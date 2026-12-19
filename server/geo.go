package main

import (
	"log"
	"net/http"
	"net/netip"
	"os"
	"path/filepath"
	"strings"
	"sync"
	"time"

	"github.com/oschwald/maxminddb-golang/v2"
)

/*
Where a sign-in comes from.

Each panel login remembers the countries it has signed in from. A sign-in with
the right password and code but from a country this login has never used is
not let in: the login is held until it is decided. The person decides it
themselves from a panel session that was already signed in before the hold
(their phone, say): whoever has only the password and the code has no such
session. Otherwise an owner or engineer (someone other than the person) sees
it in the panel and lets it through or turns it away. If nobody can,
`mango-presence unlock <login>` on the server releases it.

The country comes from a local copy of DB-IP's free "IP to Country Lite"
database (CC BY 4.0, https://db-ip.com), read from MANGO_GEOIP_DB or
dbip-country-lite.mmdb in the state directory. Nothing is sent anywhere. Without
the file the check is off (and says so in the log); private and local
addresses are never checked.
*/

type geoIP struct {
	mu sync.RWMutex
	db *maxminddb.Reader
}

var geo = &geoIP{}

func (g *geoIP) open(dir string) {
	path := os.Getenv("MANGO_GEOIP_DB")
	if path == "" {
		path = filepath.Join(dir, "dbip-country-lite.mmdb")
	}
	if !g.load(path) {
		log.Printf("geo: no country database at %s - the new-country check is off until it appears", path)
	}
	go g.watch(path)
}

func (g *geoIP) load(path string) bool {
	db, err := maxminddb.Open(path)
	if err != nil {
		return false
	}
	g.mu.Lock()
	old := g.db
	g.db = db
	g.mu.Unlock()
	if old != nil {
		_ = old.Close()
	}
	log.Printf("geo: country database %s loaded", filepath.Base(path))
	return true
}

// watch reloads the file when the monthly update replaces it.
func (g *geoIP) watch(path string) {
	var last time.Time
	if st, err := os.Stat(path); err == nil {
		last = st.ModTime()
	}
	for {
		time.Sleep(time.Hour)
		st, err := os.Stat(path)
		if err != nil || !st.ModTime().After(last) {
			continue
		}
		if g.load(path) {
			last = st.ModTime()
		}
	}
}

// country is the two-letter code for an address, or "" when unknown, local or
// when there is no database.
func (g *geoIP) country(ip string) string {
	addr, err := netip.ParseAddr(strings.TrimSpace(ip))
	if err != nil || addr.IsLoopback() || addr.IsPrivate() || addr.IsLinkLocalUnicast() || addr.IsUnspecified() {
		return ""
	}
	g.mu.RLock()
	defer g.mu.RUnlock()
	if g.db == nil {
		return ""
	}
	var rec struct {
		Country struct {
			ISOCode string `maxminddb:"iso_code"`
		} `maxminddb:"country"`
	}
	if err := g.db.Lookup(addr.Unmap()).Decode(&rec); err != nil {
		return ""
	}
	return strings.ToUpper(rec.Country.ISOCode)
}

// geoCountry can be replaced in tests.
var geoCountry = func(ip string) string { return geo.country(ip) }

const geoSchema = `
CREATE TABLE IF NOT EXISTS login_countries (
	login   TEXT NOT NULL,
	country TEXT NOT NULL,
	first   INTEGER NOT NULL,
	PRIMARY KEY (login, country)
);
CREATE TABLE IF NOT EXISTS geo_holds (
	id      INTEGER PRIMARY KEY AUTOINCREMENT,
	login   TEXT NOT NULL,
	country TEXT NOT NULL,
	ip      TEXT NOT NULL,
	at      INTEGER NOT NULL,
	status  TEXT NOT NULL DEFAULT 'open', -- open, allowed, refused
	by      TEXT NOT NULL DEFAULT ''
);`

// geoCheck runs when password and code were right. It answers whether the
// sign-in may go on; if not, the hold is recorded.
func (in *Intern) geoCheck(login, ip string) (bool, string) {
	c := geoCountry(ip)
	if c == "" {
		return true, ""
	}
	var known, seen int
	_ = in.db.QueryRow(`SELECT COUNT(*) FROM login_countries WHERE login = ?`, login).Scan(&known)
	_ = in.db.QueryRow(`SELECT COUNT(*) FROM login_countries WHERE login = ? AND country = ?`, login, c).Scan(&seen)
	if known == 0 || seen > 0 {
		_, _ = in.db.Exec(`INSERT OR IGNORE INTO login_countries (login, country, first) VALUES (?, ?, ?)`, login, c, time.Now().Unix())
		return true, c
	}
	var open int
	_ = in.db.QueryRow(`SELECT COUNT(*) FROM geo_holds WHERE login = ? AND country = ? AND status = 'open'`, login, c).Scan(&open)
	if open == 0 {
		_, _ = in.db.Exec(`INSERT INTO geo_holds (login, country, ip, at) VALUES (?, ?, ?, ?)`, login, c, ip, time.Now().Unix())
		Audit(in.db, login, "login.new-country", login, map[string]string{"country": c}, ip)
	}
	return false, c
}

func (in *Intern) geoHeld(login string) bool {
	var n int
	_ = in.db.QueryRow(`SELECT COUNT(*) FROM geo_holds WHERE login = ? AND status = 'open'`, login).Scan(&n)
	return n > 0
}

type geoHold struct {
	ID      int64     `json:"id"`
	Login   string    `json:"login"`
	Country string    `json:"country"`
	IP      string    `json:"ip"`
	At      time.Time `json:"at"`
	Known   []string  `json:"known"`
}

func (in *Intern) geoAPI(w http.ResponseWriter, r *http.Request) {
	s := sessionOf(r)
	if r.Method == http.MethodGet {
		// one's own holds are decided under /api/me/geo
		rows, err := in.db.Query(`SELECT id, login, country, ip, at FROM geo_holds WHERE status = 'open' AND login <> ? ORDER BY at DESC`, s.login)
		if err != nil {
			fail(w, http.StatusInternalServerError, "could not read the holds")
			return
		}
		holds := []geoHold{}
		for rows.Next() {
			var h geoHold
			var at int64
			if rows.Scan(&h.ID, &h.Login, &h.Country, &h.IP, &at) == nil {
				h.At = time.Unix(at, 0)
				holds = append(holds, h)
			}
		}
		rows.Close()
		for i := range holds {
			holds[i].Known = in.countries(holds[i].Login)
		}
		writeJSON(w, map[string]any{"holds": holds})
		return
	}
	var body struct {
		Action string `json:"action"`
		ID     int64  `json:"id"`
	}
	if !readJSON(w, r, &body) {
		return
	}
	var h geoHold
	if in.db.QueryRow(`SELECT id, login, country FROM geo_holds WHERE id = ? AND status = 'open'`, body.ID).Scan(&h.ID, &h.Login, &h.Country) != nil {
		fail(w, http.StatusNotFound, "no such hold")
		return
	}
	if h.Login == s.login {
		fail(w, http.StatusForbidden, "someone else has to decide about your own sign-in")
		return
	}
	if a, ok := in.account(h.Login); ok && !mayManage(s.role, a.Role) {
		fail(w, http.StatusForbidden, "your role may not decide about this login")
		return
	}
	switch body.Action {
	case "allow":
		_, _ = in.db.Exec(`UPDATE geo_holds SET status = 'allowed', by = ? WHERE id = ?`, s.login, h.ID)
		_, _ = in.db.Exec(`INSERT OR IGNORE INTO login_countries (login, country, first) VALUES (?, ?, ?)`, h.Login, h.Country, time.Now().Unix())
		Audit(in.db, s.login, "geo.allow", h.Login, map[string]string{"country": h.Country}, clientIP(r))
	case "refuse":
		// not them: the login is locked until someone resets it
		_, _ = in.db.Exec(`UPDATE geo_holds SET status = 'refused', by = ? WHERE id = ?`, s.login, h.ID)
		_, _ = in.db.Exec(`UPDATE staff SET disabled = 1 WHERE login = ?`, h.Login)
		_, _ = in.db.Exec(`DELETE FROM sessions WHERE uuid = ?`, h.Login)
		Audit(in.db, s.login, "geo.refuse", h.Login, map[string]string{"country": h.Country}, clientIP(r))
	default:
		fail(w, http.StatusBadRequest, "unknown action")
		return
	}
	writeJSON(w, map[string]any{"ok": true})
}

// ownGeoAPI lets a person decide about a sign-in held on their own login, from
// a session that existed before the hold: GET lists the open holds (each says
// whether this session may decide it), POST {action, id} decides one.
// "refuse" (that was not me) does not lock the login, which would lock the
// person out too: it closes the hold and ends every other session, and the
// person should change the password.
func (in *Intern) ownGeoAPI(w http.ResponseWriter, r *http.Request) {
	s := sessionOf(r)
	if r.Method == http.MethodGet {
		rows, err := in.db.Query(`SELECT id, login, country, ip, at FROM geo_holds WHERE status = 'open' AND login = ? ORDER BY at DESC`, s.login)
		if err != nil {
			fail(w, http.StatusInternalServerError, "could not read the holds")
			return
		}
		type ownHold struct {
			geoHold
			MayDecide bool `json:"mayDecide"`
		}
		holds := []ownHold{}
		for rows.Next() {
			var h geoHold
			var at int64
			if rows.Scan(&h.ID, &h.Login, &h.Country, &h.IP, &at) == nil {
				h.At = time.Unix(at, 0)
				holds = append(holds, ownHold{geoHold: h, MayDecide: s.created.Before(h.At)})
			}
		}
		rows.Close()
		known := in.countries(s.login)
		for i := range holds {
			holds[i].Known = known
		}
		writeJSON(w, map[string]any{"holds": holds})
		return
	}
	var body struct {
		Action string `json:"action"`
		ID     int64  `json:"id"`
	}
	if !readJSON(w, r, &body) {
		return
	}
	var h geoHold
	var at int64
	if in.db.QueryRow(`SELECT id, login, country, at FROM geo_holds WHERE id = ? AND login = ? AND status = 'open'`, body.ID, s.login).Scan(&h.ID, &h.Login, &h.Country, &at) != nil {
		fail(w, http.StatusNotFound, "no such hold")
		return
	}
	if !s.created.Before(time.Unix(at, 0)) {
		fail(w, http.StatusForbidden, "only a session that was signed in before this sign-in may decide it")
		return
	}
	switch body.Action {
	case "allow":
		_, _ = in.db.Exec(`UPDATE geo_holds SET status = 'allowed', by = ? WHERE id = ?`, s.login, h.ID)
		_, _ = in.db.Exec(`INSERT OR IGNORE INTO login_countries (login, country, first) VALUES (?, ?, ?)`, h.Login, h.Country, time.Now().Unix())
		Audit(in.db, s.login, "geo.allow.self", h.Login, map[string]string{"country": h.Country}, clientIP(r))
	case "refuse":
		_, _ = in.db.Exec(`UPDATE geo_holds SET status = 'refused', by = ? WHERE id = ?`, s.login, h.ID)
		_, _ = in.db.Exec(`DELETE FROM sessions WHERE uuid = ? AND hash <> ?`, s.login, s.hash)
		Audit(in.db, s.login, "geo.refuse.self", h.Login, map[string]string{"country": h.Country}, clientIP(r))
	default:
		fail(w, http.StatusBadRequest, "unknown action")
		return
	}
	writeJSON(w, map[string]any{"ok": true})
}

func (in *Intern) countries(login string) []string {
	rows, err := in.db.Query(`SELECT country FROM login_countries WHERE login = ? ORDER BY first`, login)
	if err != nil {
		return nil
	}
	defer rows.Close()
	out := []string{}
	for rows.Next() {
		var c string
		if rows.Scan(&c) == nil {
			out = append(out, c)
		}
	}
	return out
}

// unlockFromShell is `mango-presence unlock <login>` on the server: it releases
// a login held for a new country (letting the country in) and clears a lock
// from wrong tries. For when nobody else in the panel can.
func unlockFromShell(dir, login string) {
	db := dbFor(dir)
	if _, err := db.Exec(accountSchema + linkSchema + geoSchema); err != nil {
		log.Fatal(err)
	}
	res, err := db.Exec(`UPDATE staff SET fails = 0, lock_until = 0 WHERE login = ?`, login)
	if n, _ := res.RowsAffected(); err != nil || n == 0 {
		log.Fatalf("no login %q", login)
	}
	rows, _ := db.Query(`SELECT country FROM geo_holds WHERE login = ? AND status = 'open'`, login)
	var cs []string
	for rows != nil && rows.Next() {
		var c string
		if rows.Scan(&c) == nil {
			cs = append(cs, c)
		}
	}
	if rows != nil {
		rows.Close()
	}
	for _, c := range cs {
		_, _ = db.Exec(`INSERT OR IGNORE INTO login_countries (login, country, first) VALUES (?, ?, ?)`, login, c, time.Now().Unix())
	}
	_, _ = db.Exec(`UPDATE geo_holds SET status = 'allowed', by = 'shell' WHERE login = ? AND status = 'open'`, login)
	Audit(db, "shell", "geo.allow", login, map[string]any{"countries": cs, "unlock": true}, "")
	log.Printf("%s: unlocked (countries let in: %v)", login, cs)
}
