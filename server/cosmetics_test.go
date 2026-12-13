package main

import (
	"encoding/json"
	"fmt"
	"net/http"
	"testing"
)

const testUUID = "0123456789abcdef0123456789abcdef"

func challengeFor(t *testing.T, legacy http.Handler, uuid string) string {
	t.Helper()
	w := request(legacy, http.MethodPost, "/v1/cosmetics/challenge", `{"uuid":"`+uuid+`"}`, false)
	if w.Code != http.StatusOK {
		t.Fatalf("challenge status = %d %s", w.Code, w.Body.String())
	}
	var body struct{ ServerID string }
	_ = json.Unmarshal(w.Body.Bytes(), &body)
	if len(body.ServerID) != 40 {
		t.Fatalf("server id = %q", body.ServerID)
	}
	return body.ServerID
}

func setBody(uuid, serverID, cape, wings, hat string) string {
	return fmt.Sprintf(`{"uuid":%q,"name":"Mango","serverId":%q,"cape":%q,"wings":%q,"hat":%q}`, uuid, serverID, cape, wings, hat)
}

func TestCosmeticsNeedMojangProof(t *testing.T) {
	legacy, _ := setupHandlers(t, "secret")
	joined := map[string]string{} // serverId -> uuid Mojang would confirm
	hasJoined = func(name, serverID string) (string, error) { return joined[serverID], nil }

	// Mojang has not seen this account join: refused, and the challenge is spent.
	id := challengeFor(t, legacy, testUUID)
	if got := request(legacy, http.MethodPost, "/v1/cosmetics/set", setBody(testUUID, id, "mango", "", ""), false).Code; got != http.StatusUnauthorized {
		t.Fatalf("unproven status = %d", got)
	}
	joined[id] = testUUID
	if got := request(legacy, http.MethodPost, "/v1/cosmetics/set", setBody(testUUID, id, "mango", "", ""), false).Code; got != http.StatusUnauthorized {
		t.Fatalf("reused challenge status = %d", got)
	}

	// Someone else's proof does not count for this uuid.
	id = challengeFor(t, legacy, testUUID)
	joined[id] = "ffffffffffffffffffffffffffffffff"
	if got := request(legacy, http.MethodPost, "/v1/cosmetics/set", setBody(testUUID, id, "mango", "", ""), false).Code; got != http.StatusUnauthorized {
		t.Fatalf("wrong account status = %d", got)
	}

	id = challengeFor(t, legacy, testUUID)
	joined[id] = testUUID
	if w := request(legacy, http.MethodPost, "/v1/cosmetics/set", setBody(testUUID, id, "mango", "angel", "crown"), false); w.Code != http.StatusOK {
		t.Fatalf("proven status = %d %s", w.Code, w.Body.String())
	}
	if l, ok := cosmetics.Of(testUUID); !ok || l.Cape != "mango" || l.Wings != "angel" || l.Hat != "crown" {
		t.Fatalf("stored loadout = %+v %v", l, ok)
	}
}

func TestCosmeticsRejectUnknownAndRankedItems(t *testing.T) {
	legacy, _ := setupHandlers(t, "secret")
	hasJoined = func(name, serverID string) (string, error) { return testUUID, nil }
	for _, c := range [][3]string{{"nope", "", ""}, {"", "nope", ""}, {"", "", "nope"}, {"staff", "", ""}, {"plus", "", ""}} {
		id := challengeFor(t, legacy, testUUID)
		if got := request(legacy, http.MethodPost, "/v1/cosmetics/set", setBody(testUUID, id, c[0], c[1], c[2]), false).Code; got != http.StatusForbidden {
			t.Fatalf("%v status = %d", c, got)
		}
	}
	if !allowed("cape", "staff", "owner") || !allowed("cape", "plus", "mangoplus") || allowed("cape", "staff", "mangoplus") {
		t.Fatal("rank gates are wrong")
	}
}

func TestQueryCarriesLoadoutsOfOnlinePlayersOnly(t *testing.T) {
	legacy, _ := setupHandlers(t, "secret")
	other := "ffffffffffffffffffffffffffffffff"
	cosmetics.Set(testUUID, Loadout{Hat: "halo"})
	cosmetics.Set(other, Loadout{Cape: "ocean"})
	request(legacy, http.MethodPost, "/v1/heartbeat", `{"uuid":"`+testUUID+`"}`, false)

	w := request(legacy, http.MethodPost, "/v1/query", `{"uuids":["`+testUUID+`","`+other+`"]}`, false)
	var body struct {
		Cosmetics map[string]Loadout `json:"cosmetics"`
	}
	_ = json.Unmarshal(w.Body.Bytes(), &body)
	if len(body.Cosmetics) != 1 || body.Cosmetics[testUUID].Hat != "halo" {
		t.Fatalf("query cosmetics = %+v", body.Cosmetics)
	}

	// Clearing every slot forgets the player.
	cosmetics.Set(testUUID, Loadout{})
	if _, ok := cosmetics.Of(testUUID); ok {
		t.Fatal("empty loadout was kept")
	}
}
