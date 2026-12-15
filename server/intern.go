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
	"net/http"
	"net/url"
	"os"
	"strconv"
	"strings"
	"sync"
	"time"

	"github.com/go-webauthn/webauthn/protocol"
	"github.com/go-webauthn/webauthn/webauthn"
)

/*
The team panel on its own host (intern.mangoclient.com).

Who may sign in is decided by the in-game ranks: Owner and Support. There are
no passwords. Signing in takes two proofs:

 1. The Minecraft account. The browser shows a short code; the team member
    types it into the launcher, which proves its account to us the way a
    Minecraft server checks a player at join (Mojang's session server). Only
    then does the browser learn whose sign-in it is.
 2. A passkey (fingerprint, Windows Hello, phone, security key), bound to this
    host so a look-alike site cannot use it. Someone with no passkey yet
    registers one at this step; that is the only moment the Minecraft account
    alone is enough, and it is logged.

Sessions are random tokens; the database keeps only their SHA-256. A session
dies after 12 hours, after 2 idle hours, on sign-out, or the moment its owner
loses the Owner / Support rank. Every change goes into the audit log.

Support may see everything and hand out or take back Mango+. Owner may also
change Owner and Support, reset someone's passkeys, and read the audit log.
*/

const (
	loginLife      = 5 * time.Minute
	sessionMaxLife = 12 * time.Hour
	sessionIdle    = 2 * time.Hour
	sessionCookie  = "__Host-mango_intern"
	loginCookie    = "__Host-mango_login"
	codeAlphabet   = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789" // no 0/O, 1/I
	pendingCap     = 2000
)

type Intern struct {
	host   string // intern.mangoclient.com (or localhost:port in dev)
	origin string // https://intern.mangoclient.com
	dev    bool   // plain http on localhost, for testing on a laptop
	db     *sql.DB
	wa     *webauthn.WebAuthn

	mu      sync.Mutex
	pending map[string]*pendingLogin // by browser secret
	byCode  map[string]*pendingLogin
	adding  map[string]*webauthn.SessionData // passkey being added while signed in, by session hash
	codeLim *ipLimiter
	authLim *ipLimiter
}

type pendingLogin struct {
	secret   string
	code     string
	expires  time.Time
	serverID string
	tries    int
	uuid     string // set once the launcher proved the account
	name     string
	ceremony *webauthn.SessionData
	register bool
}

// staffUser is what the passkey library needs to know about a team member.
type staffUser struct {
	uuid  string
	name  string
	creds []webauthn.Credential
}

func (u staffUser) WebAuthnID() []byte                         { b, _ := hex.DecodeString(u.uuid); return b }
func (u staffUser) WebAuthnName() string                       { return u.name }
func (u staffUser) WebAuthnDisplayName() string                { return u.name }
func (u staffUser) WebAuthnCredentials() []webauthn.Credential { return u.creds }

func NewIntern(host string, dev bool, db *sql.DB) (*Intern, error) {
	scheme := "https://"
	if dev {
		scheme = "http://"
	}
	rpid := host
	if i := strings.LastIndex(rpid, ":"); i >= 0 {
		rpid = rpid[:i]
	}
	wa, err := webauthn.New(&webauthn.Config{
		RPID:          rpid,
		RPDisplayName: "MangoClient Intern",
		RPOrigins:     []string{scheme + host},
	})
	if err != nil {
		return nil, err
	}
	return &Intern{
		host: host, origin: scheme + host, dev: dev, db: db, wa: wa,
		pending: map[string]*pendingLogin{}, byCode: map[string]*pendingLogin{}, adding: map[string]*webauthn.SessionData{},
		codeLim: newIPLimiter(20, 10, 10_000), authLim: newIPLimiter(30, 15, 10_000),
	}, nil
}

// EnsureOwner makes sure the owner named in the environment holds the Owner
// rank, so the very first sign-in is possible.
func (in *Intern) EnsureOwner(uuid string) {
	if normaliseUUID(uuid) != "" {
		ApplyStaffEnv(in.db, "owner:"+uuid)
	}
}

func (in *Intern) Handler() http.Handler {
	mux := http.NewServeMux()
	// the launcher (no cookies, no browser)
	mux.Handle("/api/device/challenge", in.limit(in.codeLim, method(http.MethodPost, http.HandlerFunc(in.deviceChallenge))))
	mux.Handle("/api/device/confirm", in.limit(in.codeLim, method(http.MethodPost, http.HandlerFunc(in.deviceConfirm))))
	// the browser, before a session
	mux.Handle("/api/login/start", in.limit(in.authLim, in.browser(method(http.MethodPost, http.HandlerFunc(in.loginStart)))))
	mux.Handle("/api/login/status", in.browser(method(http.MethodGet, http.HandlerFunc(in.loginStatus))))
	mux.Handle("/api/login/passkey/options", in.limit(in.authLim, in.browser(method(http.MethodPost, http.HandlerFunc(in.passkeyOptions)))))
	mux.Handle("/api/login/passkey/finish", in.limit(in.authLim, in.browser(method(http.MethodPost, http.HandlerFunc(in.passkeyFinish)))))
	// signed in
	mux.Handle("/api/logout", in.browser(in.signedIn(0, method(http.MethodPost, http.HandlerFunc(in.logout)))))
	mux.Handle("/api/me", in.browser(in.signedIn(0, method(http.MethodGet, http.HandlerFunc(in.me)))))
	mux.Handle("/api/me/passkeys/options", in.browser(in.signedIn(0, method(http.MethodPost, http.HandlerFunc(in.addPasskeyOptions)))))
	mux.Handle("/api/me/passkeys/finish", in.browser(in.signedIn(0, method(http.MethodPost, http.HandlerFunc(in.addPasskeyFinish)))))
	mux.Handle("/api/me/passkeys/remove", in.browser(in.signedIn(0, method(http.MethodPost, http.HandlerFunc(in.removePasskey)))))
	mux.Handle("/api/me/sessions/revoke", in.browser(in.signedIn(0, method(http.MethodPost, http.HandlerFunc(in.revokeSessions)))))
	mux.Handle("/api/overview", in.browser(in.signedIn(0, method(http.MethodGet, http.HandlerFunc(handleAdminOverview)))))
	mux.Handle("/api/live", in.browser(in.signedIn(0, method(http.MethodGet, http.HandlerFunc(handleAdminLive)))))
	mux.Handle("/api/players", in.browser(in.signedIn(0, method(http.MethodGet, http.HandlerFunc(handleAdminPlayers)))))
	mux.Handle("/api/activity", in.browser(in.signedIn(0, method(http.MethodGet, http.HandlerFunc(handleAdminActivity)))))
	mux.Handle("/api/installs", in.browser(in.signedIn(0, method(http.MethodGet, http.HandlerFunc(handleAdminInstalls)))))
	mux.Handle("/api/system", in.browser(in.signedIn(levelEngineer, method(http.MethodGet, http.HandlerFunc(handleAdminSystem)))))
	mux.Handle("/api/ranks", in.browser(in.signedIn(0, methods([]string{http.MethodGet, http.MethodPost}, http.HandlerFunc(in.ranksAPI)))))
	mux.Handle("/api/roles", in.browser(in.signedIn(0, methods([]string{http.MethodGet, http.MethodPost}, http.HandlerFunc(in.rolesAPI)))))
	mux.Handle("/api/staff/reset", in.browser(in.signedIn(levelEngineer, method(http.MethodPost, http.HandlerFunc(in.resetStaff)))))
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
		h.Set("Permissions-Policy", "camera=(), microphone=(), geolocation=(), publickey-credentials-get=(self), publickey-credentials-create=(self)")
		h.Set("Cross-Origin-Opener-Policy", "same-origin")
		h.Set("Cache-Control", "no-store")
		h.Set("X-Robots-Tag", "noindex, nofollow")
		if r.TLS != nil {
			h.Set("Strict-Transport-Security", "max-age=31536000; includeSubDomains")
		}
		next.ServeHTTP(w, r)
	})
}

func handleInternSite(w http.ResponseWriter, r *http.Request) {
	path := strings.TrimPrefix(r.URL.Path, "/")
	switch path {
	case "", "index.html":
		path = "admin.html"
	case "admin.html", "admin.js", "admin.css", "icon.png", "webauthn.js",
		"mango-owner.png", "mango-engineer.png", "mango-support.png", "mango-mangoplus.png", "mango-member.png",
		"fonts/inter-latin.woff2", "fonts/bricolage-latin.woff2",
		"fonts/jetbrains-mono-latin-400-normal.woff2", "fonts/jetbrains-mono-latin-500-normal.woff2":
	default:
		http.NotFound(w, r)
		return
	}
	serveEmbedded(w, r, path)
}

func (in *Intern) limit(l *ipLimiter, next http.Handler) http.Handler {
	return l.wrap(next)
}

// browser guards everything a page calls: right host, HTTPS (outside dev), and
// for POST the page's own origin with a JSON body (no form can forge that).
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
	c := &http.Cookie{Name: name, Value: value, Path: "/", HttpOnly: true, Secure: true, SameSite: http.SameSiteStrictMode, MaxAge: int(life.Seconds())}
	if in.dev { // browsers allow Secure cookies on http://localhost, but not the __Host- prefix rules everywhere; keep it simple
		c.Secure = false
	}
	if life < 0 {
		c.MaxAge = -1
	}
	http.SetCookie(w, c)
}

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

func newCode() string {
	b := make([]byte, 8)
	if _, err := rand.Read(b); err != nil {
		panic(err)
	}
	for i := range b {
		b[i] = codeAlphabet[int(b[i])%len(codeAlphabet)] // 256 % 32 == 0: no bias
	}
	return string(b)
}

func normaliseCode(s string) string {
	s = strings.ToUpper(strings.NewReplacer("-", "", " ", "").Replace(s))
	if len(s) != 8 {
		return ""
	}
	for _, c := range s {
		if !strings.ContainsRune(codeAlphabet, c) {
			return ""
		}
	}
	return s
}

func (in *Intern) pruneLocked(now time.Time) {
	for k, p := range in.pending {
		if now.After(p.expires) {
			delete(in.pending, k)
			delete(in.byCode, p.code)
		}
	}
}

// --- the launcher's half ------------------------------------------------------

func (in *Intern) deviceChallenge(w http.ResponseWriter, r *http.Request) {
	var body struct {
		Code string `json:"code"`
	}
	if !readJSON(w, r, &body) {
		return
	}
	code := normaliseCode(body.Code)
	in.mu.Lock()
	defer in.mu.Unlock()
	in.pruneLocked(time.Now())
	p := in.byCode[code]
	if code == "" || p == nil || p.uuid != "" {
		fail(w, http.StatusNotFound, "code unknown or expired")
		return
	}
	if p.tries >= 5 {
		fail(w, http.StatusTooManyRequests, "too many tries for this code")
		return
	}
	p.tries++
	p.serverID = randomToken()[:40]
	writeJSON(w, map[string]string{"serverId": p.serverID})
}

func (in *Intern) deviceConfirm(w http.ResponseWriter, r *http.Request) {
	var body struct {
		Code     string `json:"code"`
		Name     string `json:"name"`
		ServerID string `json:"serverId"`
	}
	if !readJSON(w, r, &body) {
		return
	}
	code := normaliseCode(body.Code)
	name := clip(body.Name, 16)
	in.mu.Lock()
	p := in.byCode[code]
	if code == "" || p == nil || time.Now().After(p.expires) || p.uuid != "" {
		in.mu.Unlock()
		fail(w, http.StatusNotFound, "code unknown or expired")
		return
	}
	if p.serverID == "" || body.ServerID != p.serverID || name == "" {
		in.mu.Unlock()
		fail(w, http.StatusBadRequest, "ask for a challenge first")
		return
	}
	serverID := p.serverID
	p.serverID = "" // one use
	in.mu.Unlock()

	uuid, err := hasJoined(name, serverID)
	if err != nil || uuid == "" {
		fail(w, http.StatusForbidden, "Mojang could not confirm this account")
		return
	}
	uuid = normaliseUUID(uuid)
	role := ranks.Of(uuid)
	if !panelRole(role) {
		Audit(in.db, uuid, "login.denied", uuid, map[string]string{"name": name}, clientIP(r))
		fail(w, http.StatusForbidden, "this account is not on the team")
		return
	}
	in.mu.Lock()
	if cur := in.byCode[code]; cur == p && time.Now().Before(p.expires) {
		p.uuid, p.name = uuid, name
	}
	in.mu.Unlock()
	Audit(in.db, uuid, "login.account", uuid, map[string]string{"name": name}, clientIP(r))
	writeJSON(w, map[string]any{"ok": true, "name": name, "role": role})
}

// --- the browser's half -------------------------------------------------------

func (in *Intern) loginStart(w http.ResponseWriter, r *http.Request) {
	now := time.Now()
	in.mu.Lock()
	in.pruneLocked(now)
	if len(in.pending) >= pendingCap {
		in.mu.Unlock()
		fail(w, http.StatusServiceUnavailable, "too many sign-ins at once, try again in a minute")
		return
	}
	if c, err := r.Cookie(in.cookieName(loginCookie)); err == nil { // a fresh code replaces this browser's old one
		if old := in.pending[c.Value]; old != nil {
			delete(in.byCode, old.code)
			delete(in.pending, c.Value)
		}
	}
	p := &pendingLogin{secret: randomToken(), expires: now.Add(loginLife)}
	for {
		p.code = newCode()
		if in.byCode[p.code] == nil {
			break
		}
	}
	in.pending[p.secret] = p
	in.byCode[p.code] = p
	in.mu.Unlock()
	in.setCookie(w, in.cookieName(loginCookie), p.secret, loginLife)
	writeJSON(w, map[string]any{"code": p.code[:4] + "-" + p.code[4:], "expires": p.expires})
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

func (in *Intern) loginStatus(w http.ResponseWriter, r *http.Request) {
	if s := in.session(r); s != nil {
		writeJSON(w, map[string]any{"state": "signedin"})
		return
	}
	p := in.pendingFor(r)
	if p == nil {
		writeJSON(w, map[string]any{"state": "none"})
		return
	}
	in.mu.Lock()
	uuid, name := p.uuid, p.name
	in.mu.Unlock()
	if uuid == "" {
		writeJSON(w, map[string]any{"state": "waiting", "expires": p.expires})
		return
	}
	writeJSON(w, map[string]any{"state": "account", "name": name, "role": ranks.Of(uuid), "hasPasskey": len(in.credentials(uuid)) > 0})
}

func (in *Intern) credentials(uuid string) []webauthn.Credential {
	rows, err := in.db.Query(`SELECT credential FROM passkeys WHERE uuid = ?`, uuid)
	if err != nil {
		return nil
	}
	defer rows.Close()
	var out []webauthn.Credential
	for rows.Next() {
		var raw string
		var c webauthn.Credential
		if rows.Scan(&raw) == nil && json.Unmarshal([]byte(raw), &c) == nil {
			out = append(out, c)
		}
	}
	return out
}

func (in *Intern) user(uuid, name string) staffUser {
	return staffUser{uuid: uuid, name: name, creds: in.credentials(uuid)}
}

func (in *Intern) passkeyOptions(w http.ResponseWriter, r *http.Request) {
	p := in.pendingFor(r)
	if p == nil || p.uuid == "" {
		fail(w, http.StatusUnauthorized, "confirm the code in the launcher first")
		return
	}
	u := in.user(p.uuid, p.name)
	var options any
	var data *webauthn.SessionData
	var err error
	register := len(u.creds) == 0
	if register {
		options, data, err = in.wa.BeginRegistration(u,
			webauthn.WithResidentKeyRequirement(protocol.ResidentKeyRequirementPreferred),
			webauthn.WithAuthenticatorSelection(protocol.AuthenticatorSelection{UserVerification: protocol.VerificationRequired, ResidentKey: protocol.ResidentKeyRequirementPreferred}))
	} else {
		options, data, err = in.wa.BeginLogin(u, webauthn.WithUserVerification(protocol.VerificationRequired))
	}
	if err != nil {
		fail(w, http.StatusInternalServerError, "passkey: "+err.Error())
		return
	}
	in.mu.Lock()
	p.ceremony, p.register = data, register
	in.mu.Unlock()
	writeJSON(w, map[string]any{"mode": map[bool]string{true: "register", false: "login"}[register], "options": options})
}

func (in *Intern) passkeyFinish(w http.ResponseWriter, r *http.Request) {
	p := in.pendingFor(r)
	if p == nil || p.uuid == "" || p.ceremony == nil {
		fail(w, http.StatusUnauthorized, "start again")
		return
	}
	in.mu.Lock()
	data, register, uuid, name := *p.ceremony, p.register, p.uuid, p.name
	p.ceremony = nil // one try per ceremony
	in.mu.Unlock()
	role := ranks.Of(uuid)
	if !panelRole(role) {
		fail(w, http.StatusForbidden, "this account is not on the team")
		return
	}
	u := in.user(uuid, name)
	r.Body = http.MaxBytesReader(w, r.Body, 64<<10)
	if register {
		if len(u.creds) > 0 { // someone registered meanwhile: never a second first passkey
			fail(w, http.StatusConflict, "this account already has a passkey")
			return
		}
		cred, err := in.wa.FinishRegistration(u, data, r)
		if err != nil {
			Audit(in.db, uuid, "passkey.register.failed", uuid, map[string]string{"error": errText(err)}, clientIP(r))
			fail(w, http.StatusBadRequest, "the passkey was not accepted")
			return
		}
		if err := in.storeCredential(uuid, cred, "Passkey 1"); err != nil {
			fail(w, http.StatusInternalServerError, "could not save the passkey")
			return
		}
		Audit(in.db, uuid, "passkey.register.first", uuid, nil, clientIP(r))
	} else {
		cred, err := in.wa.FinishLogin(u, data, r)
		if err != nil {
			Audit(in.db, uuid, "login.passkey.failed", uuid, map[string]string{"error": errText(err)}, clientIP(r))
			fail(w, http.StatusUnauthorized, "the passkey did not match")
			return
		}
		if cred.Authenticator.CloneWarning {
			Audit(in.db, uuid, "passkey.clone-warning", uuid, nil, clientIP(r))
			fail(w, http.StatusUnauthorized, "this passkey looks copied; sign-in refused")
			return
		}
		in.updateCredential(uuid, cred)
	}
	in.mu.Lock()
	delete(in.byCode, p.code)
	delete(in.pending, p.secret)
	in.mu.Unlock()
	in.setCookie(w, in.cookieName(loginCookie), "", -1)
	in.startSession(w, r, uuid)
	Audit(in.db, uuid, "login", uuid, map[string]string{"name": name, "role": role}, clientIP(r))
	writeJSON(w, map[string]any{"ok": true})
}

func errText(err error) string {
	var pe *protocol.Error
	if errors.As(err, &pe) {
		return pe.Type + ": " + pe.Details
	}
	return err.Error()
}

func credID(c *webauthn.Credential) string { return base64.RawURLEncoding.EncodeToString(c.ID) }

func (in *Intern) storeCredential(uuid string, c *webauthn.Credential, name string) error {
	raw, err := json.Marshal(c)
	if err != nil {
		return err
	}
	_, err = in.db.Exec(`INSERT INTO passkeys (id, uuid, name, credential, created, last_used) VALUES (?, ?, ?, ?, ?, ?)`,
		credID(c), uuid, name, string(raw), time.Now().Unix(), time.Now().Unix())
	return err
}

func (in *Intern) updateCredential(uuid string, c *webauthn.Credential) {
	raw, err := json.Marshal(c)
	if err != nil {
		return
	}
	_, _ = in.db.Exec(`UPDATE passkeys SET credential = ?, last_used = ? WHERE id = ? AND uuid = ?`, string(raw), time.Now().Unix(), credID(c), uuid)
}

// --- sessions -------------------------------------------------------------------

type session struct {
	hash string
	uuid string
	role string
	name string
}

func (in *Intern) startSession(w http.ResponseWriter, r *http.Request, uuid string) {
	token := randomToken()
	now := time.Now()
	_, err := in.db.Exec(`INSERT INTO sessions (hash, uuid, created, expires, seen, ip, agent) VALUES (?, ?, ?, ?, ?, ?, ?)`,
		hashToken(token), uuid, now.Unix(), now.Add(sessionMaxLife).Unix(), now.Unix(), clientIP(r), clip(r.UserAgent(), 200))
	if err != nil {
		fail(w, http.StatusInternalServerError, "could not start a session")
		return
	}
	in.setCookie(w, in.cookieName(sessionCookie), token, sessionMaxLife)
}

// session is the signed-in team member behind this request, or nil. The rank is
// read live: taking someone's rank away signs them out on their next click.
func (in *Intern) session(r *http.Request) *session {
	c, err := r.Cookie(in.cookieName(sessionCookie))
	if err != nil || len(c.Value) < 32 {
		return nil
	}
	h := hashToken(c.Value)
	var uuid string
	var expires, seen int64
	if in.db.QueryRow(`SELECT uuid, expires, seen FROM sessions WHERE hash = ?`, h).Scan(&uuid, &expires, &seen) != nil {
		return nil
	}
	now := time.Now()
	if now.Unix() > expires || now.Sub(time.Unix(seen, 0)) > sessionIdle {
		_, _ = in.db.Exec(`DELETE FROM sessions WHERE hash = ?`, h)
		return nil
	}
	role := ranks.Of(uuid)
	if !panelRole(role) {
		_, _ = in.db.Exec(`DELETE FROM sessions WHERE uuid = ?`, uuid)
		return nil
	}
	if now.Sub(time.Unix(seen, 0)) > time.Minute {
		_, _ = in.db.Exec(`UPDATE sessions SET seen = ? WHERE hash = ?`, now.Unix(), h)
	}
	return &session{hash: h, uuid: uuid, role: role, name: ranks.NameOf(uuid)}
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
		next.ServeHTTP(w, r.WithContext(contextWith(r, s)))
	})
}

func (in *Intern) logout(w http.ResponseWriter, r *http.Request) {
	s := sessionOf(r)
	_, _ = in.db.Exec(`DELETE FROM sessions WHERE hash = ?`, s.hash)
	in.setCookie(w, in.cookieName(sessionCookie), "", -1)
	Audit(in.db, s.uuid, "logout", s.uuid, nil, clientIP(r))
	writeJSON(w, map[string]any{"ok": true})
}

func (in *Intern) me(w http.ResponseWriter, r *http.Request) {
	s := sessionOf(r)
	type pk struct {
		ID       string    `json:"id"`
		Name     string    `json:"name"`
		Created  time.Time `json:"created"`
		LastUsed time.Time `json:"lastUsed"`
	}
	type sess struct {
		ID      string    `json:"id"`
		Created time.Time `json:"created"`
		Seen    time.Time `json:"seen"`
		IP      string    `json:"ip"`
		Agent   string    `json:"agent"`
		Current bool      `json:"current"`
	}
	keys := []pk{}
	if rows, err := in.db.Query(`SELECT id, name, created, last_used FROM passkeys WHERE uuid = ? ORDER BY created`, s.uuid); err == nil {
		for rows.Next() {
			var k pk
			var c, u int64
			if rows.Scan(&k.ID, &k.Name, &c, &u) == nil {
				k.Created, k.LastUsed = time.Unix(c, 0), time.Unix(u, 0)
				keys = append(keys, k)
			}
		}
		rows.Close()
	}
	sessions := []sess{}
	if rows, err := in.db.Query(`SELECT hash, created, seen, ip, agent FROM sessions WHERE uuid = ? ORDER BY seen DESC`, s.uuid); err == nil {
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
	writeJSON(w, map[string]any{"uuid": s.uuid, "name": s.name, "role": s.role, "passkeys": keys, "sessions": sessions})
}

func (in *Intern) addPasskeyOptions(w http.ResponseWriter, r *http.Request) {
	s := sessionOf(r)
	u := in.user(s.uuid, s.name)
	var exclude []protocol.CredentialDescriptor
	for i := range u.creds {
		exclude = append(exclude, u.creds[i].Descriptor())
	}
	options, data, err := in.wa.BeginRegistration(u, webauthn.WithExclusions(exclude),
		webauthn.WithAuthenticatorSelection(protocol.AuthenticatorSelection{UserVerification: protocol.VerificationRequired, ResidentKey: protocol.ResidentKeyRequirementPreferred}))
	if err != nil {
		fail(w, http.StatusInternalServerError, "passkey: "+err.Error())
		return
	}
	in.mu.Lock()
	in.adding[s.hash] = data
	in.mu.Unlock()
	writeJSON(w, map[string]any{"options": options})
}

func (in *Intern) addPasskeyFinish(w http.ResponseWriter, r *http.Request) {
	s := sessionOf(r)
	in.mu.Lock()
	data := in.adding[s.hash]
	delete(in.adding, s.hash)
	in.mu.Unlock()
	if data == nil {
		fail(w, http.StatusBadRequest, "start again")
		return
	}
	r.Body = http.MaxBytesReader(w, r.Body, 64<<10)
	cred, err := in.wa.FinishRegistration(in.user(s.uuid, s.name), *data, r)
	if err != nil {
		fail(w, http.StatusBadRequest, "the passkey was not accepted")
		return
	}
	var n int
	_ = in.db.QueryRow(`SELECT COUNT(*) FROM passkeys WHERE uuid = ?`, s.uuid).Scan(&n)
	if err := in.storeCredential(s.uuid, cred, "Passkey "+itoa(n+1)); err != nil {
		fail(w, http.StatusInternalServerError, "could not save the passkey")
		return
	}
	Audit(in.db, s.uuid, "passkey.add", s.uuid, nil, clientIP(r))
	writeJSON(w, map[string]any{"ok": true})
}

func (in *Intern) removePasskey(w http.ResponseWriter, r *http.Request) {
	s := sessionOf(r)
	var body struct {
		ID string `json:"id"`
	}
	if !readJSON(w, r, &body) {
		return
	}
	var n int
	_ = in.db.QueryRow(`SELECT COUNT(*) FROM passkeys WHERE uuid = ?`, s.uuid).Scan(&n)
	if n <= 1 {
		fail(w, http.StatusBadRequest, "add another passkey before removing your last one")
		return
	}
	res, err := in.db.Exec(`DELETE FROM passkeys WHERE id = ? AND uuid = ?`, body.ID, s.uuid)
	if err != nil {
		fail(w, http.StatusInternalServerError, "could not remove it")
		return
	}
	if k, _ := res.RowsAffected(); k == 0 {
		fail(w, http.StatusNotFound, "no such passkey")
		return
	}
	Audit(in.db, s.uuid, "passkey.remove", s.uuid, map[string]string{"id": body.ID}, clientIP(r))
	writeJSON(w, map[string]any{"ok": true})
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
		_, _ = in.db.Exec(`DELETE FROM sessions WHERE uuid = ? AND hash <> ?`, s.uuid, s.hash)
	} else if len(body.ID) == 16 {
		_, _ = in.db.Exec(`DELETE FROM sessions WHERE uuid = ? AND substr(hash, 1, 16) = ? AND hash <> ?`, s.uuid, body.ID, s.hash)
	}
	Audit(in.db, s.uuid, "sessions.revoke", s.uuid, body, clientIP(r))
	writeJSON(w, map[string]any{"ok": true})
}

// --- ranks, staff, audit ------------------------------------------------------

func (in *Intern) ranksAPI(w http.ResponseWriter, r *http.Request) {
	s := sessionOf(r)
	if r.Method == http.MethodGet {
		writeJSON(w, map[string]any{"ranks": ranks.All(), "order": rankOrderNow(), "labels": rankLabelsNow(), "roles": roleList(), "you": map[string]any{"uuid": s.uuid, "role": s.role, "level": levelOf(s.role)}})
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
			if cur := ranks.Of(p.UUID); cur != "" && !mayGive(s.role, cur) {
				fail(w, http.StatusForbidden, "this player holds a rank your role may not change")
				return
			}
			if p.UUID == s.uuid && body.Rank != "owner" && s.role == "owner" && ranks.Count("owner") <= 1 {
				fail(w, http.StatusBadRequest, "you are the last owner")
				return
			}
		}
		member, err := ranks.Add(body.Rank, clip(body.Name, 16))
		if err != nil {
			fail(w, http.StatusBadRequest, err.Error())
			return
		}
		Audit(in.db, s.uuid, "rank.add", member.UUID, map[string]string{"rank": body.Rank, "name": member.Name}, clientIP(r))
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
		if panelRole(body.Rank) {
			_, _ = in.db.Exec(`DELETE FROM sessions WHERE uuid = ?`, uuid)
		}
		Audit(in.db, s.uuid, "rank.remove", uuid, map[string]string{"rank": body.Rank, "name": name}, clientIP(r))
		writeJSON(w, map[string]any{"ok": true})
	default:
		fail(w, http.StatusBadRequest, "unknown action")
	}
}

// resetStaff removes a team member's passkeys and sessions, so they register a
// new passkey on their next sign-in (lost phone, new PC).
func (in *Intern) resetStaff(w http.ResponseWriter, r *http.Request) {
	s := sessionOf(r)
	var body struct {
		UUID string `json:"uuid"`
	}
	if !readJSON(w, r, &body) {
		return
	}
	uuid := normaliseUUID(body.UUID)
	if uuid == "" || uuid == s.uuid {
		fail(w, http.StatusBadRequest, "pick someone else")
		return
	}
	if s.role != "owner" && levelOf(ranks.Of(uuid)) >= levelOf(s.role) {
		fail(w, http.StatusForbidden, "your role may not reset this person")
		return
	}
	_, _ = in.db.Exec(`DELETE FROM passkeys WHERE uuid = ?`, uuid)
	_, _ = in.db.Exec(`DELETE FROM sessions WHERE uuid = ?`, uuid)
	Audit(in.db, s.uuid, "staff.reset", uuid, map[string]string{"name": ranks.NameOf(uuid)}, clientIP(r))
	writeJSON(w, map[string]any{"ok": true})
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
	if h := strings.TrimSpace(strings.ToLower(osGetenv("MANGO_INTERN_DOMAIN"))); h != "" {
		return h, false
	}
	if dev := osGetenv("MANGO_INTERN_DEV"); dev != "" { // e.g. MANGO_INTERN_DEV=localhost:8443
		if u, err := url.Parse("http://" + dev); err == nil {
			return u.Host, true
		}
	}
	return "", false
}

// --- small helpers --------------------------------------------------------------

type sessionCtx struct{}

func contextWith(r *http.Request, s *session) context.Context {
	return context.WithValue(r.Context(), sessionCtx{}, s)
}

func sessionOf(r *http.Request) *session {
	s, _ := r.Context().Value(sessionCtx{}).(*session)
	return s
}

func itoa(n int) string { return strconv.Itoa(n) }

var osGetenv = os.Getenv

// rolesAPI lists the roles; engineers and owners add, change and remove the
// custom ones.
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
		writeJSON(w, map[string]any{"roles": out, "you": map[string]any{"role": s.role, "level": levelOf(s.role)}})
		return
	}
	if levelOf(s.role) < levelEngineer {
		fail(w, http.StatusForbidden, "only engineers and owners manage roles")
		return
	}
	var body struct {
		Action string `json:"action"`
		ID     string `json:"id"`
		Label  string `json:"label"`
		Color  string `json:"color"`
	}
	if !readJSON(w, r, &body) {
		return
	}
	switch body.Action {
	case "create":
		x, err := ranks.CreateRole(body.Label, body.Color)
		if err != nil {
			fail(w, http.StatusBadRequest, err.Error())
			return
		}
		Audit(in.db, s.uuid, "role.create", x.ID, map[string]string{"label": x.Label, "color": x.Color}, clientIP(r))
		writeJSON(w, map[string]any{"ok": true, "role": x})
	case "update":
		if err := ranks.UpdateRole(body.ID, body.Label, body.Color); err != nil {
			fail(w, http.StatusBadRequest, err.Error())
			return
		}
		Audit(in.db, s.uuid, "role.update", body.ID, map[string]string{"label": body.Label, "color": body.Color}, clientIP(r))
		writeJSON(w, map[string]any{"ok": true})
	case "delete":
		label := rankLabelsNow()[body.ID]
		n, err := ranks.DeleteRole(body.ID)
		if err != nil {
			fail(w, http.StatusBadRequest, err.Error())
			return
		}
		Audit(in.db, s.uuid, "role.delete", body.ID, map[string]any{"label": label, "members": n}, clientIP(r))
		writeJSON(w, map[string]any{"ok": true})
	default:
		fail(w, http.StatusBadRequest, "unknown action")
	}
}
