package gg.mangoclient.mangoconfig;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/**
 * Which presence-server answers we believe.
 *
 * The server signs every heartbeat, query and roles answer with an Ed25519 key
 * that never leaves it (header X-Mango-Sig, over the exact body bytes). Its
 * public half ships inside the jar in assets/mangoconfig/trust.txt. An answer
 * counts only when the signature checks out with one of those keys, it echoes
 * the nonce we just sent, it carries a numeric ts, and (heartbeat) it is
 * about our own account. The fresh nonce is what proves the answer is new, so
 * ts is never compared with the local clock: a player whose system clock is
 * wrong must not lose every rank. Anything else is treated as if
 * the server had said nothing: a forged or replayed answer cannot hand anyone
 * a rank, a cosmetic or a mango.
 *
 * Plain JDK and Gson only, so the self-check can run it without a game.
 */
public final class PresenceTrust {
	/** DER prefix of an X.509 SubjectPublicKeyInfo for a raw 32-byte Ed25519 key. */
	private static final byte[] ED25519_SPKI_PREFIX = {
		0x30, 0x2a, 0x30, 0x05, 0x06, 0x03, 0x2b, 0x65, 0x70, 0x03, 0x21, 0x00
	};

	private static final SecureRandom RANDOM = new SecureRandom();

	private final List<PublicKey> keys;

	PresenceTrust(List<PublicKey> keys) {
		this.keys = List.copyOf(keys);
	}

	/** Why an answer was not believed. */
	public static final class Untrusted extends Exception {
		Untrusted(String reason) {
			super(reason, null, false, false);
		}
	}

	/**
	 * The keys bundled in the jar plus, for local testing, the one in the
	 * system property mangoconfig.trustKey. That property is set on this
	 * player's own JVM, so it can only change what this one player sees.
	 * Unreadable lines are skipped (and listed in {@code problems}).
	 */
	static PresenceTrust load(List<String> problems) {
		List<PublicKey> keys = new ArrayList<>();
		try (InputStream in = resource()) {
			if (in != null) {
				BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
				String line;
				while ((line = reader.readLine()) != null) {
					line = line.trim();
					if (line.isEmpty() || line.startsWith("#")) continue;
					try {
						keys.add(key(line));
					} catch (Exception e) {
						problems.add("bad key in trust.txt: " + e.getMessage());
					}
				}
			}
		} catch (Exception e) {
			problems.add("trust.txt unreadable: " + e.getMessage());
		}
		String extra = System.getProperty("mangoconfig.trustKey", "").trim();
		if (!extra.isEmpty()) {
			try {
				keys.add(key(extra));
			} catch (Exception e) {
				problems.add("bad mangoconfig.trustKey: " + e.getMessage());
			}
		}
		return new PresenceTrust(keys);
	}

	private static InputStream resource() {
		String path = "assets/mangoconfig/trust.txt";
		InputStream in = PresenceTrust.class.getClassLoader().getResourceAsStream(path);
		if (in == null) in = PresenceTrust.class.getResourceAsStream("/" + path);
		return in;
	}

	/** A raw 32-byte Ed25519 public key, base64 (standard or url-safe). */
	static PublicKey key(String b64) throws Exception {
		String clean = b64.trim();
		byte[] raw = clean.indexOf('-') >= 0 || clean.indexOf('_') >= 0
			? Base64.getUrlDecoder().decode(clean)
			: Base64.getDecoder().decode(clean);
		if (raw.length != 32) throw new IllegalArgumentException("expected 32 bytes, got " + raw.length);
		byte[] spki = new byte[ED25519_SPKI_PREFIX.length + 32];
		System.arraycopy(ED25519_SPKI_PREFIX, 0, spki, 0, ED25519_SPKI_PREFIX.length);
		System.arraycopy(raw, 0, spki, ED25519_SPKI_PREFIX.length, 32);
		return KeyFactory.getInstance("Ed25519").generatePublic(new X509EncodedKeySpec(spki));
	}

	boolean hasKeys() {
		return !keys.isEmpty();
	}

	/** 24 url-safe characters from 18 random bytes. */
	static String nonce() {
		byte[] bytes = new byte[18];
		RANDOM.nextBytes(bytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

	/**
	 * The answer as JSON, but only if it is believable; see the class comment.
	 * {@code selfUuid} is the account a heartbeat answer must be about, or
	 * null for answers that are not about one account.
	 */
	JsonObject open(byte[] body, String sigB64, String nonce, String selfUuid) throws Untrusted {
		if (keys.isEmpty()) throw new Untrusted("no trusted key configured");
		if (body == null) throw new Untrusted("no body");
		if (sigB64 == null || sigB64.isBlank()) throw new Untrusted("unsigned answer");
		byte[] sig;
		try {
			sig = Base64.getDecoder().decode(sigB64.trim());
		} catch (IllegalArgumentException e) {
			throw new Untrusted("malformed signature");
		}
		if (!verified(body, sig)) throw new Untrusted("bad signature");

		JsonObject answer;
		try {
			JsonElement parsed = JsonParser.parseString(new String(body, StandardCharsets.UTF_8));
			if (!parsed.isJsonObject()) throw new Untrusted("not a JSON object");
			answer = parsed.getAsJsonObject();
		} catch (Untrusted e) {
			throw e;
		} catch (RuntimeException e) {
			throw new Untrusted("unparsable body");
		}

		JsonElement echoed = answer.get("nonce");
		if (echoed == null || !echoed.isJsonPrimitive() || !echoed.getAsString().equals(nonce)) {
			throw new Untrusted("nonce mismatch");
		}
		// Part of the signed body, so it must be there; freshness comes from the nonce, not from comparing it with our clock.
		JsonElement ts = answer.get("ts");
		if (ts == null || !ts.isJsonPrimitive() || !ts.getAsJsonPrimitive().isNumber()) throw new Untrusted("no ts");
		if (selfUuid != null) {
			JsonElement who = answer.get("uuid");
			String want = selfUuid.replace("-", "").toLowerCase(java.util.Locale.ROOT);
			String got = who == null || !who.isJsonPrimitive() ? "" : who.getAsString().replace("-", "").toLowerCase(java.util.Locale.ROOT);
			if (!want.equals(got)) throw new Untrusted("answer is for another account");
		}
		return answer;
	}

	private boolean verified(byte[] body, byte[] sig) {
		for (PublicKey key : keys) {
			try {
				Signature verifier = Signature.getInstance("Ed25519");
				verifier.initVerify(key);
				verifier.update(body);
				if (verifier.verify(sig)) return true;
			} catch (Exception ignored) {
				// A malformed signature for this key: try the next one.
			}
		}
		return false;
	}
}
