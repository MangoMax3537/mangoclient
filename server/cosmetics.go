package main

import (
	"crypto/rand"
	"database/sql"
	"encoding/hex"
	"encoding/json"
	"errors"
	"log"
	"net/http"
	"net/url"
	"path/filepath"
	"sync"
	"time"
)

/*
Cosmetics: the cape, wings and hat each MangoClient player has picked.

Anyone can tell the presence service "uuid X is online" - that costs nothing
if it is a lie. A loadout is different: a lie would dress up someone else. So
changing one proves the account the same way a Minecraft server does at login.
The mod asks for a challenge, has Mojang's session server note that its
account "joined" that challenge, and only then is the new loadout accepted,
after Mojang confirms it to us. Reading loadouts needs no proof: they are
shown to everyone in the game anyway.
*/

// What may be worn, per slot. The value names who may wear it: "" anyone,
// "plus" Mango+ and every role above it, "staff" the team (owner, engineer, support). The mod carries the
// same list; ids it does not know are simply not drawn.
var catalogue = map[string]map[string]string{
	"cape": {
		"mango": "", "sunset": "", "midnight": "", "aurora": "", "ocean": "",
		"sakura": "", "ember": "", "forest": "",
		"plus": "plus", "staff": "staff",
	},
	"wings": {
		"angel": "", "demon": "", "butterfly": "", "phoenix": "", "crystal": "",
	},
	"hat": {
		"crown": "", "tophat": "", "halo": "", "horns": "", "mango": "",
	},
}

type Loadout struct {
	Cape  string `json:"cape,omitempty"`
	Wings string `json:"wings,omitempty"`
	Hat   string `json:"hat,omitempty"`
}

func (l Loadout) empty() bool { return l.Cape == "" && l.Wings == "" && l.Hat == "" }

type storedLoadout struct {
	Loadout
	Updated time.Time `json:"updated"`
}

type challenge struct {
	id      string
	expires time.Time
}

type Cosmetics struct {
	mu         sync.RWMutex
	byUUID     map[string]storedLoadout
	challenges map[string]challenge
	db         *sql.DB
}

const challengeLife = 2 * time.Minute
const challengeCap = 50_000

var cosmetics *Cosmetics

func NewCosmetics(dir string) *Cosmetics {
	c := &Cosmetics{byUUID: map[string]storedLoadout{}, challenges: map[string]challenge{}, db: dbFor(dir)}
	importOnce(filepath.Join(dir, "cosmetics.json"), c.importJSON)
	c.load()
	return c
}

// allowed says whether a player of the given rank may wear an item. An empty
// id always is: it means "nothing in that slot".
func allowed(slot, id, rank string) bool {
	if id == "" {
		return true
	}
	need, ok := catalogue[slot][id]
	if !ok {
		return false
	}
	switch need {
	case "":
		return true
	case "plus":
		return levelOf(rank) >= levelPlus
	case "staff":
		return panelRole(rank)
	}
	return false
}

// Challenge hands out a fresh server id for one uuid; asking again replaces it.
func (c *Cosmetics) Challenge(uuid string) (string, error) {
	key := normaliseUUID(uuid)
	if key == "" {
		return "", errors.New("bad uuid")
	}
	buf := make([]byte, 20)
	if _, err := rand.Read(buf); err != nil {
		return "", err
	}
	id := hex.EncodeToString(buf)
	now := time.Now()
	c.mu.Lock()
	defer c.mu.Unlock()
	if len(c.challenges) >= challengeCap {
		for k, ch := range c.challenges {
			if now.After(ch.expires) {
				delete(c.challenges, k)
			}
		}
		if len(c.challenges) >= challengeCap {
			return "", errors.New("busy, try again")
		}
	}
	c.challenges[key] = challenge{id: id, expires: now.Add(challengeLife)}
	return id, nil
}

// take consumes a challenge: right or wrong, it cannot be tried twice.
func (c *Cosmetics) take(key, id string) bool {
	c.mu.Lock()
	defer c.mu.Unlock()
	ch, ok := c.challenges[key]
	delete(c.challenges, key)
	return ok && ch.id == id && time.Now().Before(ch.expires)
}

func (c *Cosmetics) Set(key string, l Loadout) {
	c.mu.Lock()
	defer c.mu.Unlock()
	if l.empty() {
		delete(c.byUUID, key)
	} else {
		c.byUUID[key] = storedLoadout{Loadout: l, Updated: time.Now()}
	}
	c.saveOneLocked(key)
}

func (c *Cosmetics) Of(uuid string) (Loadout, bool) {
	c.mu.RLock()
	defer c.mu.RUnlock()
	l, ok := c.byUUID[normaliseUUID(uuid)]
	return l.Loadout, ok
}

// Lookup answers a query: loadouts for the uuids given, keyed as they came in.
func (c *Cosmetics) Lookup(uuids []string) map[string]Loadout {
	out := map[string]Loadout{}
	c.mu.RLock()
	defer c.mu.RUnlock()
	for _, raw := range uuids {
		if l, ok := c.byUUID[normaliseUUID(raw)]; ok {
			out[raw] = l.Loadout
		}
	}
	return out
}

func (c *Cosmetics) importJSON(data []byte) error {
	var stored map[string]storedLoadout
	if err := json.Unmarshal(data, &stored); err != nil {
		return err
	}
	tx, err := c.db.Begin()
	if err != nil {
		return err
	}
	defer tx.Rollback()
	for raw, l := range stored {
		key := normaliseUUID(raw)
		if key == "" || l.empty() {
			continue
		}
		if _, err := tx.Exec(`INSERT OR REPLACE INTO cosmetics (uuid, cape, wings, hat, updated) VALUES (?, ?, ?, ?, ?)`,
			key, l.Cape, l.Wings, l.Hat, l.Updated.Unix()); err != nil {
			return err
		}
	}
	return tx.Commit()
}

func (c *Cosmetics) load() {
	rows, err := c.db.Query(`SELECT uuid, cape, wings, hat, updated FROM cosmetics`)
	if err != nil {
		log.Printf("cosmetics: %v", err)
		return
	}
	defer rows.Close()
	for rows.Next() {
		var key string
		var l storedLoadout
		var at int64
		if rows.Scan(&key, &l.Cape, &l.Wings, &l.Hat, &at) != nil || l.empty() {
			continue
		}
		l.Updated = time.Unix(at, 0)
		c.byUUID[key] = l
	}
}

// saveOneLocked writes (or removes) one player's loadout.
func (c *Cosmetics) saveOneLocked(key string) {
	l, ok := c.byUUID[key]
	var err error
	if !ok {
		_, err = c.db.Exec(`DELETE FROM cosmetics WHERE uuid = ?`, key)
	} else {
		_, err = c.db.Exec(`INSERT INTO cosmetics (uuid, cape, wings, hat, updated) VALUES (?, ?, ?, ?, ?)
			ON CONFLICT(uuid) DO UPDATE SET cape = excluded.cape, wings = excluded.wings, hat = excluded.hat, updated = excluded.updated`,
			key, l.Cape, l.Wings, l.Hat, l.Updated.Unix())
	}
	if err != nil {
		log.Printf("cosmetics save: %v", err)
	}
}

// hasJoined asks Mojang which account, if any, joined serverID under name.
// A variable so the tests can stand in for Mojang.
var hasJoined = func(name, serverID string) (string, error) {
	body, status, err := mojangGet("https://sessionserver.mojang.com/session/minecraft/hasJoined?username=" +
		url.QueryEscape(name) + "&serverId=" + url.QueryEscape(serverID))
	if err != nil {
		return "", err
	}
	if status == http.StatusNoContent || status == http.StatusNotFound {
		return "", nil
	}
	if status != http.StatusOK {
		return "", errors.New("mojang error")
	}
	var parsed struct {
		ID string `json:"id"`
	}
	if json.Unmarshal(body, &parsed) != nil {
		return "", errors.New("mojang sent something unreadable")
	}
	return normaliseUUID(parsed.ID), nil
}

// --- handlers ---------------------------------------------------------------

func handleCosmeticsChallenge(w http.ResponseWriter, r *http.Request) {
	var body struct {
		UUID string `json:"uuid"`
	}
	if !readJSON(w, r, &body) {
		return
	}
	id, err := cosmetics.Challenge(body.UUID)
	if err != nil {
		fail(w, http.StatusBadRequest, err.Error())
		return
	}
	writeJSON(w, map[string]any{"serverId": id})
}

func handleCosmeticsSet(w http.ResponseWriter, r *http.Request) {
	var body struct {
		UUID     string `json:"uuid"`
		Name     string `json:"name"`
		ServerID string `json:"serverId"`
		Cape     string `json:"cape"`
		Wings    string `json:"wings"`
		Hat      string `json:"hat"`
	}
	if !readJSON(w, r, &body) {
		return
	}
	key := normaliseUUID(body.UUID)
	if key == "" || !validName(body.Name) || len(body.ServerID) != 40 {
		fail(w, http.StatusBadRequest, "bad request")
		return
	}
	rank := ranks.Of(key)
	if !allowed("cape", body.Cape, rank) || !allowed("wings", body.Wings, rank) || !allowed("hat", body.Hat, rank) {
		fail(w, http.StatusForbidden, "not available to you")
		return
	}
	if !cosmetics.take(key, body.ServerID) {
		fail(w, http.StatusUnauthorized, "challenge expired, try again")
		return
	}
	who, err := hasJoined(body.Name, body.ServerID)
	if err != nil {
		fail(w, http.StatusBadGateway, "Mojang is not answering")
		return
	}
	if who != key {
		fail(w, http.StatusUnauthorized, "Mojang could not confirm this account")
		return
	}
	loadout := Loadout{Cape: body.Cape, Wings: body.Wings, Hat: body.Hat}
	cosmetics.Set(key, loadout)
	writeJSON(w, map[string]any{"ok": true, "cosmetics": loadout})
}
