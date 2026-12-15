package main

import (
	"fmt"
	"log"
	"os"
)

/*
Panel logins from the server's shell, for when the panel itself cannot help
(the first owners, a team member locked out). Run as the service user:

	sudo -u mangoclient env STATE_DIRECTORY=/var/lib/mangoclient mango-presence login add <name> <owner|engineer|support>
	sudo -u mangoclient env STATE_DIRECTORY=/var/lib/mangoclient mango-presence login role <name> <owner|engineer|support>

"add" prints a random start password once; the person sets their own password
and 2FA at the first sign-in. Both are in the audit log.
*/
func loginFromShell(dir string, args []string) {
	if len(args) == 3 && args[0] == "rename" {
		renameLogin(dir, args[1], args[2])
		return
	}
	if len(args) != 3 || (args[0] != "add" && args[0] != "role") {
		log.Fatal("usage: mango-presence login add|role <name> <owner|engineer|support>  |  login rename <old> <new>")
	}
	in, err := NewIntern("cli.invalid", false, dbFor(dir))
	if err != nil {
		log.Fatal(err)
	}
	ranks = NewRanks(dir) // the role registry (custom roles, order) comes with it
	name, role := cleanLogin(args[1]), args[2]
	if name == "" || !panelRole(role) {
		log.Fatal("name: 2 to 32 characters a-z 0-9 . _ -; role: owner, engineer or support")
	}
	switch args[0] {
	case "add":
		pw := newStartPassword()
		if err := in.createAccount(name, role, pw, "shell"); err != nil {
			log.Fatal(err)
		}
		Audit(in.db, "shell", "staff.create", name, map[string]string{"role": role}, "")
		fmt.Fprintf(os.Stdout, "%s (%s) start password: %s\n", name, role, pw)
	case "role":
		a, ok := in.account(name)
		if !ok {
			log.Fatalf("no login %q", name)
		}
		if a.Role == "owner" && role != "owner" && in.owners() <= 1 {
			log.Fatal("there must always be one owner: add or promote another owner first")
		}
		if _, err := in.db.Exec(`UPDATE staff SET role = ? WHERE login = ?`, role, name); err != nil {
			log.Fatal(err)
		}
		_, _ = in.db.Exec(`DELETE FROM sessions WHERE uuid = ?`, name)
		Audit(in.db, "shell", "staff.role", name, map[string]string{"from": a.Role, "to": role}, "")
		fmt.Fprintf(os.Stdout, "%s: %s -> %s\n", name, a.Role, role)
	}
}

// renameLogin gives a login a new name everywhere it is used.
func renameLogin(dir, from, to string) {
	in, err := NewIntern("cli.invalid", false, dbFor(dir))
	if err != nil {
		log.Fatal(err)
	}
	from, to = cleanLogin(from), cleanLogin(to)
	if from == "" || to == "" {
		log.Fatal("names: 2 to 32 characters a-z 0-9 . _ -")
	}
	if _, ok := in.account(from); !ok {
		log.Fatalf("no login %q", from)
	}
	if _, ok := in.account(to); ok {
		log.Fatalf("login %q exists already", to)
	}
	tx, err := in.db.Begin()
	if err != nil {
		log.Fatal(err)
	}
	for _, q := range []string{
		`UPDATE staff SET login = ? WHERE login = ?`,
		`UPDATE sessions SET uuid = ? WHERE uuid = ?`,
		`UPDATE mc_links SET login = ? WHERE login = ?`,
		`UPDATE login_countries SET login = ? WHERE login = ?`,
		`UPDATE geo_holds SET login = ? WHERE login = ?`,
	} {
		if _, err := tx.Exec(q, to, from); err != nil {
			_ = tx.Rollback()
			log.Fatal(err)
		}
	}
	if err := tx.Commit(); err != nil {
		log.Fatal(err)
	}
	Audit(in.db, "shell", "staff.rename", to, map[string]string{"from": from}, "")
	fmt.Fprintf(os.Stdout, "%s -> %s\n", from, to)
}
