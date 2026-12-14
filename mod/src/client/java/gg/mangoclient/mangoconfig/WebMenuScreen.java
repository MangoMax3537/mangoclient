package gg.mangoclient.mangoconfig;

import gg.mangoclient.mangoconfig.web.VanillaOptions;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gg.mangoclient.mangoconfig.web.ChromiumView;
import gg.mangoclient.mangoconfig.web.WebTexture;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Base64;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * The MangoClient menu as the launcher's own page (ui/src/ingame, built into web/menu), rendered by Chromium off screen over the
 * blurred game: the same fonts, notches, cards, settings rows and the same WebGL avatar viewer as the launcher. Without Chromium
 * (see {@link ChromiumView}) {@link #open} returns a short notice saying why the menu could not load.
 *
 * The page asks for the menu with {@code ready}; the game sends it whole through {@code window.mangoState} after that and after
 * every change. The page's actions arrive as {@code mango:<json>} console lines (see bridge.svelte.ts).
 */
public class WebMenuScreen extends UiScreen {
	private static ChromiumView view;
	/** The account's Mojang skin and capes (one per game: the session does not change while it runs). */
	private static MojangAccount account = new MojangAccount(() -> MinecraftClient.getInstance().getSession().getAccessToken());
	private int switchVersion = -1;
	private static boolean libraryAsked;
	/** Open with the account list showing (the title screen's account chip). */
	private boolean showAccounts;
	private int accountVersion = -1;
	private static final WebTexture texture = new WebTexture();
	private static boolean extracted;

	private final Screen parent;
	/** The page that was open last: the menu opens on it again. */
	private static int category;
	/** The page has loaded and said it is ready: a new menu only sends its state (no reload, no flash). */
	private static boolean pageReady;
	private Option.Key listening;
	private boolean ready;
	private long pushedAt;
	/** Ids of the entries and options in the last state sent, so the page's actions find them again. */
	private final Map<String, ModEntry> entryIds = new java.util.HashMap<>();
	private final Map<String, Option> optionIds = new java.util.HashMap<>();

	private WebMenuScreen(Screen parent) {
		super(Text.literal(MangoConfig.NAME));
		this.parent = parent;
		this.ready = pageReady;
	}

	/** Another account is signed in (AccountSwitch): its skin, capes and head are looked up again. */
	static void accountChanged() {
		account = new MojangAccount(() -> MinecraftClient.getInstance().getSession().getAccessToken());
		skinUrl = "";
		skinAt = 0;
	}

	/** The menu with the account list open (the title screen's account chip). */
	public static Screen openAccounts(Screen parent) {
		Screen s = open(parent);
		if (s instanceof WebMenuScreen w) {
			w.showAccounts = true;
			AccountSwitch.refresh();
		}
		return s;
	}

	/** The menu to show: this one when Chromium is there, else the Java one. */
	public static Screen open(Screen parent) {
		openedAt = System.nanoTime();
		// the menu is the launcher's page in Chromium; there is no other one: without it, a short notice says why
		if (System.getProperty("mangoconfig.cef", "").isEmpty()) return failed(parent, tr("Chromium is not installed yet. Start the game from the MangoClient launcher."));
		if (!WebTexture.supported()) return failed(parent, tr("Not available on this Minecraft version yet."));
		try {
			String url = page();
			if (url == null) return failed(parent, tr("The menu files are missing from the mod."));
			MinecraftClient mc = MinecraftClient.getInstance();
			int w = mc.getWindow().getFramebufferWidth(), h = mc.getWindow().getFramebufferHeight();
			if (view == null) view = ChromiumView.create(url, w, h);
			else view.resize(w, h);
			if (view == null) return failed(parent, tr("Chromium did not start."));
			view.drainActions(a -> { });
			return new WebMenuScreen(parent);
		} catch (Throwable t) {
			return failed(parent, tr("Chromium did not start.") + " (" + t.getClass().getSimpleName() + ")");
		}
	}

	/** Minecraft's own short notice: "MangoConfig failed to load" and why; OK goes back to where the menu was opened. */
	private static Screen failed(Screen parent, String reason) {
		System.out.println("[MangoConfig] menu failed to load: " + reason);
		return new net.minecraft.client.gui.screen.NoticeScreen(() -> MinecraftClient.getInstance().setScreen(parent), net.minecraft.text.Text.literal(tr("MangoConfig failed to load")), net.minecraft.text.Text.literal(reason));
	}


	public static Screen open() {
		return open(null);
	}

	/**
	 * Minecraft's own options as the launcher-style settings page (VanillaOptions), going back to {@code back}; null without
	 * Chromium (vanilla's screen shows then, with the Java row look).
	 */
	public static Screen openSettings(Screen back) {
		Screen s = open(back);
		if (!(s instanceof WebMenuScreen)) return null;
		// the options button always lands on the options overview, and does not become the tab the menu reopens on (its key); kept
		// across a vanilla screen opened from the options and back
		if (tabBefore < 0) tabBefore = category;
		category = MangoConfig.categories().size();
		settingsSeq++;
		return s;
	}

	/** Opened by the options button: the tab the menu had before, put back when it closes still on the options. -1: not so. */
	private static int tabBefore = -1;
	/** Counts the options-button openings: the page goes back to the options overview on each (Vanilla.svelte). */
	private static int settingsSeq;

	/** Vanilla's options were read for this screen (they are read when their page is first shown). */
	private boolean vanillaRead;


	/**
	 * The state as pure ASCII, everything else as \\uXXXX escapes (valid in JSON and JavaScript): the script reaches Chromium through
	 * JNI's modified UTF-8, which mangled characters beyond the basic plane (some language names arrived as question marks).
	 */
	static String ascii(String s) {
		StringBuilder b = null;
		for (int i = 0; i < s.length(); i++) {
			char c = s.charAt(i);
			if (c < 0x80) {
				if (b != null) b.append(c);
				continue;
			}
			if (b == null) b = new StringBuilder(s.length() + 64).append(s, 0, i);
			b.append(String.format("\\u%04x", (int) c));
		}
		return b == null ? s : b.toString();
	}

	// --- timing (debug): where opening the menu spends its time -----------------------------------------------------

	private static long openedAt;
	private boolean timedState, timedFrame;

	private static void time(String what) {
		if (Boolean.getBoolean("mangoconfig.webDebug")) System.out.println("[MangoConfig] open -> " + what + ": " + (System.nanoTime() - openedAt) / 1_000_000 + " ms");
	}

	private long askedAt;

	/**
	 * The page has not said it is ready to this menu (it may have said so while loading in the background, unheard): ask it every half
	 * second; a loaded page answers with "ready" and gets its state. Without this the menu stayed empty.
	 */
	private void askReady() {
		long now = System.currentTimeMillis();
		if (view == null || now - askedAt < 500) return;
		askedAt = now;
		view.eval("window.mangoHello&&window.mangoHello()");
	}

	// --- warming up ---------------------------------------------------------------------------------------------------

	/** Ticks since the game finished loading (its overlay gone): Chromium starts a moment after, so it never slows the loading. */
	private static int settledTicks;
	private static boolean warmTried;

	/**
	 * Each client tick: Chromium and the menu's page start in the background shortly after the game has loaded, so the first open
	 * of the menu is instant instead of waiting for Chromium and the page; while the menu is closed, the page's loading goes on.
	 */
	public static void onClientTick(MinecraftClient mc) {
		if (view != null) {
			if (!(mc.currentScreen instanceof WebMenuScreen)) {
				ChromiumView.pump();
				view.drainActions(a -> {
					if (a.contains("\"ready\"")) {
						pageReady = true;
						if (Boolean.getBoolean("mangoconfig.webDebug")) System.out.println("[MangoConfig] page ready in the background");
					}
				});
			}
			return;
		}
		if (warmTried || System.getProperty("mangoconfig.cef", "").isEmpty()) return;
		if (mc.getOverlay() != null) {
			settledTicks = 0;
			return;
		}
		if (++settledTicks < 60) return;
		warmTried = true;
		try {
			if (!WebTexture.supported()) return;
			String url = page();
			if (url != null) view = ChromiumView.create(url, mc.getWindow().getFramebufferWidth(), mc.getWindow().getFramebufferHeight());
		} catch (Throwable t) {
			System.out.println("[MangoConfig] menu warm-up failed (it starts when opened): " + t);
		}
	}

	// --- the page's files -----------------------------------------------------------------------------------

	/** Extracts the built menu (web/menu, listed in files.txt) into the game's cache folder once per game; its URL, or null. */
	private static String page() throws IOException {
		Path dir = FabricLoader.getInstance().getGameDir().resolve("mangoconfig-cache").resolve("menu");
		if (!extracted) {
			String list = new String(bytes("/assets/mangoconfig/web/menu/files.txt"), StandardCharsets.UTF_8);
			if (list.isBlank()) return null;
			// the list names the built files with their content hashes: the same list means the same files, already there from an
			// earlier game, and nothing is copied again (that was ~100 files on every start)
			Path stamp = dir.resolve(".files");
			boolean same = false;
			try {
				same = Files.isRegularFile(dir.resolve("ingame.html")) && Files.readString(stamp, StandardCharsets.UTF_8).equals(list);
			} catch (IOException ignored) {
				// no stamp yet: copy
			}
			for (String name : same ? new String[0] : list.split("\n")) {
				name = name.trim();
				if (name.isEmpty() || name.contains("..") || name.startsWith("/")) continue;
				Path target = dir.resolve(name).normalize();
				if (!target.startsWith(dir)) continue;
				try (InputStream in = WebMenuScreen.class.getResourceAsStream("/assets/mangoconfig/web/menu/" + name)) {
					if (in == null) continue;
					Files.createDirectories(target.getParent());
					Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
				}
			}
			if (!same) Files.writeString(stamp, list, StandardCharsets.UTF_8);
			extracted = true;
		}
		return dir.resolve("ingame.html").toUri().toString();
	}

	private static byte[] bytes(String path) {
		try (InputStream in = WebMenuScreen.class.getResourceAsStream(path)) {
			return in == null ? new byte[0] : in.readAllBytes();
		} catch (IOException e) {
			return new byte[0];
		}
	}

	// --- state ------------------------------------------------------------------------------------------

	/** The state last sent: only a changed one is sent again (the page re-renders on each, which made the 3D viewer stutter). */
	private String pushed = "";

	private boolean toldWaiting;

	private void push() {
		if (view != null && !ready && !toldWaiting && Boolean.getBoolean("mangoconfig.webDebug")) {
			toldWaiting = true;
			System.out.println("[MangoConfig] menu open, page not ready yet (pageReady=" + pageReady + ")");
		}
		if (view == null || !ready) return;
		pushedAt = System.currentTimeMillis();
		long built = System.nanoTime();
		String state = state();
		if (!timedState) {
			timedState = true;
			time("first state (built in " + (System.nanoTime() - built) / 1_000_000 + " ms)");
		}
		if (state.equals(pushed)) return;
		pushed = state;
		if (Boolean.getBoolean("mangoconfig.webDebug")) System.out.println("[MangoConfig] state pushed, " + state.length() + " chars");
		view.eval("window.mangoState&&window.mangoState(" + ascii(state) + ")");
	}

	private String state() {
		MinecraftClient mc = MinecraftClient.getInstance();
		entryIds.clear();
		optionIds.clear();
		Map<Option, String> ids = new IdentityHashMap<>();
		JsonObject s = new JsonObject();
		s.addProperty("lang", menuLang());
		s.addProperty("player", mc.getSession().getUsername());
		s.addProperty("zoom", zoom());
		s.addProperty("mc", FabricLoader.getInstance().getModContainer("minecraft").map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse(""));
		java.nio.file.Path game = FabricLoader.getInstance().getGameDir().toAbsolutePath().normalize().getFileName();
		s.addProperty("instance", game == null ? "" : game.toString());
		JsonObject bg = AccountSwitch.background();
		if (bg == null) s.add("background", com.google.gson.JsonNull.INSTANCE);
		else s.add("background", bg);
		List<Category> all = MangoConfig.categories();
		boolean vanilla = VanillaOptions.available();
		category = Math.max(0, Math.min(all.size() - (vanilla ? 0 : 1), category));
		s.addProperty("category", category);
		s.addProperty("settingsSeq", settingsSeq);
		JsonArray cats = new JsonArray();
		for (int ci = 0; ci < all.size(); ci++) {
			Category c = all.get(ci);
			JsonObject o = new JsonObject();
			o.addProperty("id", c.id);
			o.addProperty("name", tr(c.name));
			o.addProperty("kind", c.wardrobe ? "wardrobe" : c.grid() ? "grid" : "rows");
			JsonArray entries = new JsonArray();
			for (ModEntry e : c.entries) {
				String id = null;
				for (Map.Entry<String, ModEntry> known : entryIds.entrySet()) if (known.getValue() == e) id = known.getKey();
				if (id == null) {
					id = "e" + entryIds.size();
					entryIds.put(id, e);
				}
				JsonObject eo = new JsonObject();
				eo.addProperty("id", id);
				eo.addProperty("name", tr(e.name));
				eo.addProperty("description", tr(e.description));
				eo.addProperty("icon", iconName(e));
				eo.addProperty("enabled", e.enabled());
				eo.addProperty("hasSettings", e.hasSettings());
				eo.addProperty("changed", e.changed());
				eo.add("options", options(e.options, ids));
				entries.add(eo);
			}
			o.add("entries", entries);
			o.add("options", c.wardrobe ? new JsonArray() : options(c.options, ids));
			cats.add(o);
		}
		if (vanilla) {
			// Minecraft's own options, the page after the client's (see Menu.svelte's groups)
			JsonObject o = new JsonObject();
			o.addProperty("id", "minecraft");
			o.addProperty("name", tr("Game Options"));
			o.addProperty("kind", "vanilla");
			o.add("entries", new JsonArray());
			o.add("options", new JsonArray());
			cats.add(o);
			if (category == all.size()) {
				if (!vanillaRead || VanillaOptions.stale()) {
					vanillaRead = true;
					long t0 = System.nanoTime();
					VanillaOptions.read(parent);
					if (Boolean.getBoolean("mangoconfig.webDebug")) System.out.println("[MangoConfig] options read in " + (System.nanoTime() - t0) / 1_000_000 + " ms");
				}
				s.add("vanilla", VanillaOptions.refreshed());
			}
		}
		s.add("categories", cats);

		JsonObject cos = new JsonObject();
		JsonObject worn = new JsonObject();
		Cosmetics.Loadout mine = Cosmetics.mine();
		worn.addProperty("cape", mine.cape());
		worn.addProperty("wings", mine.wings());
		worn.addProperty("hat", mine.hat());
		cos.add("worn", worn);
		JsonArray items = new JsonArray();
		for (Cosmetics.Slot slot : Cosmetics.Slot.values()) {
			for (Cosmetics.Item it : Cosmetics.items(slot)) {
				JsonObject io = new JsonObject();
				io.addProperty("slot", slot.key);
				io.addProperty("id", it.id());
				io.addProperty("name", it.name());
				io.addProperty("unlocked", it.unlocked());
				io.addProperty("need", it.lockText());
				items.add(io);
			}
		}
		cos.add("items", items);
		cos.add("options", options(List.of(Cosmetics.enabled, Cosmetics.showOthers, Cosmetics.flap), ids));
		JsonArray lib = AccountSwitch.library();
		if (lib == null && AccountSwitch.available() && !libraryAsked) {
			libraryAsked = true;
			AccountSwitch.refreshLibrary();
		}
		cos.add("library", lib == null ? new JsonArray() : lib);
		cos.addProperty("libraryAvailable", AccountSwitch.available());
		cos.addProperty("saving", AccountSwitch.savingSkin());
		s.add("cosmetics", cos);
		skin(s);
		accountVersion = account.version();
		switchVersion = AccountSwitch.version();
		java.util.UUID me = gg.mangoclient.mangoconfig.compat.Compat.sessionUuid();
		JsonObject sw = AccountSwitch.view(me == null ? "" : me.toString());
		if (sw == null) s.add("switcher", com.google.gson.JsonNull.INSTANCE);
		else {
			sw.addProperty("inWorld", mc.world != null);
			sw.addProperty("open", showAccounts);
			s.add("switcher", sw);
		}
		JsonObject acc = account.view(german());
		if (acc == null) s.add("account", com.google.gson.JsonNull.INSTANCE);
		else s.add("account", acc);
		return s.toString();
	}

	/** The player's skin as the game has it, as a data URL (the 3D viewer reads it into WebGL). */
	private static String skinUrl = "";
	private static boolean skinSlim;
	private static long skinAt;

	/** The player's skin as a data URL ("" when the game has none yet), for the title screen's account chip. */
	static String skinDataUrl() {
		JsonObject o = new JsonObject();
		skin(o);
		return o.get("skin").getAsString();
	}

	private static void skin(JsonObject s) {
		if (!skinUrl.isEmpty() && System.currentTimeMillis() - skinAt < 5000) {
			s.addProperty("skin", skinUrl);
			s.addProperty("slim", skinSlim);
			return;
		}
		skinAt = System.currentTimeMillis();
		try {
			Path file = FabricLoader.getInstance().getGameDir().resolve("mangoconfig-cache").resolve("skin.png");
			Boolean slim = SkinPreview.exportSkin(file);
			if (slim == null) {
				s.addProperty("skin", "");
				s.addProperty("slim", false);
				return;
			}
			skinUrl = "data:image/png;base64," + Base64.getEncoder().encodeToString(Files.readAllBytes(file));
			skinSlim = slim;
			s.addProperty("skin", skinUrl);
			s.addProperty("slim", slim);
		} catch (IOException e) {
			s.addProperty("skin", "");
			s.addProperty("slim", false);
		}
	}

	private static String iconName(ModEntry e) {
		if (e.icon == null) return null;
		String path = e.icon.on().getPath();
		String name = path.substring(path.lastIndexOf('/') + 1);
		return name.endsWith("_on.png") ? name.substring(0, name.length() - "_on.png".length()) : name;
	}

	private JsonArray options(List<Option> list, Map<Option, String> ids) {
		JsonArray out = new JsonArray();
		for (Option o : list) {
			String id = ids.computeIfAbsent(o, k -> "o" + ids.size());
			optionIds.put(id, o);
			JsonObject j = new JsonObject();
			j.addProperty("id", id);
			j.addProperty("key", o.key);
			j.addProperty("label", tr(o.label));
			if (!o.hint.isEmpty()) j.addProperty("hint", o.hint);
			j.addProperty("changed", o.changed());
			if (o instanceof Option.Bool b) {
				j.addProperty("kind", "bool");
				j.addProperty("value", b.get());
			} else if (o instanceof Option.Range r) {
				j.addProperty("kind", "range");
				j.addProperty("value", r.get());
				j.addProperty("min", r.min);
				j.addProperty("max", r.max());
				j.addProperty("step", r.stepSize());
				j.addProperty("display", tr(r.display()));
			} else if (o instanceof Option.Colour c) {
				j.addProperty("kind", "colour");
				j.addProperty("value", c.get() & 0xFFFFFFFFL);
			} else if (o instanceof Option.Choice c) {
				j.addProperty("kind", "choice");
				j.addProperty("value", c.get());
				JsonArray values = new JsonArray();
				for (String v : c.values) values.add(tr(v));
				j.add("values", values);
			} else if (o instanceof Option.Key k) {
				j.addProperty("kind", "key");
				j.addProperty("display", k.display());
				j.addProperty("listening", k.listening);
			} else if (o instanceof Option.Section) {
				j.addProperty("kind", "section");
			} else if (o instanceof Option.Readout r) {
				j.addProperty("kind", "readout");
				j.addProperty("display", tr(r.value.get()));
			} else {
				continue;
			}
			out.add(j);
		}
		return out;
	}

	/** The page's CSS zoom: the launcher's density (one CSS pixel per real pixel at 900 px tall), never under 0.85. */
	private static double zoom() {
		int h = MinecraftClient.getInstance().getWindow().getFramebufferHeight();
		double z = Math.max(0.85, Math.min(3.0, h / 900.0));
		return Math.round(z * 1000) / 1000.0;
	}

	// --- actions ------------------------------------------------------------------------------------------------

	private void act(String json) {
		JsonObject a;
		try {
			a = JsonParser.parseString(json).getAsJsonObject();
		} catch (RuntimeException e) {
			return;
		}
		String t = str(a, "t");
		MinecraftClient mc = MinecraftClient.getInstance();
		switch (t) {
			case "ready" -> {
				ready = true;
				pageReady = true;
				pushed = "";
			}
			case "close" -> close();
			case "page" -> category = a.has("index") ? a.get("index").getAsInt() : category;
			case "toggle" -> {
				ModEntry e = entryIds.get(str(a, "entry"));
				if (e != null) {
					e.toggle();
					Ui.click();
				}
			}
			case "reset" -> {
				ModEntry e = entryIds.get(str(a, "entry"));
				if (e != null) e.reset();
			}
			case "set" -> set(optionIds.get(str(a, "id")), a.get("value"));
			case "resetOption" -> {
				Option o = optionIds.get(str(a, "id"));
				if (o != null) {
					o.reset();
					MangoConfig.save();
				}
			}
			case "listen" -> {
				if (optionIds.get(str(a, "id")) instanceof Option.Key k) {
					stopListening();
					listening = k;
					k.listening = true;
				}
			}
			case "wear" -> wear(str(a, "slot"), str(a, "id"));
			case "accounts" -> {
				showAccounts = a.has("open") && a.get("open").getAsBoolean();
				if (showAccounts) AccountSwitch.refresh();
			}
			case "switch" -> AccountSwitch.switchTo(str(a, "uuid"), german(), () -> {
				showAccounts = false;
				pushed = "";
			});
			case "librarySave" -> {
				byte[] png = account.skinPng();
				if (png != null) AccountSwitch.saveSkin(png, MinecraftClient.getInstance().getSession().getUsername(), account.slim());
			}
			case "libraryWear" -> {
				String id = str(a, "id");
				byte[] png = AccountSwitch.libraryPng(id);
				if (png != null) account.upload(png, AccountSwitch.librarySlim(id), german());
			}
			case "variant" -> account.setVariant(a.has("slim") && a.get("slim").getAsBoolean(), german());
			case "mojangCape" -> account.setCape(str(a, "id"), german());
			case "uploadSkin" -> {
				try {
					account.upload(Base64.getDecoder().decode(str(a, "png")), a.has("slim") && a.get("slim").getAsBoolean(), german());
				} catch (IllegalArgumentException e) {
					return;
				}
			}
			case "editHud" -> mc.setScreen(new HudEditorScreen(this));
			case "vset" -> VanillaOptions.set(str(a, "id"), a.get("value"));
			case "vlisten" -> {
				stopListening();
				VanillaOptions.listen(str(a, "id"));
			}
			case "vresetKey" -> VanillaOptions.resetKey(str(a, "id"));
			case "vresetKeys" -> VanillaOptions.resetAllKeys();
			case "vlang" -> VanillaOptions.language(str(a, "code"));
			case "vopen" -> {
				// what the row opens replaces this screen; coming back (its Done) opens the page anew (VanillaOptions.replace)
				MangoConfig.save();
				VanillaOptions.open(str(a, "id"));
				return;
			}
			default -> {
				return;
			}
		}
		push();
	}

	private static void set(Option o, JsonElement v) {
		if (o == null || v == null || v.isJsonNull()) return;
		try {
			if (o instanceof Option.Bool b) {
				b.set(v.getAsBoolean());
				Ui.click();
			} else if (o instanceof Option.Range r) r.set(v.getAsInt());
			else if (o instanceof Option.Colour c) c.set((int) v.getAsLong());
			else if (o instanceof Option.Choice c) c.set(v.getAsInt());
			else return;
		} catch (RuntimeException e) {
			return;
		}
		MangoConfig.save();
	}

	private static void wear(String slotKey, String id) {
		for (Cosmetics.Slot slot : Cosmetics.Slot.values()) {
			if (!slot.key.equals(slotKey)) continue;
			if (id.isEmpty()) {
				Cosmetics.clear(slot);
				return;
			}
			for (Cosmetics.Item it : Cosmetics.items(slot)) {
				if (it.id().equals(id) && it.unlocked() && !Cosmetics.wearing(it)) Cosmetics.toggle(it);
			}
		}
	}

	/** The menu's words in the game's language: English is the source, German comes from lang/menu_de.json. */
	private static java.util.Map<String, String> german;

	static String tr(String english) {
		if (english == null || english.isEmpty() || !german()) return english;
		if (german == null) {
			java.util.Map<String, String> map = new java.util.HashMap<>();
			try {
				JsonObject o = JsonParser.parseString(new String(bytes("/assets/mangoconfig/lang/menu_de.json"), StandardCharsets.UTF_8)).getAsJsonObject();
				for (java.util.Map.Entry<String, JsonElement> e : o.entrySet()) map.put(e.getKey(), e.getValue().getAsString());
			} catch (RuntimeException e) {
				// no translation: English
			}
			german = map;
		}
		String t = german.get(english);
		if (t != null) return t;
		// a number with a unit ("12 chunks"), and the module count ("2 of 22 HUD modules")
		java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(-?[0-9.,]+)( [a-zA-Z%]+)$").matcher(english);
		if (m.matches() && german.containsKey(m.group(2))) return m.group(1) + german.get(m.group(2));
		m = java.util.regex.Pattern.compile("^([0-9]+) of ([0-9]+) HUD modules$").matcher(english);
		if (m.matches()) return m.group(1) + " von " + m.group(2) + " HUD-Modulen";
		return english;
	}

	private static boolean german() {
		return "de".equals(menuLang());
	}

	/**
	 * The menu's language: the game's when it is German or English (the two the menu has), else the launcher's (it comes with the
	 * background through the bridge), else English.
	 */
	static String menuLang() {
		String lang = MinecraftClient.getInstance().options.language;
		if (lang != null && lang.startsWith("de")) return "de";
		if (lang != null && lang.startsWith("en")) return "en";
		JsonObject bg = AccountSwitch.background();
		String launcher = bg != null && bg.has("lang") ? bg.get("lang").getAsString() : "";
		return "de".equals(launcher) ? "de" : "en";
	}

	private static String str(JsonObject o, String key) {
		JsonElement e = o.get(key);
		return e == null || e.isJsonNull() ? "" : e.getAsString();
	}

	private void stopListening() {
		VanillaOptions.stopListening();
		if (listening != null) listening.listening = false;
		listening = null;
	}

	// --- the screen ---------------------------------------------------------------------------------------------

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		// vanilla's menu background and blur behind the page (the page puts the launcher's scrim over it)
		super.render(ctx, mouseX, mouseY, delta);
		if (view == null) return;
		MinecraftClient mc = MinecraftClient.getInstance();
		view.resize(mc.getWindow().getFramebufferWidth(), mc.getWindow().getFramebufferHeight());
		float s = Ui.px();
		ChromiumView.pump();
		view.mouseMove(Math.round(mouseX * s), Math.round(mouseY * s));
		List<String> actions = new ArrayList<>();
		view.drainActions(actions::add);
		boolean fresh = view.dirty;
		texture.upload(view);
		if (fresh && timedState && !timedFrame) {
			timedFrame = true;
			time("first frame drawn after the state");
		}
		texture.draw(ctx, s);
		// after the frame: an action may leave this screen
		for (String a : actions) act(a);
		// readouts (FPS, ping and the like) and the skin change by themselves
		if (!ready) askReady();
		if (ready && (System.currentTimeMillis() - pushedAt > 1000 || account.version() != accountVersion || AccountSwitch.version() != switchVersion)) push();
	}

	/**
	 * While a key bind waits for its key, a mouse button binds too (side buttons 4 and 5, the middle button, any other), as in vanilla.
	 * Not marked @Override: only the versions with the key binds page have the hook.
	 */
	protected boolean onMouseButton(int button) {
		if (!VanillaOptions.listening()) return false;
		VanillaOptions.bindMouse(button);
		push();
		return true;
	}

	/** A press began in this screen: only then is its release passed on. */
	private boolean pressed;

	@Override
	protected boolean onMouseDown(double mx, double my) {
		if (view == null) return false;
		pressed = true;
		float s = Ui.px();
		view.mouseDown((int) Math.round(mx * s), (int) Math.round(my * s), 0);
		return true;
	}

	@Override
	protected boolean onMouseUp(double mx, double my) {
		// the click that opened the menu (on the title screen, or the options button) ends here: its release is not the page's,
		// and on the page beside the window it closed the menu again at once
		if (view == null || !pressed) return false;
		pressed = false;
		float s = Ui.px();
		view.mouseUp((int) Math.round(mx * s), (int) Math.round(my * s), 0);
		return true;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
		if (view == null) return false;
		float s = Ui.px();
		view.scroll((int) Math.round(mouseX * s), (int) Math.round(mouseY * s), vertical * SCROLL);
		return true;
	}

	/** Chromium's wheel units per notch of the mouse wheel. */
	private static final double SCROLL = Double.parseDouble(System.getProperty("mangoconfig.webScroll", "2"));

	@Override
	protected boolean onKeyDown(int key) {
		if (VanillaOptions.listening()) {
			VanillaOptions.bindKey(key);
			push();
			return true;
		}
		if (listening != null) {
			if (key != GLFW.GLFW_KEY_ESCAPE) {
				listening.value = key;
				MangoConfig.save();
			}
			stopListening();
			push();
			return true;
		}
		if (key == Mods.openKey.value) return true;
		if (key == GLFW.GLFW_KEY_ESCAPE || view == null) return false;
		view.keyDown(key, 0, 0);
		view.keyUp(key, 0, 0);
		return true;
	}

	@Override
	protected boolean onCharTyped(char chr) {
		if (view == null || listening != null || VanillaOptions.listening()) return false;
		view.typed(chr, 0);
		return true;
	}

	@Override
	public void close() {
		if (tabBefore >= 0 && category == MangoConfig.categories().size()) category = tabBefore;
		tabBefore = -1;
		stopListening();
		MangoConfig.save();
		if (vanillaRead) VanillaOptions.finish();
		MinecraftClient.getInstance().setScreen(parent);
	}

	@Override
	public boolean shouldPause() {
		return false;
	}

	/** The game is closing (see MinecraftClientMixin): the page goes; Chromium itself goes with the title screen's. */
	public static void shutdown() {
		pageReady = false;
		if (view != null) view.close();
		view = null;
		texture.release();
	}
}
