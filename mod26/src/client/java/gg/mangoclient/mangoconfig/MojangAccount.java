package gg.mangoclient.mangoconfig;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * The signed-in Microsoft account's skin and capes, as the in-game menu shows and changes them (the launcher's Cosmetics page does
 * the same through its own login): Mojang's profile API with the game's own session token. Only two hosts are ever contacted,
 * api.minecraftservices.com and textures.minecraft.net (https); the token never leaves those requests and is never logged.
 * An offline account (Mojang answers 401) has no account here: the page then shows MangoClient's cosmetics only.
 */
public final class MojangAccount {
	private static final String API = "https://api.minecraftservices.com/minecraft/profile";
	private static final String TEXTURES = "textures.minecraft.net";
	private static final HttpClient HTTP = HttpClient.newBuilder()
		.connectTimeout(Duration.ofSeconds(8))
		.followRedirects(HttpClient.Redirect.NEVER)
		.build();

	private final Supplier<String> token;
	private volatile boolean offline;
	private volatile boolean loading;
	private volatile String busy = "";
	private volatile String error = "";
	private volatile boolean slim;
	private volatile String skinUrl = "";
	private volatile String skin = "";
	private volatile JsonArray capes = new JsonArray();
	/** Bumped on every change, so the menu sends its state again. */
	private volatile int version;
	private boolean started;

	public MojangAccount(Supplier<String> token) {
		this.token = token;
	}

	/** The current skin's PNG (as Mojang has it); null before it has loaded. */
	public byte[] skinPng() {
		String s = skin;
		if (s.isEmpty()) return null;
		try {
			return Base64.getDecoder().decode(s.substring(s.indexOf(',') + 1));
		} catch (IllegalArgumentException e) {
			return null;
		}
	}

	public boolean slim() {
		return slim;
	}

	public int version() {
		return version;
	}

	/** The page's view of the account; null for an offline account. Starts loading the profile on first use. */
	public synchronized JsonObject view(boolean german) {
		if (!started) {
			started = true;
			refresh(german);
		}
		if (offline) return null;
		JsonObject o = new JsonObject();
		o.addProperty("loading", loading);
		o.addProperty("busy", busy);
		o.addProperty("error", error);
		o.addProperty("slim", slim);
		o.addProperty("skin", skin);
		o.add("capes", capes);
		return o;
	}

	private void changed() {
		version++;
	}

	private void refresh(boolean german) {
		loading = true;
		changed();
		send(HttpRequest.newBuilder(URI.create(API)).GET(), german, "");
	}

	/** Switches the model: the current skin is uploaded again with the other one (as the launcher does it). */
	public void setVariant(boolean wantSlim, boolean german) {
		if (offline || !busy.isEmpty() || skin.isEmpty()) return;
		byte[] png;
		try {
			png = Base64.getDecoder().decode(skin.substring(skin.indexOf(',') + 1));
		} catch (IllegalArgumentException e) {
			return;
		}
		upload(png, wantSlim, german, "variant");
	}

	public void setCape(String id, boolean german) {
		if (offline || !busy.isEmpty()) return;
		HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(API + "/capes/active"));
		if (id.isEmpty()) b.DELETE();
		else {
			if (!id.matches("[0-9a-fA-F-]{8,40}")) return;
			JsonObject body = new JsonObject();
			body.addProperty("capeId", id);
			b.header("Content-Type", "application/json").PUT(HttpRequest.BodyPublishers.ofString(body.toString()));
		}
		send(b, german, "cape");
	}

	/** Uploads a skin (PNG, 64x64 or 64x32) with the given model. */
	public void upload(byte[] png, boolean wantSlim, boolean german) {
		upload(png, wantSlim, german, "upload");
	}

	private void upload(byte[] png, boolean wantSlim, boolean german, String what) {
		if (offline || !busy.isEmpty()) return;
		if (!validSkin(png)) {
			error = german ? "Das ist kein Minecraft-Skin (PNG mit 64×64 oder 64×32 Pixeln)." : "That is not a Minecraft skin (a 64×64 or 64×32 PNG).";
			changed();
			return;
		}
		String boundary = "mango" + UUID.randomUUID().toString().replace("-", "");
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		byte[] head = ("--" + boundary + "\r\nContent-Disposition: form-data; name=\"variant\"\r\n\r\n" + (wantSlim ? "slim" : "classic")
			+ "\r\n--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"skin.png\"\r\nContent-Type: image/png\r\n\r\n")
			.getBytes(StandardCharsets.UTF_8);
		out.writeBytes(head);
		out.writeBytes(png);
		out.writeBytes(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
		send(HttpRequest.newBuilder(URI.create(API + "/skins")).header("Content-Type", "multipart/form-data; boundary=" + boundary)
			.POST(HttpRequest.BodyPublishers.ofByteArray(out.toByteArray())), german, what);
	}

	static boolean validSkin(byte[] png) {
		if (png == null || png.length < 24 || png.length > 64 * 1024) return false;
		byte[] sig = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
		for (int i = 0; i < 8; i++) if (png[i] != sig[i]) return false;
		int w = ((png[16] & 0xFF) << 24) | ((png[17] & 0xFF) << 16) | ((png[18] & 0xFF) << 8) | (png[19] & 0xFF);
		int h = ((png[20] & 0xFF) << 24) | ((png[21] & 0xFF) << 16) | ((png[22] & 0xFF) << 8) | (png[23] & 0xFF);
		return w == 64 && (h == 64 || h == 32);
	}

	/** One request with the session token; a profile in the answer updates everything. Off the render thread. */
	private void send(HttpRequest.Builder request, boolean german, String what) {
		String t = token.get();
		if (t == null || t.isBlank() || t.length() < 20) {
			offline = true;
			loading = false;
			changed();
			return;
		}
		busy = what;
		error = "";
		changed();
		HttpRequest req = request.timeout(Duration.ofSeconds(15)).header("Authorization", "Bearer " + t).build();
		HTTP.sendAsync(req, HttpResponse.BodyHandlers.ofString()).thenCompose(res -> {
			int code = res.statusCode();
			if (Boolean.getBoolean("mangoconfig.webDebug")) System.out.println("[MangoConfig] Mojang " + req.method() + " " + req.uri().getPath() + " -> " + code);
			if (code == 401 || code == 403) {
				if (what.isEmpty()) offline = true;
				else error = german ? "Die Sitzung ist abgelaufen. Starte das Spiel aus dem Launcher neu." : "The session has expired. Start the game from the launcher again.";
				return CompletableFuture.completedFuture(null);
			}
			if (code / 100 != 2) {
				error = german ? "Mojang hat die Änderung abgelehnt (" + code + ")." : "Mojang refused the change (" + code + ").";
				return CompletableFuture.completedFuture(null);
			}
			return apply(res.body());
		}).exceptionally(e -> {
			error = german ? "Mojang ist gerade nicht erreichbar." : "Mojang cannot be reached right now.";
			return null;
		}).whenComplete((v, e) -> {
			busy = "";
			loading = false;
			changed();
		});
	}

	/** Reads a profile answer: the active skin (and its model), then the capes with their pictures. */
	private CompletableFuture<Void> apply(String body) {
		JsonObject p;
		try {
			p = JsonParser.parseString(body).getAsJsonObject();
		} catch (RuntimeException e) {
			return CompletableFuture.completedFuture(null);
		}
		CompletableFuture<Void> done = CompletableFuture.completedFuture(null);
		if (p.has("skins")) {
			for (JsonElement s : p.getAsJsonArray("skins")) {
				JsonObject o = s.getAsJsonObject();
				if (!"ACTIVE".equals(str(o, "state"))) continue;
				slim = "SLIM".equalsIgnoreCase(str(o, "variant"));
				String url = str(o, "url");
				if (!url.equals(skinUrl)) {
					skinUrl = url;
					done = done.thenCompose(v -> image(url)).thenAccept(png -> {
						if (png != null) skin = "data:image/png;base64," + png;
					});
				}
			}
		}
		if (p.has("capes")) {
			JsonArray list = new JsonArray();
			CompletableFuture<Void> pics = CompletableFuture.completedFuture(null);
			for (JsonElement c : p.getAsJsonArray("capes")) {
				JsonObject o = c.getAsJsonObject();
				JsonObject view = new JsonObject();
				view.addProperty("id", str(o, "id"));
				view.addProperty("alias", str(o, "alias").replace('_', ' '));
				view.addProperty("active", "ACTIVE".equals(str(o, "state")));
				view.addProperty("url", "");
				list.add(view);
				String url = str(o, "url");
				pics = pics.thenCompose(v -> image(url)).thenAccept(png -> {
					if (png != null) view.addProperty("url", "data:image/png;base64," + png);
				});
			}
			CompletableFuture<Void> all = pics;
			done = done.thenCompose(v -> all).thenRun(() -> {
				JsonArray shown = new JsonArray();
				for (JsonElement e : list) if (!e.getAsJsonObject().get("url").getAsString().isEmpty()) shown.add(e);
				capes = shown;
			});
		}
		return done;
	}

	/** A texture from textures.minecraft.net (always over https) as base64; null when it is not there. */
	private static CompletableFuture<String> image(String url) {
		URI uri;
		try {
			uri = URI.create(url.replaceFirst("^http://", "https://"));
		} catch (IllegalArgumentException e) {
			return CompletableFuture.completedFuture(null);
		}
		if (!"https".equals(uri.getScheme()) || uri.getHost() == null || !TEXTURES.equals(uri.getHost().toLowerCase(Locale.ROOT)) || uri.getPort() != -1) {
			return CompletableFuture.completedFuture(null);
		}
		return HTTP.sendAsync(HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(10)).GET().build(), HttpResponse.BodyHandlers.ofByteArray())
			.thenApply(r -> r.statusCode() == 200 && r.body().length < 256 * 1024 ? Base64.getEncoder().encodeToString(r.body()) : null)
			.exceptionally(e -> null);
	}

	private static String str(JsonObject o, String key) {
		JsonElement e = o.get(key);
		return e == null || e.isJsonNull() ? "" : e.getAsString();
	}
}
