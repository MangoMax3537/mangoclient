package gg.mangoclient.mangoconfig;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * MangoConfig's in-game account switcher: the accounts signed in to the launcher, and signing the game in as one of them. The game
 * asks the launcher that started it (crates/app/src/game_bridge.rs) over 127.0.0.1 with the one-time secret it was given in its
 * environment; the launcher refreshes the account and hands over only its short-lived Minecraft session. The token is used for the
 * swap (see Compat.switchSession) and never logged.
 */
public final class AccountSwitch {
	private AccountSwitch() {
	}

	private static final String ADDRESS = System.getenv("MANGOCLIENT_BRIDGE");
	private static final String SECRET = System.getenv("MANGOCLIENT_BRIDGE_SECRET");
	private static volatile JsonArray accounts = new JsonArray();
	private static volatile int version;
	private static volatile String busy = "";
	private static volatile String error = "";

	/** Whether the game was started by a launcher that offers the switcher. */
	public static boolean available() {
		return ADDRESS != null && SECRET != null && ADDRESS.startsWith("127.0.0.1:") && SECRET.matches("[0-9a-f]{64}");
	}

	public static int version() {
		return version;
	}

	/** The page's view: the accounts (uuid, name, kind, current) and what is going on; null without the launcher's bridge. */
	public static JsonObject view(String currentUuid) {
		if (!available()) return null;
		JsonObject o = new JsonObject();
		JsonArray list = new JsonArray();
		for (JsonElement e : accounts) {
			JsonObject a = e.getAsJsonObject().deepCopy();
			a.addProperty("current", a.get("uuid").getAsString().replace("-", "").equalsIgnoreCase(currentUuid.replace("-", "")));
			list.add(a);
		}
		o.add("accounts", list);
		o.addProperty("busy", busy);
		o.addProperty("error", error);
		return o;
	}

	/** Loads the launcher's accounts again (in the background). */
	public static void refresh() {
		if (!available()) return;
		JsonObject req = new JsonObject();
		req.addProperty("op", "accounts");
		ask(req).thenAccept(res -> {
			if (res != null && res.has("accounts")) accounts = res.getAsJsonArray("accounts");
			version++;
		});
	}

	/** Signs the game in as {@code uuid}; {@code done} runs on the render thread after the swap. */
	public static void switchTo(String uuid, boolean german, Runnable done) {
		if (!available() || !busy.isEmpty()) return;
		busy = uuid;
		error = "";
		version++;
		JsonObject req = new JsonObject();
		req.addProperty("op", "session");
		req.addProperty("uuid", uuid);
		ask(req).thenAccept(res -> net.minecraft.client.MinecraftClient.getInstance().execute(() -> {
			busy = "";
			if (res == null || !res.has("ok") || !res.get("ok").getAsBoolean()) {
				String code = res != null && res.has("code") ? res.get("code").getAsString() : "";
				error = code.contains("relogin") || code.contains("expired")
					? (german ? "Dieser Account muss sich im Launcher neu anmelden." : "This account has to sign in again in the launcher.")
					: (german ? "Der Wechsel hat nicht geklappt." : "Switching did not work.");
			} else {
				String name = res.get("name").getAsString();
				UUID id = parse(res.get("uuid").getAsString());
				String token = res.get("accessToken").getAsString();
				boolean offline = res.has("offline") && res.get("offline").getAsBoolean();
				if (id == null || !gg.mangoclient.mangoconfig.compat.Compat.switchSession(name, id, token, offline)) {
					error = german ? "Wechseln geht nur außerhalb einer Welt." : "Switching only works outside a world.";
				} else {
					SkinPreview.reset();
					WebMenuScreen.accountChanged();
					done.run();
				}
			}
			version++;
		}));
	}

	// --- the instance's background, as the launcher shows it ------------------------------------------

	private static volatile JsonObject background;
	private static volatile long backgroundAt;
	private static volatile boolean backgroundAsking;

	/** The launcher's wallpaper id as last heard (no asking): the loading screen shows the same one. Null when unknown or not a wallpaper. */
	public static String wallpaperId() {
		JsonObject bg = background;
		if (bg == null || !bg.has("kind") || !"wallpaper".equals(bg.get("kind").getAsString()) || !bg.has("id")) return null;
		return bg.get("id").getAsString();
	}

	/** The instance's background (kind, id, url, dim, blur); asked again every two seconds, so a change in the launcher follows. */
	public static JsonObject background() {
		if (available() && !backgroundAsking && System.currentTimeMillis() - backgroundAt > 2000) {
			backgroundAsking = true;
			JsonObject req = new JsonObject();
			req.addProperty("op", "background");
			ask(req).whenComplete((res, e) -> {
				backgroundAt = System.currentTimeMillis();
				backgroundAsking = false;
				if (res != null && res.has("ok") && res.get("ok").getAsBoolean()) {
					res.remove("ok");
					if (!res.equals(background)) {
						background = res;
						version++;
					}
				}
			});
		}
		return background;
	}

	// --- the launcher's skin library -----------------------------------------------------------------

	private static volatile JsonArray library = null;
	private static volatile boolean savingSkin;

	/** The launcher's saved skins (id, name, slim, url as a data URL); null without the launcher's bridge or before they load. */
	public static JsonArray library() {
		return library;
	}

	public static boolean savingSkin() {
		return savingSkin;
	}

	/**
	 * Tells the launcher what is now worn (a cape, wings, a hat put on or taken off in the game): it keeps that as its own pick, so the
	 * next launch does not put the old one back. In the background; without the launcher the game keeps it as before.
	 */
	public static void reportLoadout(Cosmetics.Loadout worn) {
		if (!available() || worn == null) return;
		JsonObject req = new JsonObject();
		req.addProperty("op", "cosmetics");
		req.addProperty("cape", worn.cape());
		req.addProperty("wings", worn.wings());
		req.addProperty("hat", worn.hat());
		ask(req);
	}

	/** Loads the skin library again (in the background). */
	public static void refreshLibrary() {
		if (!available()) return;
		JsonObject req = new JsonObject();
		req.addProperty("op", "skins");
		ask(req).thenAccept(res -> {
			if (res != null && res.has("skins")) {
				JsonArray out = new JsonArray();
				for (JsonElement e : res.getAsJsonArray("skins")) {
					JsonObject o = e.getAsJsonObject();
					JsonObject v = new JsonObject();
					v.add("id", o.get("id"));
					v.add("name", o.get("name"));
					v.add("slim", o.get("slim"));
					v.addProperty("url", "data:image/png;base64," + o.get("png").getAsString());
					out.add(v);
				}
				library = out;
			}
			version++;
		});
	}

	/** The PNG of a library skin, as the page has it (for wearing it); null when it is not there. */
	public static byte[] libraryPng(String id) {
		JsonArray list = library;
		if (list == null) return null;
		for (JsonElement e : list) {
			JsonObject o = e.getAsJsonObject();
			if (!o.get("id").getAsString().equals(id)) continue;
			String url = o.get("url").getAsString();
			try {
				return java.util.Base64.getDecoder().decode(url.substring(url.indexOf(',') + 1));
			} catch (IllegalArgumentException x) {
				return null;
			}
		}
		return null;
	}

	public static boolean librarySlim(String id) {
		JsonArray list = library;
		if (list == null) return false;
		for (JsonElement e : list) if (e.getAsJsonObject().get("id").getAsString().equals(id)) return e.getAsJsonObject().get("slim").getAsBoolean();
		return false;
	}

	/** Saves a skin into the launcher's library. */
	public static void saveSkin(byte[] png, String name, boolean slim) {
		if (!available() || savingSkin || png == null) return;
		savingSkin = true;
		version++;
		JsonObject req = new JsonObject();
		req.addProperty("op", "skinSave");
		req.addProperty("png", java.util.Base64.getEncoder().encodeToString(png));
		req.addProperty("name", name);
		req.addProperty("slim", slim);
		ask(req).whenComplete((res, e) -> {
			savingSkin = false;
			refreshLibrary();
		});
	}

	private static UUID parse(String s) {
		String hex = s.replace("-", "");
		if (!hex.matches("[0-9a-fA-F]{32}")) return null;
		return UUID.fromString(hex.replaceFirst("(.{8})(.{4})(.{4})(.{4})(.{12})", "$1-$2-$3-$4-$5"));
	}

	/** One request to the launcher (one JSON line each way), off the render thread; null when it does not answer. */
	private static CompletableFuture<JsonObject> ask(JsonObject req) {
		return CompletableFuture.supplyAsync(() -> {
			int colon = ADDRESS.lastIndexOf(':');
			int port;
			try {
				port = Integer.parseInt(ADDRESS.substring(colon + 1));
			} catch (NumberFormatException e) {
				return null;
			}
			req.addProperty("secret", SECRET);
			try (Socket s = new Socket()) {
				s.connect(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 3000);
				s.setSoTimeout(20000);
				OutputStream out = s.getOutputStream();
				out.write((req + "\n").getBytes(StandardCharsets.UTF_8));
				out.flush();
				BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
				String line = in.readLine();
				return line == null ? null : JsonParser.parseString(line).getAsJsonObject();
			} catch (Exception e) {
				return null;
			}
		});
	}
}
