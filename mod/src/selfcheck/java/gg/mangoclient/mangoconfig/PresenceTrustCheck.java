package gg.mangoclient.mangoconfig;

import com.google.gson.JsonObject;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.Signature;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;

/**
 * Self-check for {@link PresenceTrust}, run by `gradle check` (task trustCheck):
 * signs answers with a fresh JDK Ed25519 key and checks which ones are believed.
 * Exits non-zero on the first failure. No game, no network.
 */
public final class PresenceTrustCheck {
	private static int failures = 0;

	public static void main(String[] args) throws Exception {
		KeyPair pair = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
		KeyPair other = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
		// The raw 32 bytes are the tail of the X.509 encoding, as `mango-presence pubkey` prints them.
		byte[] spki = pair.getPublic().getEncoded();
		String raw = Base64.getEncoder().encodeToString(Arrays.copyOfRange(spki, spki.length - 32, spki.length));
		PresenceTrust trust = new PresenceTrust(List.of(PresenceTrust.key(raw)));

		String nonce = PresenceTrust.nonce();
		check("nonce is 24 url-safe chars", nonce.matches("[A-Za-z0-9_-]{24}"));
		check("nonces differ", !nonce.equals(PresenceTrust.nonce()));

		long now = 1_800_000_000L;
		String self = "0f4e8a2c-1b3d-4e5f-8a9b-0c1d2e3f4a5b";
		String selfHex = self.replace("-", "");
		byte[] body = ("{\"rank\":\"owner\",\"uuid\":\"" + selfHex + "\",\"ts\":" + now + ",\"nonce\":\"" + nonce + "\"}")
			.getBytes(StandardCharsets.UTF_8);
		String sig = sign(pair.getPrivate(), body);

		JsonObject ok = trust.open(body, sig, nonce, self);
		check("valid heartbeat accepted", ok != null && "owner".equals(ok.get("rank").getAsString()));
		check("valid query accepted (no uuid rule)", trust.open(body, sig, nonce, null) != null);

		byte[] tampered = new String(body, StandardCharsets.UTF_8).replace("owner", "admin").getBytes(StandardCharsets.UTF_8);
		rejects("tampered body", trust, tampered, sig, nonce, self);
		byte[] spaced = (new String(body, StandardCharsets.UTF_8) + " ").getBytes(StandardCharsets.UTF_8);
		rejects("one extra byte", trust, spaced, sig, nonce, self);
		rejects("signed by another key", trust, body, sign(other.getPrivate(), body), nonce, self);
		rejects("no signature", trust, body, null, nonce, self);
		rejects("garbage signature", trust, body, "!!!", nonce, self);
		rejects("wrong nonce", trust, body, sig, PresenceTrust.nonce(), self);
		// The ts is years away from any real clock: with the right nonce that does not matter.
		byte[] oddClock = ("{\"uuid\":\"" + selfHex + "\",\"ts\":1,\"nonce\":\"" + nonce + "\"}").getBytes(StandardCharsets.UTF_8);
		check("a wrong clock does not matter when the nonce matches",
			trust.open(oddClock, sign(pair.getPrivate(), oddClock), nonce, self) != null);
		byte[] noTs = ("{\"uuid\":\"" + selfHex + "\",\"nonce\":\"" + nonce + "\"}").getBytes(StandardCharsets.UTF_8);
		rejects("missing ts", trust, noTs, sign(pair.getPrivate(), noTs), nonce, self);
		byte[] textTs = ("{\"uuid\":\"" + selfHex + "\",\"ts\":\"soon\",\"nonce\":\"" + nonce + "\"}").getBytes(StandardCharsets.UTF_8);
		rejects("non-numeric ts", trust, textTs, sign(pair.getPrivate(), textTs), nonce, self);
		rejects("heartbeat for another account", trust, body, sig, nonce, "11111111-2222-3333-4444-555555555555");
		rejects("no trusted key", new PresenceTrust(List.of()), body, sig, nonce, self);

		byte[] noNonce = ("{\"ts\":" + now + "}").getBytes(StandardCharsets.UTF_8);
		rejects("signed answer without nonce", trust, noNonce, sign(pair.getPrivate(), noNonce), nonce, null);

		boolean badKey;
		try {
			PresenceTrust.key(Base64.getEncoder().encodeToString(new byte[31]));
			badKey = false;
		} catch (Exception e) {
			badKey = true;
		}
		check("31-byte key refused", badKey);

		if (failures > 0) {
			System.err.println("PresenceTrustCheck: " + failures + " failure(s)");
			System.exit(1);
		}
		System.out.println("PresenceTrustCheck: all checks passed");
	}

	private static String sign(PrivateKey key, byte[] body) throws Exception {
		Signature signer = Signature.getInstance("Ed25519");
		signer.initSign(key);
		signer.update(body);
		return Base64.getEncoder().encodeToString(signer.sign());
	}

	private static void rejects(String what, PresenceTrust trust, byte[] body, String sig, String nonce, String self) {
		try {
			trust.open(body, sig, nonce, self);
			check(what + " rejected", false);
		} catch (PresenceTrust.Untrusted e) {
			check(what + " rejected (" + e.getMessage() + ")", true);
		}
	}

	private static void check(String what, boolean ok) {
		System.out.println((ok ? "ok   " : "FAIL ") + what);
		if (!ok) failures++;
	}
}
