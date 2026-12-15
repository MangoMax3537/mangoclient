package main

import (
	"database/sql"
	"encoding/json"
	"errors"
	"fmt"
	"log"
	"regexp"
	"sort"
	"strings"
	"sync"
	"time"
)

/*
Roles: the ranks a player can hold, each a mango of its own colour.

Four are built in and cannot be renamed or deleted: Owner, Engineer, Support,
Mango+. Engineers and owners can add their own (a name and a colour); those sit
between Support and Mango+. The level orders them: a player is shown with one
role, and the team panel lets each role hand out only the roles below it
(Support: Mango+ and the custom roles).

The mod asks the server which role each player around it holds and draws the
mango in that role's colour; MangoConfig versions from before colours know the
three old ids only and draw nothing for the rest.
*/

type Role struct {
	ID      string `json:"id"`
	Label   string `json:"label"`
	Color   string `json:"color"` // the name colour
	Mango   string `json:"mango"` // which painted mango: a built-in role id or a palette id
	Level   int    `json:"level"`
	Builtin bool   `json:"builtin"`
	Panel   bool   `json:"panel"` // may sign in to the team panel
}

const (
	levelOwner    = 100
	levelEngineer = 80
	levelSupport  = 60
	levelCustom   = 30
	levelPlus     = 20
)

var builtinRoles = []Role{
	{ID: "owner", Label: "Owner", Color: "#ffc83d", Mango: "owner", Level: levelOwner, Builtin: true, Panel: true},
	{ID: "engineer", Label: "Engineer", Color: "#b48cff", Mango: "engineer", Level: levelEngineer, Builtin: true, Panel: true},
	{ID: "support", Label: "Support", Color: "#4ea3ff", Mango: "support", Level: levelSupport, Builtin: true, Panel: true},
	{ID: "mangoplus", Label: "Mango+", Color: "#ffad32", Mango: "mangoplus", Level: levelPlus, Builtin: true},
}

// Palette: the painted mangos a custom role can wear, each with the colour its
// members' names are shown in. Every one is a hand-made picture (web, panel
// and mod carry mango-<id>.png), so a role can only pick from this list.
type PaletteMango struct {
	ID    string `json:"id"`
	Color string `json:"color"`
}

var palette = []PaletteMango{
	{"crimson", "#ff5a6e"}, {"coral", "#ff7a5c"}, {"bronze", "#d4955a"}, {"lime", "#b6f04a"},
	{"emerald", "#4fe08a"}, {"teal", "#3ee0c4"}, {"cyan", "#4fd8f0"}, {"indigo", "#7c8cff"},
	{"magenta", "#f05ae6"}, {"rose", "#ff6fa3"}, {"silver", "#c8ccd4"},
}

func paletteColor(id string) (string, bool) {
	for _, p := range palette {
		if p.ID == id {
			return p.Color, true
		}
	}
	return "", false
}

// paletteFor finds the palette mango of an old custom role that only stored a
// colour (before the palette): the nearest colour.
func paletteFor(color string) string {
	best, bestD := palette[0].ID, 1<<30
	r, g, b := hexRGB(color)
	for _, p := range palette {
		pr, pg, pb := hexRGB(p.Color)
		d := (r-pr)*(r-pr) + (g-pg)*(g-pg) + (b-pb)*(b-pb)
		if d < bestD {
			best, bestD = p.ID, d
		}
	}
	return best
}

func hexRGB(c string) (int, int, int) {
	var r, g, b int
	if len(c) == 7 {
		_, _ = fmt.Sscanf(c[1:], "%02x%02x%02x", &r, &g, &b)
	}
	return r, g, b
}

type roleRegistry struct {
	mu    sync.RWMutex
	byID  map[string]Role
	order []string
	saved []string // the order set in the panel, if any
}

var roleReg = newRoleRegistry()

func newRoleRegistry() *roleRegistry {
	r := &roleRegistry{byID: map[string]Role{}}
	for _, b := range builtinRoles {
		r.byID[b.ID] = b
	}
	r.reorderLocked()
	return r
}

// reorderLocked puts the roles in their order: the one set in the panel, with
// roles it does not know yet placed right above Mango+ (or at the end).
// Without a saved order: by level, then by name.
func (r *roleRegistry) reorderLocked() {
	r.order = r.order[:0]
	seen := map[string]bool{}
	for _, id := range r.saved {
		if _, ok := r.byID[id]; ok && !seen[id] {
			r.order = append(r.order, id)
			seen[id] = true
		}
	}
	var rest []string
	for id := range r.byID {
		if !seen[id] {
			rest = append(rest, id)
		}
	}
	sort.SliceStable(rest, func(i, j int) bool {
		a, b := r.byID[rest[i]], r.byID[rest[j]]
		if a.Level != b.Level {
			return a.Level > b.Level
		}
		return a.Label < b.Label
	})
	for _, id := range rest {
		at := len(r.order)
		if len(r.saved) > 0 {
			for i, x := range r.order {
				if x == "mangoplus" {
					at = i
					break
				}
			}
		}
		r.order = append(r.order[:at], append([]string{id}, r.order[at:]...)...)
	}
}

// position is a role's place in the order (0 = strongest), -1 if unknown.
func position(id string) int {
	roleReg.mu.RLock()
	defer roleReg.mu.RUnlock()
	for i, x := range roleReg.order {
		if x == id {
			return i
		}
	}
	return -1
}

// loadCustom reads the custom roles from the database (built-ins are code).
func (r *roleRegistry) loadCustom(db *sql.DB) {
	_, _ = db.Exec(`ALTER TABLE roles ADD COLUMN mango TEXT NOT NULL DEFAULT ''`) // fails harmlessly once it exists
	rows, err := db.Query(`SELECT id, label, color, mango FROM roles`)
	if err != nil {
		log.Printf("roles: %v", err)
		return
	}
	defer rows.Close()
	r.mu.Lock()
	defer r.mu.Unlock()
	for id := range r.byID { // a fresh registry per database (tests open many)
		if !r.byID[id].Builtin {
			delete(r.byID, id)
		}
	}
	for rows.Next() {
		var x Role
		if rows.Scan(&x.ID, &x.Label, &x.Color, &x.Mango) == nil {
			x.Level = levelCustom
			if _, ok := paletteColor(x.Mango); !ok {
				x.Mango = paletteFor(x.Color)
			}
			x.Color, _ = paletteColor(x.Mango)
			r.byID[x.ID] = x
		}
	}
	r.saved = nil
	var raw string
	if db.QueryRow(`SELECT value FROM meta WHERE key = 'role_order'`).Scan(&raw) == nil {
		_ = json.Unmarshal([]byte(raw), &r.saved)
	}
	r.reorderLocked()
}

func validRank(id string) bool {
	roleReg.mu.RLock()
	defer roleReg.mu.RUnlock()
	_, ok := roleReg.byID[id]
	return ok
}

func roleOf(id string) (Role, bool) {
	roleReg.mu.RLock()
	defer roleReg.mu.RUnlock()
	x, ok := roleReg.byID[id]
	return x, ok
}

func levelOf(id string) int {
	x, _ := roleOf(id)
	return x.Level
}

func panelRole(id string) bool {
	x, _ := roleOf(id)
	return x.Panel
}

func rankOrderNow() []string {
	roleReg.mu.RLock()
	defer roleReg.mu.RUnlock()
	return append([]string(nil), roleReg.order...)
}

func rankLabelsNow() map[string]string {
	roleReg.mu.RLock()
	defer roleReg.mu.RUnlock()
	out := map[string]string{}
	for id, x := range roleReg.byID {
		out[id] = x.Label
	}
	return out
}

func roleList() []Role {
	roleReg.mu.RLock()
	defer roleReg.mu.RUnlock()
	out := make([]Role, 0, len(roleReg.order))
	for _, id := range roleReg.order {
		out = append(out, roleReg.byID[id])
	}
	return out
}

// mayGive says whether someone holding actor may put a player into, or take
// them out of, rank. It follows the order of the roles: owners everything,
// engineers their own role and everything below it, support only what is
// below support.
func mayGive(actor, rank string) bool {
	if !validRank(rank) {
		return false
	}
	switch actor {
	case "owner":
		return true
	case "engineer":
		return rank != "owner" && position(rank) >= position("engineer")
	case "support":
		return position(rank) > position("support")
	}
	return false
}

// SetOrder saves a new order of the roles. The owner stays on top and the
// three team roles keep owner > engineer > support; an engineer may only
// rearrange what is below engineer.
func (r *Ranks) SetOrder(actor string, ids []string) error {
	cur := rankOrderNow()
	if len(ids) != len(cur) {
		return errors.New("the order must name every role once")
	}
	seen := map[string]bool{}
	for _, id := range ids {
		if !validRank(id) || seen[id] {
			return errors.New("the order must name every role once")
		}
		seen[id] = true
	}
	idx := func(list []string, id string) int {
		for i, x := range list {
			if x == id {
				return i
			}
		}
		return -1
	}
	if ids[0] != "owner" {
		return errors.New("owner stays on top")
	}
	if !(idx(ids, "owner") < idx(ids, "engineer") && idx(ids, "engineer") < idx(ids, "support")) {
		return errors.New("owner, engineer and support keep their order")
	}
	if actor == "engineer" {
		e := idx(cur, "engineer")
		for i := 0; i <= e; i++ {
			if ids[i] != cur[i] {
				return errors.New("you may only move roles below engineer")
			}
		}
	} else if actor != "owner" {
		return errors.New("only engineers and owners order roles")
	}
	raw, _ := json.Marshal(ids)
	if _, err := r.db.Exec(`INSERT INTO meta (key, value) VALUES ('role_order', ?) ON CONFLICT(key) DO UPDATE SET value = excluded.value`, string(raw)); err != nil {
		return err
	}
	roleReg.mu.Lock()
	roleReg.saved = append([]string(nil), ids...)
	roleReg.reorderLocked()
	roleReg.mu.Unlock()
	r.mu.Lock()
	r.reindexLocked() // "strongest first" follows the new order
	r.mu.Unlock()
	return nil
}

var colorRe = regexp.MustCompile(`^#[0-9a-fA-F]{6}$`)
var slugRe = regexp.MustCompile(`[^a-z0-9]+`)

func cleanLabel(s string) (string, error) {
	s = strings.TrimSpace(s)
	if s == "" || len([]rune(s)) > 24 {
		return "", errors.New("name: 1 to 24 characters")
	}
	for _, c := range s {
		if c < 0x20 || c == '<' || c == '>' {
			return "", errors.New("name: letters, digits and simple signs only")
		}
	}
	return s, nil
}

func (r *Ranks) CreateRole(label, mango string) (Role, error) {
	label, err := cleanLabel(label)
	if err != nil {
		return Role{}, err
	}
	color, ok := paletteColor(mango)
	if !ok {
		return Role{}, errors.New("mango: pick one of the palette")
	}
	id := strings.Trim(slugRe.ReplaceAllString(strings.ToLower(label), "-"), "-")
	if id == "" {
		id = "role"
	}
	base := id
	for i := 2; validRank(id); i++ {
		id = base + "-" + itoa(i)
	}
	x := Role{ID: id, Label: label, Color: color, Mango: mango, Level: levelCustom}
	if _, err := r.db.Exec(`INSERT INTO roles (id, label, color, mango, created) VALUES (?, ?, ?, ?, ?)`, x.ID, x.Label, x.Color, x.Mango, time.Now().Unix()); err != nil {
		return Role{}, err
	}
	roleReg.mu.Lock()
	roleReg.byID[x.ID] = x
	roleReg.reorderLocked()
	roleReg.mu.Unlock()
	return x, nil
}

func (r *Ranks) UpdateRole(id, label, mango string) error {
	x, ok := roleOf(id)
	if !ok {
		return errors.New("no such role")
	}
	if x.Builtin {
		return errors.New("built-in roles stay as they are")
	}
	label, err := cleanLabel(label)
	if err != nil {
		return err
	}
	color, ok := paletteColor(mango)
	if !ok {
		return errors.New("mango: pick one of the palette")
	}
	if _, err := r.db.Exec(`UPDATE roles SET label = ?, color = ?, mango = ? WHERE id = ?`, label, color, mango, id); err != nil {
		return err
	}
	roleReg.mu.Lock()
	x.Label, x.Color, x.Mango = label, color, mango
	roleReg.byID[id] = x
	roleReg.reorderLocked()
	roleReg.mu.Unlock()
	return nil
}

// DeleteRole removes a custom role; everyone holding it loses it.
func (r *Ranks) DeleteRole(id string) (int, error) {
	x, ok := roleOf(id)
	if !ok {
		return 0, errors.New("no such role")
	}
	if x.Builtin {
		return 0, errors.New("built-in roles stay as they are")
	}
	r.mu.Lock()
	n := len(r.byRank[id])
	delete(r.byRank, id)
	r.reindexLocked()
	r.saveLocked()
	r.mu.Unlock()
	if _, err := r.db.Exec(`DELETE FROM roles WHERE id = ?`, id); err != nil {
		return n, err
	}
	roleReg.mu.Lock()
	delete(roleReg.byID, id)
	roleReg.reorderLocked()
	roleReg.mu.Unlock()
	return n, nil
}

// --- one-time settings from the environment -------------------------------------

// ApplyStaffEnv reads MANGO_STAFF ("owner:<uuid>,engineer:<uuid>") and gives
// each listed player that role, once: a later change in the panel is not
// undone by the next restart.
func ApplyStaffEnv(db *sql.DB, spec string) {
	for _, part := range strings.Split(spec, ",") {
		role, uuid, ok := strings.Cut(strings.TrimSpace(part), ":")
		uuid = normaliseUUID(uuid)
		if !ok || uuid == "" || !validRank(role) {
			if strings.TrimSpace(part) != "" {
				log.Printf("MANGO_STAFF: cannot read %q (want role:uuid)", part)
			}
			continue
		}
		key := "staff-env:" + role + ":" + uuid
		var seen int
		if db.QueryRow(`SELECT COUNT(*) FROM meta WHERE key = ?`, key).Scan(&seen) == nil && seen > 0 {
			continue
		}
		name := ranks.NameOf(uuid)
		if name == "" {
			if n, err := resolveUUID(uuid); err == nil && n != "" {
				name = n
			} else {
				name = uuid
			}
		}
		ranks.Put(role, Member{Name: name, UUID: uuid, Added: time.Now()})
		_, _ = db.Exec(`INSERT INTO meta (key, value) VALUES (?, ?)`, key, time.Now().UTC().Format(time.RFC3339))
		Audit(db, "env", "rank.set", uuid, map[string]string{"rank": role, "name": name}, "")
		log.Printf("MANGO_STAFF: %s (%s) is now %s", name, uuid, role)
	}
}
