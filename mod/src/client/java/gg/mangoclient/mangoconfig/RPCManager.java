package gg.mangoclient.mangoconfig;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ServerInfo;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * What Discord shows while MangoClient is running.
 *
 * Everything that can block - the pipe to Discord, the connect, the retry -
 * lives on one daemon thread. The client tick only ever writes a string into
 * {@link #desired}; the thread notices and sends. That split is the whole
 * design: a player without Discord pays a string comparison per tick, and a
 * Discord that is closed, busy or restarting can never stall a frame.
 *
 * Nothing here logs. Not running Discord is the normal case for a lot of
 * players, and a line every minute saying so is noise, not information.
 */
public final class RPCManager {
	private static final long APPLICATION_ID = 1541134992334135457L;

	/** The artwork uploaded to the Discord application, and its tooltip. */
	private static final String LARGE_IMAGE = "mangoclient";
	private static final String LARGE_IMAGE_TEXT = "Mango Client";

	/**
	 * What Discord shows: the first line is the Minecraft version, the second where you are. In a world or the menu the
	 * MangoClient artwork is large with your head small on it (your account's name on hover); on a server the server's icon is
	 * large with the MangoClient artwork small, like other clients do it.
	 *
	 * The two pictures Discord shows that the application does not carry are URLs Discord fetches itself (this game never
	 * contacts those hosts): the head from mc-heads.net by the account's id, a server's icon from api.mcsrvstat.us by its address.
	 */
	record Presence(String details, String state, String large, String largeText, String small, String smallText) {
	}

	private static final String HEAD_URL = "https://mc-heads.net/avatar/%s/64";
	private static final String SERVER_ICON_URL = "https://api.mcsrvstat.us/icon/%s";

	/** The button under the presence. Everyone who sees the profile can click it. */
	private static final String BUTTON_LABEL = "mangoclient.com";
	private static final String BUTTON_URL = "https://mangoclient.com";

	private static final String MENU = "In the Menu";
	private static final String SINGLEPLAYER = "In a World";


	/** How long to wait before looking for Discord again. */
	private static final long RECONNECT_MS = 60_000;
	/** How often the sender wakes up to see whether the state moved. */
	private static final long POLL_MS = 500;
	/** Discord rate-limits presence updates; stay well under it. */
	private static final long MIN_GAP_MS = 15_000;

	/**
	 * Set once, reused for every update. Rebuilding it per update would restart
	 * the elapsed timer in Discord on every world change.
	 */
	private static long start;

	/** Null whenever there is no live pipe - which is also the retry signal. */
	private static volatile DiscordPipe client;

	/** Written by the client tick, read by the sender thread. */
	private static volatile Presence desired;

	/** What Discord was last told, so an unchanged state costs nothing. */
	private static volatile String sent;
	private static volatile long lastSendMs;

	private static boolean started;
	private static volatile boolean running = true;

	private RPCManager() {
	}

	// --- lifecycle ------------------------------------------------------------

	public static void start() {
		if (started) return;
		started = true;
		start = System.currentTimeMillis() / 1000;

		// Daemon, so the game can exit without waiting for Discord.
		Thread thread = new Thread(RPCManager::loop, "MangoConfig-DiscordRPC");
		thread.setDaemon(true);
		thread.start();

		Runtime.getRuntime().addShutdownHook(
			new Thread(RPCManager::stop, "MangoConfig-DiscordRPC-Shutdown"));
	}

	/** Tell Discord we are gone. Safe to call twice, or having never connected. */
	public static void stop() {
		running = false;
		drop();
	}

	/**
	 * Push a presence now. The tick loop goes through here too, but it is worth
	 * having on its own: anything in the client that wants to say something
	 * different for a moment can just call it.
	 */
	public static void update(Presence p) {
		DiscordPipe live = client;
		if (live == null || p == null) return;
		try {
			live.setActivity(activity(p));
		} catch (java.io.IOException e) {
			drop();
			return;
		}
		sent = p.toString();
		lastSendMs = System.currentTimeMillis();
	}

	// --- the client tick ------------------------------------------------------

	/**
	 * Called every client tick, in a menu as much as in a world. It decides what
	 * the state should be and stops there - deciding is cheap, sending is not.
	 */
	public static void onClientTick(MinecraftClient mc) {
		if (mc == null) return;
		desired = stateFor(mc);
	}

	private static Presence stateFor(MinecraftClient mc) {
		String version = "Minecraft " + net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer("minecraft")
			.map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("");
		if (mc.world == null) return own(mc, version, MENU);

		// No server entry means the world is our own. A world opened to LAN
		// still has none for the host, which is right: they are the server.
		ServerInfo info = mc.getCurrentServerEntry();
		if (info == null || mc.isInSingleplayer()) return own(mc, version, SINGLEPLAYER);
		String host = hostOf(info.address);
		// The server's icon only when it has one (the ping brought it): otherwise the MangoClient artwork stays large with the
		// head on it, as in a world of our own; without a head (no account id) it is the artwork alone.
		boolean hasIcon = gg.mangoclient.mangoconfig.compat.Compat.hasServerIcon(info) && host.matches("[a-z0-9.-]+");
		if (!hasIcon) return own(mc, version, "On " + host);
		return new Presence(version, "On " + host, String.format(SERVER_ICON_URL, host), host, LARGE_IMAGE, LARGE_IMAGE_TEXT);
	}

	/** In a world of our own or the menu: the MangoClient artwork, the player's head on it. */
	private static Presence own(MinecraftClient mc, String version, String state) {
		java.util.UUID id = gg.mangoclient.mangoconfig.compat.Compat.sessionUuid();
		String head = id == null ? null : String.format(HEAD_URL, id.toString().replace("-", ""));
		return new Presence(version, state, LARGE_IMAGE, LARGE_IMAGE_TEXT, head, mc.getSession().getUsername());
	}

	/**
	 * The bare host out of whatever the server list holds: a port, a bracketed
	 * IPv6 address and the trailing dot of a fully qualified name all come off.
	 */
	static String hostOf(String address) {
		if (address == null) return "";
		String host = address.trim().toLowerCase(Locale.ROOT);

		if (host.startsWith("[")) {
			int end = host.indexOf(']');
			host = end < 0 ? host.substring(1) : host.substring(1, end);
		} else {
			int colon = host.indexOf(':');
			if (colon >= 0) host = host.substring(0, colon);
		}

		while (host.endsWith(".")) host = host.substring(0, host.length() - 1);
		return host;
	}

	// --- the sender thread ----------------------------------------------------

	private static void loop() {
		while (running) {
			try {
				if (client != null) push();
				else connect();
			} catch (Throwable ignored) {
				// Discord is not running, or walked away mid-send. Either way the
				// pipe is no use now; drop it and let the next round try again.
				drop();
			}
			sleep(client == null ? RECONNECT_MS : POLL_MS);
		}
	}

	/** Throws when Discord is not there, which is the ordinary outcome. */
	private static void connect() throws Exception {
		DiscordPipe fresh = DiscordPipe.open(APPLICATION_ID);
		// A fresh pipe remembers nothing, so neither do we: the next round sends
		// the current state even though it has not changed.
		sent = null;
		lastSendMs = 0;
		client = fresh;
	}

	private static void push() {
		Presence p = desired;
		if (p == null || p.toString().equals(sent)) return;
		if (System.currentTimeMillis() - lastSendMs < MIN_GAP_MS) return;
		update(p);
	}

	private static void drop() {
		DiscordPipe old = client;
		client = null;
		sent = null;
		if (old != null) old.close();
	}



	/** Discord's activity object: the two lines, the elapsed time, the pictures and the button to mangoclient.com. */
	private static JsonObject activity(Presence p) {
		JsonObject a = new JsonObject();
		a.addProperty("details", p.details());
		a.addProperty("state", p.state());
		JsonObject time = new JsonObject();
		time.addProperty("start", start);
		a.add("timestamps", time);
		JsonObject assets = new JsonObject();
		assets.addProperty("large_image", p.large());
		assets.addProperty("large_text", p.largeText());
		if (p.small() != null) {
			assets.addProperty("small_image", p.small());
			assets.addProperty("small_text", p.smallText());
		}
		a.add("assets", assets);
		JsonObject button = new JsonObject();
		button.addProperty("label", BUTTON_LABEL);
		button.addProperty("url", BUTTON_URL);
		JsonArray buttons = new JsonArray();
		buttons.add(button);
		a.add("buttons", buttons);
		return a;
	}

	private static void sleep(long ms) {
		try {
			Thread.sleep(ms);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			running = false;
		}
	}
}
