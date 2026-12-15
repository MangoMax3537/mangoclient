package gg.mangoclient.mangoconfig;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gg.mangoclient.mangoconfig.compat.Compat;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.Identifier;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Who else is on MangoClient right now, and what they are to it.
 *
 * A background thread tells the presence server "I am online" and asks which
 * of the players around us are too, and which of those hold a rank. The render
 * hooks only ever touch {@link #isMango(UUID)} and {@link #withBadge(Component, UUID)}:
 * two volatile fields and some text building, nothing that can block a frame on
 * the network.
 */
public final class Presence {
	private static final String DEFAULT_BASE = "https://stats.mangoclient.com";
	private static final String LEGACY_BASE = "http://94.249.184.45:8880";
	/**
	 * Where to ask, in order: HTTPS first, the legacy address only when that
	 * cannot be reached (answers from either must carry a valid signature).
	 * An explicit mangoconfig.apiBase is used alone.
	 */
	private static final List<String> BASES = apiBases();
	private static final Duration TIMEOUT = Duration.ofSeconds(5);

	private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("MangoConfig");
	/** The server keys we believe; see {@link PresenceTrust}. */
	private static final PresenceTrust TRUST = loadTrust();
	/** At most one "ignored an answer" warning per this long. */
	private static final long WARN_MS = 10 * 60_000;
	private static long lastWarn = -WARN_MS;

	/** How often we tell the server we are here. */
	private static final long BEAT_MS = 30_000;
	/** How often we re-ask about a tab list that is not changing. */
	private static final long REFRESH_MS = 30_000;
	/** The fastest we will re-ask after it does change. */
	private static final long MIN_GAP_MS = 3_000;
	/** How often we glance at the tab list. Cheap: it is a list copy. */
	private static final long POLL_MS = 500;

	/** How often we re-read the role list (ids and colours). */
	private static final long ROLES_MS = 10 * 60_000;
	/** The soonest we re-read it because a rank id we do not know showed up. */
	private static final long ROLES_RETRY_MS = 60_000;

	/**
	 * Hand-painted glyphs for the ranks that have one: the mango is the app's
	 * own logo, and a tint could only have multiplied it - the green leaf would
	 * have survived into the gold and the blue. See mango.json, where the
	 * bitmaps sit at U+E000 upwards in the order used here.
	 */
	private static final String GLYPH_MEMBER = "\uE000";
	private static final Map<String, String> RANK_GLYPHS = Map.of(
		"mangoplus", "\uE001", // the logo in its own colours
		"owner", "\uE002",     // gold
		"support", "\uE003",   // blue
		"engineer", "\uE008"   // lilac, painted from the blue one
	);

	/**
	 * The painted mango for each id a role can wear (the `mango` field of
	 * /v1/roles): the four built-in ones above plus the 11-colour palette for
	 * custom roles, at U+E009 upwards in mango.json (mango_<id>.png).
	 */
	private static final Map<String, String> MANGO_GLYPHS = Map.ofEntries(
		Map.entry("mangoplus", "\uE001"),
		Map.entry("owner", "\uE002"),
		Map.entry("support", "\uE003"),
		Map.entry("engineer", "\uE008"),
		Map.entry("crimson", "\uE009"),
		Map.entry("coral", "\uE00A"),
		Map.entry("bronze", "\uE00B"),
		Map.entry("lime", "\uE00C"),
		Map.entry("emerald", "\uE00D"),
		Map.entry("teal", "\uE00E"),
		Map.entry("cyan", "\uE00F"),
		Map.entry("indigo", "\uE010"),
		Map.entry("magenta", "\uE011"),
		Map.entry("rose", "\uE012"),
		Map.entry("silver", "\uE013")
	);

	/**
	 * Fallback for a role whose mango id this jar does not know yet (a
	 * palette entry added after it was built): drawn in two layers, the
	 * greyscale body tinted with the role's colour, then, pulled back over it
	 * by a negative space, the green leaf untinted. BODY advances 9, the
	 * space -9, LEAF 8 and the pad 1, so the badge is exactly as wide as the
	 * hand-painted ones and the name after it does not move.
	 */
	private static final String GLYPH_BODY = "\uE004";
	private static final String GLYPH_LEAF = "\uE006\uE005\uE007";

	/** Colours of the built-in roles, so they draw before the first role list arrives. */
	private static final Map<String, Integer> BUILTIN_COLORS = Map.of(
		"owner", 0xffc83d,
		"engineer", 0xb48cff,
		"support", 0x4ea3ff,
		"mangoplus", 0xffad32
	);

	/**
	 * White, so each bitmap is drawn exactly as it was painted; italic off so
	 * /nick styles and team formatting cannot lean the mango over, bold off so
	 * they cannot fatten it either.
	 */
	private static final Style BADGE_STYLE = Compat
		.withFont(Style.EMPTY, Identifier.fromNamespaceAndPath("mangoconfig", "mango"))
		.withColor(ChatFormatting.WHITE)
		.withItalic(false)
		.withBold(false);

	/** UUIDs the server vouched for; swapped whole, never mutated. */
	private static volatile Set<UUID> online = Set.of();
	/** Ranks for the players we last asked about, same rule. */
	private static volatile Map<UUID, String> ranks = Map.of();
	/** Our own rank, which the heartbeat answers with, so it needs no query. */
	private static volatile String selfRank = "";
	/** Role id to RGB from /v1/roles; the last good answer survives a failed fetch. */
	private static volatile Map<String, Integer> roleColors = BUILTIN_COLORS;
	/** Role id to mango id from /v1/roles, same rule. Built-in roles need no entry. */
	private static volatile Map<String, String> roleMangos = Map.of();

	/** Read once: neither changes while the game is running. */
	private static final String MC_VERSION = version("minecraft", false);
	private static final String MOD_VERSION = version("mangoconfig", true);

	private Presence() {
	}

	private static List<String> apiBases() {
		String prop = System.getProperty("mangoconfig.apiBase");
		if (prop == null || prop.isBlank()) return List.of(DEFAULT_BASE, LEGACY_BASE);
		String raw = prop.trim().replaceAll("/+$", "");
		try {
			URI uri = URI.create(raw);
			String path = uri.getRawPath();
			boolean originOnly = uri.getHost() != null && uri.getUserInfo() == null
				&& uri.getRawQuery() == null && uri.getRawFragment() == null
				&& (path == null || path.isEmpty());
			if (originOnly && ("https".equalsIgnoreCase(uri.getScheme()) || LEGACY_BASE.equals(raw))) return List.of(raw);
		} catch (IllegalArgumentException ignored) {
		}
		System.err.println("[MangoConfig] mangoconfig.apiBase must be HTTPS; using the default presence endpoint");
		return List.of(DEFAULT_BASE, LEGACY_BASE);
	}

	private static PresenceTrust loadTrust() {
		List<String> problems = new ArrayList<>();
		PresenceTrust trust = PresenceTrust.load(problems);
		for (String problem : problems) LOG.warn("[MangoConfig] presence trust: {}", problem);
		if (!trust.hasKeys()) {
			LOG.warn("[MangoConfig] no trusted presence-server key in this build (assets/mangoconfig/trust.txt is empty):"
				+ " ranks, cosmetics and other players' mangos from the server are not shown");
		}
		return trust;
	}

	public static void init() {
		Thread t = new Thread(Presence::loop, "MangoConfig-Presence");
		t.setDaemon(true);
		t.start();
	}

	public static boolean badgeEnabled() {
		return Mods.mangoBadge.value;
	}

	/** Whether anything needs to know who around us is on MangoClient. */
	private static boolean wanted() {
		return badgeEnabled() || (Cosmetics.enabled.value && Cosmetics.showOthers.value);
	}

	/**
	 * Our own rank id: "" for none, otherwise a role id from the server, e.g.
	 * "mangoplus", "owner", "engineer", "support" or a custom role such as
	 * "builder". Any non-empty rank is Mango+ or above.
	 */
	public static String selfRank() {
		return selfRank;
	}

	/** Yourself always counts: your own badge must not depend on the network. */
	public static boolean isMango(UUID uuid) {
		if (uuid == null) return false;
		Minecraft mc = Minecraft.getInstance();
		if (mc != null && mc.player != null && uuid.equals(mc.player.getUUID())) return true;
		return online.contains(uuid);
	}

	/** This player's mango, a space, then the name as it was. */
	public static Component withBadge(Component name, UUID uuid) {
		MutableComponent out = Component.empty();
		out.append(badge(rankOf(uuid)));
		out.append(" ");
		out.append(name);
		return out;
	}

	private static String rankOf(UUID uuid) {
		String rank = null;
		Minecraft mc = Minecraft.getInstance();
		if (mc != null && mc.player != null && mc.player.getUUID().equals(uuid)) {
			rank = selfRank;
		}
		if (rank == null || rank.isEmpty()) rank = ranks.get(uuid);
		return rank == null ? "" : rank;
	}

	/**
	 * The painted mango the role wears (its `mango` id from the role list, or
	 * the built-in glyph of a built-in rank), the tinted two-layer mango for a
	 * mango id this jar does not know but whose colour we have, and the member
	 * mango otherwise (a role so new that the role list has not caught up yet).
	 */
	private static MutableComponent badge(String rank) {
		if (rank.isEmpty()) return Component.literal(GLYPH_MEMBER).setStyle(BADGE_STYLE);
		String mango = roleMangos.get(rank);
		String painted = mango == null ? null : MANGO_GLYPHS.get(mango);
		if (painted == null) painted = RANK_GLYPHS.get(rank);
		if (painted != null) return Component.literal(painted).setStyle(BADGE_STYLE);
		Integer rgb = roleColors.get(rank);
		if (rgb == null) return Component.literal(GLYPH_MEMBER).setStyle(BADGE_STYLE);
		MutableComponent out = Component.literal(GLYPH_BODY).setStyle(BADGE_STYLE.withColor(TextColor.fromRgb(rgb)));
		out.append(Component.literal(GLYPH_LEAF).setStyle(BADGE_STYLE));
		return out;
	}

	/** Whether we hold a rank id that neither has a glyph nor a known colour. */
	private static boolean unknownRank() {
		Map<String, Integer> colors = roleColors;
		if (unknown(selfRank, colors)) return true;
		for (String rank : ranks.values()) {
			if (unknown(rank, colors)) return true;
		}
		return false;
	}

	private static boolean unknown(String rank, Map<String, Integer> colors) {
		return rank != null && !rank.isEmpty() && !RANK_GLYPHS.containsKey(rank) && !colors.containsKey(rank)
			&& !MANGO_GLYPHS.containsKey(roleMangos.getOrDefault(rank, ""));
	}

	// --- the background loop --------------------------------------------------

	/**
	 * Polls twice a second but only speaks when it has something to say: the
	 * first tick after joining, whenever the tab list changes (at most every
	 * {@link #MIN_GAP_MS}), and every {@link #REFRESH_MS} otherwise. That is
	 * what puts the badges on screen as the world loads instead of half a
	 * minute into it.
	 */
	private static void loop() {
		HttpClient http = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();
		Set<UUID> asked = Set.of();
		long lastBeat = 0;
		long lastQuery = 0;
		long lastRoles = -ROLES_MS;
		String lastWhere = "";

		while (true) {
			try {
				Thread.sleep(POLL_MS);

				// At start, every ROLES_MS, and early (at most once a minute)
				// when a rank id we cannot colour shows up. Its own try: a
				// failed fetch keeps the last list and must not skip the beat.
				long tick = System.currentTimeMillis();
				if (tick - lastRoles >= ROLES_MS || (tick - lastRoles >= ROLES_RETRY_MS && unknownRank())) {
					lastRoles = tick;
					try {
						roles(http);
					} catch (InterruptedException e) {
						throw e;
					} catch (Exception e) {
						// Server down or an odd answer: keep the colours we have.
					}
				}

				Minecraft mc = Minecraft.getInstance();
				if (mc == null || mc.player == null || mc.getConnection() == null) {
					// Out of a world: forget everyone, and let the next join
					// start over with an immediate heartbeat and query.
					forget();
					asked = Set.of();
					lastBeat = 0;
					lastQuery = 0;
					lastWhere = "";
					continue;
				}

				long now = System.currentTimeMillis();
				String where = where(mc);
				// A server switch beats at once, so the admin list never shows
				// the server someone left half a minute ago.
				if (now - lastBeat >= BEAT_MS || !where.equals(lastWhere)) {
					// Not gated on the toggle: switching the badge off hides the
					// mangos from you, it does not hide you from everyone else.
					lastBeat = now;
					lastWhere = where;
					beat(http, mc.player.getUUID(), mc.getUser().getName(), where);
				}

				if (!wanted()) {
					forget();
					asked = Set.of();
					continue;
				}

				Set<UUID> tab = tabList(mc);
				if (tab.isEmpty()) {
					forget();
					asked = Set.of();
					continue;
				}

				boolean changed = !tab.equals(asked);
				boolean due = now - lastQuery >= REFRESH_MS;
				if (!due && !(changed && now - lastQuery >= MIN_GAP_MS)) continue;

				// Stamped before the request, not after: a server that is down
				// must not turn this into a request every half second.
				asked = tab;
				lastQuery = now;
				query(http, tab);
			} catch (InterruptedException e) {
				return;
			} catch (Exception e) {
				// Server down or no internet: keep the last answer, try later.
			}
		}
	}

	private static void forget() {
		online = Set.of();
		ranks = Map.of();
		Cosmetics.setOthers(Map.of());
	}

	/** The tab list belongs to the client thread; copy it there, use it here. */
	private static Set<UUID> tabList(Minecraft mc) throws Exception {
		return CompletableFuture.supplyAsync(() -> {
			Set<UUID> ids = new LinkedHashSet<>();
			if (mc.getConnection() != null) {
				for (PlayerInfo entry : mc.getConnection().getOnlinePlayers()) {
					UUID id = Compat.profileId(entry.getProfile());
					if (id != null) ids.add(id);
				}
			}
			return ids;
		}, mc).get();
	}

	/** "singleplayer", or the address the player typed for the server they are on. */
	private static String where(Minecraft mc) {
		if (mc.isLocalServer()) return "singleplayer";
		ServerData info = mc.getCurrentServer();
		if (info == null || info.ip == null) return "";
		String address = info.ip.trim().toLowerCase(java.util.Locale.ROOT);
		return address.length() > 96 ? address.substring(0, 96) : address;
	}

	private static String version(String modId, boolean stripBuild) {
		return FabricLoader.getInstance().getModContainer(modId)
			.map(m -> m.getMetadata().getVersion().getFriendlyString())
			.map(v -> stripBuild ? v.split("\\+")[0] : v)
			.orElse("");
	}

	private static void beat(HttpClient http, UUID self, String name, String where) throws Exception {
		JsonObject json = new JsonObject();
		json.addProperty("uuid", self.toString());
		json.addProperty("name", name);
		json.addProperty("mc", MC_VERSION);
		json.addProperty("mod", MOD_VERSION);
		json.addProperty("server", where);
		String nonce = PresenceTrust.nonce();
		json.addProperty("nonce", nonce);
		// Sent even without a trusted key (others still see us online); only
		// the answer is ignored then.
		JsonObject answer = signed(http, "/v1/heartbeat", json.toString(), nonce, self.toString());
		if (answer == null) return;
		JsonElement rank = answer.get("rank");
		selfRank = rank == null || rank.isJsonNull() ? "" : rank.getAsString();
		// What the server has us wearing; absent means nothing.
		Cosmetics.heard(Cosmetics.Loadout.parse(answer.get("cosmetics")));
	}

	private static void query(HttpClient http, Set<UUID> uuids) throws Exception {
		// Nothing we could believe: do not even ask.
		if (!TRUST.hasKeys()) return;
		JsonArray array = new JsonArray();
		for (UUID uuid : uuids) array.add(uuid.toString());
		JsonObject body = new JsonObject();
		body.add("uuids", array);
		String nonce = PresenceTrust.nonce();
		body.addProperty("nonce", nonce);

		// Not believable: keep the last good online set, ranks and looks.
		JsonObject answer = signed(http, "/v1/query", body.toString(), nonce, null);
		if (answer == null) return;

		Set<UUID> fresh = new LinkedHashSet<>();
		JsonArray onlineArray = answer.getAsJsonArray("online");
		if (onlineArray != null) {
			for (JsonElement element : onlineArray) {
				UUID uuid = parse(element.getAsString());
				if (uuid != null) fresh.add(uuid);
			}
		}

		// Ranks arrived with the 1.9.0 server; an older one simply leaves them
		// out and every mango stays grey.
		Map<UUID, String> freshRanks = new HashMap<>();
		JsonElement rankElement = answer.get("ranks");
		if (rankElement != null && rankElement.isJsonObject()) {
			for (Map.Entry<String, JsonElement> entry : rankElement.getAsJsonObject().entrySet()) {
				UUID uuid = parse(entry.getKey());
				if (uuid != null && entry.getValue().isJsonPrimitive()) {
					freshRanks.put(uuid, entry.getValue().getAsString());
				}
			}
		}

		// Loadouts arrived with the 2.2 server, for MangoClient players only.
		Map<UUID, Cosmetics.Loadout> freshLooks = new HashMap<>();
		JsonElement looks = answer.get("cosmetics");
		if (looks != null && looks.isJsonObject()) {
			for (Map.Entry<String, JsonElement> entry : looks.getAsJsonObject().entrySet()) {
				UUID uuid = parse(entry.getKey());
				Cosmetics.Loadout loadout = Cosmetics.Loadout.parse(entry.getValue());
				if (uuid != null && fresh.contains(uuid) && !loadout.empty()) freshLooks.put(uuid, loadout);
			}
		}

		online = Set.copyOf(fresh);
		ranks = Map.copyOf(freshRanks);
		Cosmetics.setOthers(freshLooks);
	}

	/** {"roles":[{"id":"owner","color":"#ffc83d","label":"Owner","mango":"owner"}, ...]} */
	private static void roles(HttpClient http) throws Exception {
		if (!TRUST.hasKeys()) return;
		String nonce = PresenceTrust.nonce();
		// The nonce is url-safe by construction, so it needs no escaping.
		JsonObject answer = signed(http, "/v1/roles?nonce=" + nonce, null, nonce, null);
		if (answer == null) return;
		JsonArray list = answer.getAsJsonArray("roles");
		if (list == null) throw new IllegalStateException("no roles");
		Map<String, Integer> fresh = new HashMap<>(BUILTIN_COLORS);
		Map<String, String> freshMangos = new HashMap<>();
		for (JsonElement element : list) {
			if (!element.isJsonObject()) continue;
			JsonObject role = element.getAsJsonObject();
			JsonElement id = role.get("id");
			if (id == null || !id.isJsonPrimitive() || id.getAsString().isEmpty()) continue;
			JsonElement color = role.get("color");
			Integer rgb = color == null || !color.isJsonPrimitive() ? null : rgb(color.getAsString());
			if (rgb != null) fresh.put(id.getAsString(), rgb);
			// Older servers send no mango: the role then falls back to its colour.
			JsonElement mango = role.get("mango");
			if (mango != null && mango.isJsonPrimitive() && !mango.getAsString().isEmpty()) {
				freshMangos.put(id.getAsString(), mango.getAsString());
			}
		}
		roleColors = Map.copyOf(fresh);
		roleMangos = Map.copyOf(freshMangos);
	}

	/** "#rrggbb" to 0xrrggbb, anything else to null. */
	private static Integer rgb(String raw) {
		if (raw == null || raw.length() != 7 || raw.charAt(0) != '#') return null;
		try {
			return Integer.parseInt(raw.substring(1), 16);
		} catch (NumberFormatException e) {
			return null;
		}
	}

	private static UUID parse(String raw) {
		try {
			return UUID.fromString(raw);
		} catch (IllegalArgumentException e) {
			return null;
		}
	}

	/**
	 * A signed answer from the server (POST when {@code body} is set, GET
	 * otherwise), or null when it is not believable (see {@link PresenceTrust}):
	 * the caller then changes nothing. The signature is checked over the raw
	 * bytes, before anything is parsed.
	 */
	private static JsonObject signed(HttpClient http, String path, String body, String nonce, String selfUuid) throws Exception {
		HttpResponse<byte[]> response = exchange(http, path, body, HttpResponse.BodyHandlers.ofByteArray(), true);
		if (response.statusCode() / 100 != 2) throw new IllegalStateException("HTTP " + response.statusCode());
		try {
			return TRUST.open(response.body(), response.headers().firstValue("X-Mango-Sig").orElse(null),
				nonce, selfUuid);
		} catch (PresenceTrust.Untrusted e) {
			if (TRUST.hasKeys()) distrust(path, e.getMessage());
			return null;
		}
	}

	/** One warning per {@link #WARN_MS}, however many answers are ignored. */
	private static synchronized void distrust(String path, String why) {
		long now = System.currentTimeMillis();
		if (now - lastWarn < WARN_MS) return;
		lastWarn = now;
		int q = path.indexOf('?');
		LOG.warn("[MangoConfig] ignored an answer from the presence server ({}: {}); keeping the last good state",
			q < 0 ? path : path.substring(0, q), why);
	}

	private static final HttpClient SHARED = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();

	/** A POST to the presence server, whatever it answers. HTTPS only (no legacy fallback): it carries the cosmetics login. */
	static HttpResponse<String> request(String path, String body) throws Exception {
		return exchange(SHARED, path, body, HttpResponse.BodyHandlers.ofString(), false);
	}

	/**
	 * Tries each base in turn, moving on only when one cannot be reached at
	 * all (connect failure, timeout, TLS failure). Any answer, even an error
	 * status, ends the search: a bad answer is not a reason to try HTTP.
	 */
	private static <T> HttpResponse<T> exchange(HttpClient http, String path, String body,
			HttpResponse.BodyHandler<T> handler, boolean fallback) throws Exception {
		IOException failure = null;
		for (int i = 0; i < BASES.size(); i++) {
			if (i > 0 && !fallback) break;
			HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(BASES.get(i) + path)).timeout(TIMEOUT);
			if (body == null) {
				request.GET();
			} else {
				request.header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body));
			}
			try {
				return http.send(request.build(), handler);
			} catch (IOException e) {
				failure = e;
			}
		}
		throw failure;
	}
}
