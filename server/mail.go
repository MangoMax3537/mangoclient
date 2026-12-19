package main

import (
	"bytes"
	"context"
	"encoding/json"
	"fmt"
	"io"
	"log"
	"net/http"
	"net/mail"
	"os"
	"strings"
	"time"
)

/*
Mails to team logins.

Each panel login can store one address (set by the person, with a 2FA code).
The server then writes to it from noreply@mangoclient.com when the login signs
in and when something changes on it: password, 2FA, role, locked, deleted,
the address itself. The mails are plain English text.

Sending goes through Resend's HTTP API (https://resend.com) with the key in
RESEND_API_KEY; MANGO_MAIL_FROM overrides the sender. Without a key nothing is
sent (the log says so once). Sending never blocks or fails a request: it runs
in the background and only logs errors. The key is never logged.
*/

const (
	defaultMailFrom = "MangoClient <noreply@mangoclient.com>"
	resendURL       = "https://api.resend.com/emails"
	supportAddress  = "support@mangoclient.com"
)

type mailMessage struct {
	To      string
	Subject string
	Text    string
}

// sendMail delivers one message and mailReady says whether it can; tests replace both.
var (
	sendMail  = resendSend
	mailReady = func() bool { return strings.TrimSpace(os.Getenv("RESEND_API_KEY")) != "" }
)

var mailOffOnce = make(chan struct{}, 1)

func resendSend(m mailMessage) error {
	key := strings.TrimSpace(os.Getenv("RESEND_API_KEY"))
	if key == "" {
		select {
		case mailOffOnce <- struct{}{}:
			log.Printf("mail: RESEND_API_KEY is not set - no mails are sent")
		default:
		}
		return nil
	}
	from := strings.TrimSpace(os.Getenv("MANGO_MAIL_FROM"))
	if from == "" {
		from = defaultMailFrom
	}
	body, err := json.Marshal(map[string]any{
		"from":    from,
		"to":      []string{m.To},
		"subject": m.Subject,
		"text":    m.Text,
	})
	if err != nil {
		return err
	}
	ctx, cancel := context.WithTimeout(context.Background(), 15*time.Second)
	defer cancel()
	req, err := http.NewRequestWithContext(ctx, http.MethodPost, resendURL, bytes.NewReader(body))
	if err != nil {
		return err
	}
	req.Header.Set("Authorization", "Bearer "+key)
	req.Header.Set("Content-Type", "application/json")
	res, err := http.DefaultClient.Do(req)
	if err != nil {
		return err
	}
	defer res.Body.Close()
	if res.StatusCode/100 != 2 {
		msg, _ := io.ReadAll(io.LimitReader(res.Body, 300))
		return fmt.Errorf("resend: %s: %s", res.Status, strings.TrimSpace(string(msg)))
	}
	return nil
}

// cleanEmail checks an address typed into the panel: one plain address, no
// name part, a dot in the domain. "" clears it.
func cleanEmail(s string) (string, bool) {
	s = strings.TrimSpace(s)
	if s == "" {
		return "", true
	}
	if len(s) > 254 || strings.ContainsAny(s, "\r\n<>,; ") {
		return "", false
	}
	a, err := mail.ParseAddress(s)
	if err != nil || a.Name != "" || a.Address != s {
		return "", false
	}
	at := strings.LastIndexByte(s, '@')
	if at < 1 || !strings.Contains(s[at+1:], ".") || strings.HasSuffix(s, ".") {
		return "", false
	}
	return strings.ToLower(s[:at]) + s[at:], true
}

func (in *Intern) emailOf(login string) string {
	var e string
	_ = in.db.QueryRow(`SELECT email FROM staff WHERE login = ?`, login).Scan(&e)
	return e
}

// mailTo writes to an address in the background.
func mailTo(to, subject, text string) {
	if to == "" {
		return
	}
	m := mailMessage{To: to, Subject: subject, Text: text + mailFooter}
	go func() {
		if err := sendMail(m); err != nil {
			log.Printf("mail: %q not sent: %v", m.Subject, err)
		}
	}()
}

// notify writes to a login's stored address, if it has one.
func (in *Intern) notify(login, subject, text string) {
	mailTo(in.emailOf(login), subject, text)
}

const mailFooter = `

--
MangoClient team panel
This mail was sent automatically, replies are not read.
Questions? Write to ` + supportAddress + `.`

func mailTime(t time.Time) string {
	return t.UTC().Format("2 January 2006, 15:04 UTC")
}

// shortAgent turns a user agent into "Firefox on Linux" and the like.
func shortAgent(ua string) string {
	browser, system := "", ""
	switch {
	case strings.Contains(ua, "Edg/"):
		browser = "Edge"
	case strings.Contains(ua, "OPR/"):
		browser = "Opera"
	case strings.Contains(ua, "Firefox/"):
		browser = "Firefox"
	case strings.Contains(ua, "Chrome/"):
		browser = "Chrome"
	case strings.Contains(ua, "Safari/"):
		browser = "Safari"
	}
	switch {
	case strings.Contains(ua, "iPhone"):
		system = "iPhone"
	case strings.Contains(ua, "iPad"):
		system = "iPad"
	case strings.Contains(ua, "Android"):
		system = "Android"
	case strings.Contains(ua, "Windows"):
		system = "Windows"
	case strings.Contains(ua, "Mac OS X"):
		system = "macOS"
	case strings.Contains(ua, "Linux"):
		system = "Linux"
	}
	switch {
	case browser != "" && system != "":
		return browser + " on " + system
	case browser != "":
		return browser
	case system != "":
		return system
	}
	return "unknown device"
}

func mailSignIn(login, ip, country, agent string, at time.Time) (string, string) {
	where := ip
	if country != "" {
		where = ip + " (" + country + ")"
	}
	return "New sign-in to your MangoClient team login",
		fmt.Sprintf(`Hi %s,

your team panel login was just used to sign in.

Time:    %s
Device:  %s
Address: %s

If this was you, there is nothing to do.
If it was not you: sign in at https://intern.mangoclient.com, change your
password under Account and sign out all other devices, then tell an Owner
so they can reset your two-factor codes.`, login, mailTime(at), shortAgent(agent), where)
}

func mailChange(login, what string, at time.Time) (string, string) {
	return "Your MangoClient team login was changed",
		fmt.Sprintf(`Hi %s,

%s

Time: %s

If you did not expect this, tell an Owner right away.`, login, what, mailTime(at))
}
