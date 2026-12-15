package main

import (
	"crypto/ed25519"
	"encoding/base64"
	"encoding/json"
	"net/http"
	"os"
	"path/filepath"
	"strings"
	"testing"
	"time"
)

func TestAnswersAreSignedAndCarryTheNonce(t *testing.T) {
	legacy, _ := setupHandlers(t, "")
	dir := t.TempDir()
	k, err := loadSigner(dir)
	if err != nil {
		t.Fatal(err)
	}
	answers = k
	t.Cleanup(func() { answers = nil })
	pub, _ := base64.StdEncoding.DecodeString(k.publicKey())
	ranks.Put("support", Member{Name: "Helper", UUID: playerUUID, Added: time.Now()})

	w := request(legacy, http.MethodPost, "/v1/query", `{"uuids":["`+playerUUID+`"],"nonce":"abcdefghijklmnop1234"}`, false)
	sig, _ := base64.StdEncoding.DecodeString(w.Header().Get("X-Mango-Sig"))
	body := w.Body.Bytes()
	if !ed25519.Verify(pub, body, sig) {
		t.Fatal("signature does not verify")
	}
	var got map[string]any
	_ = json.Unmarshal(body, &got)
	if got["nonce"] != "abcdefghijklmnop1234" || got["ts"] == nil || !strings.Contains(string(body), `"support"`) {
		t.Fatalf("body = %s", body)
	}
	// one changed byte: no longer valid
	tampered := []byte(strings.Replace(string(body), "support", "owner!!", 1))
	if ed25519.Verify(pub, tampered, sig) {
		t.Fatal("a changed answer still verifies")
	}
	// a nonce that is not one is dropped, not echoed
	w = request(legacy, http.MethodPost, "/v1/query", `{"uuids":[],"nonce":"\",\"ranks\":{}"}`, false)
	if strings.Contains(w.Body.String(), `"nonce"`) {
		t.Fatalf("odd nonce echoed: %s", w.Body)
	}
	// the heartbeat answer names the account it is for
	w = request(legacy, http.MethodPost, "/v1/heartbeat", `{"uuid":"`+playerUUID+`","nonce":"abcdefghijklmnop5678"}`, false)
	sig, _ = base64.StdEncoding.DecodeString(w.Header().Get("X-Mango-Sig"))
	if !ed25519.Verify(pub, w.Body.Bytes(), sig) || !strings.Contains(w.Body.String(), `"uuid":"`+playerUUID+`"`) {
		t.Fatalf("heartbeat = %s", w.Body)
	}
	// the key stays across restarts and its file is private
	k2, _ := loadSigner(dir)
	if k2.publicKey() != k.publicKey() {
		t.Fatal("key changed on restart")
	}
	if st, _ := os.Stat(filepath.Join(dir, "signing.key")); st.Mode().Perm() != 0o600 {
		t.Fatalf("key file mode = %v", st.Mode().Perm())
	}
}
