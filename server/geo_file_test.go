package main

import (
	"os"
	"testing"
)

// Runs only when a real DB-IP file is given (MANGO_GEOIP_DB): checks it reads.
func TestRealCountryFile(t *testing.T) {
	if os.Getenv("MANGO_GEOIP_DB") == "" {
		t.Skip("no MANGO_GEOIP_DB")
	}
	g := &geoIP{}
	g.open(t.TempDir())
	for ip, want := range map[string]string{"8.8.8.8": "US", "88.198.0.1": "DE", "192.168.0.23": "", "127.0.0.1": ""} {
		if got := g.country(ip); got != want {
			t.Fatalf("%s = %q, want %q", ip, got, want)
		}
	}
}
