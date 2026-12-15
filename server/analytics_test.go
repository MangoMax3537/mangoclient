package main

import (
	"encoding/json"
	"os"
	"path/filepath"
	"testing"
	"time"
)

func TestDevBuildsNeverCount(t *testing.T) {
	st := NewStore(t.TempDir())
	st.LauncherBeat("aaaaaaaa-dev-run", "2.0.0-dev", "linux")
	st.LauncherBeat("bbbbbbbb-no-ver", "", "linux")
	if got := st.Stats(); got.LaunchersOpen != 0 || len(st.installs) != 0 {
		t.Fatalf("dev beats were stored: %+v", got)
	}
}

func TestAnInstallCountsFromItsSecondDay(t *testing.T) {
	st := NewStore(t.TempDir())
	st.LauncherBeat("cccccccc-real-01", "2.4.2", "win32")
	s := st.Stats()
	if s.LaunchersOpen != 1 || s.Installs != 0 || s.ActiveMonth != 0 {
		t.Fatalf("first day: %+v", s)
	}
	// the next day
	st.mu.Lock()
	rec := st.installs["cccccccc-real-01"]
	rec.LastDay = dayOf(time.Now().AddDate(0, 0, -1))
	st.mu.Unlock()
	st.LauncherBeat("cccccccc-real-01", "2.4.2", "win32")
	s = st.Stats()
	if s.Installs != 1 || s.ActiveMonth != 1 || s.ByOS["win32"] != 1 || s.ByVersion["2.4.2"] != 1 {
		t.Fatalf("second day: %+v", s)
	}
	var n int
	_ = st.db.QueryRow(`SELECT COUNT(*) FROM install_days WHERE id = ?`, "cccccccc-real-01").Scan(&n)
	if n != 1 { // the faked "yesterday" was never written; today is
		t.Fatalf("day rows = %d", n)
	}
}

func TestCleanupDropsDevInstallsAndKeepsABackup(t *testing.T) {
	dir := t.TempDir()
	day := 24 * time.Hour
	now := time.Now()
	old := map[string]*Install{
		"dev00000-0000": {First: now.Add(-30 * day), Last: now.Add(-30 * day), Version: "2.0.0-dev", OS: "linux"},
		"once0000-0000": {First: now.Add(-3 * day), Last: now.Add(-3*day + time.Minute), Version: "2.4.1", OS: "win32"},
		"kept0000-0000": {First: now.Add(-9 * day), Last: now.Add(-1 * day), Version: "2.4.2", OS: "darwin"},
	}
	data, _ := json.Marshal(old)
	_ = os.WriteFile(filepath.Join(dir, "installs.json"), data, 0o600)
	st := NewStore(dir)
	if _, ok := st.installs["dev00000-0000"]; ok {
		t.Fatal("dev install kept")
	}
	if _, err := os.Stat(filepath.Join(dir, "installs.json.before-cleanup")); err != nil {
		t.Fatal("no backup of the old list")
	}
	s := st.Stats()
	if s.Installs != 1 || s.ByOS["darwin"] != 1 || s.ByOS["linux"] != 0 {
		t.Fatalf("stats after cleanup: %+v", s)
	}
	days, cohorts := st.Activity(30)
	if len(days) != 30 || days[29].Day != dayOf(time.Now()) {
		t.Fatalf("days = %d, last %s", len(days), days[len(days)-1].Day)
	}
	var month int
	for _, d := range days {
		if d.Month > month {
			month = d.Month
		}
	}
	if month != 2 { // once and kept, seeded from their first and last day
		t.Fatalf("month peak = %d", month)
	}
	if len(cohorts) != 12 {
		t.Fatalf("cohorts = %d", len(cohorts))
	}
}
