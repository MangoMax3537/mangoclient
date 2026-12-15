package gg.mangoclient.mangoconfig;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gg.mangoclient.mangoconfig.compat.Compat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Identifier;

import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * Capes, wings and hats: what there is, what you wear, and what everyone
 * around you wears.
 *
 * Your own pick is a setting like any other and is drawn straight away, even
 * offline. Other players' picks come with the presence query, so only people
 * on MangoClient show any. To show yours to them, the pick is sent to the
 * presence server, which first has Mojang confirm the account is really yours
 * (the same "joined a server" check every Minecraft server does at login), so
 * nobody can dress somebody else up.
 *
 * The catalogue here mirrors the server's in server/cosmetics.go.
 */
public final class Cosmetics {
	private Cosmetics() {
	}

	public enum Slot {
		CAPE("cape", "Capes"), WINGS("wings", "Wings"), HAT("hat", "Hats");

		public final String key;
		public final String title;

		Slot(String key, String title) {
			this.key = key;
			this.title = title;
		}
	}

	/** {@code need}: "" anyone, "plus" Mango+ and staff, "staff" staff only. */
	public record Item(Slot slot, String id, String name, String need) {
		public Identifier preview() {
			String prefix = slot == Slot.CAPE ? "cape" : slot == Slot.WINGS ? "wings" : "hat";
			return Identifier.of("mangoconfig", "textures/cosmetics/preview/" + prefix + "_" + id + ".png");
		}

		public boolean unlocked() {
			String rank = Presence.selfRank();
			return switch (need) {
				// Every role is Mango+ or above, custom ones included.
				case "plus" -> !rank.isEmpty();
				case "staff" -> rank.equals("owner") || rank.equals("engineer") || rank.equals("support");
				default -> true;
			};
		}

		public String lockText() {
			return need.equals("staff") ? "Staff only" : need.equals("plus") ? "Mango+" : "";
		}
	}

	public static final List<Item> CAPES = List.of(
		new Item(Slot.CAPE, "mango", "Mango", ""),
		new Item(Slot.CAPE, "sunset", "Sunset", ""),
		new Item(Slot.CAPE, "midnight", "Midnight", ""),
		new Item(Slot.CAPE, "aurora", "Aurora", ""),
		new Item(Slot.CAPE, "ocean", "Ocean", ""),
		new Item(Slot.CAPE, "sakura", "Sakura", ""),
		new Item(Slot.CAPE, "ember", "Ember", ""),
		new Item(Slot.CAPE, "forest", "Forest", ""),
		new Item(Slot.CAPE, "plus", "Mango+", "plus"),
		new Item(Slot.CAPE, "staff", "Staff", "staff"));
	public static final List<Item> WINGS = List.of(
		new Item(Slot.WINGS, "angel", "Angel", ""),
		new Item(Slot.WINGS, "demon", "Demon", ""),
		new Item(Slot.WINGS, "butterfly", "Butterfly", ""),
		new Item(Slot.WINGS, "phoenix", "Phoenix", ""),
		new Item(Slot.WINGS, "crystal", "Crystal", ""));
	public static final List<Item> HATS = List.of(
		new Item(Slot.HAT, "crown", "Crown", ""),
		new Item(Slot.HAT, "tophat", "Top Hat", ""),
		new Item(Slot.HAT, "halo", "Halo", ""),
		new Item(Slot.HAT, "horns", "Horns", ""),
		new Item(Slot.HAT, "mango", "Mango", ""));

	public static List<Item> items(Slot slot) {
		return switch (slot) {
			case CAPE -> CAPES;
			case WINGS -> WINGS;
			case HAT -> HATS;
		};
	}

	/** What one player wears; "" is an empty slot. */
	public record Loadout(String cape, String wings, String hat) {
		public static final Loadout EMPTY = new Loadout("", "", "");

		public boolean empty() {
			return cape.isEmpty() && wings.isEmpty() && hat.isEmpty();
		}

		public String get(Slot slot) {
			return switch (slot) {
				case CAPE -> cape;
				case WINGS -> wings;
				case HAT -> hat;
			};
		}

		static Loadout parse(JsonElement element) {
			if (element == null || !element.isJsonObject()) return EMPTY;
			JsonObject o = element.getAsJsonObject();
			return new Loadout(known(Slot.CAPE, o.get("cape")), known(Slot.WINGS, o.get("wings")), known(Slot.HAT, o.get("hat")));
		}

		/** Ids this build does not know are dropped: a newer server may have more. */
		private static String known(Slot slot, JsonElement e) {
			if (e == null || !e.isJsonPrimitive()) return "";
			String id = e.getAsString();
			for (Item item : items(slot)) if (item.id.equals(id)) return id;
			return "";
		}
	}

	// --- settings -------------------------------------------------------------

	public static final Option.Bool enabled = new Option.Bool("cosmetics", "Show Cosmetics", true);
	public static final Option.Bool showOthers = new Option.Bool("cosmeticsOthers", "Others' Cosmetics", true);
	public static final Option.Bool flap = new Option.Bool("cosmeticsFlap", "Animate Wings", true);

	static {
		enabled.hint("Capes, wings and hats, on you and on others.");
		showOthers.hint("What other MangoClient players wear.");
		flap.hint("Wings beat slowly instead of holding still.");
	}

	private static final Option.Choice cape = choice("cosmeticCape", CAPES);
	private static final Option.Choice wings = choice("cosmeticWings", WINGS);
	private static final Option.Choice hat = choice("cosmeticHat", HATS);

	private static Option.Choice choice(String key, List<Item> items) {
		String[] values = new String[items.size() + 1];
		values[0] = "";
		for (int i = 0; i < items.size(); i++) values[i + 1] = items.get(i).id;
		return new Option.Choice(key, key, 0, values);
	}

	private static Option.Choice option(Slot slot) {
		return switch (slot) {
			case CAPE -> cape;
			case WINGS -> wings;
			case HAT -> hat;
		};
	}

	public static List<Option> all() {
		return List.of(enabled, showOthers, flap, cape, wings, hat);
	}

	/** What you have picked, whether or not the server has it yet. */
	public static Loadout mine() {
		return new Loadout(cape.value(), wings.value(), hat.value());
	}

	public static boolean wearing(Item item) {
		return option(item.slot).value().equals(item.id);
	}

	/** Puts an item on, or takes it off if it is already on. */
	public static void toggle(Item item) {
		Option.Choice o = option(item.slot);
		if (o.value().equals(item.id)) o.set(0);
		else if (item.unlocked()) {
			for (int i = 0; i < o.values.length; i++) if (o.values[i].equals(item.id)) o.set(i);
		}
		MangoConfig.save();
		syncSoon();
		AccountSwitch.reportLoadout(mine());
	}

	public static void clear(Slot slot) {
		option(slot).set(0);
		MangoConfig.save();
		syncSoon();
		AccountSwitch.reportLoadout(mine());
	}

	// --- who wears what ---------------------------------------------------------

	/** The loadouts the presence server sent for the players around us. */
	private static volatile Map<UUID, Loadout> others = Map.of();

	static void setOthers(Map<UUID, Loadout> fresh) {
		others = Map.copyOf(fresh);
	}

	/** What to draw on this player; null for nothing. Called from render code. */
	public static Loadout of(UUID uuid) {
		if (uuid == null || !enabled.value) return null;
		var session = MinecraftClient.getInstance().getSession();
		if (uuid.equals(gg.mangoclient.mangoconfig.compat.Bridge.sessionUuid(MinecraftClient.getInstance()))) {
			Loadout own = mine();
			return own.empty() ? null : own;
		}
		if (!showOthers.value) return null;
		return others.get(uuid);
	}

	public static Identifier capeTexture(String id) {
		return Identifier.of("mangoconfig", "textures/cosmetics/capes/" + id + ".png");
	}

	public static Identifier wingTexture(String id) {
		return Identifier.of("mangoconfig", "textures/cosmetics/wings/" + id + ".png");
	}

	// --- sync -------------------------------------------------------------------

	public enum Status {
		LOCAL("Not synced yet"),
		SYNCING("Syncing…"),
		SYNCED("Synced: everyone on MangoClient sees it"),
		OFFLINE("Offline account: only you see it"),
		FAILED("Sync failed, will retry");

		public final String text;

		Status(String text) {
			this.text = text;
		}
	}

	private static volatile Status status = Status.LOCAL;
	private static volatile String detail = "";
	/** The loadout the server holds for us, as of the last heartbeat or sync. */
	private static volatile Loadout onServer = null;
	private static volatile boolean autoTried;

	private static final ScheduledExecutorService WORKER = Executors.newSingleThreadScheduledExecutor(r -> {
		Thread t = new Thread(r, "MangoConfig-Cosmetics");
		t.setDaemon(true);
		return t;
	});
	private static ScheduledFuture<?> pending;

	public static Status status() {
		return status;
	}

	public static String detail() {
		return detail;
	}

	/** Gathers a few quick clicks into one sync. */
	public static synchronized void syncSoon() {
		if (pending != null) pending.cancel(false);
		status = Status.SYNCING;
		pending = WORKER.schedule(Cosmetics::sync, 1200, TimeUnit.MILLISECONDS);
	}

	/**
	 * The heartbeat's answer: what the server has for us. Once a session, if
	 * that is not what we picked (changed while offline, say), send ours.
	 */
	static void heard(Loadout server) {
		onServer = server;
		Loadout own = mine();
		if (own.equals(server)) {
			if (status == Status.LOCAL) status = Status.SYNCED;
			return;
		}
		if (!autoTried && status != Status.SYNCING) {
			autoTried = true;
			syncSoon();
		}
	}

	private static void sync() {
		Loadout want = mine();
		try {
			MinecraftClient mc = MinecraftClient.getInstance();
			var session = mc.getSession();
			UUID uuid = gg.mangoclient.mangoconfig.compat.Bridge.sessionUuid(mc);
			String token = session.getAccessToken();
			if (uuid == null || token == null || token.length() < 20) {
				status = Status.OFFLINE;
				detail = "";
				return;
			}

			JsonObject ask = new JsonObject();
			ask.addProperty("uuid", uuid.toString());
			HttpResponse<String> challenge = Presence.request("/v1/cosmetics/challenge", ask.toString());
			if (challenge.statusCode() != 200) throw new IllegalStateException(error(challenge));
			String serverId = JsonParser.parseString(challenge.body()).getAsJsonObject().get("serverId").getAsString();

			try {
				gg.mangoclient.mangoconfig.compat.Bridge.joinServer(mc, uuid, token, serverId);
			} catch (Exception e) {
				// Not a premium session, or one Mojang no longer accepts.
				status = Status.OFFLINE;
				detail = "";
				return;
			}

			JsonObject set = new JsonObject();
			set.addProperty("uuid", uuid.toString());
			set.addProperty("name", session.getUsername());
			set.addProperty("serverId", serverId);
			set.addProperty("cape", want.cape());
			set.addProperty("wings", want.wings());
			set.addProperty("hat", want.hat());
			HttpResponse<String> done = Presence.request("/v1/cosmetics/set", set.toString());
			if (done.statusCode() != 200) throw new IllegalStateException(error(done));
			onServer = want;
			// Picked again while this was on its way: that pick is already queued.
			if (status == Status.SYNCING && pending != null && !pending.isDone() && pending.getDelay(TimeUnit.MILLISECONDS) > 0) return;
			status = Status.SYNCED;
			detail = "";
		} catch (Exception e) {
			status = Status.FAILED;
			detail = e.getMessage() == null ? "" : e.getMessage();
			synchronized (Cosmetics.class) {
				pending = WORKER.schedule(Cosmetics::sync, 60, TimeUnit.SECONDS);
			}
		}
	}

	private static String error(HttpResponse<String> response) {
		try {
			JsonElement e = JsonParser.parseString(response.body()).getAsJsonObject().get("error");
			if (e != null) return e.getAsString();
		} catch (Exception ignored) {
		}
		return "HTTP " + response.statusCode();
	}
}
