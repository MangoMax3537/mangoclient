package main

import (
	"bytes"
	"crypto/rand"
	"encoding/base64"
	"encoding/json"
	"errors"
	"image"
	"image/draw"
	"image/png"
	"io"
	"net/http"
	"net/url"
	"strings"
	"sync"
	"time"

	xdraw "golang.org/x/image/draw" // nearest-neighbour scaling keeps the pixels square
)

/*
Linking Minecraft accounts to a panel login.

A panel login says which account it wants to link (a Minecraft name). The
panel then shows an 8-character code that is bound to exactly that login and
that account, is good for 10 minutes and works once. Reloading the page shows
the same code; asking again for the same account gives the same code until it
runs out.

The team member types the code into MangoClient. The launcher first asks what
the code is for and shows it ("link <account> to panel login <login>?"), then
proves the account the way a Minecraft server checks a player at join
(Mojang's session server). Only if Mojang names exactly the account the code
was made for is it linked. A code from someone else therefore cannot link
your account to their login: their code is bound to their account.

Every code allows 5 tries; the launcher endpoints are rate limited per
address; everything is in the audit log. One Minecraft account belongs to at
most one login. One linked account per login is the main one: its head is the
login's picture in the panel.
*/

const (
	linkLife     = 10 * time.Minute
	linkTries    = 5
	linkAlphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789" // no 0/O, 1/I
	maxLinks     = 8
)

const linkSchema = `
CREATE TABLE IF NOT EXISTS mc_links (
	uuid   TEXT PRIMARY KEY,
	login  TEXT NOT NULL,
	name   TEXT NOT NULL,
	main   INTEGER NOT NULL DEFAULT 0,
	linked INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS mc_links_login ON mc_links(login);
CREATE TABLE IF NOT EXISTS heads (
	uuid    TEXT PRIMARY KEY,
	png     BLOB NOT NULL,
	fetched INTEGER NOT NULL
);`

type linkCode struct {
	code     string
	login    string
	uuid     string
	name     string
	expires  time.Time
	tries    int
	serverID string
}

type linker struct {
	mu      sync.Mutex
	byCode  map[string]*linkCode
	byLogin map[string]*linkCode // login + "/" + uuid
}

func newLinker() *linker {
	return &linker{byCode: map[string]*linkCode{}, byLogin: map[string]*linkCode{}}
}

func (l *linker) pruneLocked(now time.Time) {
	for k, c := range l.byCode {
		if now.After(c.expires) {
			delete(l.byCode, k)
			delete(l.byLogin, c.login+"/"+c.uuid)
		}
	}
}

func newLinkCode() string {
	b := make([]byte, 8)
	if _, err := rand.Read(b); err != nil {
		panic(err)
	}
	for i := range b {
		b[i] = linkAlphabet[int(b[i])%len(linkAlphabet)] // 256 % 32 == 0: no bias
	}
	return string(b)
}

func normaliseLinkCode(s string) string {
	s = strings.ToUpper(strings.NewReplacer("-", "", " ", "").Replace(s))
	if len(s) != 8 {
		return ""
	}
	for _, c := range s {
		if !strings.ContainsRune(linkAlphabet, c) {
			return ""
		}
	}
	return s
}

func showCode(c string) string { return c[:4] + "-" + c[4:] }

// --- the panel's half -----------------------------------------------------------

type mcLink struct {
	UUID   string    `json:"uuid"`
	Name   string    `json:"name"`
	Main   bool      `json:"main"`
	Linked time.Time `json:"linked"`
}

func (in *Intern) links(login string) []mcLink {
	rows, err := in.db.Query(`SELECT uuid, name, main, linked FROM mc_links WHERE login = ? ORDER BY main DESC, linked`, login)
	if err != nil {
		return nil
	}
	defer rows.Close()
	out := []mcLink{}
	for rows.Next() {
		var x mcLink
		var main int
		var at int64
		if rows.Scan(&x.UUID, &x.Name, &main, &at) == nil {
			x.Main, x.Linked = main == 1, time.Unix(at, 0)
			out = append(out, x)
		}
	}
	return out
}

// mainUUID is the account whose head is this login's picture ("" for none).
func (in *Intern) mainUUID(login string) string {
	var u string
	_ = in.db.QueryRow(`SELECT uuid FROM mc_links WHERE login = ? ORDER BY main DESC, linked LIMIT 1`, login).Scan(&u)
	return u
}

func (in *Intern) pendingLinks(login string) []map[string]any {
	in.link.mu.Lock()
	defer in.link.mu.Unlock()
	in.link.pruneLocked(time.Now())
	out := []map[string]any{}
	for _, c := range in.link.byCode {
		if c.login == login {
			out = append(out, map[string]any{"code": showCode(c.code), "name": c.name, "uuid": c.uuid, "expires": c.expires})
		}
	}
	return out
}

// linkStart: a login asks to link one account by name; the same code comes back
// while it is still valid.
func (in *Intern) linkStart(login, name string) (map[string]any, int, error) {
	p, err := resolveName(clip(name, 16))
	if err != nil {
		return nil, http.StatusBadRequest, errors.New("no Minecraft account has this name")
	}
	var owner string
	_ = in.db.QueryRow(`SELECT login FROM mc_links WHERE uuid = ?`, p.UUID).Scan(&owner)
	if owner == login {
		return nil, http.StatusConflict, errors.New("this account is linked already")
	}
	if owner != "" {
		return nil, http.StatusConflict, errors.New("this account is linked to another login")
	}
	if len(in.links(login)) >= maxLinks {
		return nil, http.StatusBadRequest, errors.New("at most 8 linked accounts")
	}
	now := time.Now()
	in.link.mu.Lock()
	defer in.link.mu.Unlock()
	in.link.pruneLocked(now)
	key := login + "/" + p.UUID
	c := in.link.byLogin[key]
	if c == nil {
		n := 0
		for _, x := range in.link.byCode {
			if x.login == login {
				n++
			}
		}
		if n >= 3 {
			return nil, http.StatusTooManyRequests, errors.New("finish or wait for the open codes first")
		}
		c = &linkCode{login: login, uuid: p.UUID, name: p.Name, expires: now.Add(linkLife)}
		for {
			c.code = newLinkCode()
			if in.link.byCode[c.code] == nil {
				break
			}
		}
		in.link.byCode[c.code] = c
		in.link.byLogin[key] = c
	}
	return map[string]any{"code": showCode(c.code), "name": c.name, "uuid": c.uuid, "expires": c.expires}, http.StatusOK, nil
}

func (in *Intern) linkCancel(login, uuid string) {
	in.link.mu.Lock()
	defer in.link.mu.Unlock()
	if c := in.link.byLogin[login+"/"+uuid]; c != nil {
		delete(in.link.byCode, c.code)
		delete(in.link.byLogin, login+"/"+uuid)
	}
}

// --- the launcher's half ---------------------------------------------------------

func (in *Intern) codeFor(raw string) (*linkCode, bool) {
	code := normaliseLinkCode(raw)
	in.link.mu.Lock()
	defer in.link.mu.Unlock()
	in.link.pruneLocked(time.Now())
	c := in.link.byCode[code]
	return c, code != "" && c != nil
}

// linkPending tells the launcher whether the panel is waiting to link this
// account right now, so the launcher shows its Team-Panel section only then
// (and never to anyone else). It says yes or no, nothing more.
func (in *Intern) linkPending(w http.ResponseWriter, r *http.Request) {
	var body struct {
		UUID string `json:"uuid"`
	}
	if !readJSON(w, r, &body) {
		return
	}
	uuid := normaliseUUID(body.UUID)
	pending := false
	in.link.mu.Lock()
	in.link.pruneLocked(time.Now())
	for _, c := range in.link.byCode {
		if uuid != "" && c.uuid == uuid {
			pending = true
			break
		}
	}
	in.link.mu.Unlock()
	writeJSON(w, map[string]bool{"pending": pending})
}

// linkInfo tells the launcher what a code is for, so it can ask before acting.
func (in *Intern) linkInfo(w http.ResponseWriter, r *http.Request) {
	var body struct {
		Code string `json:"code"`
	}
	if !readJSON(w, r, &body) {
		return
	}
	c, ok := in.codeFor(body.Code)
	if !ok {
		fail(w, http.StatusNotFound, "code unknown or expired")
		return
	}
	writeJSON(w, map[string]any{"login": c.login, "name": c.name, "uuid": c.uuid, "expires": c.expires})
}

func (in *Intern) linkChallenge(w http.ResponseWriter, r *http.Request) {
	var body struct {
		Code string `json:"code"`
	}
	if !readJSON(w, r, &body) {
		return
	}
	c, ok := in.codeFor(body.Code)
	if !ok {
		fail(w, http.StatusNotFound, "code unknown or expired")
		return
	}
	in.link.mu.Lock()
	defer in.link.mu.Unlock()
	if c.tries >= linkTries {
		delete(in.link.byCode, c.code)
		delete(in.link.byLogin, c.login+"/"+c.uuid)
		fail(w, http.StatusTooManyRequests, "too many tries for this code; make a new one in the panel")
		return
	}
	c.tries++
	c.serverID = randomToken()[:40]
	writeJSON(w, map[string]string{"serverId": c.serverID})
}

func (in *Intern) linkConfirm(w http.ResponseWriter, r *http.Request) {
	var body struct {
		Code     string `json:"code"`
		Name     string `json:"name"`
		ServerID string `json:"serverId"`
	}
	if !readJSON(w, r, &body) {
		return
	}
	c, ok := in.codeFor(body.Code)
	if !ok {
		fail(w, http.StatusNotFound, "code unknown or expired")
		return
	}
	in.link.mu.Lock()
	serverID := c.serverID
	c.serverID = "" // one use
	in.link.mu.Unlock()
	if serverID == "" || body.ServerID != serverID {
		fail(w, http.StatusBadRequest, "ask for a challenge first")
		return
	}
	uuid, err := hasJoined(clip(body.Name, 16), serverID)
	if err != nil || uuid == "" {
		fail(w, http.StatusForbidden, "Mojang could not confirm this account")
		return
	}
	uuid = normaliseUUID(uuid)
	if uuid != c.uuid {
		Audit(in.db, c.login, "mc.link.wrong-account", uuid, map[string]string{"wanted": c.uuid, "name": body.Name}, clientIP(r))
		fail(w, http.StatusForbidden, "this code is for another Minecraft account")
		return
	}
	a, ok := in.account(c.login)
	if !ok || a.Disabled {
		fail(w, http.StatusForbidden, "this panel login cannot link accounts")
		return
	}
	in.link.mu.Lock()
	delete(in.link.byCode, c.code)
	delete(in.link.byLogin, c.login+"/"+c.uuid)
	in.link.mu.Unlock()
	main := 0
	if len(in.links(c.login)) == 0 {
		main = 1
	}
	if _, err := in.db.Exec(`INSERT INTO mc_links (uuid, login, name, main, linked) VALUES (?, ?, ?, ?, ?)`, c.uuid, c.login, c.name, main, time.Now().Unix()); err != nil {
		fail(w, http.StatusConflict, "this account is linked to a login already")
		return
	}
	Audit(in.db, c.login, "mc.link", c.uuid, map[string]string{"name": c.name}, clientIP(r))
	writeJSON(w, map[string]any{"ok": true, "login": c.login, "name": c.name})
}

// --- the panel's account list ---------------------------------------------------------

func (in *Intern) linksAPI(w http.ResponseWriter, r *http.Request) {
	s := sessionOf(r)
	if r.Method == http.MethodGet {
		writeJSON(w, map[string]any{"accounts": in.links(s.login), "pending": in.pendingLinks(s.login)})
		return
	}
	var body struct {
		Action string `json:"action"`
		Name   string `json:"name"`
		UUID   string `json:"uuid"`
	}
	if !readJSON(w, r, &body) {
		return
	}
	switch body.Action {
	case "start":
		out, status, err := in.linkStart(s.login, body.Name)
		if err != nil {
			fail(w, status, err.Error())
			return
		}
		writeJSON(w, out)
	case "cancel":
		in.linkCancel(s.login, normaliseUUID(body.UUID))
		writeJSON(w, map[string]any{"ok": true})
	case "main":
		uuid := normaliseUUID(body.UUID)
		res, _ := in.db.Exec(`UPDATE mc_links SET main = CASE WHEN uuid = ? THEN 1 ELSE 0 END WHERE login = ?`, uuid, s.login)
		if n, _ := res.RowsAffected(); n == 0 {
			fail(w, http.StatusNotFound, "no such linked account")
			return
		}
		Audit(in.db, s.login, "mc.main", uuid, nil, clientIP(r))
		writeJSON(w, map[string]any{"ok": true})
	case "unlink":
		uuid := normaliseUUID(body.UUID)
		res, _ := in.db.Exec(`DELETE FROM mc_links WHERE uuid = ? AND login = ?`, uuid, s.login)
		if n, _ := res.RowsAffected(); n == 0 {
			fail(w, http.StatusNotFound, "no such linked account")
			return
		}
		// keep one main account if any is left
		_, _ = in.db.Exec(`UPDATE mc_links SET main = 1 WHERE login = ? AND uuid = (SELECT uuid FROM mc_links WHERE login = ? ORDER BY linked LIMIT 1) AND NOT EXISTS (SELECT 1 FROM mc_links WHERE login = ? AND main = 1)`, s.login, s.login, s.login)
		Audit(in.db, s.login, "mc.unlink", uuid, nil, clientIP(r))
		writeJSON(w, map[string]any{"ok": true})
	default:
		fail(w, http.StatusBadRequest, "unknown action")
	}
}

// --- heads --------------------------------------------------------------------------

var headCache sync.Map // uuid -> []byte, besides the table

// skinURL asks Mojang for the account's skin; only textures.minecraft.net is trusted.
var skinURL = func(uuid string) (string, error) {
	body, status, err := mojangGet("https://sessionserver.mojang.com/session/minecraft/profile/" + uuid)
	if err != nil || status != http.StatusOK {
		return "", errors.New("profile lookup failed")
	}
	var p struct {
		Properties []struct {
			Name  string `json:"name"`
			Value string `json:"value"`
		} `json:"properties"`
	}
	if json.Unmarshal(body, &p) != nil {
		return "", errors.New("bad profile")
	}
	for _, prop := range p.Properties {
		if prop.Name != "textures" {
			continue
		}
		raw, err := base64.StdEncoding.DecodeString(prop.Value)
		if err != nil {
			return "", err
		}
		var t struct {
			Textures struct {
				Skin struct {
					URL string `json:"url"`
				} `json:"SKIN"`
			} `json:"textures"`
		}
		if json.Unmarshal(raw, &t) != nil || t.Textures.Skin.URL == "" {
			return "", errors.New("no skin")
		}
		u, err := url.Parse(t.Textures.Skin.URL)
		if err != nil || u.Hostname() != "textures.minecraft.net" {
			return "", errors.New("unexpected skin host")
		}
		u.Scheme = "https"
		return u.String(), nil
	}
	return "", errors.New("no skin")
}

// headPNG cuts the face (and the hat layer over it) out of a skin, 64 x 64.
func headPNG(skin image.Image) ([]byte, error) {
	b := skin.Bounds()
	if b.Dx() < 64 || b.Dy() < 32 {
		return nil, errors.New("not a skin")
	}
	face := image.NewRGBA(image.Rect(0, 0, 8, 8))
	draw.Draw(face, face.Bounds(), skin, b.Min.Add(image.Pt(8, 8)), draw.Src)
	// The hat layer counts only if it has see-through pixels: old skins (like
	// Notch's) filled it solid black, and Minecraft ignores it then too.
	hat := image.NewRGBA(image.Rect(0, 0, 8, 8))
	draw.Draw(hat, hat.Bounds(), skin, b.Min.Add(image.Pt(40, 8)), draw.Src)
	seeThrough := false
	for i := 3; i < len(hat.Pix); i += 4 {
		if hat.Pix[i] < 255 {
			seeThrough = true
			break
		}
	}
	if seeThrough {
		draw.Draw(face, face.Bounds(), hat, image.Point{}, draw.Over)
	}
	for i := 3; i < len(face.Pix); i += 4 {
		face.Pix[i] = 255 // the face itself is never see-through
	}
	out := image.NewRGBA(image.Rect(0, 0, 64, 64))
	xdraw.NearestNeighbor.Scale(out, out.Bounds(), face, face.Bounds(), draw.Src, nil)
	var buf bytes.Buffer
	if err := png.Encode(&buf, out); err != nil {
		return nil, err
	}
	return buf.Bytes(), nil
}

func (in *Intern) head(w http.ResponseWriter, r *http.Request) {
	uuid := normaliseUUID(strings.TrimSuffix(strings.TrimPrefix(r.URL.Path, "/api/head/"), ".png"))
	if uuid == "" {
		http.NotFound(w, r)
		return
	}
	send := func(b []byte) {
		w.Header().Set("Content-Type", "image/png")
		w.Header().Set("Cache-Control", "private, max-age=3600")
		_, _ = w.Write(b)
	}
	if b, ok := headCache.Load(uuid); ok {
		send(b.([]byte))
		return
	}
	var stored []byte
	var fetched int64
	if in.db.QueryRow(`SELECT png, fetched FROM heads WHERE uuid = ?`, uuid).Scan(&stored, &fetched) == nil && time.Since(time.Unix(fetched, 0)) < 24*time.Hour {
		headCache.Store(uuid, stored)
		send(stored)
		return
	}
	u, err := skinURL(uuid)
	var b []byte
	if err == nil {
		var resp *http.Response
		if resp, err = mojang.Get(u); err == nil {
			var skin image.Image
			skin, err = png.Decode(io.LimitReader(resp.Body, 1<<20))
			resp.Body.Close()
			if err == nil {
				b, err = headPNG(skin)
			}
		}
	}
	if err != nil {
		if stored != nil { // Mojang is away: an old head beats none
			send(stored)
			return
		}
		http.NotFound(w, r)
		return
	}
	_, _ = in.db.Exec(`INSERT INTO heads (uuid, png, fetched) VALUES (?, ?, ?) ON CONFLICT(uuid) DO UPDATE SET png = excluded.png, fetched = excluded.fetched`, uuid, b, time.Now().Unix())
	headCache.Store(uuid, b)
	send(b)
}
