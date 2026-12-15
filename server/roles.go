package main

import (
	"database/sql"
	"errors"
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
	Color   string `json:"color"`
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
	{ID: "owner", Label: "Owner", Color: "#ffc83d", Level: levelOwner, Builtin: true, Panel: true},
	{ID: "engineer", Label: "Engineer", Color: "#b48cff", Level: levelEngineer, Builtin: true, Panel: true},
	{ID: "support", Label: "Support", Color: "#4ea3ff", Level: levelSupport, Builtin: true, Panel: true},
	{ID: "mangoplus", Label: "Mango+", Color: "#ffad32", Level: levelPlus, Builtin: true},
}

type roleRegistry struct {
	mu    sync.RWMutex
	byID  map[string]Role
	order []string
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

func (r *roleRegistry) reorderLocked() {
	r.order = r.order[:0]
	for id := range r.byID {
		r.order = append(r.order, id)
	}
	sort.SliceStable(r.order, func(i, j int) bool {
		a, b := r.byID[r.order[i]], r.byID[r.order[j]]
		if a.Level != b.Level {
			return a.Level > b.Level
		}
		return a.Label < b.Label
	})
}

// loadCustom reads the custom roles from the database (built-ins are code).
func (r *roleRegistry) loadCustom(db *sql.DB) {
	rows, err := db.Query(`SELECT id, label, color FROM roles`)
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
		if rows.Scan(&x.ID, &x.Label, &x.Color) == nil {
			x.Level = levelCustom
			r.byID[x.ID] = x
		}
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
// them out of, rank: owners everything, engineers everything but owner,
// support only what sits below support.
func mayGive(actor, rank string) bool {
	if !validRank(rank) {
		return false
	}
	switch actor {
	case "owner":
		return true
	case "engineer":
		return rank != "owner"
	case "support":
		return levelOf(rank) < levelSupport
	}
	return false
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

func (r *Ranks) CreateRole(label, color string) (Role, error) {
	label, err := cleanLabel(label)
	if err != nil {
		return Role{}, err
	}
	if !colorRe.MatchString(color) {
		return Role{}, errors.New("colour: #rrggbb")
	}
	id := strings.Trim(slugRe.ReplaceAllString(strings.ToLower(label), "-"), "-")
	if id == "" {
		id = "role"
	}
	base := id
	for i := 2; validRank(id); i++ {
		id = base + "-" + itoa(i)
	}
	x := Role{ID: id, Label: label, Color: strings.ToLower(color), Level: levelCustom}
	if _, err := r.db.Exec(`INSERT INTO roles (id, label, color, created) VALUES (?, ?, ?, ?)`, x.ID, x.Label, x.Color, time.Now().Unix()); err != nil {
		return Role{}, err
	}
	roleReg.mu.Lock()
	roleReg.byID[x.ID] = x
	roleReg.reorderLocked()
	roleReg.mu.Unlock()
	return x, nil
}

func (r *Ranks) UpdateRole(id, label, color string) error {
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
	if !colorRe.MatchString(color) {
		return errors.New("colour: #rrggbb")
	}
	if _, err := r.db.Exec(`UPDATE roles SET label = ?, color = ? WHERE id = ?`, label, strings.ToLower(color), id); err != nil {
		return err
	}
	roleReg.mu.Lock()
	x.Label, x.Color = label, strings.ToLower(color)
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
