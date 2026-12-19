package main

import (
	"crypto/tls"
	"encoding/json"
	"net/http"
	"net/http/httptest"
	"os"
	"path/filepath"
	"strings"
	"testing"
	"time"
)

const (
	playerUUID = "33333333333333333333333333333333"
	internName = "intern.mango.example"
)

func setupIntern(t *testing.T) (*Intern, http.Handler) {
	t.Helper()
	dir := t.TempDir()
	store = NewStore(dir)
	ranks = NewRanks(dir)
	cosmetics = NewCosmetics(dir)
	in, err := NewIntern(internName, false, dbFor(dir))
	if err != nil {
		t.Fatal(err)
	}
	in.authLim = newIPLimiter(10_000, 10_000, 10) // the tests make many calls from one address
	in.linkLim = newIPLimiter(10_000, 10_000, 10)
	return in, in.Handler()
}

func call(h http.Handler, method, path, body string, cookies ...*http.Cookie) *httptest.ResponseRecorder {
	r := httptest.NewRequest(method, "https://"+internName+path, strings.NewReader(body))
	r.TLS = &tls.ConnectionState{}
	r.RemoteAddr = "192.0.2.7:4000"
	r.Header.Set("Origin", "https://"+internName)
	r.Header.Set("Content-Type", "application/json")
	for _, c := range cookies {
		if c != nil {
			r.AddCookie(c)
		}
	}
	w := httptest.NewRecorder()
	h.ServeHTTP(w, r)
	return w
}

func cookieFrom(w *httptest.ResponseRecorder, name string) *http.Cookie {
	for _, c := range w.Result().Cookies() {
		if c.Name == name && c.MaxAge >= 0 {
			return c
		}
	}
	return nil
}

func decode(t *testing.T, w *httptest.ResponseRecorder) map[string]any {
	t.Helper()
	var out map[string]any
	_ = json.Unmarshal(w.Body.Bytes(), &out)
	return out
}

// codeNow is what an authenticator app would show (offset steps from now).
func codeNow(t *testing.T, secret string, offset int64) string {
	t.Helper()
	c, err := totpAt(secret, uint64(time.Now().Unix()/totpStep+offset))
	if err != nil {
		t.Fatal(err)
	}
	return c
}

// ready makes a login that has finished its first sign-in and returns its 2FA secret.
func ready(t *testing.T, in *Intern, login, role, password string) string {
	t.Helper()
	if err := in.createAccount(login, role, password, "test"); err != nil {
		t.Fatal(err)
	}
	secret := newTOTPSecret()
	if _, err := in.db.Exec(`UPDATE staff SET must_reset = 0, totp = ? WHERE login = ?`, secret, login); err != nil {
		t.Fatal(err)
	}
	return secret
}

// signIn runs the whole sign-in and returns the session cookie.
func signIn(t *testing.T, h http.Handler, login, password, secret string) *http.Cookie {
	t.Helper()
	w := call(h, http.MethodPost, "/api/login", `{"login":"`+login+`","password":"`+password+`"}`)
	if w.Code != http.StatusOK || decode(t, w)["state"] != "code" {
		t.Fatalf("password step = %d %s", w.Code, w.Body)
	}
	pending := cookieFrom(w, loginCookie)
	w = call(h, http.MethodPost, "/api/login/code", `{"code":"`+codeNow(t, secret, 0)+`"}`, pending)
	if w.Code != http.StatusOK {
		t.Fatalf("code step = %d %s", w.Code, w.Body)
	}
	c := cookieFrom(w, sessionCookie)
	if c == nil || !c.HttpOnly || !c.Secure || c.SameSite != http.SameSiteStrictMode {
		t.Fatalf("session cookie = %+v", c)
	}
	return c
}

func TestTOTPMatchesTheRFC(t *testing.T) {
	// RFC 6238 vector: secret "12345678901234567890", T = 59 s -> 94287082, six digits 287082
	secret := b32.EncodeToString([]byte("12345678901234567890"))
	got, err := totpAt(secret, 59/30)
	if err != nil || got != "287082" {
		t.Fatalf("totp = %s %v", got, err)
	}
	if _, ok := checkTOTP(secret, "287082", 1, time.Unix(59, 0)); ok {
		t.Fatal("a used step was accepted again")
	}
	if u := totpURI("max", secret); !strings.HasPrefix(u, "otpauth://totp/MangoClient%20Team:max?") || strings.Contains(u, "+") || !strings.Contains(u, "issuer=MangoClient%20Team") {
		t.Fatalf("uri = %s", u)
	}
	if svg, err := qrSVG(totpURI("max", secret)); err != nil || !strings.HasPrefix(svg, "<svg") {
		t.Fatal("qr")
	}
}

func TestFirstSignInSetsPasswordAnd2FA(t *testing.T) {
	in, h := setupIntern(t)
	in.Bootstrap("Max", "start-password-123")
	in.Bootstrap("other", "another-password-1") // only while no login exists
	if _, ok := in.account("other"); ok {
		t.Fatal("bootstrap ran twice")
	}
	if w := call(h, http.MethodPost, "/api/login", `{"login":"max","password":"wrong-password-000"}`); w.Code != http.StatusUnauthorized {
		t.Fatalf("wrong password = %d", w.Code)
	}
	w := call(h, http.MethodPost, "/api/login", `{"login":"max","password":"start-password-123"}`)
	if decode(t, w)["state"] != "password" {
		t.Fatalf("first step = %s", w.Body)
	}
	pending := cookieFrom(w, loginCookie)
	if got := call(h, http.MethodGet, "/api/overview", "", pending).Code; got != http.StatusUnauthorized {
		t.Fatalf("overview mid sign-in = %d", got)
	}
	if w := call(h, http.MethodPost, "/api/login/password", `{"password":"short"}`, pending); w.Code != http.StatusBadRequest {
		t.Fatalf("short password = %d", w.Code)
	}
	if w := call(h, http.MethodPost, "/api/login/password", `{"password":"start-password-123"}`, pending); w.Code != http.StatusBadRequest {
		t.Fatalf("same as start password = %d", w.Code)
	}
	w = call(h, http.MethodPost, "/api/login/password", `{"password":"my-own-password-456"}`, pending)
	st := decode(t, w)
	if st["state"] != "setup" || !strings.HasPrefix(st["qr"].(string), "data:image/svg+xml;base64,") || !strings.HasPrefix(st["uri"].(string), "otpauth://totp/") {
		t.Fatalf("setup step = %s", w.Body)
	}
	secret := st["secret"].(string)
	if w := call(h, http.MethodPost, "/api/login/setup", `{"code":"000000"}`, pending); w.Code != http.StatusUnauthorized {
		t.Fatalf("wrong setup code = %d", w.Code)
	}
	w = call(h, http.MethodPost, "/api/login/setup", `{"code":"`+codeNow(t, secret, 0)+`"}`, pending)
	session := cookieFrom(w, sessionCookie)
	if w.Code != http.StatusOK || session == nil {
		t.Fatalf("setup = %d %s", w.Code, w.Body)
	}
	if got := call(h, http.MethodGet, "/api/overview", "", session).Code; got != http.StatusOK {
		t.Fatalf("overview signed in = %d", got)
	}
	if w := call(h, http.MethodPost, "/api/login", `{"login":"max","password":"start-password-123"}`); w.Code != http.StatusUnauthorized {
		t.Fatalf("start password still works = %d", w.Code)
	}
	w = call(h, http.MethodPost, "/api/login", `{"login":"max","password":"my-own-password-456"}`)
	if decode(t, w)["state"] != "code" {
		t.Fatalf("second sign-in = %s", w.Body)
	}
	p2 := cookieFrom(w, loginCookie)
	if w := call(h, http.MethodPost, "/api/login/code", `{"code":"`+codeNow(t, secret, 0)+`"}`, p2); w.Code != http.StatusUnauthorized {
		t.Fatalf("reused code = %d", w.Code)
	}
	if w := call(h, http.MethodPost, "/api/login/code", `{"code":"`+codeNow(t, secret, 1)+`"}`, p2); w.Code != http.StatusOK {
		t.Fatalf("next code = %d %s", w.Code, w.Body)
	}
}

func TestWrongTriesLockTheLogin(t *testing.T) {
	in, h := setupIntern(t)
	ready(t, in, "max", "owner", "good-password-123")
	for i := 0; i < failLimit; i++ {
		call(h, http.MethodPost, "/api/login", `{"login":"max","password":"bad-password-000"}`)
	}
	if w := call(h, http.MethodPost, "/api/login", `{"login":"max","password":"good-password-123"}`); w.Code != http.StatusTooManyRequests {
		t.Fatalf("after %d misses = %d", failLimit, w.Code)
	}
	if w := call(h, http.MethodPost, "/api/login", `{"login":"nobody","password":"good-password-123"}`); w.Code != http.StatusUnauthorized || !strings.Contains(w.Body.String(), "wrong login or password") {
		t.Fatalf("unknown login = %d %s", w.Code, w.Body)
	}
}

func TestInternDataNeedsASession(t *testing.T) {
	_, h := setupIntern(t)
	for _, path := range []string{"/api/overview", "/api/activity", "/api/live", "/api/players", "/api/system", "/api/ranks", "/api/roles", "/api/staff", "/api/audit", "/api/me"} {
		if got := call(h, http.MethodGet, path, "").Code; got != http.StatusUnauthorized {
			t.Fatalf("%s without session = %d", path, got)
		}
	}
}

func TestInternRefusesPlainHTTPForeignOriginsAndForms(t *testing.T) {
	_, h := setupIntern(t)
	r := httptest.NewRequest(http.MethodPost, "http://"+internName+"/api/login", strings.NewReader(`{}`))
	r.Header.Set("Origin", "https://"+internName)
	r.Header.Set("Content-Type", "application/json")
	w := httptest.NewRecorder()
	h.ServeHTTP(w, r)
	if w.Code != http.StatusForbidden {
		t.Fatalf("plain http = %d", w.Code)
	}
	r = httptest.NewRequest(http.MethodPost, "https://"+internName+"/api/login", strings.NewReader(`{}`))
	r.TLS = &tls.ConnectionState{}
	r.Header.Set("Origin", "https://evil.example")
	r.Header.Set("Content-Type", "application/json")
	w = httptest.NewRecorder()
	h.ServeHTTP(w, r)
	if w.Code != http.StatusForbidden {
		t.Fatalf("foreign origin = %d", w.Code)
	}
	r = httptest.NewRequest(http.MethodPost, "https://"+internName+"/api/login", strings.NewReader(`a=b`))
	r.TLS = &tls.ConnectionState{}
	r.Header.Set("Origin", "https://"+internName)
	r.Header.Set("Content-Type", "application/x-www-form-urlencoded")
	w = httptest.NewRecorder()
	h.ServeHTTP(w, r)
	if w.Code != http.StatusUnsupportedMediaType {
		t.Fatalf("form post = %d", w.Code)
	}
	if got := call(h, http.MethodGet, "/", "").Header().Get("Content-Security-Policy"); !strings.Contains(got, "frame-ancestors 'none'") {
		t.Fatalf("CSP = %q", got)
	}
	if got := call(h, http.MethodGet, "/wallpapers/../main.go", "").Code; got == http.StatusOK {
		t.Fatalf("path escape = %d", got)
	}
}

func TestLoginsAreManagedByRole(t *testing.T) {
	in, h := setupIntern(t)
	ownerSecret := ready(t, in, "max", "owner", "owner-password-123")
	engSecret := ready(t, in, "henrik", "engineer", "engineer-password-1")
	supSecret := ready(t, in, "helper", "support", "support-password-1")
	owner := signIn(t, h, "max", "owner-password-123", ownerSecret)
	eng := signIn(t, h, "henrik", "engineer-password-1", engSecret)
	sup := signIn(t, h, "helper", "support-password-1", supSecret)

	if w := call(h, http.MethodGet, "/api/staff", "", sup); w.Code != http.StatusForbidden {
		t.Fatalf("support listing logins = %d", w.Code)
	}
	if w := call(h, http.MethodPost, "/api/staff", `{"action":"create","login":"boss2","role":"owner"}`, eng); w.Code != http.StatusForbidden {
		t.Fatalf("engineer creating an owner = %d", w.Code)
	}
	w := call(h, http.MethodPost, "/api/staff", `{"action":"create","login":"New.Person","role":"support"}`, eng)
	pw, _ := decode(t, w)["password"].(string)
	if w.Code != http.StatusOK || len(pw) < 12 {
		t.Fatalf("engineer creating support = %d %s", w.Code, w.Body)
	}
	if a, ok := in.account("new.person"); !ok || !a.MustReset || a.TwoFA {
		t.Fatalf("new login = %+v", a)
	}
	if st := decode(t, call(h, http.MethodPost, "/api/login", `{"login":"new.person","password":"`+pw+`"}`)); st["state"] != "password" {
		t.Fatalf("new person's first step = %v", st)
	}
	if w := call(h, http.MethodPost, "/api/staff", `{"action":"reset-2fa","login":"max"}`, eng); w.Code != http.StatusForbidden {
		t.Fatalf("engineer resetting the owner = %d", w.Code)
	}
	if w := call(h, http.MethodPost, "/api/staff", `{"action":"reset-2fa","login":"henrik"}`, owner); w.Code != http.StatusOK {
		t.Fatalf("owner resetting 2FA = %d", w.Code)
	}
	if got := call(h, http.MethodGet, "/api/me", "", eng).Code; got != http.StatusUnauthorized {
		t.Fatalf("session after a 2FA reset = %d", got)
	}
	if w := call(h, http.MethodPost, "/api/staff", `{"action":"disable","login":"helper"}`, owner); w.Code != http.StatusOK {
		t.Fatalf("disable = %d", w.Code)
	}
	if got := call(h, http.MethodGet, "/api/me", "", sup).Code; got != http.StatusUnauthorized {
		t.Fatalf("session of a disabled login = %d", got)
	}
	if w := call(h, http.MethodPost, "/api/staff", `{"action":"role","login":"max","role":"support"}`, owner); w.Code != http.StatusBadRequest {
		t.Fatalf("own role change = %d", w.Code)
	}
	a := call(h, http.MethodGet, "/api/audit", "", owner).Body.String()
	for _, want := range []string{`"staff.create"`, `"staff.reset-2fa"`, `"staff.disable"`, `"login"`} {
		if !strings.Contains(a, want) {
			t.Fatalf("audit lacks %s: %s", want, a)
		}
	}
}

func TestChangingTheOwnPasswordNeedsTheOldOneAndACode(t *testing.T) {
	in, h := setupIntern(t)
	secret := ready(t, in, "max", "owner", "owner-password-123")
	s := signIn(t, h, "max", "owner-password-123", secret)
	if w := call(h, http.MethodPost, "/api/me/password", `{"current":"wrong-one-123456","new":"brand-new-pass-789","code":"`+codeNow(t, secret, 1)+`"}`, s); w.Code != http.StatusUnauthorized {
		t.Fatalf("wrong current = %d", w.Code)
	}
	if w := call(h, http.MethodPost, "/api/me/password", `{"current":"owner-password-123","new":"brand-new-pass-789","code":"`+codeNow(t, secret, 1)+`"}`, s); w.Code != http.StatusOK {
		t.Fatalf("change = %d %s", w.Code, w.Body)
	}
}

func TestRolesDecideWhoGivesWhichRank(t *testing.T) {
	in, h := setupIntern(t)
	old := resolveName
	resolveName = func(name string) (profile, error) { return profile{Name: name, UUID: playerUUID}, nil }
	t.Cleanup(func() { resolveName = old })
	supSecret := ready(t, in, "helper", "support", "support-password-1")
	engSecret := ready(t, in, "henrik", "engineer", "engineer-password-1")
	sup := signIn(t, h, "helper", "support-password-1", supSecret)
	eng := signIn(t, h, "henrik", "engineer-password-1", engSecret)

	if w := call(h, http.MethodPost, "/api/ranks", `{"action":"add","rank":"support","name":"Someone"}`, sup); w.Code != http.StatusForbidden {
		t.Fatalf("support giving support = %d", w.Code)
	}
	if w := call(h, http.MethodPost, "/api/ranks", `{"action":"add","rank":"mangoplus","name":"Someone"}`, sup); w.Code != http.StatusOK {
		t.Fatalf("support giving mango+ = %d %s", w.Code, w.Body)
	}
	if w := call(h, http.MethodPost, "/api/ranks", `{"action":"add","rank":"owner","name":"Someone"}`, eng); w.Code != http.StatusForbidden {
		t.Fatalf("engineer giving owner = %d", w.Code)
	}
	if w := call(h, http.MethodPost, "/api/roles", `{"action":"create","label":"Builder","mango":"teal"}`, sup); w.Code != http.StatusForbidden {
		t.Fatalf("support creating a role = %d", w.Code)
	}
	w := call(h, http.MethodPost, "/api/roles", `{"action":"create","label":"Builder","mango":"teal"}`, eng)
	if w.Code != http.StatusOK || !strings.Contains(w.Body.String(), `"id":"builder"`) {
		t.Fatalf("engineer creating a role = %d %s", w.Code, w.Body)
	}
	if w := call(h, http.MethodPost, "/api/roles", `{"action":"create","label":"<b>","mango":"red"}`, eng); w.Code != http.StatusBadRequest {
		t.Fatalf("bad role = %d", w.Code)
	}
	if w := call(h, http.MethodPost, "/api/roles", `{"action":"delete","id":"support"}`, eng); w.Code != http.StatusBadRequest {
		t.Fatalf("deleting a built-in role = %d", w.Code)
	}
	if w := call(h, http.MethodPost, "/api/ranks", `{"action":"add","rank":"builder","name":"Someone"}`, sup); w.Code != http.StatusOK {
		t.Fatalf("support giving a custom role = %d %s", w.Code, w.Body)
	}
	pub := httptest.NewRecorder()
	handleRanks(pub, httptest.NewRequest(http.MethodGet, "/v1/ranks", nil))
	if !strings.Contains(pub.Body.String(), `"mango":"teal"`) && strings.Contains(pub.Body.String(), `"#3ee0c4"`) || !strings.Contains(pub.Body.String(), `"engineer"`) {
		t.Fatalf("public ranks = %s", pub.Body)
	}
	if w := call(h, http.MethodPost, "/api/roles", `{"action":"delete","id":"builder"}`, eng); w.Code != http.StatusOK {
		t.Fatalf("deleting a custom role = %d", w.Code)
	}
	if ranks.Of(playerUUID) != "" {
		t.Fatal("holder kept a deleted role")
	}
	if !allowed("cape", "staff", "engineer") || allowed("cape", "staff", "mangoplus") || !allowed("cape", "plus", "mangoplus") {
		t.Fatal("cosmetic gates")
	}
}

func TestSessionsExpireWhenIdle(t *testing.T) {
	in, h := setupIntern(t)
	secret := ready(t, in, "max", "owner", "owner-password-123")
	c := signIn(t, h, "max", "owner-password-123", secret)
	if _, err := in.db.Exec(`UPDATE sessions SET seen = ?`, time.Now().Add(-sessionIdle-time.Minute).Unix()); err != nil {
		t.Fatal(err)
	}
	if w := call(h, http.MethodGet, "/api/me", "", c); w.Code != http.StatusUnauthorized {
		t.Fatalf("idle session = %d", w.Code)
	}
}

func TestRanksJSONIsImportedOnce(t *testing.T) {
	dir := t.TempDir()
	legacy := `{"support":[{"name":"Old","uuid":"44444444-4444-4444-4444-444444444444","added":"2026-01-01T00:00:00Z"}]}`
	_ = os.WriteFile(filepath.Join(dir, "ranks.json"), []byte(legacy), 0o600)
	r := NewRanks(dir)
	if r.Of("44444444444444444444444444444444") != "support" {
		t.Fatalf("not imported: %+v", r.All())
	}
	if _, err := os.Stat(filepath.Join(dir, "ranks.json.imported")); err != nil {
		t.Fatal("ranks.json was not renamed")
	}
	delete(dbByDir, dir) // a restart: everything comes from the database now
	if NewRanks(dir).Of("44444444444444444444444444444444") != "support" {
		t.Fatal("rank lost after restart")
	}
}

func TestPublicHostDoesNotServeThePanel(t *testing.T) {
	_, web := setupHandlers(t, "")
	for _, path := range []string{"/admin.js", "/api/overview", "/admin/overview"} {
		w := request(web, http.MethodGet, path, "", true)
		if w.Code == http.StatusOK {
			t.Fatalf("%s on the public host = %d", path, w.Code)
		}
	}
}

func TestStaffFromTheEnvironmentAppliesOnce(t *testing.T) {
	in, _ := setupIntern(t)
	ApplyStaffEnv(in.db, "engineer:"+playerUUID)
	if ranks.Of(playerUUID) != "engineer" {
		t.Fatal("not applied")
	}
	ranks.Put("support", Member{Name: "x", UUID: playerUUID, Added: time.Now()}) // changed in the panel later
	ApplyStaffEnv(in.db, "engineer:"+playerUUID)                                 // a restart
	if ranks.Of(playerUUID) != "support" {
		t.Fatal("the environment undid a panel change")
	}
}

func TestTooManySignInsFromOneAddressAreSlowed(t *testing.T) {
	in, _ := setupIntern(t)
	in.authLim = newIPLimiter(30, 10, 10_000)
	h := in.Handler()
	var last int
	for i := 0; i < 12; i++ {
		last = call(h, http.MethodPost, "/api/login", `{"login":"x","password":"y"}`).Code
	}
	if last != http.StatusTooManyRequests {
		t.Fatalf("12th try = %d", last)
	}
}

func TestThePanelIsClosedToCrawlers(t *testing.T) {
	_, h := setupIntern(t)
	w := call(h, http.MethodGet, "/robots.txt", "")
	if w.Code != http.StatusOK || !strings.Contains(w.Body.String(), "Disallow: /") {
		t.Fatalf("robots.txt = %d %q", w.Code, w.Body)
	}
	if got := call(h, http.MethodGet, "/", "").Header().Get("X-Robots-Tag"); !strings.Contains(got, "noindex") {
		t.Fatalf("X-Robots-Tag = %q", got)
	}
}
