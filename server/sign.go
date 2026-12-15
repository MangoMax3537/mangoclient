package main

import (
	"crypto/ed25519"
	"crypto/rand"
	"encoding/base64"
	"encoding/json"
	"errors"
	"log"
	"net/http"
	"os"
	"path/filepath"
	"strconv"
	"time"
)

/*
Signed answers.

Ranks, role colours and cosmetics decide what every MangoConfig draws over
other players. So the answers that carry them are signed with an Ed25519 key
that never leaves this server; the official mod carries the public key and
draws nothing from an answer whose signature does not check out. Whoever sits
in between (an open Wi-Fi, a fork pointing the mod at its own server) cannot
make a valid answer without this key.

What is signed is the exact body sent: the signature goes in the header
X-Mango-Sig (base64), the key id in X-Mango-Key. Inside the body, "ts" (unix
seconds) and the "nonce" the mod sent with its request (echoed back) stop an
old answer from being replayed: the mod accepts an answer only with its own
nonce, or, for the requests that have none, a fresh "ts".

The key: MANGO_SIGNING_KEY (base64 of the 32-byte seed) or, if unset,
signing.key in the state directory, made on first start (0600). The public
key is printed with `mango-presence pubkey`.
*/

type signer struct {
	priv ed25519.PrivateKey
	id   string // first 8 bytes of the public key, hex-ish for the header
}

var answers *signer

func loadSigner(dir string) (*signer, error) {
	var seed []byte
	if env := os.Getenv("MANGO_SIGNING_KEY"); env != "" {
		b, err := base64.StdEncoding.DecodeString(env)
		if err != nil || len(b) != ed25519.SeedSize {
			return nil, errors.New("MANGO_SIGNING_KEY must be base64 of 32 bytes")
		}
		seed = b
	} else {
		path := filepath.Join(dir, "signing.key")
		if b, err := os.ReadFile(path); err == nil {
			seed, err = base64.StdEncoding.DecodeString(string(b))
			if err != nil || len(seed) != ed25519.SeedSize {
				return nil, errors.New("signing.key is damaged")
			}
		} else {
			seed = make([]byte, ed25519.SeedSize)
			if _, err := rand.Read(seed); err != nil {
				return nil, err
			}
			if err := os.WriteFile(path, []byte(base64.StdEncoding.EncodeToString(seed)), 0o600); err != nil {
				return nil, err
			}
			log.Print("signing: new key made in signing.key - put its public key into MangoConfig (mango-presence pubkey)")
		}
	}
	priv := ed25519.NewKeyFromSeed(seed)
	pub := priv.Public().(ed25519.PublicKey)
	return &signer{priv: priv, id: base64.RawURLEncoding.EncodeToString(pub[:6])}, nil
}

func (s *signer) publicKey() string {
	return base64.StdEncoding.EncodeToString(s.priv.Public().(ed25519.PublicKey))
}

// writeSigned sends value as JSON with "ts" (and the request's nonce) added,
// signed over the exact bytes sent.
func writeSigned(w http.ResponseWriter, value map[string]any, nonce string) {
	value["ts"] = time.Now().Unix()
	if nonce != "" {
		value["nonce"] = nonce
	}
	body, err := json.Marshal(value)
	if err != nil {
		fail(w, http.StatusInternalServerError, "could not encode")
		return
	}
	w.Header().Set("Content-Type", "application/json")
	if answers != nil {
		w.Header().Set("X-Mango-Sig", base64.StdEncoding.EncodeToString(ed25519.Sign(answers.priv, body)))
		w.Header().Set("X-Mango-Key", answers.id)
	}
	w.Header().Set("Content-Length", strconv.Itoa(len(body)))
	_, _ = w.Write(body)
}

// cleanNonce keeps a mod's nonce only if it looks like one (no smuggling of
// other fields through it).
func cleanNonce(n string) string {
	if len(n) < 16 || len(n) > 64 {
		return ""
	}
	for _, c := range n {
		if !(c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9' || c == '-' || c == '_') {
			return ""
		}
	}
	return n
}
