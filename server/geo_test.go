package main

import (
	"net/http"
	"strings"
	"testing"
	"time"
)

func TestTheFourthMissPausesForTwentyMinutes(t *testing.T) {
	in, h := setupIntern(t)
	ready(t, in, "max", "owner", "good-password-123")
	var w = call(h, http.MethodPost, "/api/login", `{"login":"max","password":"bad-password-000"}`)
	for i := 1; i < failLimit; i++ {
		w = call(h, http.MethodPost, "/api/login", `{"login":"max","password":"bad-password-000"}`)
	}
	if w.Code != http.StatusTooManyRequests || w.Header().Get("Retry-After") == "" {
		t.Fatalf("4th miss = %d %v", w.Code, w.Header())
	}
	a, _ := in.account("max")
	if d := time.Until(a.lockUntil); d < 19*time.Minute || d > 21*time.Minute {
		t.Fatalf("pause = %v", d)
	}
	// still wrong after the pause: twice as long
	_, _ = in.db.Exec(`UPDATE staff SET lock_until = 0 WHERE login = 'max'`)
	call(h, http.MethodPost, "/api/login", `{"login":"max","password":"bad-password-000"}`)
	a, _ = in.account("max")
	if d := time.Until(a.lockUntil); d < 39*time.Minute || d > 41*time.Minute {
		t.Fatalf("second pause = %v", d)
	}
}

func TestANewCountryIsHeldUntilSomeoneElseAllowsIt(t *testing.T) {
	in, h := setupIntern(t)
	country := "DE"
	old := geoCountry
	geoCountry = func(string) string { return country }
	t.Cleanup(func() { geoCountry = old })
	maxSecret := ready(t, in, "max", "owner", "owner-password-123")
	engSecret := ready(t, in, "henrik", "engineer", "engineer-password-1")
	signIn(t, h, "max", "owner-password-123", maxSecret) // learns DE
	eng := signIn(t, h, "henrik", "engineer-password-1", engSecret)

	country = "US"
	w := call(h, http.MethodPost, "/api/login", `{"login":"max","password":"owner-password-123"}`)
	p := cookieFrom(w, loginCookie)
	w = call(h, http.MethodPost, "/api/login/code", `{"code":"`+codeNow(t, maxSecret, 1)+`"}`, p)
	if w.Code != http.StatusForbidden || cookieFrom(w, sessionCookie) != nil || !strings.Contains(w.Body.String(), `"US"`) {
		t.Fatalf("new country = %d %s", w.Code, w.Body)
	}
	// held: even the right password gets no further now
	if w := call(h, http.MethodPost, "/api/login", `{"login":"max","password":"owner-password-123"}`); w.Code != http.StatusForbidden {
		t.Fatalf("held login = %d", w.Code)
	}
	holds := decode(t, call(h, http.MethodGet, "/api/geo", "", eng))["holds"].([]any)
	if len(holds) != 1 {
		t.Fatalf("holds = %v", holds)
	}
	if id := holds[0].(map[string]any)["id"].(float64); id != 1 {
		t.Fatalf("hold id = %v", id)
	}
	if w := call(h, http.MethodPost, "/api/geo", `{"action":"allow","id":1}`, eng); w.Code != http.StatusForbidden {
		t.Fatalf("engineer deciding about an owner = %d", w.Code)
	}
	// the owner cannot approve their own
	in2 := ready(t, in, "boss2", "owner", "second-owner-pass-1")
	country = "DE"
	o2 := signIn(t, h, "boss2", "second-owner-pass-1", in2)
	if w := call(h, http.MethodPost, "/api/geo", `{"action":"allow","id":1}`, o2); w.Code != http.StatusOK {
		t.Fatalf("other owner allowing = %d %s", w.Code, w.Body)
	}
	country = "US"
	_, _ = in.db.Exec(`UPDATE staff SET last_step = 0 WHERE login = 'max'`) // as if the next 30 s had passed
	w = call(h, http.MethodPost, "/api/login", `{"login":"max","password":"owner-password-123"}`)
	p = cookieFrom(w, loginCookie)
	if w := call(h, http.MethodPost, "/api/login/code", `{"code":"`+codeNow(t, maxSecret, 0)+`"}`, p); w.Code != http.StatusOK {
		t.Fatalf("after allowing = %d %s", w.Code, w.Body)
	}
}

func TestRefusingANewCountryLocksTheLogin(t *testing.T) {
	in, h := setupIntern(t)
	country := "DE"
	old := geoCountry
	geoCountry = func(string) string { return country }
	t.Cleanup(func() { geoCountry = old })
	supSecret := ready(t, in, "helper", "support", "support-password-1")
	ownSecret := ready(t, in, "max", "owner", "owner-password-123")
	signIn(t, h, "helper", "support-password-1", supSecret)
	owner := signIn(t, h, "max", "owner-password-123", ownSecret)
	country = "BR"
	w := call(h, http.MethodPost, "/api/login", `{"login":"helper","password":"support-password-1"}`)
	call(h, http.MethodPost, "/api/login/code", `{"code":"`+codeNow(t, supSecret, 1)+`"}`, cookieFrom(w, loginCookie))
	country = "DE"
	if w := call(h, http.MethodPost, "/api/geo", `{"action":"refuse","id":1}`, owner); w.Code != http.StatusOK {
		t.Fatalf("refuse = %d", w.Code)
	}
	if a, _ := in.account("helper"); !a.Disabled {
		t.Fatal("refused login not locked")
	}
	// and the shell unlock releases holds and pauses
	_, _ = in.db.Exec(`UPDATE staff SET lock_until = ?, fails = 9 WHERE login = 'max'`, time.Now().Add(time.Hour).Unix())
	dir := ""
	for d, db := range dbByDir {
		if db == in.db {
			dir = d
		}
	}
	unlockFromShell(dir, "max")
	if a, _ := in.account("max"); a.fails != 0 || time.Now().Before(a.lockUntil) {
		t.Fatal("shell unlock did not clear the pause")
	}
}
