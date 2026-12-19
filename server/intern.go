package main

import (
	"context"
	"crypto/rand"
	"crypto/sha256"
	"database/sql"
	"encoding/base64"
	"encoding/hex"
	"encoding/json"
	"errors"
	"log"
	"net/http"
	"net/url"
	"os"
	"regexp"
	"strconv"
	"strings"
	"sync"
	"time"

	"golang.org/x/crypto/bcrypt"
)

/*
The team panel on its own host (intern.mangoclient.com).

Logins are made in the panel: an owner or engineer creates one with a name, a
role (Owner, Engineer, Support) and a start password. On the first sign-in the
person picks their own password and sets up two-factor codes with any
authenticator app (Google Authenticator, Aegis, 1Password ...). From then on a
sign-in is name + password + the six-digit code.

The very first login comes from the server's environment: MANGO_ADMIN_LOGIN
(name, default "admin") and MANGO_ADMIN_PASSWORD, made an owner once while no
login exists at all. It too must set a new password and 2FA on first use.

Passwords are kept as bcrypt hashes; sessions as SHA-256 of a random token. A
session dies after 7 days, after 3 idle days, on sign-out, or when its login
is disabled, deleted, demoted below the panel or has its password reset.
Wrong passwords or codes slow the guesser down per address and per login.
Every change goes into the audit log.

Rights follow the login's role: Support sees everything and hands out Mango+
and custom roles; Engineer also the higher ranks except Owner, manages roles
and Support / Engineer logins; Owner everything.
*/

const (
	loginLife      = 10 * time.Minute
	sessionMaxLife = 7 * 24 * time.Hour
	sessionIdle    = 3 * 24 * time.Hour
	sessionCookie  = "__Host-mango_intern"
	loginCookie    = "__Host-mango_login"
	pendingCap     = 2000
	minPassword    = 12
	failLimit      = 4                // wrong passwords or codes in a row before the login pauses
	firstLock      = 20 * time.Minute // then 20 minutes, doubling with every further miss
	maxLock        = 24 * time.Hour
)

type Intern struct {
	host   string
	origin string
	dev    bool
	db     *sql.DB

	mu      sync.Mutex
	pending map[string]*pendingLogin // by browser secret
	authLim *ipLimiter
	linkLim *ipLimiter
	link    *linker

	mailTests map[string]time.Time // last test mail per login
}

type pendingLogin struct {
	secret   string
	login    string
	expires  time.Time
	pwOK     bool   // password checked
	newPW    bool   // must set a new password first
	setup    string // TOTP secret being set up
	attempts int
}

type account struct {
	Main      string    `json:"main,omitempty"` // uuid of the main Minecraft account
	MainName  string    `json:"mainName,omitempty"`
	Login     string    `json:"login"`
	Role      string    `json:"role"`
	TwoFA     bool      `json:"twoFactor"`
	MustReset bool      `json:"mustChangePassword"`
	Disabled  bool      `json:"disabled"`
	Created   time.Time `json:"created"`
	CreatedBy string    `json:"createdBy"`
	LastLogin time.Time `json:"lastLogin"`
	hash      string
	secret    string
	lastStep  int64
	fails     int
	lockUntil time.Time
}

const accountSchema = `
CREATE TABLE IF NOT EXISTS staff (
	login      TEXT PRIMARY KEY,
	role       TEXT NOT NULL,
	pw_hash    TEXT NOT NULL,
	must_reset INTEGER NOT NULL DEFAULT 1,
	totp       TEXT NOT NULL DEFAULT '',
	last_step  INTEGER NOT NULL DEFAULT 0,
	fails      INTEGER NOT NULL DEFAULT 0,
	lock_until INTEGER NOT NULL DEFAULT 0,
	disabled   INTEGER NOT NULL DEFAULT 0,
	created    INTEGER NOT NULL,
	created_by TEXT NOT NULL DEFAULT '',
	last_login INTEGER NOT NULL DEFAULT 0
);`

func NewIntern(host string, dev bool, db *sql.DB) (*Intern, error) {
	if _, err := db.Exec(accountSchema + linkSchema + geoSchema); err != nil {
		return nil, err
	}
	_, _ = db.Exec(`ALTER TABLE staff ADD COLUMN email TEXT NOT NULL DEFAULT ''`) // fails harmlessly once it exists
	scheme := "https://"
	if dev {
		scheme = "http://"
	}
	return &Intern{
		host: host, origin: scheme + host, dev: dev, db: db,
		pending:   map[string]*pendingLogin{},
		mailTests: map[string]time.Time{},
		authLim:   newIPLimiter(30, 10, 10_000),
		linkLim:   newIPLimiter(20, 8, 10_000),
		link:      newLinker(),
	}, nil
}

// Bootstrap makes the first login from the environment, once, while there is
// no login at all.
func (in *Intern) Bootstrap(login, password string) {
	var n int
	_ = in.db.QueryRow(`SELECT COUNT(*) FROM staff`).Scan(&n)
	if n > 0 {
		return
	}
	if password == "" {
		log.Print("intern: no login exists and MANGO_ADMIN_PASSWORD is unset - nobody can sign in")
		return
	}
	login = cleanLogin(login)
	if login == "" {
		login = "admin"
	}
	if err := in.createAccount(login, "owner", password, "env"); err != nil {
		log.Printf("intern: first login: %v", err)
		return
	}
	Audit(in.db, "env", "staff.create", login, map[string]string{"role": "owner"}, "")
	log.Printf("intern: first login %q created from the environment (owner); it must set a new password and 2FA", login)
}

var loginRe = regexp.MustCompile(`^[a-z0-9][a-z0-9._-]{1,31}$`)

func cleanLogin(s string) string {
	s = strings.ToLower(strings.TrimSpace(s))
	if !loginRe.MatchString(s) {
		return ""
	}
	return s
}

func (in *Intern) createAccount(login, role, password, by string) error {
	if !panelRole(role) {
		return errors.New("role: owner, engineer or support")
	}
	if len(password) < minPassword {
		return errors.New("password: at least 12 characters")
	}
	hash, err := bcrypt.GenerateFromPassword([]byte(password), 12)
	if err != nil {
		return err
	}
	_, err = in.db.Exec(`INSERT INTO staff (login, role, pw_hash, must_reset, created, created_by) VALUES (?, ?, ?, 1, ?, ?)`,
		login, role, string(hash), time.Now().Unix(), by)
	if err != nil && strings.Contains(err.Error(), "UNIQUE") {
		return errors.New("this login exists already")
	}
	return err
}

func (in *Intern) account(login string) (*account, bool) {
	var a account
	var must, dis int
	var created, last, lock int64
	err := in.db.QueryRow(`SELECT login, role, pw_hash, must_reset, totp, last_step, fails, lock_until, disabled, created, created_by, last_login FROM staff WHERE login = ?`, login).
		Scan(&a.Login, &a.Role, &a.hash, &must, &a.secret, &a.lastStep, &a.fails, &lock, &dis, &created, &a.CreatedBy, &last)
	if err != nil {
		return nil, false
	}
	a.MustReset, a.Disabled, a.TwoFA = must == 1, dis == 1, a.secret != ""
	a.Created, a.lockUntil = time.Unix(created, 0), time.Unix(lock, 0)
	if last > 0 {
		a.LastLogin = time.Unix(last, 0)
	}
	return &a, true
}

func (in *Intern) Handler() http.Handler {
	mux := http.NewServeMux()
	lim := func(h http.Handler) http.Handler { return in.authLim.wrap(h) }
	// signing in, step by step
	mux.Handle("/api/login/status", in.browser(method(http.MethodGet, http.HandlerFunc(in.loginStatus))))
	mux.Handle("/api/login", lim(in.browser(method(http.MethodPost, http.HandlerFunc(in.loginPassword)))))
	mux.Handle("/api/login/password", lim(in.browser(method(http.MethodPost, http.HandlerFunc(in.loginNewPassword)))))
	mux.Handle("/api/login/setup", lim(in.browser(method(http.MethodPost, http.HandlerFunc(in.loginSetup)))))
	mux.Handle("/api/login/code", lim(in.browser(method(http.MethodPost, http.HandlerFunc(in.loginCode)))))
	mux.Handle("/api/login/cancel", in.browser(method(http.MethodPost, http.HandlerFunc(in.loginCancel))))
	// the launcher linking an account (no cookies: the code is the only key)
	mux.Handle("/api/link/pending", in.linkLim.wrap(method(http.MethodPost, http.HandlerFunc(in.linkPending))))
	mux.Handle("/api/link/info", in.linkLim.wrap(method(http.MethodPost, http.HandlerFunc(in.linkInfo))))
	mux.Handle("/api/link/challenge", in.linkLim.wrap(method(http.MethodPost, http.HandlerFunc(in.linkChallenge))))
	mux.Handle("/api/link/confirm", in.linkLim.wrap(method(http.MethodPost, http.HandlerFunc(in.linkConfirm))))
	// signed in
	mux.Handle("/api/me/links", in.browser(in.signedIn(0, methods([]string{http.MethodGet, http.MethodPost}, http.HandlerFunc(in.linksAPI)))))
	mux.Handle("/api/head/", in.browser(in.signedIn(0, method(http.MethodGet, http.HandlerFunc(in.head)))))
	mux.Handle("/api/logout", in.browser(in.signedIn(0, method(http.MethodPost, http.HandlerFunc(in.logout)))))
	mux.Handle("/api/me", in.browser(in.signedIn(0, method(http.MethodGet, http.HandlerFunc(in.me)))))
	mux.Handle("/api/me/password", lim(in.browser(in.signedIn(0, method(http.MethodPost, http.HandlerFunc(in.changePassword))))))
	mux.Handle("/api/me/email", lim(in.browser(in.signedIn(0, method(http.MethodPost, http.HandlerFunc(in.emailAPI))))))
	mux.Handle("/api/me/sessions/revoke", in.browser(in.signedIn(0, method(http.MethodPost, http.HandlerFunc(in.revokeSessions)))))
	mux.Handle("/api/overview", in.browser(in.signedIn(0, method(http.MethodGet, http.HandlerFunc(handleAdminOverview)))))
	mux.Handle("/api/activity", in.browser(in.signedIn(0, method(http.MethodGet, http.HandlerFunc(handleAdminActivity)))))
	mux.Handle("/api/live", in.browser(in.signedIn(0, method(http.MethodGet, http.HandlerFunc(handleAdminLive)))))
	mux.Handle("/api/players", in.browser(in.signedIn(0, method(http.MethodGet, http.HandlerFunc(handleAdminPlayers)))))
	mux.Handle("/api/system", in.browser(in.signedIn(levelEngineer, method(http.MethodGet, http.HandlerFunc(handleAdminSystem)))))
	mux.Handle("/api/ranks", in.browser(in.signedIn(0, methods([]string{http.MethodGet, http.MethodPost}, http.HandlerFunc(in.ranksAPI)))))
	mux.Handle("/api/roles", in.browser(in.signedIn(0, methods([]string{http.MethodGet, http.MethodPost}, http.HandlerFunc(in.rolesAPI)))))
	mux.Handle("/api/staff", in.browser(in.signedIn(levelEngineer, methods([]string{http.MethodGet, http.MethodPost}, http.HandlerFunc(in.staffAPI)))))
	mux.Handle("/api/me/geo", in.browser(in.signedIn(0, methods([]string{http.MethodGet, http.MethodPost}, http.HandlerFunc(in.ownGeoAPI)))))
	mux.Handle("/api/geo", in.browser(in.signedIn(levelEngineer, methods([]string{http.MethodGet, http.MethodPost}, http.HandlerFunc(in.geoAPI)))))
	mux.Handle("/api/audit", in.browser(in.signedIn(levelEngineer, method(http.MethodGet, http.HandlerFunc(in.audit)))))
	mux.Handle("/api/", http.NotFoundHandler())
	mux.Handle("/", methods([]string{http.MethodGet, http.MethodHead}, http.HandlerFunc(handleInternSite)))
	return internHeaders(mux)
}

func internHeaders(next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		h := w.Header()
		h.Set("Content-Security-Policy", "default-src 'self'; img-src 'self' data:; script-src 'self'; style-src 'self'; connect-src 'self'; object-src 'none'; frame-ancestors 'none'; base-uri 'none'; form-action 'self'")
		h.Set("X-Content-Type-Options", "nosniff")
		h.Set("X-Frame-Options", "DENY")
		h.Set("Referrer-Policy", "no-referrer")
		h.Set("Permissions-Policy", "camera=(), microphone=(), geolocation=()")
		h.Set("Cross-Origin-Opener-Policy", "same-origin")
		h.Set("Cache-Control", "no-store")
		h.Set("X-Robots-Tag", "noindex, nofollow")
		if r.TLS != nil {
			h.Set("Strict-Transport-Security", "max-age=31536000; includeSubDomains")
		}
		next.ServeHTTP(w, r)
	})
}

// panelViews are the panel's addresses (/live, /players ...): each is the same
// page, which opens that view.
var panelViews = map[string]bool{
	"overview": true, "live": true, "servers": true, "players": true, "ranks": true,
	"account": true, "logins": true, "audit": true, "system": true, "login": true,
}

// internFiles is everything the panel page loads; nothing else is served.
var internFiles = map[string]bool{
	"admin.html": true, "admin.js": true, "admin.css": true, "icon.png": true,
	"mango-owner.png": true, "mango-engineer.png": true, "mango-support.png": true, "mango-mangoplus.png": true, "mango-member.png": true, "mango-body.png": true, "mango-leaf.png": true,
	"mango-crimson.png": true, "mango-coral.png": true, "mango-bronze.png": true, "mango-lime.png": true, "mango-emerald.png": true,
	"mango-teal.png": true, "mango-cyan.png": true, "mango-indigo.png": true, "mango-magenta.png": true, "mango-rose.png": true, "mango-silver.png": true,
	"fonts/inter-latin.woff2": true, "fonts/bricolage-latin.woff2": true,
	"fonts/jetbrains-mono-latin-400-normal.woff2": true, "fonts/jetbrains-mono-latin-500-normal.woff2": true,
}

func handleInternSite(w http.ResponseWriter, r *http.Request) {
	path := strings.TrimPrefix(r.URL.Path, "/")
	if path == "robots.txt" { // the team panel is for nobody's search results
		w.Header().Set("Content-Type", "text/plain; charset=utf-8")
		_, _ = w.Write([]byte("User-agent: *\nDisallow: /\n"))
		return
	}
	if path == "" || path == "index.html" || panelViews[strings.TrimSuffix(path, "/")] {
		path = "admin.html"
	}
	wallpaper := strings.HasPrefix(path, "wallpapers/") && strings.HasSuffix(path, ".webp") && !strings.Contains(path, "..")
	if !internFiles[path] && !wallpaper {
		http.NotFound(w, r)
		return
	}
	if wallpaper || strings.HasPrefix(path, "fonts/") {
		w.Header().Set("Cache-Control", "public, max-age=604800")
	}
	serveEmbedded(w, r, path)
}

// browser guards everything a page calls: HTTPS (outside dev), and for POST the
// page's own origin with a JSON body (no form on another site can forge that).
func (in *Intern) browser(next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		if !in.dev && r.TLS == nil {
			fail(w, http.StatusForbidden, "HTTPS only")
			return
		}
		if r.Method == http.MethodPost {
			if !strings.EqualFold(r.Header.Get("Origin"), in.origin) {
				fail(w, http.StatusForbidden, "cross-origin request denied")
				return
			}
			if !strings.HasPrefix(r.Header.Get("Content-Type"), "application/json") {
				fail(w, http.StatusUnsupportedMediaType, "JSON only")
				return
			}
		}
		next.ServeHTTP(w, r)
	})
}

func (in *Intern) setCookie(w http.ResponseWriter, name, value string, life time.Duration) {
	c := &http.Cookie{Name: in.cookieName(name), Value: value, Path: "/", HttpOnly: true, Secure: !in.dev, SameSite: http.SameSiteStrictMode, MaxAge: int(life.Seconds())}
	if life < 0 {
		c.MaxAge = -1
	}
	http.SetCookie(w, c)
}

// __Host- cookies need HTTPS; a laptop test on http://localhost drops the prefix.
func (in *Intern) cookieName(name string) string {
	if in.dev {
		return strings.TrimPrefix(name, "__Host-")
	}
	return name
}

func hashToken(t string) string {
	sum := sha256.Sum256([]byte(t))
	return hex.EncodeToString(sum[:])
}

func (in *Intern) pruneLocked(now time.Time) {
	for k, p := range in.pending {
		if now.After(p.expires) {
			delete(in.pending, k)
		}
	}
}

func (in *Intern) pendingFor(r *http.Request) *pendingLogin {
	c, err := r.Cookie(in.cookieName(loginCookie))
	if err != nil {
		return nil
	}
	in.mu.Lock()
	defer in.mu.Unlock()
	p := in.pending[c.Value]
	if p == nil || time.Now().After(p.expires) {
		return nil
	}
	return p
}

func (in *Intern) dropPending(w http.ResponseWriter, p *pendingLogin) {
	in.mu.Lock()
	delete(in.pending, p.secret)
	in.mu.Unlock()
	in.setCookie(w, loginCookie, "", -1)
}

// --- signing in -------------------------------------------------------------------

// next says what the sign-in needs now, and everything the page shows for it.
func (in *Intern) next(p *pendingLogin) map[string]any {
	a, ok := in.account(p.login)
	if !ok {
		return map[string]any{"state": "none"}
	}
	in.mu.Lock()
	newPW := p.newPW
	in.mu.Unlock()
	switch {
	case newPW:
		return map[string]any{"state": "password", "login": a.Login}
	case !a.TwoFA:
		in.mu.Lock()
		if p.setup == "" {
			p.setup = newTOTPSecret()
		}
		secret := p.setup
		in.mu.Unlock()
		uri := totpURI(a.Login, secret)
		svg, _ := qrSVG(uri)
		return map[string]any{"state": "setup", "login": a.Login, "secret": secret, "uri": uri,
			"qr": "data:image/svg+xml;base64," + base64.StdEncoding.EncodeToString([]byte(svg))}
	default:
		return map[string]any{"state": "code", "login": a.Login}
	}
}

func (in *Intern) loginStatus(w http.ResponseWriter, r *http.Request) {
	if s := in.session(r); s != nil {
		writeJSON(w, map[string]any{"state": "signedin"})
		return
	}
	p := in.pendingFor(r)
	if p == nil || !p.pwOK {
		writeJSON(w, map[string]any{"state": "none"})
		return
	}
	writeJSON(w, in.next(p))
}

// bad counts a wrong password or code against the login. From the 4th miss in
// a row the login pauses for 20 minutes, and every further miss doubles that,
// up to a day. A right sign-in clears it.
func (in *Intern) bad(a *account, r *http.Request, what string) {
	fails := a.fails + 1
	lock := int64(0)
	if fails >= failLimit {
		d := firstLock << uint(fails-failLimit)
		if d > maxLock || d <= 0 {
			d = maxLock
		}
		lock = time.Now().Add(d).Unix()
	}
	_, _ = in.db.Exec(`UPDATE staff SET fails = ?, lock_until = ? WHERE login = ?`, fails, lock, a.Login)
	Audit(in.db, a.Login, what, a.Login, map[string]int{"fails": fails}, clientIP(r))
}

// paused answers a sign-in while the login is paused: 429 with how long.
func paused(w http.ResponseWriter, until time.Time) {
	secs := int(time.Until(until).Seconds()) + 1
	w.Header().Set("Retry-After", strconv.Itoa(secs))
	w.Header().Set("Content-Type", "application/json")
	w.WriteHeader(http.StatusTooManyRequests)
	_ = json.NewEncoder(w).Encode(map[string]any{"error": "too many wrong tries, try again later", "retryAfter": secs})
}

// dummyHash makes an unknown login cost the same bcrypt work as a known one.
var dummyHash, _ = bcrypt.GenerateFromPassword([]byte("no such login, same work"), 12)

func (in *Intern) loginPassword(w http.ResponseWriter, r *http.Request) {
	var body struct {
		Login    string `json:"login"`
		Password string `json:"password"`
	}
	if !readJSON(w, r, &body) {
		return
	}
	a, ok := in.account(cleanLogin(body.Login))
	if !ok {
		_ = bcrypt.CompareHashAndPassword(dummyHash, []byte(body.Password))
		fail(w, http.StatusUnauthorized, "wrong login or password")
		return
	}
	if time.Now().Before(a.lockUntil) {
		paused(w, a.lockUntil)
		return
	}
	if bcrypt.CompareHashAndPassword([]byte(a.hash), []byte(body.Password)) != nil {
		in.bad(a, r, "login.password.failed")
		if a.fails+1 >= failLimit {
			acc, _ := in.account(a.Login)
			paused(w, acc.lockUntil)
			return
		}
		fail(w, http.StatusUnauthorized, "wrong login or password")
		return
	}
	if in.geoHeld(a.Login) {
		fail(w, http.StatusForbidden, "held: a sign-in from a new country waits for approval")
		return
	}
	if a.Disabled {
		fail(w, http.StatusForbidden, "this login is disabled")
		return
	}
	now := time.Now()
	in.mu.Lock()
	in.pruneLocked(now)
	if len(in.pending) >= pendingCap {
		in.mu.Unlock()
		fail(w, http.StatusServiceUnavailable, "too many sign-ins at once, try again in a minute")
		return
	}
	if c, err := r.Cookie(in.cookieName(loginCookie)); err == nil {
		delete(in.pending, c.Value)
	}
	p := &pendingLogin{secret: randomToken(), login: a.Login, expires: now.Add(loginLife), pwOK: true, newPW: a.MustReset}
	in.pending[p.secret] = p
	in.mu.Unlock()
	in.setCookie(w, loginCookie, p.secret, loginLife)
	writeJSON(w, in.next(p))
}

func (in *Intern) loginNewPassword(w http.ResponseWriter, r *http.Request) {
	p := in.pendingFor(r)
	if p == nil || !p.pwOK || !p.newPW {
		fail(w, http.StatusUnauthorized, "start again")
		return
	}
	var body struct {
		Password string `json:"password"`
	}
	if !readJSON(w, r, &body) {
		return
	}
	a, ok := in.account(p.login)
	if !ok {
		fail(w, http.StatusUnauthorized, "start again")
		return
	}
	if err := checkPassword(body.Password, a.Login); err != nil {
		fail(w, http.StatusBadRequest, err.Error())
		return
	}
	if bcrypt.CompareHashAndPassword([]byte(a.hash), []byte(body.Password)) == nil {
		fail(w, http.StatusBadRequest, "pick a password other than the start password")
		return
	}
	hash, err := bcrypt.GenerateFromPassword([]byte(body.Password), 12)
	if err != nil {
		fail(w, http.StatusInternalServerError, "could not save the password")
		return
	}
	_, _ = in.db.Exec(`UPDATE staff SET pw_hash = ?, must_reset = 0 WHERE login = ?`, string(hash), a.Login)
	in.mu.Lock()
	p.newPW = false
	in.mu.Unlock()
	Audit(in.db, a.Login, "password.set", a.Login, nil, clientIP(r))
	writeJSON(w, in.next(p))
}

func checkPassword(pw, login string) error {
	if len([]rune(pw)) < minPassword {
		return errors.New("password: at least 12 characters")
	}
	if len(pw) > 200 {
		return errors.New("password: at most 200 characters")
	}
	if strings.Contains(strings.ToLower(pw), login) {
		return errors.New("password: must not contain the login name")
	}
	return nil
}

func (in *Intern) loginSetup(w http.ResponseWriter, r *http.Request) {
	p := in.pendingFor(r)
	if p == nil || !p.pwOK || p.newPW || p.setup == "" {
		fail(w, http.StatusUnauthorized, "start again")
		return
	}
	var body struct {
		Code string `json:"code"`
	}
	if !readJSON(w, r, &body) {
		return
	}
	a, ok := in.account(p.login)
	if !ok || a.TwoFA {
		fail(w, http.StatusConflict, "2FA is already set up for this login")
		return
	}
	step, good := checkTOTP(p.setup, body.Code, 0, time.Now())
	if !good {
		in.mu.Lock()
		p.attempts++
		tooMany := p.attempts >= 6
		in.mu.Unlock()
		if tooMany {
			in.dropPending(w, p)
			fail(w, http.StatusTooManyRequests, "too many wrong codes, sign in again")
			return
		}
		fail(w, http.StatusUnauthorized, "wrong code - check the time on your phone")
		return
	}
	_, _ = in.db.Exec(`UPDATE staff SET totp = ?, last_step = ? WHERE login = ? AND totp = ''`, p.setup, step, a.Login)
	Audit(in.db, a.Login, "2fa.setup", a.Login, nil, clientIP(r))
	in.finish(w, r, p, a)
}

func (in *Intern) loginCode(w http.ResponseWriter, r *http.Request) {
	p := in.pendingFor(r)
	if p == nil || !p.pwOK || p.newPW {
		fail(w, http.StatusUnauthorized, "start again")
		return
	}
	var body struct {
		Code string `json:"code"`
	}
	if !readJSON(w, r, &body) {
		return
	}
	a, ok := in.account(p.login)
	if !ok || !a.TwoFA {
		fail(w, http.StatusUnauthorized, "start again")
		return
	}
	if time.Now().Before(a.lockUntil) {
		paused(w, a.lockUntil)
		return
	}
	step, good := checkTOTP(a.secret, body.Code, a.lastStep, time.Now())
	if !good {
		in.bad(a, r, "login.code.failed")
		if a.fails+1 >= failLimit {
			in.dropPending(w, p)
			acc, _ := in.account(a.Login)
			paused(w, acc.lockUntil)
			return
		}
		fail(w, http.StatusUnauthorized, "wrong code")
		return
	}
	// the step is stored only if it is newer: two tabs cannot use one code twice
	res, err := in.db.Exec(`UPDATE staff SET last_step = ? WHERE login = ? AND last_step < ?`, step, a.Login, step)
	if err != nil {
		fail(w, http.StatusInternalServerError, "try again")
		return
	}
	if k, _ := res.RowsAffected(); k == 0 {
		fail(w, http.StatusUnauthorized, "this code was used already, wait for the next one")
		return
	}
	in.finish(w, r, p, a)
}

func (in *Intern) finish(w http.ResponseWriter, r *http.Request, p *pendingLogin, a *account) {
	in.dropPending(w, p)
	ok, country := in.geoCheck(a.Login, clientIP(r))
	if !ok {
		w.Header().Set("Content-Type", "application/json")
		w.WriteHeader(http.StatusForbidden)
		_ = json.NewEncoder(w).Encode(map[string]any{"error": "held: a sign-in from a new country waits for approval", "country": country})
		return
	}
	_, _ = in.db.Exec(`UPDATE staff SET fails = 0, lock_until = 0, last_login = ? WHERE login = ?`, time.Now().Unix(), a.Login)
	in.startSession(w, r, a.Login)
	Audit(in.db, a.Login, "login", a.Login, map[string]string{"role": a.Role}, clientIP(r))
	subject, text := mailSignIn(a.Login, clientIP(r), country, r.UserAgent(), time.Now())
	in.notify(a.Login, subject, text)
	writeJSON(w, map[string]any{"ok": true})
}

func (in *Intern) loginCancel(w http.ResponseWriter, r *http.Request) {
	if p := in.pendingFor(r); p != nil {
		in.dropPending(w, p)
	}
	writeJSON(w, map[string]any{"ok": true})
}

// --- sessions -------------------------------------------------------------------

type session struct {
	hash    string
	login   string
	role    string
	created time.Time
}

func (in *Intern) startSession(w http.ResponseWriter, r *http.Request, login string) {
	token := randomToken()
	now := time.Now()
	_, err := in.db.Exec(`INSERT INTO sessions (hash, uuid, created, expires, seen, ip, agent) VALUES (?, ?, ?, ?, ?, ?, ?)`,
		hashToken(token), login, now.Unix(), now.Add(sessionMaxLife).Unix(), now.Unix(), clientIP(r), clip(r.UserAgent(), 200))
	if err != nil {
		fail(w, http.StatusInternalServerError, "could not start a session")
		return
	}
	in.setCookie(w, sessionCookie, token, sessionMaxLife)
}

// session is the signed-in login behind this request, or nil. Role and state
// are read live: disabling or demoting a login ends its sessions at once.
func (in *Intern) session(r *http.Request) *session {
	c, err := r.Cookie(in.cookieName(sessionCookie))
	if err != nil || len(c.Value) < 32 {
		return nil
	}
	h := hashToken(c.Value)
	var login string
	var created, expires, seen int64
	if in.db.QueryRow(`SELECT uuid, created, expires, seen FROM sessions WHERE hash = ?`, h).Scan(&login, &created, &expires, &seen) != nil {
		return nil
	}
	now := time.Now()
	if now.Unix() > expires || now.Sub(time.Unix(seen, 0)) > sessionIdle {
		_, _ = in.db.Exec(`DELETE FROM sessions WHERE hash = ?`, h)
		return nil
	}
	a, ok := in.account(login)
	if !ok || a.Disabled || !panelRole(a.Role) || !a.TwoFA || a.MustReset {
		_, _ = in.db.Exec(`DELETE FROM sessions WHERE uuid = ?`, login)
		return nil
	}
	if now.Sub(time.Unix(seen, 0)) > time.Minute {
		_, _ = in.db.Exec(`UPDATE sessions SET seen = ? WHERE hash = ?`, now.Unix(), h)
	}
	return &session{hash: h, login: a.Login, role: a.Role, created: time.Unix(created, 0)}
}

func (in *Intern) signedIn(need int, next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		s := in.session(r)
		if s == nil {
			fail(w, http.StatusUnauthorized, "sign in first")
			return
		}
		if levelOf(s.role) < need {
			fail(w, http.StatusForbidden, "your role may not do this")
			return
		}
		next.ServeHTTP(w, r.WithContext(context.WithValue(r.Context(), sessionCtx{}, s)))
	})
}

type sessionCtx struct{}

func sessionOf(r *http.Request) *session {
	s, _ := r.Context().Value(sessionCtx{}).(*session)
	return s
}

func (in *Intern) logout(w http.ResponseWriter, r *http.Request) {
	s := sessionOf(r)
	_, _ = in.db.Exec(`DELETE FROM sessions WHERE hash = ?`, s.hash)
	in.setCookie(w, sessionCookie, "", -1)
	Audit(in.db, s.login, "logout", s.login, nil, clientIP(r))
	writeJSON(w, map[string]any{"ok": true})
}

func (in *Intern) me(w http.ResponseWriter, r *http.Request) {
	s := sessionOf(r)
	a, _ := in.account(s.login)
	type sess struct {
		ID      string    `json:"id"`
		Created time.Time `json:"created"`
		Seen    time.Time `json:"seen"`
		IP      string    `json:"ip"`
		Agent   string    `json:"agent"`
		Current bool      `json:"current"`
	}
	sessions := []sess{}
	if rows, err := in.db.Query(`SELECT hash, created, seen, ip, agent FROM sessions WHERE uuid = ? ORDER BY seen DESC`, s.login); err == nil {
		for rows.Next() {
			var x sess
			var h string
			var c, se int64
			if rows.Scan(&h, &c, &se, &x.IP, &x.Agent) == nil {
				x.ID, x.Created, x.Seen, x.Current = h[:16], time.Unix(c, 0), time.Unix(se, 0), h == s.hash
				sessions = append(sessions, x)
			}
		}
		rows.Close()
	}
	links := in.links(s.login)
	writeJSON(w, map[string]any{"login": s.login, "role": s.role, "level": levelOf(s.role), "account": a, "sessions": sessions, "email": in.emailOf(s.login),
		"accounts": links, "main": in.mainUUID(s.login), "needsLink": len(links) == 0})
}

func (in *Intern) changePassword(w http.ResponseWriter, r *http.Request) {
	s := sessionOf(r)
	var body struct {
		Current string `json:"current"`
		New     string `json:"new"`
		Code    string `json:"code"`
	}
	if !readJSON(w, r, &body) {
		return
	}
	a, _ := in.account(s.login)
	if bcrypt.CompareHashAndPassword([]byte(a.hash), []byte(body.Current)) != nil {
		in.bad(a, r, "password.change.failed")
		fail(w, http.StatusUnauthorized, "the current password is wrong")
		return
	}
	step, good := checkTOTP(a.secret, body.Code, a.lastStep, time.Now())
	if !good {
		in.bad(a, r, "password.change.failed")
		fail(w, http.StatusUnauthorized, "wrong code")
		return
	}
	if err := checkPassword(body.New, a.Login); err != nil {
		fail(w, http.StatusBadRequest, err.Error())
		return
	}
	hash, err := bcrypt.GenerateFromPassword([]byte(body.New), 12)
	if err != nil {
		fail(w, http.StatusInternalServerError, "could not save the password")
		return
	}
	_, _ = in.db.Exec(`UPDATE staff SET pw_hash = ?, last_step = ?, fails = 0 WHERE login = ?`, string(hash), step, a.Login)
	_, _ = in.db.Exec(`DELETE FROM sessions WHERE uuid = ? AND hash <> ?`, a.Login, s.hash)
	Audit(in.db, a.Login, "password.change", a.Login, nil, clientIP(r))
	subject, text := mailChange(a.Login, "Your password was changed, and all your other devices were signed out.", time.Now())
	in.notify(a.Login, subject, text)
	writeJSON(w, map[string]any{"ok": true})
}

// emailAPI sets the login's own address for alerts (needs a 2FA code, so a
// stolen session cannot redirect them) or sends a test mail to it.
func (in *Intern) emailAPI(w http.ResponseWriter, r *http.Request) {
	s := sessionOf(r)
	var body struct {
		Action string `json:"action"`
		Email  string `json:"email"`
		Code   string `json:"code"`
	}
	if !readJSON(w, r, &body) {
		return
	}
	a, _ := in.account(s.login)
	switch body.Action {
	case "set":
		email, ok := cleanEmail(body.Email)
		if !ok {
			fail(w, http.StatusBadRequest, "that is not an e-mail address")
			return
		}
		step, good := checkTOTP(a.secret, body.Code, a.lastStep, time.Now())
		if !good {
			in.bad(a, r, "email.change.failed")
			fail(w, http.StatusUnauthorized, "wrong code")
			return
		}
		old := in.emailOf(a.Login)
		_, _ = in.db.Exec(`UPDATE staff SET email = ?, last_step = ?, fails = 0 WHERE login = ?`, email, step, a.Login)
		Audit(in.db, a.Login, "email.change", a.Login, nil, clientIP(r))
		if old != "" && old != email {
			what := "The e-mail address for your alerts was changed. Mails now go to " + email + "."
			if email == "" {
				what = "The e-mail address for your alerts was removed. No more mails are sent."
			}
			subject, text := mailChange(a.Login, what, time.Now())
			mailTo(old, subject, text)
		}
		writeJSON(w, map[string]any{"ok": true, "email": email})
	case "test":
		email := in.emailOf(a.Login)
		if email == "" {
			fail(w, http.StatusBadRequest, "save an e-mail address first")
			return
		}
		if !mailReady() {
			fail(w, http.StatusServiceUnavailable, "mail sending is not set up on the server yet")
			return
		}
		in.mu.Lock()
		last := in.mailTests[a.Login]
		if time.Since(last) < time.Minute {
			in.mu.Unlock()
			fail(w, http.StatusTooManyRequests, "wait a minute before the next test mail")
			return
		}
		in.mailTests[a.Login] = time.Now()
		in.mu.Unlock()
		mailTo(email, "MangoClient test mail", "Hi "+a.Login+",\n\nthis is a test. Mails from the team panel reach you at this address.")
		writeJSON(w, map[string]any{"ok": true})
	default:
		fail(w, http.StatusBadRequest, "unknown action")
	}
}

func (in *Intern) revokeSessions(w http.ResponseWriter, r *http.Request) {
	s := sessionOf(r)
	var body struct {
		ID     string `json:"id"`
		Others bool   `json:"others"`
	}
	if !readJSON(w, r, &body) {
		return
	}
	if body.Others {
		_, _ = in.db.Exec(`DELETE FROM sessions WHERE uuid = ? AND hash <> ?`, s.login, s.hash)
	} else if len(body.ID) == 16 {
		_, _ = in.db.Exec(`DELETE FROM sessions WHERE uuid = ? AND substr(hash, 1, 16) = ? AND hash <> ?`, s.login, body.ID, s.hash)
	}
	Audit(in.db, s.login, "sessions.revoke", s.login, body, clientIP(r))
	writeJSON(w, map[string]any{"ok": true})
}

// --- logins (owner and engineer) ------------------------------------------------------

// mayManage: owners manage every login; engineers manage support and engineer
// logins, never an owner.
func mayManage(actor, targetRole string) bool {
	if actor == "owner" {
		return true
	}
	return actor == "engineer" && targetRole != "owner"
}

func newStartPassword() string {
	b := make([]byte, 12)
	if _, err := rand.Read(b); err != nil {
		panic(err)
	}
	return base64.RawURLEncoding.EncodeToString(b) // 16 characters
}

func (in *Intern) staffAPI(w http.ResponseWriter, r *http.Request) {
	s := sessionOf(r)
	if r.Method == http.MethodGet {
		rows, err := in.db.Query(`SELECT login FROM staff ORDER BY created`)
		if err != nil {
			fail(w, http.StatusInternalServerError, "could not read the logins")
			return
		}
		var logins []string
		for rows.Next() {
			var l string
			if rows.Scan(&l) == nil {
				logins = append(logins, l)
			}
		}
		rows.Close()
		out := []*account{}
		for _, l := range logins {
			if a, ok := in.account(l); ok {
				for _, m := range in.links(l) {
					if m.Main {
						a.Main, a.MainName = m.UUID, m.Name
					}
				}
				out = append(out, a)
			}
		}
		writeJSON(w, map[string]any{"logins": out, "you": map[string]any{"login": s.login, "role": s.role}})
		return
	}
	var body struct {
		Action   string `json:"action"`
		Login    string `json:"login"`
		Role     string `json:"role"`
		Password string `json:"password"`
	}
	if !readJSON(w, r, &body) {
		return
	}
	login := cleanLogin(body.Login)
	if login == "" {
		fail(w, http.StatusBadRequest, "login: 2 to 32 characters, a-z 0-9 . _ -")
		return
	}
	ip := clientIP(r)
	if body.Action == "create" {
		if !panelRole(body.Role) || !mayManage(s.role, body.Role) {
			fail(w, http.StatusForbidden, "your role may not create this login")
			return
		}
		pw := body.Password
		generated := pw == ""
		if generated {
			pw = newStartPassword()
		}
		if err := in.createAccount(login, body.Role, pw, s.login); err != nil {
			fail(w, http.StatusBadRequest, err.Error())
			return
		}
		Audit(in.db, s.login, "staff.create", login, map[string]string{"role": body.Role}, ip)
		out := map[string]any{"ok": true}
		if generated {
			out["password"] = pw // shown once, never stored in clear
		}
		writeJSON(w, out)
		return
	}
	a, ok := in.account(login)
	if !ok {
		fail(w, http.StatusNotFound, "no such login")
		return
	}
	if login == s.login {
		fail(w, http.StatusBadRequest, "change your own login under Konto")
		return
	}
	if !mayManage(s.role, a.Role) {
		fail(w, http.StatusForbidden, "your role may not change this login")
		return
	}
	endSessions := func() { _, _ = in.db.Exec(`DELETE FROM sessions WHERE uuid = ?`, login) }
	changed := func(what string) {
		subject, text := mailChange(login, what, time.Now())
		in.notify(login, subject, text)
	}
	switch body.Action {
	case "reset-password":
		pw := newStartPassword()
		hash, err := bcrypt.GenerateFromPassword([]byte(pw), 12)
		if err != nil {
			fail(w, http.StatusInternalServerError, "could not reset")
			return
		}
		_, _ = in.db.Exec(`UPDATE staff SET pw_hash = ?, must_reset = 1, fails = 0, lock_until = 0 WHERE login = ?`, string(hash), login)
		endSessions()
		Audit(in.db, s.login, "staff.reset-password", login, nil, ip)
		changed("Your password was reset by " + s.login + ". You pick a new one at your next sign-in. All your devices were signed out.")
		writeJSON(w, map[string]any{"ok": true, "password": pw})
	case "reset-2fa":
		_, _ = in.db.Exec(`UPDATE staff SET totp = '', last_step = 0 WHERE login = ?`, login)
		endSessions()
		Audit(in.db, s.login, "staff.reset-2fa", login, nil, ip)
		changed("Your two-factor codes were reset by " + s.login + ". You set them up again at your next sign-in. All your devices were signed out.")
		writeJSON(w, map[string]any{"ok": true})
	case "role":
		if !panelRole(body.Role) || !mayManage(s.role, body.Role) {
			fail(w, http.StatusForbidden, "your role may not give this role")
			return
		}
		if a.Role == "owner" && body.Role != "owner" && in.owners() <= 1 {
			fail(w, http.StatusBadRequest, "there must always be one owner")
			return
		}
		_, _ = in.db.Exec(`UPDATE staff SET role = ? WHERE login = ?`, body.Role, login)
		Audit(in.db, s.login, "staff.role", login, map[string]string{"from": a.Role, "to": body.Role}, ip)
		changed("Your role was changed from " + a.Role + " to " + body.Role + " by " + s.login + ".")
		writeJSON(w, map[string]any{"ok": true})
	case "disable", "enable":
		if body.Action == "disable" && a.Role == "owner" && in.owners() <= 1 {
			fail(w, http.StatusBadRequest, "there must always be one owner")
			return
		}
		dis := 0
		if body.Action == "disable" {
			dis = 1
			endSessions()
		}
		_, _ = in.db.Exec(`UPDATE staff SET disabled = ? WHERE login = ?`, dis, login)
		Audit(in.db, s.login, "staff."+body.Action, login, nil, ip)
		if dis == 1 {
			changed("Your login was locked by " + s.login + ". You cannot sign in until it is unlocked.")
		} else {
			changed("Your login was unlocked by " + s.login + ". You can sign in again.")
		}
		writeJSON(w, map[string]any{"ok": true})
	case "delete":
		if a.Role == "owner" && in.owners() <= 1 {
			fail(w, http.StatusBadRequest, "there must always be one owner")
			return
		}
		changed("Your login was deleted by " + s.login + ". You can no longer sign in to the team panel.") // before the address is gone
		_, _ = in.db.Exec(`DELETE FROM staff WHERE login = ?`, login)
		_, _ = in.db.Exec(`DELETE FROM mc_links WHERE login = ?`, login)
		endSessions()
		Audit(in.db, s.login, "staff.delete", login, map[string]string{"role": a.Role}, ip)
		writeJSON(w, map[string]any{"ok": true})
	default:
		fail(w, http.StatusBadRequest, "unknown action")
	}
}

func (in *Intern) owners() int {
	var n int
	_ = in.db.QueryRow(`SELECT COUNT(*) FROM staff WHERE role = 'owner' AND disabled = 0`).Scan(&n)
	return n
}

// --- in-game ranks and roles ----------------------------------------------------------

func (in *Intern) ranksAPI(w http.ResponseWriter, r *http.Request) {
	s := sessionOf(r)
	if r.Method == http.MethodGet {
		writeJSON(w, map[string]any{"ranks": ranks.All(), "order": rankOrderNow(), "labels": rankLabelsNow(), "roles": roleList(), "you": map[string]any{"login": s.login, "role": s.role, "level": levelOf(s.role)}})
		return
	}
	var body struct {
		Action string `json:"action"`
		Rank   string `json:"rank"`
		Name   string `json:"name"`
		UUID   string `json:"uuid"`
	}
	if !readJSON(w, r, &body) {
		return
	}
	switch body.Action {
	case "add":
		if !mayGive(s.role, body.Rank) {
			fail(w, http.StatusForbidden, "your role may not give this rank")
			return
		}
		// moving someone out of a rank you may not touch is not allowed either
		if p, err := resolveName(clip(body.Name, 16)); err == nil {
			cur := ranks.Of(p.UUID)
			if cur != "" && !mayGive(s.role, cur) {
				fail(w, http.StatusForbidden, "this player holds a rank your role may not change")
				return
			}
			if cur == "owner" && body.Rank != "owner" && ranks.Count("owner") <= 1 {
				fail(w, http.StatusBadRequest, "there must always be one owner")
				return
			}
		}
		member, err := ranks.Add(body.Rank, clip(body.Name, 16))
		if err != nil {
			fail(w, http.StatusBadRequest, err.Error())
			return
		}
		Audit(in.db, s.login, "rank.add", member.UUID, map[string]string{"rank": body.Rank, "name": member.Name}, clientIP(r))
		writeJSON(w, map[string]any{"ok": true, "member": member})
	case "remove":
		if !mayGive(s.role, body.Rank) {
			fail(w, http.StatusForbidden, "your role may not take this rank")
			return
		}
		uuid := normaliseUUID(body.UUID)
		if body.Rank == "owner" && ranks.Count("owner") <= 1 {
			fail(w, http.StatusBadRequest, "there must always be one owner")
			return
		}
		name := ranks.NameOf(uuid)
		if err := ranks.Remove(body.Rank, uuid); err != nil {
			fail(w, http.StatusBadRequest, err.Error())
			return
		}
		Audit(in.db, s.login, "rank.remove", uuid, map[string]string{"rank": body.Rank, "name": name}, clientIP(r))
		writeJSON(w, map[string]any{"ok": true})
	default:
		fail(w, http.StatusBadRequest, "unknown action")
	}
}

func (in *Intern) rolesAPI(w http.ResponseWriter, r *http.Request) {
	s := sessionOf(r)
	if r.Method == http.MethodGet {
		type row struct {
			Role
			Members int `json:"members"`
		}
		all := ranks.All()
		out := []row{}
		for _, x := range roleList() {
			out = append(out, row{Role: x, Members: len(all[x.ID])})
		}
		writeJSON(w, map[string]any{"roles": out, "palette": palette, "you": map[string]any{"role": s.role, "level": levelOf(s.role)}})
		return
	}
	if levelOf(s.role) < levelEngineer {
		fail(w, http.StatusForbidden, "only engineers and owners manage roles")
		return
	}
	var body struct {
		Action string   `json:"action"`
		ID     string   `json:"id"`
		Label  string   `json:"label"`
		Color  string   `json:"color"`
		Mango  string   `json:"mango"`
		IDs    []string `json:"ids"`
	}
	if !readJSON(w, r, &body) {
		return
	}
	switch body.Action {
	case "create":
		x, err := ranks.CreateRole(body.Label, body.Mango)
		if err != nil {
			fail(w, http.StatusBadRequest, err.Error())
			return
		}
		Audit(in.db, s.login, "role.create", x.ID, map[string]string{"label": x.Label, "mango": x.Mango}, clientIP(r))
		writeJSON(w, map[string]any{"ok": true, "role": x})
	case "update":
		if err := ranks.UpdateRole(body.ID, body.Label, body.Mango); err != nil {
			fail(w, http.StatusBadRequest, err.Error())
			return
		}
		Audit(in.db, s.login, "role.update", body.ID, map[string]string{"label": body.Label, "mango": body.Mango}, clientIP(r))
		writeJSON(w, map[string]any{"ok": true})
	case "order":
		if err := ranks.SetOrder(s.role, body.IDs); err != nil {
			fail(w, http.StatusBadRequest, err.Error())
			return
		}
		Audit(in.db, s.login, "role.order", "", map[string]any{"order": body.IDs}, clientIP(r))
		writeJSON(w, map[string]any{"ok": true, "order": rankOrderNow()})
	case "delete":
		label := rankLabelsNow()[body.ID]
		n, err := ranks.DeleteRole(body.ID)
		if err != nil {
			fail(w, http.StatusBadRequest, err.Error())
			return
		}
		Audit(in.db, s.login, "role.delete", body.ID, map[string]any{"label": label, "members": n}, clientIP(r))
		writeJSON(w, map[string]any{"ok": true})
	default:
		fail(w, http.StatusBadRequest, "unknown action")
	}
}

func (in *Intern) audit(w http.ResponseWriter, r *http.Request) {
	rows := AuditLog(in.db, 300)
	names := map[string]string{}
	for _, row := range rows {
		for _, u := range []string{row.Actor, row.Target} {
			if _, ok := names[u]; !ok && len(u) == 32 {
				names[u] = ranks.NameOf(u)
			}
		}
	}
	writeJSON(w, map[string]any{"entries": rows, "names": names})
}

// The host the panel lives on, as the server sees it.
func internHost() (string, bool) {
	if h := strings.TrimSpace(strings.ToLower(os.Getenv("MANGO_INTERN_DOMAIN"))); h != "" {
		return h, false
	}
	if dev := os.Getenv("MANGO_INTERN_DEV"); dev != "" { // e.g. MANGO_INTERN_DEV=localhost:8455
		if u, err := url.Parse("http://" + dev); err == nil {
			return u.Host, true
		}
	}
	return "", false
}

func itoa(n int) string { return strconv.Itoa(n) }
