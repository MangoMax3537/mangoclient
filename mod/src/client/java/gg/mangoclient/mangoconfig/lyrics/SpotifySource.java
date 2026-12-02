package gg.mangoclient.mangoconfig.lyrics;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The Spotify Web API, signed in with the player's own Spotify developer app
 * (Authorization Code with PKCE, so no client secret is ever needed).
 *
 * Signing in happens in the browser: a tiny page on 127.0.0.1 explains the two
 * minutes of setup, takes the Client ID, sends the player to Spotify and
 * catches the redirect. The refresh token is kept in its own file, not in
 * mangoconfig.json, so sharing a config never shares a login.
 */
public final class SpotifySource implements MusicSource {
	public static final int PORT = 43819;
	public static final String REDIRECT = "http://127.0.0.1:" + PORT + "/callback";
	private static final String SCOPES = "user-read-currently-playing user-read-playback-state";
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
	private final Path file = FabricLoader.getInstance().getConfigDir().resolve("mangoconfig-spotify.json");
	private final SecureRandom random = new SecureRandom();

	private volatile String clientId = "";
	private volatile String refreshToken = "";
	private volatile String accessToken = "";
	private volatile long accessExpires;

	private volatile Track current;
	private volatile String status = "Not signed in";
	private volatile boolean wanted;
	private volatile Thread poller;
	private volatile ServerSocket server;
	private volatile String pendingState;
	private volatile String pendingVerifier;

	public SpotifySource() {
		load();
	}

	public boolean signedIn() {
		return !refreshToken.isEmpty();
	}

	public boolean signingIn() {
		return server != null;
	}

	// --- polling -------------------------------------------------------------

	@Override
	public synchronized void start() {
		wanted = true;
		if (running()) return;
		Thread t = new Thread(this::loop, "MangoConfig Spotify");
		t.setDaemon(true);
		poller = t;
		t.start();
	}

	@Override
	public synchronized void stop() {
		wanted = false;
		Thread t = poller;
		poller = null;
		if (t != null) t.interrupt();
		current = null;
	}

	@Override
	public boolean running() {
		Thread t = poller;
		return t != null && t.isAlive();
	}

	private void loop() {
		long wait = 1500;
		while (wanted && poller == Thread.currentThread()) {
			try {
				if (!signedIn()) {
					current = null;
					if (!signingIn()) status = "Not signed in - switch on Spotify account to connect";
					wait = 2000;
				} else {
					wait = poll();
				}
				Thread.sleep(wait);
			} catch (InterruptedException e) {
				return;
			} catch (Exception e) {
				status = "Spotify error: " + e.getMessage();
				try {
					Thread.sleep(5000);
				} catch (InterruptedException ie) {
					return;
				}
			}
		}
	}

	/** One look at the player; returns how long to wait before the next. */
	private long poll() throws Exception {
		String token = token();
		if (token == null) return 5000;
		HttpRequest req = HttpRequest.newBuilder(URI.create("https://api.spotify.com/v1/me/player/currently-playing?additional_types=episode"))
			.header("Authorization", "Bearer " + token)
			.timeout(Duration.ofSeconds(8))
			.GET().build();
		long sentAt = System.currentTimeMillis();
		HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
		long rtt = System.currentTimeMillis() - sentAt;
		int code = res.statusCode();
		if (code == 204 || (code == 200 && res.body().isBlank())) {
			current = null;
			status = "Connected - nothing playing";
			return 3000;
		}
		if (code == 401) {
			accessToken = "";
			return 500;
		}
		if (code == 429) {
			long retry = res.headers().firstValue("Retry-After").map(Long::parseLong).orElse(10L);
			status = "Spotify asks us to slow down (" + retry + " s)";
			return Math.max(1, retry) * 1000;
		}
		if (code != 200) {
			status = "Spotify answered " + code;
			return 5000;
		}
		JsonObject o = JsonParser.parseString(res.body()).getAsJsonObject();
		JsonElement itemEl = o.get("item");
		if (itemEl == null || itemEl.isJsonNull()) {
			current = null;
			status = "Connected - nothing playing";
			return 3000;
		}
		JsonObject item = itemEl.getAsJsonObject();
		String id = str(item, "id");
		String title = str(item, "name");
		long duration = item.has("duration_ms") ? item.get("duration_ms").getAsLong() : 0;
		StringBuilder artists = new StringBuilder();
		String album = "";
		String art = null;
		if (item.has("artists")) {
			for (JsonElement a : item.getAsJsonArray("artists")) {
				if (!artists.isEmpty()) artists.append(", ");
				artists.append(str(a.getAsJsonObject(), "name"));
			}
		}
		if (item.has("album") && item.get("album").isJsonObject()) {
			JsonObject al = item.getAsJsonObject("album");
			album = str(al, "name");
			art = smallestImage(al);
		} else if (item.has("show") && item.get("show").isJsonObject()) {
			JsonObject show = item.getAsJsonObject("show");
			artists.append(str(show, "name"));
			art = smallestImage(show);
		}
		boolean playing = o.has("is_playing") && o.get("is_playing").getAsBoolean();
		long progress = o.has("progress_ms") && !o.get("progress_ms").isJsonNull() ? o.get("progress_ms").getAsLong() : 0;
		// progress_ms was true roughly half a round trip ago.
		if (playing) progress += rtt / 2;
		current = new Track(id.isEmpty() ? "sp:" + Lyric.key(artists.toString(), title) : "sp:" + id,
			title, artists.toString(), album, duration, progress, System.currentTimeMillis(), playing, art, "Spotify");
		status = "Connected - " + (playing ? "playing" : "paused");
		return playing ? 1500 : 3000;
	}

	/** The cover at about 300 px: big enough to sample a colour, small to download. */
	private static String smallestImage(JsonObject o) {
		if (!o.has("images")) return null;
		JsonArray images = o.getAsJsonArray("images");
		String best = null;
		int bestDiff = Integer.MAX_VALUE;
		for (JsonElement e : images) {
			JsonObject img = e.getAsJsonObject();
			int w = img.has("width") && !img.get("width").isJsonNull() ? img.get("width").getAsInt() : 300;
			int diff = Math.abs(w - 300);
			if (diff < bestDiff) {
				bestDiff = diff;
				best = str(img, "url");
			}
		}
		return best;
	}

	private static String str(JsonObject o, String k) {
		return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsString() : "";
	}

	// --- tokens --------------------------------------------------------------

	private synchronized String token() throws Exception {
		if (!accessToken.isEmpty() && System.currentTimeMillis() < accessExpires - 30_000) return accessToken;
		if (refreshToken.isEmpty() || clientId.isEmpty()) return null;
		JsonObject o = tokenRequest(Map.of(
			"grant_type", "refresh_token",
			"refresh_token", refreshToken,
			"client_id", clientId));
		if (o == null) return null;
		accept(o);
		return accessToken;
	}

	private JsonObject tokenRequest(Map<String, String> form) throws Exception {
		HttpRequest req = HttpRequest.newBuilder(URI.create("https://accounts.spotify.com/api/token"))
			.header("Content-Type", "application/x-www-form-urlencoded")
			.timeout(Duration.ofSeconds(10))
			.POST(HttpRequest.BodyPublishers.ofString(form(form))).build();
		HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
		if (res.statusCode() == 400 && res.body().contains("invalid_grant")) {
			// Revoked or expired for good: the player has to sign in again.
			refreshToken = "";
			accessToken = "";
			save();
			status = "Spotify login expired - switch Spotify account off and on";
			return null;
		}
		if (res.statusCode() != 200) {
			status = "Spotify login failed (" + res.statusCode() + ")";
			return null;
		}
		return JsonParser.parseString(res.body()).getAsJsonObject();
	}

	private void accept(JsonObject o) {
		accessToken = str(o, "access_token");
		long expires = o.has("expires_in") ? o.get("expires_in").getAsLong() : 3600;
		accessExpires = System.currentTimeMillis() + expires * 1000;
		String refresh = str(o, "refresh_token");
		if (!refresh.isEmpty() && !refresh.equals(refreshToken)) {
			refreshToken = refresh;
			save();
		}
	}

	private static String form(Map<String, String> form) {
		StringBuilder sb = new StringBuilder();
		form.forEach((k, v) -> {
			if (!sb.isEmpty()) sb.append('&');
			sb.append(enc(k)).append('=').append(enc(v));
		});
		return sb.toString();
	}

	private static String enc(String s) {
		return URLEncoder.encode(s, StandardCharsets.UTF_8);
	}

	public synchronized void signOut() {
		refreshToken = "";
		accessToken = "";
		current = null;
		save();
		closeServer();
		status = "Signed out";
	}

	// --- sign-in in the browser ----------------------------------------------

	/**
	 * Starts the little sign-in server and hands back the page to open. With a
	 * Client ID already saved that page goes straight on to Spotify.
	 */
	public synchronized String beginSignIn(Consumer<String> opener) {
		try {
			if (server == null) {
				ServerSocket s = new ServerSocket(PORT, 8, InetAddress.getByName("127.0.0.1"));
				s.setSoTimeout(1000);
				server = s;
				Thread t = new Thread(() -> serve(s), "MangoConfig Spotify sign-in");
				t.setDaemon(true);
				t.start();
			}
			status = "Finish signing in in your browser...";
			String url = "http://127.0.0.1:" + PORT + "/" + (clientId.isEmpty() ? "" : "start");
			opener.accept(url);
			return url;
		} catch (Exception e) {
			status = "Could not open the sign-in page: " + e.getMessage();
			return null;
		}
	}

	private void serve(ServerSocket s) {
		long until = System.currentTimeMillis() + 15 * 60_000;
		while (server == s && System.currentTimeMillis() < until) {
			try (Socket c = s.accept()) {
				c.setSoTimeout(5000);
				handle(c);
			} catch (java.net.SocketTimeoutException ignored) {
			} catch (Exception e) {
				if (server != s) break;
			}
		}
		if (server == s) {
			closeServer();
			if (!signedIn()) status = "Sign-in timed out - switch Spotify account on to try again";
		}
	}

	private synchronized void closeServer() {
		ServerSocket s = server;
		server = null;
		if (s != null) {
			try {
				s.close();
			} catch (Exception ignored) {
			}
		}
	}

	private void handle(Socket c) throws Exception {
		BufferedReader in = new BufferedReader(new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8));
		String requestLine = in.readLine();
		if (requestLine == null) return;
		String[] parts = requestLine.split(" ");
		if (parts.length < 2 || !parts[0].equals("GET")) {
			respond(c, 405, "text/plain", "Method not allowed");
			return;
		}
		URI uri = URI.create(parts[1]);
		Map<String, String> q = query(uri.getRawQuery());
		switch (uri.getPath()) {
			case "/" -> respond(c, 200, "text/html", setupPage(null));
			case "/start" -> {
				String id = q.getOrDefault("client_id", clientId).strip();
				if (!id.matches("[0-9a-fA-F]{32}")) {
					respond(c, 200, "text/html", setupPage("That doesn't look like a Client ID (32 letters and digits)."));
					return;
				}
				clientId = id;
				save();
				pendingVerifier = randomString(64);
				pendingState = randomString(24);
				String challenge = Base64.getUrlEncoder().withoutPadding()
					.encodeToString(MessageDigest.getInstance("SHA-256").digest(pendingVerifier.getBytes(StandardCharsets.US_ASCII)));
				String auth = "https://accounts.spotify.com/authorize?" + form(new java.util.LinkedHashMap<>(Map.of(
					"client_id", clientId,
					"response_type", "code",
					"redirect_uri", REDIRECT,
					"code_challenge_method", "S256",
					"code_challenge", challenge,
					"scope", SCOPES,
					"state", pendingState)));
				redirect(c, auth);
			}
			case "/callback" -> {
				String error = q.get("error");
				if (error != null) {
					respond(c, 200, "text/html", setupPage("Spotify said: " + escape(error) + ". Check the Redirect URI and try again."));
					return;
				}
				if (pendingState == null || !pendingState.equals(q.get("state")) || q.get("code") == null) {
					respond(c, 200, "text/html", setupPage("That sign-in link is stale. Start again below."));
					return;
				}
				JsonObject token = tokenRequest(Map.of(
					"grant_type", "authorization_code",
					"code", q.get("code"),
					"redirect_uri", REDIRECT,
					"client_id", clientId,
					"code_verifier", pendingVerifier));
				pendingState = null;
				if (token == null) {
					respond(c, 200, "text/html", setupPage("Spotify didn't accept the sign-in (" + escape(status) + ")."));
					return;
				}
				accept(token);
				status = "Connected";
				respond(c, 200, "text/html", page("<h1>Connected &#127926;</h1><p>Spotify is linked to MangoClient. You can close this tab and go back to Minecraft.</p>"));
				new Thread(() -> {
					try {
						Thread.sleep(1500);
					} catch (InterruptedException ignored) {
					}
					closeServer();
				}, "MangoConfig Spotify sign-in close").start();
			}
			case "/forget" -> {
				clientId = "";
				save();
				respond(c, 200, "text/html", setupPage(null));
			}
			default -> respond(c, 404, "text/plain", "Not found");
		}
	}

	private String setupPage(String error) {
		String err = error == null ? "" : "<p class=err>" + error + "</p>";
		return page("<h1>Connect Spotify to MangoClient</h1>"
			+ "<p>MangoClient reads what you're playing through your own free Spotify developer app. It only takes a minute, and you only do it once.</p>"
			+ "<ol>"
			+ "<li>Open the <a href=\"https://developer.spotify.com/dashboard\" target=_blank>Spotify Developer Dashboard</a> and log in.</li>"
			+ "<li>Click <b>Create app</b>. Any name and description will do.</li>"
			+ "<li>Under <b>Redirect URIs</b> add exactly <code>" + REDIRECT + "</code></li>"
			+ "<li>Tick <b>Web API</b>, accept the terms and save.</li>"
			+ "<li>Copy the app's <b>Client ID</b> and paste it here:</li>"
			+ "</ol>" + err
			+ "<form action=/start method=get><input name=client_id placeholder=\"Client ID\" value=\"" + escape(clientId) + "\" autofocus>"
			+ "<button>Connect</button></form>"
			+ "<p class=small>Only song, artist and playback position are read. The login stays on this computer, in config/mangoconfig-spotify.json.</p>");
	}

	private static String page(String body) {
		return "<!doctype html><meta charset=utf-8><title>MangoClient - Spotify</title>"
			+ "<style>body{background:#191614;color:#fff;font:16px/1.5 system-ui,sans-serif;max-width:640px;margin:48px auto;padding:0 20px}"
			+ "h1{color:#E89A2C}a{color:#1BD96A}code{background:#2A2621;padding:2px 6px;border-radius:4px}"
			+ "input{width:60%;padding:10px;border-radius:6px;border:1px solid #38332C;background:#201C18;color:#fff;font-size:16px}"
			+ "button{padding:10px 18px;margin-left:8px;border:0;border-radius:6px;background:#E89A2C;color:#2A1600;font-weight:700;font-size:16px;cursor:pointer}"
			+ ".err{color:#FF4B4B}.small{color:#A89F92;font-size:13px}li{margin:6px 0}</style>" + body;
	}

	private static void respond(Socket c, int code, String type, String body) throws Exception {
		byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
		OutputStream out = c.getOutputStream();
		out.write(("HTTP/1.1 " + code + " OK\r\nContent-Type: " + type + "; charset=utf-8\r\nContent-Length: " + bytes.length
			+ "\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
		out.write(bytes);
		out.flush();
	}

	private static void redirect(Socket c, String location) throws Exception {
		OutputStream out = c.getOutputStream();
		out.write(("HTTP/1.1 302 Found\r\nLocation: " + location + "\r\nContent-Length: 0\r\nConnection: close\r\n\r\n")
			.getBytes(StandardCharsets.US_ASCII));
		out.flush();
	}

	private static Map<String, String> query(String raw) {
		Map<String, String> out = new HashMap<>();
		if (raw == null) return out;
		for (String pair : raw.split("&")) {
			int i = pair.indexOf('=');
			if (i <= 0) continue;
			out.put(URLDecoder.decode(pair.substring(0, i), StandardCharsets.UTF_8),
				URLDecoder.decode(pair.substring(i + 1), StandardCharsets.UTF_8));
		}
		return out;
	}

	private static String escape(String s) {
		return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
	}

	private String randomString(int length) {
		String chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
		StringBuilder sb = new StringBuilder(length);
		for (int i = 0; i < length; i++) sb.append(chars.charAt(random.nextInt(chars.length())));
		return sb.toString();
	}

	// --- the login file ------------------------------------------------------

	private void load() {
		try {
			if (!Files.exists(file)) return;
			JsonObject o = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
			clientId = str(o, "clientId");
			refreshToken = str(o, "refreshToken");
		} catch (Exception ignored) {
		}
	}

	private void save() {
		try {
			JsonObject o = new JsonObject();
			o.addProperty("clientId", clientId);
			o.addProperty("refreshToken", refreshToken);
			Files.createDirectories(file.getParent());
			Files.writeString(file, GSON.toJson(o));
		} catch (Exception ignored) {
		}
	}

	@Override
	public Track current() {
		return current;
	}

	@Override
	public String status() {
		return status;
	}
}
