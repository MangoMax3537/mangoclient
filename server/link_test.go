package main

import (
	"bytes"
	"image"
	"image/color"
	"image/png"
	"net/http"
	"strings"
	"testing"
)

const altUUID = "66666666666666666666666666666666"

func TestLinkingNeedsTheRightAccount(t *testing.T) {
	in, h := setupIntern(t)
	secret := ready(t, in, "max", "owner", "owner-password-123")
	s := signIn(t, h, "max", "owner-password-123", secret)
	oldName, oldJoin := resolveName, hasJoined
	resolveName = func(name string) (profile, error) { return profile{Name: name, UUID: playerUUID}, nil }
	joined := map[string]string{}
	hasJoined = func(name, serverID string) (string, error) { return joined[serverID], nil }
	t.Cleanup(func() { resolveName, hasJoined = oldName, oldJoin })

	if got := decode(t, call(h, http.MethodGet, "/api/me", "", s))["needsLink"]; got != true {
		t.Fatalf("needsLink = %v", got)
	}
	a := decode(t, call(h, http.MethodPost, "/api/me/links", `{"action":"start","name":"MaxMC"}`, s))
	b := decode(t, call(h, http.MethodPost, "/api/me/links", `{"action":"start","name":"MaxMC"}`, s))
	code, _ := a["code"].(string)
	if len(code) != 9 || code != b["code"] {
		t.Fatalf("code not stable: %v / %v", a, b)
	}
	if got := decode(t, call(h, http.MethodGet, "/api/me/links", "", s))["pending"].([]any); len(got) != 1 {
		t.Fatalf("pending after reload = %v", got)
	}
	// the launcher sees a request is waiting for this account, and only for it
	if decode(t, call(h, http.MethodPost, "/api/link/pending", `{"uuid":"`+playerUUID+`"}`))["pending"] != true {
		t.Fatal("pending not seen")
	}
	if decode(t, call(h, http.MethodPost, "/api/link/pending", `{"uuid":"`+altUUID+`"}`))["pending"] != false {
		t.Fatal("pending for another account")
	}
	// the launcher asks what the code is for
	info := decode(t, call(h, http.MethodPost, "/api/link/info", `{"code":"`+strings.ToLower(code)+`"}`))
	if info["login"] != "max" || info["name"] != "MaxMC" {
		t.Fatalf("info = %v", info)
	}
	// someone else's account proves itself with this code: refused
	ch := decode(t, call(h, http.MethodPost, "/api/link/challenge", `{"code":"`+code+`"}`))
	sid, _ := ch["serverId"].(string)
	joined[sid] = altUUID
	if w := call(h, http.MethodPost, "/api/link/confirm", `{"code":"`+code+`","name":"Other","serverId":"`+sid+`"}`); w.Code != http.StatusForbidden {
		t.Fatalf("wrong account = %d", w.Code)
	}
	// the serverId was used up
	if w := call(h, http.MethodPost, "/api/link/confirm", `{"code":"`+code+`","name":"MaxMC","serverId":"`+sid+`"}`); w.Code != http.StatusBadRequest {
		t.Fatalf("reused serverId = %d", w.Code)
	}
	ch = decode(t, call(h, http.MethodPost, "/api/link/challenge", `{"code":"`+code+`"}`))
	sid, _ = ch["serverId"].(string)
	joined[sid] = playerUUID
	w := call(h, http.MethodPost, "/api/link/confirm", `{"code":"`+code+`","name":"MaxMC","serverId":"`+sid+`"}`)
	if w.Code != http.StatusOK || decode(t, w)["login"] != "max" {
		t.Fatalf("right account = %d %s", w.Code, w.Body)
	}
	me := decode(t, call(h, http.MethodGet, "/api/me", "", s))
	if me["needsLink"] != false || me["main"] != playerUUID {
		t.Fatalf("me after link = %v", me)
	}
	// the code is gone; the account cannot be linked twice
	if w := call(h, http.MethodPost, "/api/link/info", `{"code":"`+code+`"}`); w.Code != http.StatusNotFound {
		t.Fatalf("used code = %d", w.Code)
	}
	if w := call(h, http.MethodPost, "/api/me/links", `{"action":"start","name":"MaxMC"}`, s); w.Code != http.StatusConflict {
		t.Fatalf("linking again = %d", w.Code)
	}
	if !strings.Contains(call(h, http.MethodGet, "/api/audit", "", s).Body.String(), `"mc.link.wrong-account"`) {
		t.Fatal("wrong-account try not in the audit log")
	}
}

func TestLinkCodesRunOutOfTries(t *testing.T) {
	in, h := setupIntern(t)
	secret := ready(t, in, "max", "owner", "owner-password-123")
	s := signIn(t, h, "max", "owner-password-123", secret)
	old := resolveName
	resolveName = func(name string) (profile, error) { return profile{Name: name, UUID: playerUUID}, nil }
	t.Cleanup(func() { resolveName = old })
	code := decode(t, call(h, http.MethodPost, "/api/me/links", `{"action":"start","name":"MaxMC"}`, s))["code"].(string)
	for i := 0; i < linkTries; i++ {
		call(h, http.MethodPost, "/api/link/challenge", `{"code":"`+code+`"}`)
	}
	if w := call(h, http.MethodPost, "/api/link/challenge", `{"code":"`+code+`"}`); w.Code != http.StatusTooManyRequests {
		t.Fatalf("after %d tries = %d", linkTries, w.Code)
	}
	if w := call(h, http.MethodPost, "/api/link/info", `{"code":"`+code+`"}`); w.Code != http.StatusNotFound {
		t.Fatalf("code after too many tries = %d", w.Code)
	}
	if normaliseLinkCode("abcd-efgh") != "ABCDEFGH" || normaliseLinkCode("ABCD0FGH") != "" {
		t.Fatal("code normalisation")
	}
}

func TestHeadIsTheFaceWithTheHatOverIt(t *testing.T) {
	skin := image.NewRGBA(image.Rect(0, 0, 64, 64))
	for y := 8; y < 16; y++ {
		for x := 8; x < 16; x++ {
			skin.Set(x, y, color.RGBA{200, 150, 100, 255}) // face
		}
	}
	skin.Set(40, 8, color.RGBA{255, 0, 0, 255}) // one hat pixel, top-left
	b, err := headPNG(skin)
	if err != nil {
		t.Fatal(err)
	}
	img, _ := png.Decode(bytes.NewReader(b))
	if img.Bounds().Dx() != 64 {
		t.Fatalf("size = %v", img.Bounds())
	}
	if r, _, _, _ := img.At(2, 2).RGBA(); r>>8 != 255 {
		t.Fatal("hat layer not on top")
	}
	if r, g, _, _ := img.At(40, 40).RGBA(); r>>8 != 200 || g>>8 != 150 {
		t.Fatal("face missing")
	}
}

func TestASolidHatLayerIsIgnoredLikeInTheGame(t *testing.T) {
	skin := image.NewRGBA(image.Rect(0, 0, 64, 32)) // old format
	for y := 0; y < 16; y++ {
		for x := 0; x < 64; x++ {
			skin.Set(x, y, color.RGBA{0, 0, 0, 255}) // hat area solid black
		}
	}
	for y := 8; y < 16; y++ {
		for x := 8; x < 16; x++ {
			skin.Set(x, y, color.RGBA{180, 130, 90, 255})
		}
	}
	b, err := headPNG(skin)
	if err != nil {
		t.Fatal(err)
	}
	img, _ := png.Decode(bytes.NewReader(b))
	if r, _, _, _ := img.At(10, 10).RGBA(); r>>8 != 180 {
		t.Fatal("solid hat layer covered the face")
	}
}
