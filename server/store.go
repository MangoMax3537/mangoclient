package main

import (
	"database/sql"
	"encoding/json"
	"log"
	"os"
	"path/filepath"
	"sort"
	"strings"
	"sync"
	"time"
)

/*
The whole of MangoClient's memory: who is playing, who has the launcher open,
and how many people ever installed it.

Presence is deliberately in-memory only - it is a question about *now*, and a
restart that forgets it is repaired within one heartbeat. Installs are the
opposite: the count only means something if it survives reboots, so they are
written to disk (lazily, from one goroutine, never on the request path).

The admin dashboard adds three things on top, all written the same lazy way:
a profile per player (name, last server, playtime), a five-minute history of
the two live numbers, and per-day sets of who showed up.
*/

// How long a heartbeat vouches for someone. Clients beat every 30 s, so this
// tolerates two lost beats before a player blinks out.
const onlineTTL = 3 * time.Minute

// An install is "active" if the launcher was opened in the last month; that is
// the honest number to put next to a lifetime download count.
const activeWindow = 30 * 24 * time.Hour
const maxActivePlayers = 100_000
const maxSeenPlayers = 1_000_000

// The dashboard's memory: a week of five-minute samples, two months of days.
const sampleEvery = 5 * time.Minute
const maxSamples = 7 * 24 * 12
const keepDays = 60

// Install is one copy of the launcher on one machine, keyed by a random id the
// launcher generates on first run. No account, no hardware id, nothing that
// points back at a person.
type Install struct {
	First    time.Time `json:"first"`
	Last     time.Time `json:"last"`
	Version  string    `json:"version,omitempty"`
	OS       string    `json:"os,omitempty"`
	Sessions int       `json:"sessions,omitempty"`
	Days     int       `json:"days,omitempty"`    // distinct days (UTC) it was open
	LastDay  string    `json:"lastDay,omitempty"` // 2006-01-02
}

// Kept is the rule for "an install": seen on at least two different days. A
// copy opened once and thrown away - a test run, a try in a sandbox - is not
// one, and nobody has to guess which ids were real.
func (i *Install) Kept() bool { return i.Days >= 2 }

// devVersion: pre-release and development builds never count. Release builds
// of the launcher only report from 2.4.3 on, this catches the older ones.
func devVersion(v string) bool { return v == "" || strings.Contains(v, "-") }

func dayOf(t time.Time) string { return t.UTC().Format("2006-01-02") }

// BeatInfo is what MangoConfig 1.10.1+ says about itself next to the uuid.
// Older mods send none of it, and every field may be empty.
type BeatInfo struct {
	Name   string
	MC     string
	Mod    string
	Server string
}

// Session is one player in game right now.
type Session struct {
	BeatInfo
	Since time.Time
	Last  time.Time
}

// Profile is everything we remember about a player between sessions.
type Profile struct {
	Name     string    `json:"name,omitempty"`
	First    time.Time `json:"first"`
	Last     time.Time `json:"last"`
	MC       string    `json:"mc,omitempty"`
	Mod      string    `json:"mod,omitempty"`
	Server   string    `json:"server,omitempty"`
	Sessions int       `json:"sessions,omitempty"`
	Playtime int64     `json:"playtime,omitempty"` // seconds
}

// Sample is one point on the dashboard's live chart.
type Sample struct {
	T         time.Time `json:"t"`
	InGame    int       `json:"inGame"`
	Launchers int       `json:"launchers"`
}

// Day is one calendar day (UTC): who played, which launchers opened, the peak.
type Day struct {
	Players   map[string]bool `json:"players"`
	Launchers map[string]bool `json:"launchers"`
	New       int             `json:"new"`
	Peak      int             `json:"peak"`
}

type Store struct {
	mu sync.Mutex

	// uuid (normalised) -> session, for players in-game with the mod.
	players map[string]*Session
	// install id -> record, for launchers that are open right now and ever.
	installs map[string]*Install
	// uuid -> last seen, so "players ever" is a real number and not a guess.
	seen map[string]time.Time
	// uuid -> what we know about them, for the admin directory.
	profiles map[string]*Profile
	history  []Sample
	days     map[string]*Day

	// uuids whose name nobody told us; one goroutine asks Mojang, slowly.
	unnamed chan string

	dir   string
	dirty bool
	db    *sql.DB
}

func NewStore(dir string) *Store {
	s := &Store{
		players:  map[string]*Session{},
		installs: map[string]*Install{},
		seen:     map[string]time.Time{},
		profiles: map[string]*Profile{},
		days:     map[string]*Day{},
		unnamed:  make(chan string, 1024),
		dir:      dir,
		db:       dbFor(dir),
	}
	s.load()
	s.cleanup()
	return s
}

// --- presence ---------------------------------------------------------------

// Beat records that a player is in-game on MangoClient right now.
func (s *Store) Beat(uuid string, info BeatInfo) {
	key := normaliseUUID(uuid)
	if key == "" {
		return
	}
	info = cleanBeat(info)
	now := time.Now()
	s.mu.Lock()
	defer s.mu.Unlock()
	session, exists := s.players[key]
	if !exists && len(s.players) >= maxActivePlayers {
		s.sweepLocked(now)
		if len(s.players) >= maxActivePlayers {
			return
		}
	}
	if _, ok := s.seen[key]; !ok && len(s.seen) < maxSeenPlayers {
		s.dirty = true
		s.seen[key] = now
	} else if ok {
		s.seen[key] = now
	}

	profile := s.profiles[key]
	if profile == nil {
		if len(s.profiles) >= maxSeenPlayers {
			profile = &Profile{} // counted nowhere, but never nil below
		} else {
			profile = &Profile{First: now}
			s.profiles[key] = profile
		}
	}

	fresh := !exists || now.Sub(session.Last) > onlineTTL
	if fresh {
		session = &Session{Since: now}
		s.players[key] = session
		profile.Sessions++
	} else {
		profile.Playtime += int64(now.Sub(session.Last).Seconds())
	}
	session.Last = now

	// An old mod sends only the uuid: keep what a newer beat or Mojang told us.
	if info.Name != "" {
		session.Name, profile.Name = info.Name, info.Name
	} else if profile.Name != "" {
		session.Name = profile.Name
	}
	if info.MC != "" {
		session.MC, profile.MC = info.MC, info.MC
	}
	if info.Mod != "" {
		session.Mod, profile.Mod = info.Mod, info.Mod
	}
	session.Server = info.Server
	if info.Server != "" {
		profile.Server = info.Server
	}
	profile.Last = now
	s.dirty = true

	day := s.dayLocked(now)
	day.Players[key] = true

	if session.Name == "" && fresh {
		select {
		case s.unnamed <- key:
		default:
		}
	}
}

// Online filters the caller's list down to the ones we have heard from,
// answering with the exact strings it asked with so no client has to care
// about how we spell a uuid.
func (s *Store) Online(uuids []string) []string {
	cutoff := time.Now().Add(-onlineTTL)
	out := make([]string, 0, len(uuids))
	s.mu.Lock()
	defer s.mu.Unlock()
	for _, raw := range uuids {
		if session, ok := s.players[normaliseUUID(raw)]; ok && session.Last.After(cutoff) {
			out = append(out, raw)
		}
	}
	return out
}

// LauncherBeat records that a launcher is open, and registers it as an install
// the first time we ever see its id.
func (s *Store) LauncherBeat(id, version, osName string) {
	if len(id) < 8 || len(id) > 64 || devVersion(version) {
		return
	}
	now := time.Now()
	today := dayOf(now)
	s.mu.Lock()
	day := s.dayLocked(now)
	rec, ok := s.installs[id]
	if !ok {
		if len(s.installs) > 500_000 {
			s.mu.Unlock()
			return
		}
		rec = &Install{First: now}
		s.installs[id] = rec
		day.New++
	}
	// A gap longer than the online window means this is a fresh open, not the
	// same session still beating.
	if now.Sub(rec.Last) > onlineTTL {
		rec.Sessions++
	}
	firstToday := rec.LastDay != today
	if firstToday {
		rec.Days++
		rec.LastDay = today
	}
	rec.Last = now
	rec.Version = version
	rec.OS = osName
	day.Launchers[id] = true
	s.dirty = true
	s.mu.Unlock()
	if firstToday {
		s.markDay(today, id, version, osName)
	}
}

// markDay notes that an install was open on a day: the daily, weekly and
// monthly counts and the retention are all read from this one table.
func (s *Store) markDay(day, id, version, osName string) {
	if _, err := s.db.Exec(`INSERT OR IGNORE INTO install_days (day, id, version, os) VALUES (?, ?, ?, ?)`, day, id, version, osName); err != nil {
		log.Printf("install_days: %v", err)
	}
}

// cleanup runs at start: development builds leave the install list (the file
// as it was is kept once as installs.json.before-cleanup), old records learn
// their day count, and the day table is filled from what the records know.
func (s *Store) cleanup() {
	s.mu.Lock()
	removed := 0
	for id, rec := range s.installs {
		if devVersion(rec.Version) {
			delete(s.installs, id)
			removed++
			continue
		}
		if rec.Days == 0 && !rec.First.IsZero() {
			rec.Days = 1
			if dayOf(rec.First) != dayOf(rec.Last) {
				rec.Days = 2
			}
			rec.LastDay = dayOf(rec.Last)
			s.dirty = true
		}
	}
	type seed struct{ day, id, version, os string }
	var seeds []seed
	var n int
	_ = s.db.QueryRow(`SELECT COUNT(*) FROM install_days`).Scan(&n)
	if n == 0 {
		for id, rec := range s.installs {
			seeds = append(seeds, seed{dayOf(rec.First), id, rec.Version, rec.OS})
			if dayOf(rec.Last) != dayOf(rec.First) {
				seeds = append(seeds, seed{dayOf(rec.Last), id, rec.Version, rec.OS})
			}
		}
	}
	if removed > 0 {
		s.dirty = true
	}
	s.mu.Unlock()

	if removed > 0 {
		src := filepath.Join(s.dir, "installs.json")
		dst := src + ".before-cleanup"
		if _, err := os.Stat(dst); err != nil {
			if data, err := os.ReadFile(src); err == nil {
				writeAtomic(dst, data)
			}
		}
		log.Printf("analytics: removed %d development installs (old list kept in installs.json.before-cleanup)", removed)
	}
	if len(seeds) > 0 {
		tx, err := s.db.Begin()
		if err != nil {
			return
		}
		for _, x := range seeds {
			_, _ = tx.Exec(`INSERT OR IGNORE INTO install_days (day, id, version, os) VALUES (?, ?, ?, ?)`, x.day, x.id, x.version, x.os)
		}
		_ = tx.Commit()
	}
}

// Stats is the shape the website and /v1/stats speak.
type Stats struct {
	InGame        int            `json:"inGame"`
	LaunchersOpen int            `json:"launchersOpen"`
	Installs      int            `json:"installs"`
	ActiveMonth   int            `json:"activeMonth"`
	PlayersEver   int            `json:"playersEver"`
	Sessions      int            `json:"sessions"`
	ByOS          map[string]int `json:"byOS"`
	ByVersion     map[string]int `json:"byVersion"`
	Since         time.Time      `json:"since"`
}

func (s *Store) Stats() Stats {
	s.mu.Lock()
	defer s.mu.Unlock()
	return s.statsLocked(time.Now())
}

func (s *Store) statsLocked(now time.Time) Stats {
	cutoff := now.Add(-onlineTTL)
	active := now.Add(-activeWindow)

	st := Stats{ByOS: map[string]int{}, ByVersion: map[string]int{}, Since: startedAt}
	for _, session := range s.players {
		if session.Last.After(cutoff) {
			st.InGame++
		}
	}
	for _, rec := range s.installs {
		if rec.Last.After(cutoff) {
			st.LaunchersOpen++ // open right now counts at once
		}
		if !rec.Kept() {
			continue
		}
		st.Installs++
		st.Sessions += rec.Sessions
		if rec.Last.After(active) {
			st.ActiveMonth++
			if rec.OS != "" {
				st.ByOS[rec.OS]++
			}
			st.ByVersion[rec.Version]++
		}
	}
	st.PlayersEver = len(s.seen)
	return st
}

// ActivityDay is one day of the team panel's activity chart.
type ActivityDay struct {
	Day    string `json:"day"`
	Daily  int    `json:"daily"`  // installs open that day (installs as counted everywhere: seen on two days)
	Weekly int    `json:"weekly"` // ... in the 7 days up to it
	Month  int    `json:"month"`  // ... in the 30 days up to it
	New    int    `json:"new"`    // first seen that day
}

// Cohort: installs first seen in one week, and how many came back later.
type Cohort struct {
	Week    string `json:"week"` // Monday, 2006-01-02
	Size    int    `json:"size"`
	Week1   int    `json:"week1"` // open again 7-13 days after their first day
	Week4   int    `json:"week4"` // open again 28+ days after
	Kept    int    `json:"kept"`  // seen on a second day at all
	Pending bool   `json:"pending,omitempty"`
}

// Activity reads the day table: one row per day for the last n days, and the
// weekly cohorts of the last 12 weeks.
func (s *Store) Activity(n int) ([]ActivityDay, []Cohort) {
	today := time.Now().UTC()
	from := dayOf(today.AddDate(0, 0, -(n + 30)))
	rows, err := s.db.Query(`SELECT day, id FROM install_days WHERE day >= ?`, from)
	if err != nil {
		return nil, nil
	}
	byDay := map[string]map[string]bool{}
	for rows.Next() {
		var d, id string
		if rows.Scan(&d, &id) == nil {
			if byDay[d] == nil {
				byDay[d] = map[string]bool{}
			}
			byDay[d][id] = true
		}
	}
	rows.Close()
	firsts := map[string]string{} // id -> first day
	if r2, err := s.db.Query(`SELECT id, MIN(day) FROM install_days GROUP BY id`); err == nil {
		for r2.Next() {
			var id, d string
			if r2.Scan(&id, &d) == nil {
				firsts[id] = d
			}
		}
		r2.Close()
	}
	// the same rule as everywhere: only installs seen on two days count
	kept := map[string]bool{}
	if r4, err := s.db.Query(`SELECT id FROM install_days GROUP BY id HAVING COUNT(*) >= 2`); err == nil {
		for r4.Next() {
			var id string
			if r4.Scan(&id) == nil {
				kept[id] = true
			}
		}
		r4.Close()
	}
	for d, ids := range byDay {
		for id := range ids {
			if !kept[id] {
				delete(byDay[d], id)
			}
		}
	}
	newOn := map[string]int{}
	for id, d := range firsts {
		if kept[id] {
			newOn[d]++
		}
	}
	window := func(end time.Time, days int) int {
		seen := map[string]bool{}
		for i := 0; i < days; i++ {
			for id := range byDay[dayOf(end.AddDate(0, 0, -i))] {
				seen[id] = true
			}
		}
		return len(seen)
	}
	out := make([]ActivityDay, 0, n)
	for i := n - 1; i >= 0; i-- {
		d := today.AddDate(0, 0, -i)
		k := dayOf(d)
		out = append(out, ActivityDay{Day: k, Daily: len(byDay[k]), Weekly: window(d, 7), Month: window(d, 30), New: newOn[k]})
	}

	// cohorts: every day each install was open, grouped by the week of its first day
	all := map[string][]string{}
	if r3, err := s.db.Query(`SELECT id, day FROM install_days`); err == nil {
		for r3.Next() {
			var id, d string
			if r3.Scan(&id, &d) == nil {
				all[id] = append(all[id], d)
			}
		}
		r3.Close()
	}
	monday := func(t time.Time) time.Time {
		wd := (int(t.Weekday()) + 6) % 7
		return time.Date(t.Year(), t.Month(), t.Day()-wd, 0, 0, 0, 0, time.UTC)
	}
	start := monday(today).AddDate(0, 0, -7*11)
	cohorts := map[string]*Cohort{}
	for id, first := range firsts {
		f, err := time.Parse("2006-01-02", first)
		if err != nil || f.Before(start) {
			continue
		}
		wk := dayOf(monday(f))
		c := cohorts[wk]
		if c == nil {
			c = &Cohort{Week: wk}
			cohorts[wk] = c
		}
		c.Size++
		var w1, w4, kept bool
		for _, d := range all[id] {
			t, _ := time.Parse("2006-01-02", d)
			gap := int(t.Sub(f).Hours() / 24)
			if gap >= 1 {
				kept = true
			}
			if gap >= 7 && gap <= 13 {
				w1 = true
			}
			if gap >= 28 {
				w4 = true
			}
		}
		if w1 {
			c.Week1++
		}
		if w4 {
			c.Week4++
		}
		if kept {
			c.Kept++
		}
	}
	list := []Cohort{}
	for w := start; !w.After(today); w = w.AddDate(0, 0, 7) {
		k := dayOf(w)
		c := cohorts[k]
		if c == nil {
			c = &Cohort{Week: k}
		}
		c.Pending = today.Sub(w) < 35*24*time.Hour
		list = append(list, *c)
	}
	return out, list
}

// --- the admin's view -------------------------------------------------------

// LivePlayer is one row of the admin's "online now" table.
type LivePlayer struct {
	UUID   string    `json:"uuid"`
	Name   string    `json:"name"`
	MC     string    `json:"mc"`
	Mod    string    `json:"mod"`
	Server string    `json:"server"`
	Since  time.Time `json:"since"`
	Last   time.Time `json:"last"`
	Rank   string    `json:"rank"`
}

func (s *Store) Live() []LivePlayer {
	cutoff := time.Now().Add(-onlineTTL)
	s.mu.Lock()
	out := make([]LivePlayer, 0, len(s.players))
	for key, session := range s.players {
		if !session.Last.After(cutoff) {
			continue
		}
		out = append(out, LivePlayer{
			UUID: key, Name: session.Name, MC: session.MC, Mod: session.Mod,
			Server: session.Server, Since: session.Since, Last: session.Last,
		})
	}
	s.mu.Unlock()
	for i := range out {
		out[i].Rank = ranks.Of(out[i].UUID)
	}
	sort.Slice(out, func(i, j int) bool { return out[i].Since.Before(out[j].Since) })
	return out
}

// KnownPlayer is one row of the directory of everyone ever seen.
type KnownPlayer struct {
	UUID string `json:"uuid"`
	Profile
	Online bool   `json:"online"`
	Rank   string `json:"rank"`
}

// Directory lists everyone ever seen, most recent first, optionally filtered
// by a piece of their name, uuid or last server.
func (s *Store) Directory(query string, limit int) ([]KnownPlayer, int) {
	query = strings.ToLower(strings.ReplaceAll(strings.TrimSpace(query), "-", ""))
	cutoff := time.Now().Add(-onlineTTL)
	s.mu.Lock()
	out := make([]KnownPlayer, 0, 256)
	for key, profile := range s.profiles {
		if query != "" && !strings.Contains(strings.ToLower(profile.Name), query) &&
			!strings.Contains(key, query) && !strings.Contains(profile.Server, query) {
			continue
		}
		session := s.players[key]
		out = append(out, KnownPlayer{UUID: key, Profile: *profile, Online: session != nil && session.Last.After(cutoff)})
	}
	s.mu.Unlock()
	sort.Slice(out, func(i, j int) bool { return out[i].Last.After(out[j].Last) })
	total := len(out)
	if len(out) > limit {
		out = out[:limit]
	}
	for i := range out {
		out[i].Rank = ranks.Of(out[i].UUID)
	}
	return out, total
}

// InstallRow is one launcher in the admin's install list.
type InstallRow struct {
	ID string `json:"id"`
	Install
	Online bool `json:"online"`
}

func (s *Store) Installs() []InstallRow {
	cutoff := time.Now().Add(-onlineTTL)
	s.mu.Lock()
	out := make([]InstallRow, 0, len(s.installs))
	for id, rec := range s.installs {
		out = append(out, InstallRow{ID: id, Install: *rec, Online: rec.Last.After(cutoff)})
	}
	s.mu.Unlock()
	sort.Slice(out, func(i, j int) bool { return out[i].Last.After(out[j].Last) })
	return out
}

// DaySummary is one bar in the admin's daily chart.
type DaySummary struct {
	Day       string `json:"day"`
	Players   int    `json:"players"`
	Launchers int    `json:"launchers"`
	New       int    `json:"new"`
	Peak      int    `json:"peak"`
}

// Overview is the admin dashboard's front page in one answer.
type Overview struct {
	Stats
	History    []Sample       `json:"history"`
	Days       []DaySummary   `json:"days"`
	ByMC       map[string]int `json:"byMC"`
	ByMod      map[string]int `json:"byMod"`
	ByServer   map[string]int `json:"byServer"`
	TopServers []ServerCount  `json:"topServers"`
	Playtime   int64          `json:"playtime"`
	NewPlayers int            `json:"newPlayersWeek"`
}

type ServerCount struct {
	Server  string `json:"server"`
	Online  int    `json:"online"`
	Players int    `json:"players"` // distinct players whose last server it was
}

func (s *Store) Overview() Overview {
	now := time.Now()
	cutoff := now.Add(-onlineTTL)
	week := now.Add(-7 * 24 * time.Hour)
	s.mu.Lock()
	defer s.mu.Unlock()

	ov := Overview{
		Stats:    s.statsLocked(now),
		History:  append([]Sample(nil), s.history...),
		ByMC:     map[string]int{},
		ByMod:    map[string]int{},
		ByServer: map[string]int{},
	}
	servers := map[string]*ServerCount{}
	count := func(name string) *ServerCount {
		if servers[name] == nil {
			servers[name] = &ServerCount{Server: name}
		}
		return servers[name]
	}
	for _, session := range s.players {
		if !session.Last.After(cutoff) {
			continue
		}
		ov.ByMC[orUnknown(session.MC)]++
		ov.ByMod[orUnknown(session.Mod)]++
		ov.ByServer[orUnknown(session.Server)]++
		if session.Server != "" {
			count(session.Server).Online++
		}
	}
	for _, profile := range s.profiles {
		ov.Playtime += profile.Playtime
		if profile.First.After(week) {
			ov.NewPlayers++
		}
		if profile.Server != "" {
			count(profile.Server).Players++
		}
	}
	for _, sc := range servers {
		ov.TopServers = append(ov.TopServers, *sc)
	}
	sort.Slice(ov.TopServers, func(i, j int) bool {
		a, b := ov.TopServers[i], ov.TopServers[j]
		if a.Online != b.Online {
			return a.Online > b.Online
		}
		if a.Players != b.Players {
			return a.Players > b.Players
		}
		return a.Server < b.Server
	})
	if len(ov.TopServers) > 25 {
		ov.TopServers = ov.TopServers[:25]
	}

	for i := 29; i >= 0; i-- {
		key := now.AddDate(0, 0, -i).UTC().Format("2006-01-02")
		summary := DaySummary{Day: key}
		if day := s.days[key]; day != nil {
			summary.Players, summary.Launchers, summary.New, summary.Peak = len(day.Players), len(day.Launchers), day.New, day.Peak
		}
		ov.Days = append(ov.Days, summary)
	}
	return ov
}

func orUnknown(s string) string {
	if s == "" {
		return "unknown"
	}
	return s
}

// --- housekeeping and disk --------------------------------------------------

// Maintain drops stale presence and flushes what changed. One goroutine owns
// both jobs so nothing on the request path ever waits on a disk write.
func (s *Store) Maintain() {
	go s.nameUnnamed()
	lastSample := time.Time{}
	for now := range time.Tick(30 * time.Second) {
		s.mu.Lock()
		s.sweepLocked(now)
		st := s.statsLocked(now)
		day := s.dayLocked(now)
		if st.InGame > day.Peak {
			day.Peak = st.InGame
			s.dirty = true
		}
		if now.Sub(lastSample) >= sampleEvery {
			lastSample = now
			s.history = append(s.history, Sample{T: now, InGame: st.InGame, Launchers: st.LaunchersOpen})
			if len(s.history) > maxSamples {
				s.history = s.history[len(s.history)-maxSamples:]
			}
			s.dirty = true
		}
		dirty := s.dirty
		s.dirty = false
		var installs, seen, profiles, history, days []byte
		if dirty {
			installs, _ = json.Marshal(s.installs)
			seen, _ = json.Marshal(s.seen)
			profiles, _ = json.Marshal(s.profiles)
			history, _ = json.Marshal(s.history)
			days, _ = json.Marshal(s.days)
		}
		s.mu.Unlock()
		if dirty {
			writeAtomic(filepath.Join(s.dir, "installs.json"), installs)
			writeAtomic(filepath.Join(s.dir, "players.json"), seen)
			writeAtomic(filepath.Join(s.dir, "profiles.json"), profiles)
			writeAtomic(filepath.Join(s.dir, "history.json"), history)
			writeAtomic(filepath.Join(s.dir, "days.json"), days)
		}
	}
}

// nameUnnamed asks Mojang for the names old mods never send. One a second at
// most, and only once per session, so it cannot get us rate-limited.
func (s *Store) nameUnnamed() {
	for key := range s.unnamed {
		s.mu.Lock()
		profile := s.profiles[key]
		known := profile != nil && profile.Name != ""
		s.mu.Unlock()
		if known {
			continue
		}
		name, err := resolveUUID(key)
		if err == nil && name != "" {
			s.mu.Lock()
			if profile := s.profiles[key]; profile != nil {
				profile.Name = name
			}
			if session := s.players[key]; session != nil && session.Name == "" {
				session.Name = name
			}
			s.dirty = true
			s.mu.Unlock()
		}
		time.Sleep(time.Second)
	}
}

func (s *Store) dayLocked(now time.Time) *Day {
	key := now.UTC().Format("2006-01-02")
	day := s.days[key]
	if day == nil {
		day = &Day{Players: map[string]bool{}, Launchers: map[string]bool{}}
		s.days[key] = day
		oldest := now.AddDate(0, 0, -keepDays).UTC().Format("2006-01-02")
		for k := range s.days {
			if k < oldest {
				delete(s.days, k)
			}
		}
	}
	return day
}

func (s *Store) sweepLocked(now time.Time) {
	cutoff := now.Add(-onlineTTL)
	for key, session := range s.players {
		if session.Last.Before(cutoff) {
			delete(s.players, key)
		}
	}
}

func (s *Store) load() {
	if data, err := os.ReadFile(filepath.Join(s.dir, "installs.json")); err == nil {
		_ = json.Unmarshal(data, &s.installs)
	}
	if data, err := os.ReadFile(filepath.Join(s.dir, "players.json")); err == nil {
		_ = json.Unmarshal(data, &s.seen)
	}
	if data, err := os.ReadFile(filepath.Join(s.dir, "profiles.json")); err == nil {
		_ = json.Unmarshal(data, &s.profiles)
	}
	if data, err := os.ReadFile(filepath.Join(s.dir, "history.json")); err == nil {
		_ = json.Unmarshal(data, &s.history)
	}
	if data, err := os.ReadFile(filepath.Join(s.dir, "days.json")); err == nil {
		_ = json.Unmarshal(data, &s.days)
	}
	for _, day := range s.days {
		if day.Players == nil {
			day.Players = map[string]bool{}
		}
		if day.Launchers == nil {
			day.Launchers = map[string]bool{}
		}
	}
	if len(s.seen) > maxSeenPlayers {
		bounded := make(map[string]time.Time, maxSeenPlayers)
		for key, seen := range s.seen {
			bounded[key] = seen
			if len(bounded) == maxSeenPlayers {
				break
			}
		}
		s.seen = bounded
	}
	// Players seen before profiles existed get one from what we do know, and
	// a name from Mojang over the next while.
	for key, last := range s.seen {
		if s.profiles[key] == nil {
			s.profiles[key] = &Profile{First: last, Last: last}
		}
		if s.profiles[key].Name == "" {
			select {
			case s.unnamed <- key:
			default:
			}
		}
	}
}

func writeAtomic(path string, data []byte) {
	if len(data) == 0 {
		return
	}
	tmp := path + ".tmp"
	if err := os.WriteFile(tmp, data, 0o600); err != nil {
		log.Printf("cannot write %s: %v", tmp, err)
		return
	}
	if err := os.Rename(tmp, path); err != nil {
		log.Printf("cannot replace %s: %v", path, err)
	}
	_ = os.Chmod(path, 0o600)
}

// cleanBeat keeps only what a well-behaved mod could have sent: a real
// Minecraft name, short version strings, a printable server address.
func cleanBeat(info BeatInfo) BeatInfo {
	if !validName(info.Name) {
		info.Name = ""
	}
	info.MC = printable(clip(info.MC, 24))
	info.Mod = printable(clip(info.Mod, 24))
	info.Server = strings.ToLower(printable(clip(info.Server, 96)))
	return info
}

func validName(name string) bool {
	if len(name) < 2 || len(name) > 16 {
		return false
	}
	for i := 0; i < len(name); i++ {
		c := name[i]
		if !(c >= '0' && c <= '9' || c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c == '_') {
			return false
		}
	}
	return true
}

func printable(s string) string {
	return strings.Map(func(r rune) rune {
		if r < 0x20 || r == 0x7f {
			return -1
		}
		return r
	}, s)
}

// normaliseUUID makes "0a1b..." and "0A1B-..." the same key, and rejects
// anything that is not a uuid at all.
func normaliseUUID(s string) string {
	s = strings.ToLower(strings.TrimSpace(s))
	s = strings.ReplaceAll(s, "-", "")
	if len(s) != 32 {
		return ""
	}
	for i := 0; i < len(s); i++ {
		c := s[i]
		if !(c >= '0' && c <= '9' || c >= 'a' && c <= 'f') {
			return ""
		}
	}
	return s
}
