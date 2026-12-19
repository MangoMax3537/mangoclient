package main

import (
	"net/http"
	"strings"
	"sync"
	"testing"
	"time"
)

// captureMail replaces the sender and returns what was "sent".
func captureMail(t *testing.T) func() []mailMessage {
	var mu sync.Mutex
	var got []mailMessage
	old, oldReady := sendMail, mailReady
	mailReady = func() bool { return true }
	sendMail = func(m mailMessage) error {
		mu.Lock()
		got = append(got, m)
		mu.Unlock()
		return nil
	}
	t.Cleanup(func() { sendMail, mailReady = old, oldReady })
	return func() []mailMessage {
		// sending runs in the background
		time.Sleep(50 * time.Millisecond)
		mu.Lock()
		defer mu.Unlock()
		return append([]mailMessage(nil), got...)
	}
}

// mailWith is the one mail to `to` whose text has `part` (mails go out in the background, in any order).
func mailWith(mails []mailMessage, to, part string) *mailMessage {
	for i := range mails {
		if mails[i].To == to && strings.Contains(mails[i].Subject+"\n"+mails[i].Text, part) {
			return &mails[i]
		}
	}
	return nil
}

func TestCleanEmail(t *testing.T) {
	for in, want := range map[string]string{
		"Henrik@Example.com":  "henrik@Example.com",
		" a.b+c@mango.co.uk ": "a.b+c@mango.co.uk",
		"":                    "",
	} {
		if got, ok := cleanEmail(in); !ok || got != want {
			t.Errorf("%q = %q %v", in, got, ok)
		}
	}
	for _, bad := range []string{"no-at", "a@b", "Max <a@b.com>", "a@b.com, c@d.com", "a@b.com\r\nBcc: x@y.z", "a@b.", "@b.com"} {
		if _, ok := cleanEmail(bad); ok {
			t.Errorf("%q accepted", bad)
		}
	}
}

func TestSettingTheAddressNeedsACodeAndSignInsAreMailed(t *testing.T) {
	sent := captureMail(t)
	in, h := setupIntern(t)
	secret := ready(t, in, "henrik", "engineer", "engineer-password-1")
	c := signIn(t, h, "henrik", "engineer-password-1", secret)
	if n := len(sent()); n != 0 {
		t.Fatalf("mails without an address = %d", n)
	}
	if w := call(h, http.MethodPost, "/api/me/email", `{"action":"set","email":"xyzhenrik@mangoclient.com","code":"000000"}`, c); w.Code != http.StatusUnauthorized {
		t.Fatalf("wrong code = %d", w.Code)
	}
	if w := call(h, http.MethodPost, "/api/me/email", `{"action":"set","email":"not an address","code":"`+codeNow(t, secret, 1)+`"}`, c); w.Code != http.StatusBadRequest {
		t.Fatalf("bad address = %d", w.Code)
	}
	if w := call(h, http.MethodPost, "/api/me/email", `{"action":"set","email":"xyzhenrik@mangoclient.com","code":"`+codeNow(t, secret, 1)+`"}`, c); w.Code != http.StatusOK {
		t.Fatalf("set = %d %s", w.Code, w.Body)
	}
	if got := decode(t, call(h, http.MethodGet, "/api/me", "", c))["email"]; got != "xyzhenrik@mangoclient.com" {
		t.Fatalf("me.email = %v", got)
	}
	if w := call(h, http.MethodPost, "/api/me/email", `{"action":"test"}`, c); w.Code != http.StatusOK {
		t.Fatalf("test = %d", w.Code)
	}
	if w := call(h, http.MethodPost, "/api/me/email", `{"action":"test"}`, c); w.Code != http.StatusTooManyRequests {
		t.Fatalf("second test = %d", w.Code)
	}

	_, _ = in.db.Exec(`UPDATE staff SET last_step = 0 WHERE login = 'henrik'`)
	signIn(t, h, "henrik", "engineer-password-1", secret)
	mails := sent()
	to := "xyzhenrik@mangoclient.com"
	if len(mails) != 2 || mailWith(mails, to, "MangoClient test mail") == nil {
		t.Fatalf("mails = %+v", mails)
	}
	if m := mailWith(mails, to, "New sign-in"); m == nil || !strings.Contains(m.Text, "Hi henrik") || !strings.Contains(m.Text, supportAddress) {
		t.Fatalf("sign-in mail = %+v", mails)
	}
}

func TestChangesToALoginAreMailedToIt(t *testing.T) {
	sent := captureMail(t)
	in, h := setupIntern(t)
	ownSecret := ready(t, in, "max", "owner", "owner-password-123")
	ready(t, in, "helper", "support", "support-password-1")
	_, _ = in.db.Exec(`UPDATE staff SET email = 'helper@example.com' WHERE login = 'helper'`)
	owner := signIn(t, h, "max", "owner-password-123", ownSecret)
	for _, body := range []string{
		`{"action":"reset-2fa","login":"helper"}`,
		`{"action":"role","login":"helper","role":"engineer"}`,
		`{"action":"disable","login":"helper"}`,
		`{"action":"delete","login":"helper"}`,
	} {
		if w := call(h, http.MethodPost, "/api/staff", body, owner); w.Code != http.StatusOK {
			t.Fatalf("%s = %d %s", body, w.Code, w.Body)
		}
	}
	mails := sent()
	if len(mails) != 4 {
		t.Fatalf("mails = %+v", mails)
	}
	for _, want := range []string{"two-factor codes were reset by max", "from support to engineer", "locked by max", "deleted by max"} {
		if mailWith(mails, "helper@example.com", want) == nil {
			t.Errorf("no mail with %q in %+v", want, mails)
		}
	}
}

func TestChangingTheAddressTellsTheOldOne(t *testing.T) {
	sent := captureMail(t)
	in, h := setupIntern(t)
	secret := ready(t, in, "henrik", "engineer", "engineer-password-1")
	_, _ = in.db.Exec(`UPDATE staff SET email = 'old@example.com' WHERE login = 'henrik'`)
	c := signIn(t, h, "henrik", "engineer-password-1", secret)
	if w := call(h, http.MethodPost, "/api/me/email", `{"action":"set","email":"new@example.com","code":"`+codeNow(t, secret, 1)+`"}`, c); w.Code != http.StatusOK {
		t.Fatalf("set = %d", w.Code)
	}
	mails := sent()
	// the sign-in mail and the notice to the old address
	if len(mails) != 2 || mailWith(mails, "old@example.com", "Mails now go to new@example.com") == nil {
		t.Fatalf("mails = %+v", mails)
	}
}

func TestShortAgent(t *testing.T) {
	for ua, want := range map[string]string{
		"Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Safari/537.36":            "Chrome on Linux",
		"Mozilla/5.0 (iPhone; CPU iPhone OS 18_7 like Mac OS X) AppleWebKit/605.1.15 Version/18.0 Mobile Safari/604.1": "Safari on iPhone",
		"Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:133.0) Gecko/20100101 Firefox/133.0":                             "Firefox on Windows",
		"": "unknown device",
	} {
		if got := shortAgent(ua); got != want {
			t.Errorf("%q = %q", ua, got)
		}
	}
}
