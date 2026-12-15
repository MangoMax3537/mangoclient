package main

import (
	"crypto/tls"
	"fmt"
	"net/http"
	"net/http/httptest"
	"strings"
	"testing"
	"time"
)

func setupHandlers(t *testing.T, password string) (http.Handler, http.Handler) {
	t.Helper()
	dir := t.TempDir()
	store = NewStore(dir)
	ranks = NewRanks(dir)
	cosmetics = NewCosmetics(dir)
	return newLegacyMux(), newWebMux()
}

func request(handler http.Handler, method, target, body string, tlsOn bool) *httptest.ResponseRecorder {
	r := httptest.NewRequest(method, target, strings.NewReader(body))
	r.RemoteAddr = "192.0.2.1:1234"
	if tlsOn {
		r.TLS = &tls.ConnectionState{}
	}
	w := httptest.NewRecorder()
	handler.ServeHTTP(w, r)
	return w
}

func TestLegacyAndWebRoutesAreSeparated(t *testing.T) {
	legacy, web := setupHandlers(t, "secret")
	if got := request(legacy, http.MethodGet, "/", "", false).Code; got != http.StatusNotFound {
		t.Fatalf("legacy site status = %d", got)
	}
	// the mod's calls answer on the HTTPS site as well (new mods use it first)
	if got := request(web, http.MethodPost, "/v1/heartbeat", `{"uuid":"0123456789abcdef0123456789abcdef"}`, true).Code; got != http.StatusOK {
		t.Fatalf("web presence status = %d", got)
	}
	if got := request(web, http.MethodPost, "/v1/launcher", `{}`, true).Code; got != http.StatusNotFound {
		t.Fatalf("launcher ping on the web host = %d", got)
	}
	if got := request(legacy, http.MethodGet, "/v1/query", "", false).Code; got != http.StatusMethodNotAllowed {
		t.Fatalf("method status = %d", got)
	}
}

func TestBodyLimitCorsAndSecurityHeaders(t *testing.T) {
	legacy, web := setupHandlers(t, "secret")
	huge := `{"uuid":"` + strings.Repeat("a", 70<<10) + `"}`
	w := request(legacy, http.MethodPost, "/v1/heartbeat", huge, false)
	if w.Code != http.StatusBadRequest {
		t.Fatalf("large body status = %d", w.Code)
	}
	if w.Header().Get("Access-Control-Allow-Origin") != "*" {
		t.Fatal("public legacy CORS missing")
	}
	if w.Header().Get("X-Content-Type-Options") != "nosniff" {
		t.Fatal("security headers missing")
	}
	w = request(web, http.MethodGet, "/v1/stats", "", true)
	if w.Header().Get("Access-Control-Allow-Origin") != "*" {
		t.Fatal("public web CORS missing")
	}
	if w.Header().Get("Strict-Transport-Security") == "" {
		t.Fatal("HSTS missing")
	}
	w = request(web, http.MethodGet, "/admin/session", "", true)
	if w.Header().Get("Access-Control-Allow-Origin") != "" {
		t.Fatal("admin CORS must be absent")
	}
}

func TestRateLimit(t *testing.T) {
	limiter := newIPLimiter(60, 2, 2)
	now := time.Now()
	if !limiter.allow("a", now) || !limiter.allow("a", now) || limiter.allow("a", now) {
		t.Fatal("burst was not enforced")
	}
}

func TestStoreCapsPresenceAndSeenPlayers(t *testing.T) {
	s := NewStore(t.TempDir())
	now := time.Now()
	for i := 0; i < maxActivePlayers; i++ {
		s.players[fmt.Sprintf("%032x", i)] = &Session{Since: now, Last: now}
	}
	s.Beat("ffffffffffffffffffffffffffffffff", BeatInfo{})
	if len(s.players) != maxActivePlayers {
		t.Fatalf("players grew to %d", len(s.players))
	}
	s.players = map[string]*Session{}
	for i := 0; i < maxSeenPlayers; i++ {
		s.seen[fmt.Sprintf("%032x", i)] = now
	}
	s.Beat("ffffffffffffffffffffffffffffffff", BeatInfo{})
	if len(s.seen) != maxSeenPlayers {
		t.Fatalf("seen grew to %d", len(s.seen))
	}
}

func TestHeartbeatDetailsReachTheAdminViews(t *testing.T) {
	legacy, _ := setupHandlers(t, "secret")
	body := `{"uuid":"0123456789abcdef0123456789abcdef","name":"Mango_Max","mc":"1.21.11","mod":"1.10.1","server":"Hypixel.NET"}`
	if got := request(legacy, http.MethodPost, "/v1/heartbeat", body, false).Code; got != http.StatusOK {
		t.Fatalf("heartbeat status = %d", got)
	}
	// An old mod, only the uuid: must still be accepted.
	if got := request(legacy, http.MethodPost, "/v1/heartbeat", `{"uuid":"fedcba9876543210fedcba9876543210"}`, false).Code; got != http.StatusOK {
		t.Fatalf("legacy heartbeat status = %d", got)
	}
	live := store.Live()
	if len(live) != 2 {
		t.Fatalf("live = %d players", len(live))
	}
	var found bool
	for _, p := range live {
		if p.UUID == "0123456789abcdef0123456789abcdef" {
			found = true
			if p.Name != "Mango_Max" || p.MC != "1.21.11" || p.Mod != "1.10.1" || p.Server != "hypixel.net" {
				t.Fatalf("live row = %+v", p)
			}
		}
	}
	if !found {
		t.Fatal("player missing from live list")
	}
	ov := store.Overview()
	if ov.InGame != 2 || ov.ByServer["hypixel.net"] != 1 || ov.ByMC["unknown"] != 1 || len(ov.Days) != 30 {
		t.Fatalf("overview = %+v", ov)
	}
	if players, total := store.Directory("mango", 10); total != 1 || players[0].Name != "Mango_Max" || !players[0].Online {
		t.Fatalf("directory = %+v (%d)", players, total)
	}
	// A hostile name is dropped, not stored.
	request(legacy, http.MethodPost, "/v1/heartbeat", `{"uuid":"0123456789abcdef0123456789abcdef","name":"<script>"}`, false)
	if players, _ := store.Directory("0123", 10); players[0].Name != "Mango_Max" {
		t.Fatalf("name overwritten: %+v", players[0])
	}
}
