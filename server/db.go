package main

import (
	"database/sql"
	"encoding/json"
	"log"
	"os"
	"path/filepath"
	"sync"
	"time"

	_ "modernc.org/sqlite"
)

/*
The database: one SQLite file, mango.db, in the state directory.

It holds what must never be lost or forged: the ranks, every player's
cosmetics, the team's passkeys and sign-in sessions, and the audit log of who
changed what. The live analytics (installs, history) stay in their JSON files
for now: they are rebuilt from heartbeats anyway.

SQLite is compiled into the binary (modernc.org/sqlite, pure Go), so there is
no second service to run. A backup is a copy of mango.db (take it with
`sqlite3 mango.db ".backup backup.db"` while the service runs).

On the first start with a database, ranks.json and cosmetics.json are read in
once and renamed to *.imported, so nothing is ever read from two places.
*/

const schema = `
PRAGMA journal_mode = WAL;
PRAGMA foreign_keys = ON;
CREATE TABLE IF NOT EXISTS ranks (
	uuid     TEXT PRIMARY KEY,
	name     TEXT NOT NULL,
	rank     TEXT NOT NULL,
	added_at INTEGER NOT NULL,
	added_by TEXT NOT NULL DEFAULT ''
);
CREATE TABLE IF NOT EXISTS cosmetics (
	uuid    TEXT PRIMARY KEY,
	cape    TEXT NOT NULL DEFAULT '',
	wings   TEXT NOT NULL DEFAULT '',
	hat     TEXT NOT NULL DEFAULT '',
	updated INTEGER NOT NULL
);
CREATE TABLE IF NOT EXISTS passkeys (
	id         TEXT PRIMARY KEY,
	uuid       TEXT NOT NULL,
	name       TEXT NOT NULL,
	credential TEXT NOT NULL,
	created    INTEGER NOT NULL,
	last_used  INTEGER NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS passkeys_uuid ON passkeys(uuid);
CREATE TABLE IF NOT EXISTS sessions (
	hash    TEXT PRIMARY KEY,
	uuid    TEXT NOT NULL,
	created INTEGER NOT NULL,
	expires INTEGER NOT NULL,
	seen    INTEGER NOT NULL,
	ip      TEXT NOT NULL DEFAULT '',
	agent   TEXT NOT NULL DEFAULT ''
);
CREATE INDEX IF NOT EXISTS sessions_uuid ON sessions(uuid);
CREATE TABLE IF NOT EXISTS roles (
	id      TEXT PRIMARY KEY,
	label   TEXT NOT NULL,
	color   TEXT NOT NULL,
	created INTEGER NOT NULL
);
CREATE TABLE IF NOT EXISTS meta (
	key   TEXT PRIMARY KEY,
	value TEXT NOT NULL
);
CREATE TABLE IF NOT EXISTS install_days (
	day     TEXT NOT NULL,
	id      TEXT NOT NULL,
	version TEXT NOT NULL DEFAULT '',
	os      TEXT NOT NULL DEFAULT '',
	PRIMARY KEY (day, id)
);
CREATE INDEX IF NOT EXISTS install_days_id ON install_days(id);
CREATE TABLE IF NOT EXISTS audit (
	id     INTEGER PRIMARY KEY AUTOINCREMENT,
	at     INTEGER NOT NULL,
	actor  TEXT NOT NULL,
	action TEXT NOT NULL,
	target TEXT NOT NULL DEFAULT '',
	detail TEXT NOT NULL DEFAULT '',
	ip     TEXT NOT NULL DEFAULT ''
);
`

var (
	dbMu    sync.Mutex
	dbByDir = map[string]*sql.DB{}
)

// dbFor opens (once per directory) the database in dir. Every part of the
// service shares the one handle; SQLite serialises the writes.
func dbFor(dir string) *sql.DB {
	dbMu.Lock()
	defer dbMu.Unlock()
	if db, ok := dbByDir[dir]; ok {
		return db
	}
	path := filepath.Join(dir, "mango.db")
	db, err := sql.Open("sqlite", "file:"+path+"?_pragma=busy_timeout(5000)&_pragma=foreign_keys(1)")
	if err != nil {
		log.Fatalf("database: %v", err)
	}
	db.SetMaxOpenConns(1) // one writer; reads are fast enough through it
	if _, err := db.Exec(schema); err != nil {
		log.Fatalf("database schema: %v", err)
	}
	_ = os.Chmod(path, 0o600)
	dbByDir[dir] = db
	return db
}

// importOnce reads a legacy JSON file into the database the first time, then
// renames it so it is never read again.
func importOnce(path string, into func(data []byte) error) {
	data, err := os.ReadFile(path)
	if err != nil {
		return
	}
	if err := into(data); err != nil {
		log.Printf("import %s: %v (left in place)", filepath.Base(path), err)
		return
	}
	if err := os.Rename(path, path+".imported"); err != nil {
		log.Printf("import %s: rename: %v", filepath.Base(path), err)
	}
	log.Printf("imported %s into mango.db", filepath.Base(path))
}

// Audit writes one line of the log: who (uuid) did what to whom.
func Audit(db *sql.DB, actor, action, target string, detail any, ip string) {
	d := ""
	if detail != nil {
		if b, err := json.Marshal(detail); err == nil {
			d = string(b)
		}
	}
	if _, err := db.Exec(`INSERT INTO audit (at, actor, action, target, detail, ip) VALUES (?, ?, ?, ?, ?, ?)`,
		time.Now().Unix(), actor, action, target, d, ip); err != nil {
		log.Printf("audit: %v", err)
	}
}

type AuditRow struct {
	At     time.Time `json:"at"`
	Actor  string    `json:"actor"`
	Action string    `json:"action"`
	Target string    `json:"target"`
	Detail string    `json:"detail"`
	IP     string    `json:"ip"`
}

func AuditLog(db *sql.DB, limit int) []AuditRow {
	rows, err := db.Query(`SELECT at, actor, action, target, detail, ip FROM audit ORDER BY id DESC LIMIT ?`, limit)
	if err != nil {
		return nil
	}
	defer rows.Close()
	out := []AuditRow{}
	for rows.Next() {
		var r AuditRow
		var at int64
		if rows.Scan(&at, &r.Actor, &r.Action, &r.Target, &r.Detail, &r.IP) == nil {
			r.At = time.Unix(at, 0)
			out = append(out, r)
		}
	}
	return out
}
