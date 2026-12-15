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
	ownerUUID   = "11111111111111111111111111111111"
	supportUUID = "22222222222222222222222222222222"
	playerUUID  = "33333333333333333333333333333333"
	internName  = "intern.mango.example"
)

// setupIntern builds the panel on a fresh database with one owner and one
// support, and Mojang replaced by a table of who "joined" what.
func setupIntern(t *testing.T) (*Intern, http.Handler, map[string]string) {
	t.Helper()
	dir := t.TempDir()
	store = NewStore(dir)
	ranks = NewRanks(dir)
	cosmetics = NewCosmetics(dir)
	ranks.Put("owner", Member{Name: "Owner", UUID: ownerUUID, Added: time.Now()})
	ranks.Put("support", Member{Name: "Helper", UUID: supportUUID, Added: time.Now()})
	in, err := NewIntern(internName, false, dbFor(dir))
	if err != nil {
		t.Fatal(err)
	}
	joined := map[string]string{} // serverId -> uuid
	old := hasJoined
	hasJoined = func(name, serverID string) (string, error) { return joined[serverID], nil }
	t.Cleanup(func() { hasJoined = old })
	return in, in.Handler(), joined
}

func call(h http.Handler, method, path, body string, cookies ...*http.Cookie) *httptest.ResponseRecorder {
	r := httptest.NewRequest(method, "https://"+internName+path, strings.NewReader(body))
	r.TLS = &tls.ConnectionState{}
	r.RemoteAddr = "192.0.2.7:4000"
	r.Header.Set("Origin", "https://"+internName)
	r.Header.Set("Content-Type", "application/json")
	for _, c := range cookies {
		r.AddCookie(c)
	}
	w := httptest.NewRecorder()
	h.ServeHTTP(w, r)
	return w
}

func cookieFrom(w *httptest.ResponseRecorder, name string) *http.Cookie {
	for _, c := range w.Result().Cookies() {
		if c.Name == name {
			return c
		}
	}
	return nil
}

// signIn puts a session for uuid straight into the database, as a finished
// passkey sign-in would.
func signIn(t *testing.T, in *Intern, uuid string) *http.Cookie {
	t.Helper()
	token := randomToken()
	now := time.Now()
	if _, err := in.db.Exec(`INSERT INTO sessions (hash, uuid, created, expires, seen) VALUES (?, ?, ?, ?, ?)`,
		hashToken(token), uuid, now.Unix(), now.Add(time.Hour).Unix(), now.Unix()); err != nil {
		t.Fatal(err)
	}
	return &http.Cookie{Name: sessionCookie, Value: token}
}

func TestInternDataNeedsASession(t *testing.T) {
	_, h, _ := setupIntern(t)
	for _, path := range []string{"/api/overview", "/api/live", "/api/players", "/api/installs", "/api/system", "/api/ranks", "/api/audit", "/api/me"} {
		if got := call(h, http.MethodGet, path, "").Code; got != http.StatusUnauthorized {
			t.Fatalf("%s without session = %d", path, got)
		}
	}
}

func TestInternRefusesPlainHTTPForeignOriginsAndForms(t *testing.T) {
	_, h, _ := setupIntern(t)
	r := httptest.NewRequest(http.MethodPost, "http://"+internName+"/api/login/start", strings.NewReader(`{}`))
	r.Header.Set("Origin", "https://"+internName)
	r.Header.Set("Content-Type", "application/json")
	w := httptest.NewRecorder()
	h.ServeHTTP(w, r)
	if w.Code != http.StatusForbidden {
		t.Fatalf("plain http = %d", w.Code)
	}
	r = httptest.NewRequest(http.MethodPost, "https://"+internName+"/api/login/start", strings.NewReader(`{}`))
	r.TLS = &tls.ConnectionState{}
	r.Header.Set("Origin", "https://evil.example")
	r.Header.Set("Content-Type", "application/json")
	w = httptest.NewRecorder()
	h.ServeHTTP(w, r)
	if w.Code != http.StatusForbidden {
		t.Fatalf("foreign origin = %d", w.Code)
	}
	r = httptest.NewRequest(http.MethodPost, "https://"+internName+"/api/login/start", strings.NewReader(`a=b`))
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
}

func TestLauncherConfirmsOnlyTeamAccounts(t *testing.T) {
	in, h, joined := setupIntern(t)

	start := call(h, http.MethodPost, "/api/login/start", `{}`)
	if start.Code != http.StatusOK {
		t.Fatalf("start = %d", start.Code)
	}
	var got struct{ Code string }
	_ = json.Unmarshal(start.Body.Bytes(), &got)
	browser := cookieFrom(start, loginCookie)
	if browser == nil || !browser.HttpOnly || !browser.Secure || browser.SameSite != http.SameSiteStrictMode {
		t.Fatalf("login cookie = %+v", browser)
	}

	// a player who is not on the team proves their account: refused
	ch := call(h, http.MethodPost, "/api/device/challenge", `{"code":"`+strings.ToLower(got.Code)+`"}`)
	var c struct{ ServerID string }
	_ = json.Unmarshal(ch.Body.Bytes(), &c)
	if ch.Code != http.StatusOK || c.ServerID == "" {
		t.Fatalf("challenge = %d %s", ch.Code, ch.Body)
	}
	joined[c.ServerID] = playerUUID
	if w := call(h, http.MethodPost, "/api/device/confirm", `{"code":"`+got.Code+`","name":"Someone","serverId":"`+c.ServerID+`"}`); w.Code != http.StatusForbidden {
		t.Fatalf("non-team confirm = %d", w.Code)
	}
	// the same serverId cannot be used twice
	if w := call(h, http.MethodPost, "/api/device/confirm", `{"code":"`+got.Code+`","name":"Helper","serverId":"`+c.ServerID+`"}`); w.Code != http.StatusBadRequest {
		t.Fatalf("reused serverId = %d", w.Code)
	}
	// Mojang says nobody joined: refused
	ch = call(h, http.MethodPost, "/api/device/challenge", `{"code":"`+got.Code+`"}`)
	_ = json.Unmarshal(ch.Body.Bytes(), &c)
	if w := call(h, http.MethodPost, "/api/device/confirm", `{"code":"`+got.Code+`","name":"Helper","serverId":"`+c.ServerID+`"}`); w.Code != http.StatusForbidden {
		t.Fatalf("unproven confirm = %d", w.Code)
	}
	// support proves their account: the browser learns who it is, nothing more
	ch = call(h, http.MethodPost, "/api/device/challenge", `{"code":"`+got.Code+`"}`)
	_ = json.Unmarshal(ch.Body.Bytes(), &c)
	joined[c.ServerID] = supportUUID
	if w := call(h, http.MethodPost, "/api/device/confirm", `{"code":"`+got.Code+`","name":"Helper","serverId":"`+c.ServerID+`"}`); w.Code != http.StatusOK {
		t.Fatalf("team confirm = %d %s", w.Code, w.Body)
	}
	st := call(h, http.MethodGet, "/api/login/status", "", browser)
	if !strings.Contains(st.Body.String(), `"state":"account"`) || !strings.Contains(st.Body.String(), `"hasPasskey":false`) {
		t.Fatalf("status = %s", st.Body)
	}
	// still no session: the data stays closed until a passkey
	if got := call(h, http.MethodGet, "/api/overview", "", browser).Code; got != http.StatusUnauthorized {
		t.Fatalf("overview before passkey = %d", got)
	}
	opt := call(h, http.MethodPost, "/api/login/passkey/options", `{}`, browser)
	if opt.Code != http.StatusOK || !strings.Contains(opt.Body.String(), `"mode":"register"`) || !strings.Contains(opt.Body.String(), internName) {
		t.Fatalf("passkey options = %d %s", opt.Code, opt.Body)
	}
	// a finished code cannot be claimed by another launcher
	if w := call(h, http.MethodPost, "/api/device/challenge", `{"code":"`+got.Code+`"}`); w.Code != http.StatusNotFound {
		t.Fatalf("challenge after confirm = %d", w.Code)
	}
	_ = in
}

func TestCodesExpireAndAreLimited(t *testing.T) {
	in, h, _ := setupIntern(t)
	start := call(h, http.MethodPost, "/api/login/start", `{}`)
	var got struct{ Code string }
	_ = json.Unmarshal(start.Body.Bytes(), &got)
	for i := 0; i < 5; i++ {
		call(h, http.MethodPost, "/api/device/challenge", `{"code":"`+got.Code+`"}`)
	}
	if w := call(h, http.MethodPost, "/api/device/challenge", `{"code":"`+got.Code+`"}`); w.Code != http.StatusTooManyRequests {
		t.Fatalf("sixth challenge = %d", w.Code)
	}
	in.mu.Lock()
	for _, p := range in.pending {
		p.expires = time.Now().Add(-time.Second)
	}
	in.mu.Unlock()
	if w := call(h, http.MethodPost, "/api/device/challenge", `{"code":"`+got.Code+`"}`); w.Code != http.StatusNotFound {
		t.Fatalf("expired code = %d", w.Code)
	}
	if normaliseCode("abcd-efgh") != "ABCDEFGH" || normaliseCode("ABCD0FGH") != "" || normaliseCode("short") != "" {
		t.Fatal("code normalisation")
	}
}

func TestRolesDecideWhoGivesWhichRank(t *testing.T) {
	in, h, _ := setupIntern(t)
	old := resolveName
	resolveName = func(name string) (profile, error) { return profile{Name: name, UUID: playerUUID}, nil }
	t.Cleanup(func() { resolveName = old })
	support := signIn(t, in, supportUUID)

	if w := call(h, http.MethodPost, "/api/ranks", `{"action":"add","rank":"support","name":"Someone"}`, support); w.Code != http.StatusForbidden {
		t.Fatalf("support giving support = %d", w.Code)
	}
	if w := call(h, http.MethodPost, "/api/ranks", `{"action":"add","rank":"mangoplus","name":"Someone"}`, support); w.Code != http.StatusOK {
		t.Fatalf("support giving mango+ = %d %s", w.Code, w.Body)
	}
	if ranks.Of(playerUUID) != "mangoplus" {
		t.Fatal("rank not given")
	}
	if w := call(h, http.MethodGet, "/api/audit", "", support); w.Code != http.StatusForbidden {
		t.Fatalf("support reading audit = %d", w.Code)
	}
	owner := signIn(t, in, ownerUUID)
	if w := call(h, http.MethodPost, "/api/ranks", `{"action":"remove","rank":"owner","uuid":"`+ownerUUID+`"}`, owner); w.Code != http.StatusBadRequest {
		t.Fatalf("removing the last owner = %d", w.Code)
	}
	// taking support away ends their session at once
	if w := call(h, http.MethodPost, "/api/ranks", `{"action":"remove","rank":"support","uuid":"`+supportUUID+`"}`, owner); w.Code != http.StatusOK {
		t.Fatalf("owner removing support = %d", w.Code)
	}
	if w := call(h, http.MethodGet, "/api/me", "", support); w.Code != http.StatusUnauthorized {
		t.Fatalf("session after losing the rank = %d", w.Code)
	}
	a := call(h, http.MethodGet, "/api/audit", "", owner)
	if !strings.Contains(a.Body.String(), `"rank.add"`) || !strings.Contains(a.Body.String(), `"rank.remove"`) {
		t.Fatalf("audit = %s", a.Body)
	}
}

func TestSessionsExpireWhenIdle(t *testing.T) {
	in, h, _ := setupIntern(t)
	c := signIn(t, in, ownerUUID)
	if _, err := in.db.Exec(`UPDATE sessions SET seen = ?`, time.Now().Add(-3*time.Hour).Unix()); err != nil {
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

func TestRolesAndWhoMayHandThemOut(t *testing.T) {
	in, h, _ := setupIntern(t)
	old := resolveName
	resolveName = func(name string) (profile, error) { return profile{Name: name, UUID: playerUUID}, nil }
	t.Cleanup(func() { resolveName = old })
	const engUUID = "55555555555555555555555555555555"
	ranks.Put("engineer", Member{Name: "Eng", UUID: engUUID, Added: time.Now()})
	eng := signIn(t, in, engUUID)
	support := signIn(t, in, supportUUID)

	if w := call(h, http.MethodPost, "/api/roles", `{"action":"create","label":"Builder","color":"#33cc99"}`, support); w.Code != http.StatusForbidden {
		t.Fatalf("support creating a role = %d", w.Code)
	}
	w := call(h, http.MethodPost, "/api/roles", `{"action":"create","label":"Builder","color":"#33cc99"}`, eng)
	if w.Code != http.StatusOK || !strings.Contains(w.Body.String(), `"id":"builder"`) {
		t.Fatalf("engineer creating a role = %d %s", w.Code, w.Body)
	}
	if w := call(h, http.MethodPost, "/api/roles", `{"action":"create","label":"<b>","color":"red"}`, eng); w.Code != http.StatusBadRequest {
		t.Fatalf("bad role = %d", w.Code)
	}
	if w := call(h, http.MethodPost, "/api/roles", `{"action":"delete","id":"support"}`, eng); w.Code != http.StatusBadRequest {
		t.Fatalf("deleting a built-in role = %d", w.Code)
	}
	// support hands out the custom role, not engineer
	if w := call(h, http.MethodPost, "/api/ranks", `{"action":"add","rank":"builder","name":"Someone"}`, support); w.Code != http.StatusOK {
		t.Fatalf("support giving a custom role = %d %s", w.Code, w.Body)
	}
	if w := call(h, http.MethodPost, "/api/ranks", `{"action":"add","rank":"engineer","name":"Someone"}`, support); w.Code != http.StatusForbidden {
		t.Fatalf("support giving engineer = %d", w.Code)
	}
	// engineer may not make owners
	if w := call(h, http.MethodPost, "/api/ranks", `{"action":"add","rank":"owner","name":"Someone"}`, eng); w.Code != http.StatusForbidden {
		t.Fatalf("engineer giving owner = %d", w.Code)
	}
	// the public list carries the colours
	pub := httptest.NewRecorder()
	handleRanks(pub, httptest.NewRequest(http.MethodGet, "/v1/ranks", nil))
	if !strings.Contains(pub.Body.String(), `"#33cc99"`) || !strings.Contains(pub.Body.String(), `"engineer"`) {
		t.Fatalf("public ranks = %s", pub.Body)
	}
	// deleting the role takes it from its holders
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

func TestStaffFromTheEnvironmentAppliesOnce(t *testing.T) {
	in, _, _ := setupIntern(t)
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
