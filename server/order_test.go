package main

import (
	"net/http"
	"strings"
	"testing"
)

func TestRolesCanBeOrderedAndRightsFollowTheOrder(t *testing.T) {
	in, h := setupIntern(t)
	old := resolveName
	resolveName = func(name string) (profile, error) { return profile{Name: name, UUID: playerUUID}, nil }
	t.Cleanup(func() { resolveName = old })
	owner := signIn(t, h, "max", "owner-password-123", ready(t, in, "max", "owner", "owner-password-123"))
	eng := signIn(t, h, "henrik", "engineer-password-1", ready(t, in, "henrik", "engineer", "engineer-password-1"))
	sup := signIn(t, h, "helper", "support-password-1", ready(t, in, "helper", "support", "support-password-1"))
	call(h, http.MethodPost, "/api/roles", `{"action":"create","label":"Builder","mango":"teal"}`, eng)
	if got := strings.Join(rankOrderNow(), ","); got != "owner,engineer,support,builder,mangoplus" {
		t.Fatalf("order = %s", got)
	}
	// support cannot order; engineer cannot touch engineer or above
	if w := call(h, http.MethodPost, "/api/roles", `{"action":"order","ids":["owner","engineer","support","mangoplus","builder"]}`, sup); w.Code != http.StatusForbidden {
		t.Fatalf("support ordering = %d", w.Code)
	}
	if w := call(h, http.MethodPost, "/api/roles", `{"action":"order","ids":["owner","support","engineer","builder","mangoplus"]}`, eng); w.Code != http.StatusBadRequest {
		t.Fatalf("engineer swapping team roles = %d", w.Code)
	}
	if w := call(h, http.MethodPost, "/api/roles", `{"action":"order","ids":["engineer","owner","support","builder","mangoplus"]}`, owner); w.Code != http.StatusBadRequest {
		t.Fatalf("owner off the top = %d", w.Code)
	}
	// the engineer moves Builder above Support: Support may no longer give it
	if w := call(h, http.MethodPost, "/api/roles", `{"action":"order","ids":["owner","engineer","builder","support","mangoplus"]}`, eng); w.Code != http.StatusOK {
		t.Fatalf("engineer moving builder up = %d %s", w.Code, w.Body)
	}
	if w := call(h, http.MethodPost, "/api/ranks", `{"action":"add","rank":"builder","name":"Someone"}`, sup); w.Code != http.StatusForbidden {
		t.Fatalf("support giving a role above support = %d", w.Code)
	}
	if w := call(h, http.MethodPost, "/api/ranks", `{"action":"add","rank":"builder","name":"Someone"}`, eng); w.Code != http.StatusOK {
		t.Fatalf("engineer giving builder = %d", w.Code)
	}
	// the order survives a restart and the public list follows it
	roleReg.loadCustom(in.db)
	if got := strings.Join(rankOrderNow(), ","); got != "owner,engineer,builder,support,mangoplus" {
		t.Fatalf("order after reload = %s", got)
	}
}

func TestEveryViewHasItsOwnAddress(t *testing.T) {
	_, h := setupIntern(t)
	for _, p := range []string{"/overview", "/live", "/players", "/ranks", "/account", "/logins", "/audit", "/system", "/servers/"} {
		w := call(h, http.MethodGet, p, "")
		if w.Code != http.StatusOK || !strings.Contains(w.Body.String(), "<html") {
			t.Fatalf("%s = %d", p, w.Code)
		}
	}
	if w := call(h, http.MethodGet, "/nonsense", ""); w.Code != http.StatusNotFound {
		t.Fatalf("unknown address = %d", w.Code)
	}
}

func TestCustomRolesPickAPaintedMango(t *testing.T) {
	in, h := setupIntern(t)
	eng := signIn(t, h, "henrik", "engineer-password-1", ready(t, in, "henrik", "engineer", "engineer-password-1"))
	if w := call(h, http.MethodPost, "/api/roles", `{"action":"create","label":"Free","mango":"#123456"}`, eng); w.Code != http.StatusBadRequest {
		t.Fatalf("free colour = %d", w.Code)
	}
	w := call(h, http.MethodPost, "/api/roles", `{"action":"create","label":"Pink","mango":"rose"}`, eng)
	if w.Code != http.StatusOK || !strings.Contains(w.Body.String(), `"color":"#ff6fa3"`) {
		t.Fatalf("palette role = %d %s", w.Code, w.Body)
	}
	if !strings.Contains(call(h, http.MethodGet, "/api/roles", "", eng).Body.String(), `"palette":[{"id":"crimson"`) {
		t.Fatal("palette not listed")
	}
	// a role from before the palette keeps the nearest painted mango
	_, _ = in.db.Exec(`INSERT INTO roles (id, label, color, created) VALUES ('old', 'Old', '#30d0b0', 0)`)
	roleReg.loadCustom(in.db)
	if x, _ := roleOf("old"); x.Mango != "teal" || x.Color != "#3ee0c4" {
		t.Fatalf("old role = %+v", x)
	}
}
