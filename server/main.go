package main

import (
	"crypto/rand"
	"crypto/subtle"
	"embed"
	"encoding/hex"
	"encoding/json"
	"io"
	"io/fs"
	"log"
	"net"
	"net/http"
	"os"
	"path/filepath"
	"strings"
	"sync"
	"time"

	"golang.org/x/crypto/acme/autocert"
)

/*
mango-presence: one small service behind everything MangoClient knows about
itself. It answers three different audiences from one process -

  - the mod, asking who around it is on MangoClient and what rank they hold,
  - the launcher, saying "I exist" and "I am open right now",
  - the website, showing both of those to anyone who visits.

Ports: 8880 is the API the shipped mods already point at and must never move;
80 and 443 are the same handler again, so the site is just the host name - with
a Let's Encrypt certificate of its own once MANGO_DOMAIN names one.
*/

//go:embed web
var webFiles embed.FS

var startedAt = time.Now()

var (
	store *Store
	ranks *Ranks
)

func main() {
	dir := os.Getenv("STATE_DIRECTORY")
	if dir == "" {
		dir = "."
	}
	// systemd hands us a list when there are several state directories.
	// SplitList knows the separator per platform, which a hand-rolled split on
	// ':' does not: it would cut "C:/..." in half when testing on Windows.
	if parts := filepath.SplitList(dir); len(parts) > 0 && parts[0] != "" {
		dir = parts[0]
	}

	// mango-presence pubkey: the public key MangoConfig must carry to trust this server's answers
	if len(os.Args) == 2 && os.Args[1] == "pubkey" {
		k, err := loadSigner(dir)
		if err != nil {
			log.Fatal(err)
		}
		os.Stdout.WriteString(k.publicKey() + "\n")
		return
	}
	// mango-presence login add|role <name> <role>: panel logins from the shell
	if len(os.Args) >= 2 && os.Args[1] == "login" {
		loginFromShell(dir, os.Args[2:])
		return
	}
	// mango-presence unlock <login>: release a held or paused panel login (run as the service user)
	if len(os.Args) == 3 && os.Args[1] == "unlock" {
		unlockFromShell(dir, os.Args[2])
		return
	}
	geo.open(dir)
	k, err := loadSigner(dir)
	if err != nil {
		log.Fatalf("signing: %v", err)
	}
	answers = k
	log.Printf("signing: answers signed with key %s", k.id)

	store = NewStore(dir)
	ranks = NewRanks(dir)
	cosmetics = NewCosmetics(dir)

	go store.Maintain()
	go ranks.RefreshNames()

	legacyMux := newLegacyMux()
	webMux := newWebMux()

	// The team panel: its own host name, its own handler.
	var panel http.Handler
	internName, internDev := internHost()
	if internName != "" {
		in, err := NewIntern(internName, internDev, dbFor(dir))
		if err != nil {
			log.Fatalf("intern: %v", err)
		}
		in.Bootstrap(os.Getenv("MANGO_ADMIN_LOGIN"), os.Getenv("MANGO_ADMIN_PASSWORD"))
		ApplyStaffEnv(dbFor(dir), os.Getenv("MANGO_STAFF"))
		panel = in.Handler()
		if internDev {
			log.Printf("intern: DEV mode on http://%s (no TLS) - never use this on the server", internName)
		}
	} else {
		log.Print("MANGO_INTERN_DOMAIN is unset - the team panel is off")
	}
	webMux = byHost(internName, panel, webMux)

	// MANGO_API_DOMAIN=api.mangoclient.com: the API on a name of its own, so
	// the launcher talks neither to the website's name nor to the panel's.
	apiName := strings.ToLower(strings.TrimSpace(os.Getenv("MANGO_API_DOMAIN")))
	if apiName != "" {
		webMux = byHost(apiName, newAPIMux(), webMux)
	}

	// MANGO_INTERN_LOCAL=127.0.0.1:8455: the panel also on a local-only port,
	// for an SSH tunnel (ssh -L 8455:127.0.0.1:8455 server) while the public
	// name is not ready. Bound to loopback only; the tunnel is the encryption.
	if local := os.Getenv("MANGO_INTERN_LOCAL"); local != "" {
		host, port, err := net.SplitHostPort(local)
		if err != nil || (host != "127.0.0.1" && host != "::1") {
			log.Fatalf("MANGO_INTERN_LOCAL must be 127.0.0.1:<port>, not %q", local)
		}
		lin, err := NewIntern("localhost:"+port, true, dbFor(dir))
		if err != nil {
			log.Fatalf("intern local: %v", err)
		}
		go listen(local, byHost("localhost:"+port, lin.Handler(), http.NotFoundHandler()))
		log.Printf("intern: also on http://%s (local only, for an SSH tunnel)", local)
	}

	// 8880 is the port the mods in the wild already know; losing it would blind
	// every copy of MangoConfig ever shipped. It stays plain HTTP for exactly
	// that reason: the shipped mods ask for http://<ip>:8880 and always will.
	if dev := os.Getenv("MANGO_DEV_LISTEN"); dev != "" { // a laptop: one plain port, no TLS
		log.Printf("DEV: listening on %s only", dev)
		listen(dev, webMux)
		return
	}
	go listen(":8880", legacyMux)

	domain := os.Getenv("MANGO_DOMAIN")
	if domain == "" {
		// No name yet: the site is the bare IP on port 80.
		listen(":80", webMux)
		return
	}

	// With a name, Let's Encrypt issues and renews the certificate on its own,
	// cached in the state directory so a restart does not ask for a new one.
	manager := &autocert.Manager{
		Cache:      autocert.DirCache(filepath.Join(dir, "acme")),
		Prompt:     autocert.AcceptTOS,
		HostPolicy: autocert.HostWhitelist(hostsFor(domain, internName, apiName)...),
	}
	go listenTLS(":443", webMux, manager)
	// Port 80 answers the ACME challenge first, then sends anyone who came by
	// the name up to the encrypted site. Anyone who came by the bare IP is
	// served in place: there can be no certificate for an address, and the
	// site answered on that address long before it had a name.
	listen(":80", manager.HTTPHandler(upgradeByName(domain, webMux, apiName)))
}

func newLegacyMux() http.Handler {
	mux := http.NewServeMux()
	public := newIPLimiter(600, 120, 100_000)
	telemetry := newIPLimiter(120, 30, 100_000)
	mux.Handle("/v1/heartbeat", public.wrap(method(http.MethodPost, http.HandlerFunc(handleHeartbeat))))
	mux.Handle("/v1/query", public.wrap(method(http.MethodPost, http.HandlerFunc(handleQuery))))
	// Every role with its colour, so the mod can draw roles it has never heard of.
	mux.Handle("/v1/roles", public.wrap(method(http.MethodGet, http.HandlerFunc(handleRoles))))
	mux.Handle("/v1/launcher", telemetry.wrap(method(http.MethodPost, http.HandlerFunc(handleLauncher))))
	// Each change of loadout costs a round trip to Mojang, so it gets a
	// tighter budget than the presence calls a mod makes every few seconds.
	wardrobe := newIPLimiter(30, 10, 100_000)
	mux.Handle("/v1/cosmetics/challenge", wardrobe.wrap(method(http.MethodPost, http.HandlerFunc(handleCosmeticsChallenge))))
	mux.Handle("/v1/cosmetics/set", wardrobe.wrap(method(http.MethodPost, http.HandlerFunc(handleCosmeticsSet))))
	return securityHeaders(publicCORS(mux))
}

func newWebMux() http.Handler {
	mux := http.NewServeMux()
	public := newIPLimiter(600, 120, 100_000)
	mux.Handle("/v1/stats", publicCORSGet(public.wrap(method(http.MethodGet, http.HandlerFunc(handleStats)))))
	mux.Handle("/v1/ranks", publicCORSGet(public.wrap(method(http.MethodGet, http.HandlerFunc(handleRanks)))))
	mux.Handle("/v1/roles", publicCORSGet(public.wrap(method(http.MethodGet, http.HandlerFunc(handleRoles)))))
	// The mod's calls over HTTPS too: new MangoConfig versions talk to
	// https://stats.mangoclient.com and fall back to the old port only when
	// that fails. (No CORS: no web page calls these.)
	mod := newIPLimiter(600, 120, 100_000)
	mux.Handle("/v1/heartbeat", mod.wrap(method(http.MethodPost, http.HandlerFunc(handleHeartbeat))))
	mux.Handle("/v1/query", mod.wrap(method(http.MethodPost, http.HandlerFunc(handleQuery))))
	wardrobe := newIPLimiter(30, 10, 100_000)
	mux.Handle("/v1/cosmetics/challenge", wardrobe.wrap(method(http.MethodPost, http.HandlerFunc(handleCosmeticsChallenge))))
	mux.Handle("/v1/cosmetics/set", wardrobe.wrap(method(http.MethodPost, http.HandlerFunc(handleCosmeticsSet))))
	mux.Handle("/v1/", http.NotFoundHandler())
	mux.Handle("/admin", http.HandlerFunc(redirectToIntern))
	mux.Handle("/admin/", http.HandlerFunc(redirectToIntern))
	mux.Handle("/", methods([]string{http.MethodGet, http.MethodHead}, http.HandlerFunc(handleSite)))
	return securityHeaders(mux)
}

// newAPIMux is api.mangoclient.com: every /v1 call of the launcher and the
// mod over HTTPS, and nothing else (no website, no panel).
func newAPIMux() http.Handler {
	mux := http.NewServeMux()
	public := newIPLimiter(600, 120, 100_000)
	telemetry := newIPLimiter(120, 30, 100_000)
	wardrobe := newIPLimiter(30, 10, 100_000)
	mux.Handle("/v1/launcher", telemetry.wrap(method(http.MethodPost, http.HandlerFunc(handleLauncher))))
	mux.Handle("/v1/heartbeat", public.wrap(method(http.MethodPost, http.HandlerFunc(handleHeartbeat))))
	mux.Handle("/v1/query", public.wrap(method(http.MethodPost, http.HandlerFunc(handleQuery))))
	mux.Handle("/v1/stats", publicCORSGet(public.wrap(method(http.MethodGet, http.HandlerFunc(handleStats)))))
	mux.Handle("/v1/ranks", publicCORSGet(public.wrap(method(http.MethodGet, http.HandlerFunc(handleRanks)))))
	mux.Handle("/v1/roles", publicCORSGet(public.wrap(method(http.MethodGet, http.HandlerFunc(handleRoles)))))
	mux.Handle("/v1/cosmetics/challenge", wardrobe.wrap(method(http.MethodPost, http.HandlerFunc(handleCosmeticsChallenge))))
	mux.Handle("/v1/cosmetics/set", wardrobe.wrap(method(http.MethodPost, http.HandlerFunc(handleCosmeticsSet))))
	mux.Handle("/", http.NotFoundHandler())
	return securityHeaders(mux)
}

func upgradeByName(domain string, plain http.Handler, also ...string) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		host := r.Host
		if i := strings.IndexByte(host, ':'); i >= 0 {
			host = host[:i]
		}
		named := strings.EqualFold(host, domain) || strings.EqualFold(host, "www."+domain)
		for _, a := range also {
			named = named || (a != "" && strings.EqualFold(host, a))
		}
		if !named {
			plain.ServeHTTP(w, r)
			return
		}
		http.Redirect(w, r, "https://"+host+r.URL.RequestURI(), http.StatusMovedPermanently)
	})
}

func listenTLS(addr string, handler http.Handler, manager *autocert.Manager) {
	server := &http.Server{
		Addr:              addr,
		Handler:           handler,
		TLSConfig:         manager.TLSConfig(),
		ReadHeaderTimeout: 10 * time.Second,
		ReadTimeout:       20 * time.Second,
		WriteTimeout:      20 * time.Second,
		IdleTimeout:       90 * time.Second,
	}
	log.Printf("listening on %s (tls)", addr)
	log.Printf("%s: %v", addr, server.ListenAndServeTLS("", ""))
}

func listen(addr string, handler http.Handler) {
	server := &http.Server{
		Addr:              addr,
		Handler:           handler,
		ReadHeaderTimeout: 10 * time.Second,
		ReadTimeout:       20 * time.Second,
		WriteTimeout:      20 * time.Second,
		IdleTimeout:       90 * time.Second,
	}
	log.Printf("listening on %s", addr)
	err := server.ListenAndServe()
	log.Printf("%s: %v", addr, err)
	// Port 80 may be taken or forbidden; the API on 8880 still has to live.
	if addr == ":80" {
		select {}
	}
	os.Exit(1)
}

// --- the mod ----------------------------------------------------------------

func handleHeartbeat(w http.ResponseWriter, r *http.Request) {
	// Everything past the uuid arrived with MangoConfig 1.10.1; older mods
	// send the uuid alone and still decode fine.
	var body struct {
		UUID   string `json:"uuid"`
		Name   string `json:"name"`
		MC     string `json:"mc"`
		Mod    string `json:"mod"`
		Server string `json:"server"`
		Nonce  string `json:"nonce"`
	}
	if !readJSON(w, r, &body) {
		return
	}
	store.Beat(body.UUID, BeatInfo{Name: body.Name, MC: body.MC, Mod: body.Mod, Server: body.Server})
	answer := map[string]any{"ok": true, "rank": ranks.Of(body.UUID)}
	// Your own loadout, so a fresh install picks up what you wore before.
	if loadout, ok := cosmetics.Of(body.UUID); ok {
		answer["cosmetics"] = loadout
	}
	answer["uuid"] = normaliseUUID(body.UUID) // the rank is for this account, and the signature says so
	writeSigned(w, answer, cleanNonce(body.Nonce))
}

func handleQuery(w http.ResponseWriter, r *http.Request) {
	var body struct {
		UUIDs []string `json:"uuids"`
		Nonce string   `json:"nonce"`
	}
	if !readJSON(w, r, &body) {
		return
	}
	if len(body.UUIDs) > 512 {
		body.UUIDs = body.UUIDs[:512]
	}
	online := store.Online(body.UUIDs)
	// "online" is what mods before 1.8.0 read; "ranks" and "cosmetics" are
	// additive, so an old mod keeps working and a new one gets the extras.
	// Cosmetics only for those on MangoClient right now: someone who left it
	// is not wearing them any more.
	writeSigned(w, map[string]any{"online": online, "ranks": ranks.Lookup(body.UUIDs), "cosmetics": cosmetics.Lookup(online)}, cleanNonce(body.Nonce))
}

// --- the launcher -----------------------------------------------------------

func handleLauncher(w http.ResponseWriter, r *http.Request) {
	var body struct {
		ID      string `json:"id"`
		Version string `json:"version"`
		OS      string `json:"os"`
	}
	if !readJSON(w, r, &body) {
		return
	}
	store.LauncherBeat(body.ID, clip(body.Version, 24), clip(body.OS, 16))
	writeJSON(w, map[string]any{"ok": true})
}

// --- the website ------------------------------------------------------------

func handleStats(w http.ResponseWriter, r *http.Request) {
	writeJSON(w, store.Stats())
}

func handleRoles(w http.ResponseWriter, r *http.Request) {
	type slim struct {
		ID    string `json:"id"`
		Color string `json:"color"`
		Label string `json:"label"`
		Mango string `json:"mango"`
	}
	out := []slim{}
	for _, x := range roleList() {
		out = append(out, slim{x.ID, x.Color, x.Label, x.Mango})
	}
	writeSigned(w, map[string]any{"roles": out}, cleanNonce(r.URL.Query().Get("nonce")))
}

func handleRanks(w http.ResponseWriter, r *http.Request) {
	writeJSON(w, map[string]any{"ranks": ranks.All(), "order": rankOrderNow(), "labels": rankLabelsNow(), "roles": roleList()})
}

func handleAdminRanks(w http.ResponseWriter, r *http.Request) {
	if r.Method == http.MethodGet {
		handleRanks(w, r)
		return
	}
	var body struct {
		Action string `json:"action"`
		Rank   string `json:"rank"`
		Name   string `json:"name"`
		UUID   string `json:"uuid"`
	}
	if !readJSON(w, r, &body) {
		return
	}
	switch body.Action {
	case "add":
		member, err := ranks.Add(body.Rank, body.Name)
		if err != nil {
			fail(w, http.StatusBadRequest, err.Error())
			return
		}
		writeJSON(w, map[string]any{"ok": true, "member": member})
	case "remove":
		if err := ranks.Remove(body.Rank, body.UUID); err != nil {
			fail(w, http.StatusBadRequest, err.Error())
			return
		}
		writeJSON(w, map[string]any{"ok": true})
	default:
		fail(w, http.StatusBadRequest, "unknown action")
	}
}

// handleSite: the public host forwards to the website's stats page and keeps
// the rank mangos. The team panel lives on its own host.
func handleSite(w http.ResponseWriter, r *http.Request) {
	path := strings.TrimPrefix(r.URL.Path, "/")
	switch path {
	case "", "index.html":
		// The stats page moved to the website; this host keeps the API.
		lang := "en"
		if strings.HasPrefix(strings.ToLower(r.Header.Get("Accept-Language")), "de") {
			lang = "de"
		}
		http.Redirect(w, r, "https://mangoclient.com/"+lang+"/stats/", http.StatusFound)
		return
	case "icon.png", "mango-owner.png", "mango-engineer.png", "mango-support.png", "mango-mangoplus.png", "mango-member.png":
		serveEmbedded(w, r, path)
	default:
		http.NotFound(w, r)
	}
}

func serveEmbedded(w http.ResponseWriter, r *http.Request, path string) {
	sub, _ := fs.Sub(webFiles, "web")
	data, err := fs.ReadFile(sub, path)
	if err != nil {
		http.NotFound(w, r)
		return
	}
	switch {
	case strings.HasSuffix(path, ".html"):
		w.Header().Set("Content-Type", "text/html; charset=utf-8")
	case strings.HasSuffix(path, ".css"):
		w.Header().Set("Content-Type", "text/css; charset=utf-8")
	case strings.HasSuffix(path, ".js"):
		w.Header().Set("Content-Type", "text/javascript; charset=utf-8")
	case strings.HasSuffix(path, ".png"):
		w.Header().Set("Content-Type", "image/png")
	case strings.HasSuffix(path, ".svg"):
		w.Header().Set("Content-Type", "image/svg+xml")
	case strings.HasSuffix(path, ".webp"):
		w.Header().Set("Content-Type", "image/webp")
	case strings.HasSuffix(path, ".woff2"):
		w.Header().Set("Content-Type", "font/woff2")
	}
	if w.Header().Get("Cache-Control") == "" {
		w.Header().Set("Cache-Control", "no-cache")
	}
	_, _ = w.Write(data)
}

// The old /admin page moved to the team panel's own host.
func redirectToIntern(w http.ResponseWriter, r *http.Request) {
	if host, dev := internHost(); host != "" {
		scheme := "https://"
		if dev {
			scheme = "http://"
		}
		http.Redirect(w, r, scheme+host+"/", http.StatusMovedPermanently)
		return
	}
	http.NotFound(w, r)
}

// byHost sends the team panel's host to the panel and everything else to the
// public site, so the panel's API never answers on the public name.
func byHost(internHostName string, panel, site http.Handler) http.Handler {
	names := []string{internHostName}
	if rest, ok := strings.CutPrefix(internHostName, "localhost:"); ok { // a laptop test: both spellings of this machine
		names = append(names, "127.0.0.1:"+rest)
	}
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		matched := false
		for _, n := range names {
			matched = matched || strings.EqualFold(r.Host, n)
		}
		if panel != nil && matched {
			panel.ServeHTTP(w, r)
			return
		}
		site.ServeHTTP(w, r)
	})
}

func randomToken() string {
	buf := make([]byte, 32)
	_, _ = rand.Read(buf)
	return hex.EncodeToString(buf)
}

// --- plumbing ---------------------------------------------------------------

func readJSON(w http.ResponseWriter, r *http.Request, into any) bool {
	r.Body = http.MaxBytesReader(w, r.Body, 64<<10)
	decoder := json.NewDecoder(r.Body)
	decoder.DisallowUnknownFields()
	if err := decoder.Decode(into); err != nil {
		fail(w, http.StatusBadRequest, "bad json")
		return false
	}
	if err := decoder.Decode(&struct{}{}); err != io.EOF {
		fail(w, http.StatusBadRequest, "one json value only")
		return false
	}
	return true
}

func writeJSON(w http.ResponseWriter, value any) {
	w.Header().Set("Content-Type", "application/json")
	_ = json.NewEncoder(w).Encode(value)
}

func fail(w http.ResponseWriter, status int, message string) {
	w.Header().Set("Content-Type", "application/json")
	w.WriteHeader(status)
	_ = json.NewEncoder(w).Encode(map[string]any{"error": message})
}

func clip(s string, n int) string {
	s = strings.TrimSpace(s)
	if len(s) > n {
		return s[:n]
	}
	return s
}

func clientIP(r *http.Request) string {
	host, _, err := net.SplitHostPort(r.RemoteAddr)
	if err != nil {
		return r.RemoteAddr
	}
	return host
}

func method(want string, next http.Handler) http.Handler { return methods([]string{want}, next) }

func methods(allowed []string, next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		for _, candidate := range allowed {
			if r.Method == candidate {
				next.ServeHTTP(w, r)
				return
			}
		}
		w.Header().Set("Allow", strings.Join(allowed, ", "))
		fail(w, http.StatusMethodNotAllowed, "method not allowed")
	})
}

func sameOrigin(r *http.Request) bool {
	origin := r.Header.Get("Origin")
	if origin == "" {
		return false
	}
	want := "https://" + r.Host
	return subtle.ConstantTimeCompare([]byte(strings.ToLower(origin)), []byte(strings.ToLower(want))) == 1
}

func securityHeaders(next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		w.Header().Set("Content-Security-Policy", "default-src 'self'; img-src 'self' data: https://mc-heads.net; script-src 'self'; style-src 'self'; object-src 'none'; frame-ancestors 'none'; base-uri 'none'")
		w.Header().Set("X-Content-Type-Options", "nosniff")
		w.Header().Set("X-Frame-Options", "DENY")
		w.Header().Set("Referrer-Policy", "no-referrer")
		w.Header().Set("Permissions-Policy", "camera=(), microphone=(), geolocation=()")
		if r.TLS != nil {
			w.Header().Set("Strict-Transport-Security", "max-age=31536000; includeSubDomains")
		}
		next.ServeHTTP(w, r)
	})
}

func publicCORS(next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		w.Header().Set("Access-Control-Allow-Origin", "*")
		w.Header().Set("Access-Control-Allow-Headers", "Content-Type")
		w.Header().Set("Access-Control-Allow-Methods", "POST, OPTIONS")
		if r.Method == http.MethodOptions {
			w.WriteHeader(http.StatusNoContent)
			return
		}
		next.ServeHTTP(w, r)
	})
}

func publicCORSGet(next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		w.Header().Set("Access-Control-Allow-Origin", "*")
		w.Header().Set("Access-Control-Allow-Methods", "GET, OPTIONS")
		if r.Method == http.MethodOptions {
			w.WriteHeader(http.StatusNoContent)
			return
		}
		next.ServeHTTP(w, r)
	})
}

type rateRecord struct {
	tokens     float64
	last, seen time.Time
}
type ipLimiter struct {
	mu          sync.Mutex
	rate, burst float64
	cap         int
	entries     map[string]*rateRecord
}

func newIPLimiter(perMinute, burst, cap int) *ipLimiter {
	return &ipLimiter{rate: float64(perMinute) / 60, burst: float64(burst), cap: cap, entries: map[string]*rateRecord{}}
}

func (l *ipLimiter) allow(ip string, now time.Time) bool {
	l.mu.Lock()
	defer l.mu.Unlock()
	rec := l.entries[ip]
	if rec == nil {
		if len(l.entries) >= l.cap {
			for key, old := range l.entries {
				if now.Sub(old.seen) > 10*time.Minute {
					delete(l.entries, key)
				}
			}
			if len(l.entries) >= l.cap {
				return false
			}
		}
		rec = &rateRecord{tokens: l.burst, last: now}
		l.entries[ip] = rec
	}
	rec.tokens = min(l.burst, rec.tokens+now.Sub(rec.last).Seconds()*l.rate)
	rec.last, rec.seen = now, now
	if rec.tokens < 1 {
		return false
	}
	rec.tokens--
	return true
}

func (l *ipLimiter) wrap(next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		if !l.allow(clientIP(r), time.Now()) {
			fail(w, http.StatusTooManyRequests, "rate limit exceeded")
			return
		}
		next.ServeHTTP(w, r)
	})
}

func hostsFor(domain string, more ...string) []string {
	hosts := []string{domain, "www." + domain}
	for _, h := range more {
		if h != "" && !strings.Contains(h, ":") {
			hosts = append(hosts, h)
		}
	}
	return hosts
}
