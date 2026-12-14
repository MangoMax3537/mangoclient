package gg.mangoclient.mangoconfig.web;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gg.mangoclient.mangoconfig.ClientTheme;
import gg.mangoclient.mangoconfig.WebMenuScreen;
import gg.mangoclient.mangoconfig.compat.Compat;
import gg.mangoclient.mangoconfig.mixin.CyclingButtonAccessor;
import gg.mangoclient.mangoconfig.mixin.GameOptionsScreenAccessor;
import gg.mangoclient.mangoconfig.mixin.OptionsScreenAccessor;
import gg.mangoclient.mangoconfig.mixin.SliderAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.option.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screen.option.ChatOptionsScreen;
import net.minecraft.client.gui.screen.option.ControlsOptionsScreen;
import net.minecraft.client.gui.screen.option.CreditsAndAttributionScreen;
import net.minecraft.client.gui.screen.option.FontOptionsScreen;
import net.minecraft.client.gui.screen.option.GameOptionsScreen;
import net.minecraft.client.gui.screen.option.KeybindsScreen;
import net.minecraft.client.gui.screen.option.LanguageOptionsScreen;
import net.minecraft.client.gui.screen.option.OnlineOptionsScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.option.SkinOptionsScreen;
import net.minecraft.client.gui.screen.option.SoundOptionsScreen;
import net.minecraft.client.gui.screen.option.TelemetryInfoScreen;
import net.minecraft.client.gui.screen.option.VideoOptionsScreen;
import net.minecraft.client.gui.screen.pack.PackScreen;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.CyclingButtonWidget;
import net.minecraft.client.gui.widget.LockButtonWidget;
import net.minecraft.client.gui.widget.OptionListWidget;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.option.SimpleOption;
import net.minecraft.client.util.InputUtil;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Vanilla's options, read from vanilla's own screens, for the launcher-style options page (WebMenuScreen, Vanilla.svelte).
 *
 * The options screen is built off screen and each of its buttons pressed while {@link #capturing}: the screen a button would
 * open is caught instead of shown (SetScreenMixin). The page keeps vanilla's structure: the options screen's own options, then
 * one page per button. A vanilla options screen (one with an option list) is a page of its options, read from its widgets
 * (cycling buttons are switches or choices, sliders are sliders); the key binds and the languages get pages of their own; any
 * other screen (resource packs, credits, a screen a mod put in vanilla's place) is a card that opens it. A value changes through
 * the widget exactly as a click would, so every callback vanilla or a mod hooked runs. 1.21.11.
 */
public final class VanillaOptions {
	private VanillaOptions() {
	}

	/** An option list's section heading (OptionHeaderMixin). */
	public interface HeaderView {
		Text mangoconfig$title();
	}

	/** An option list's row and its widgets (OptionRowMixin). */
	public interface RowView {
		List<ClickableWidget> mangoconfig$widgets();
	}

	private static boolean capturing;
	private static Screen caught;

	/** The current reading: where the page goes back to, its widgets by id, and the screens read (for their closing work). */
	private static Screen parent;
	private static final Map<String, ClickableWidget> widgets = new HashMap<>();
	private static final List<GameOptionsScreen> read = new ArrayList<>();
	private static final Set<Screen> readSet = Collections.newSetFromMap(new IdentityHashMap<>());
	/** Screen classes already read: a screen that links back to one (accessibility to controls) adds nothing. */
	private static final Set<Class<?>> seen = new HashSet<>();
	private static JsonObject sections;

	public static boolean available() {
		return true;
	}

	/** SetScreenMixin: true when the screen was caught (not to be shown). */
	public static boolean capture(Screen screen) {
		if (!capturing) return false;
		caught = screen;
		return true;
	}

	/** SetScreenMixin: vanilla's options screen (or one the page read, when its own Done goes back) as the page; null to show it. */
	public static Screen replace(Screen screen) {
		if (screen == null || !ClientTheme.vanillaSkin.get()) return null;
		Screen back;
		if (screen.getClass() == OptionsScreen.class) back = ((OptionsScreenAccessor) screen).mangoconfig$parent();
		else if (readSet.contains(screen) && parent != null) back = parent;
		else return null;
		return WebMenuScreen.openSettings(back);
	}

	// --- reading ------------------------------------------------------------------------------------------------------

	/** Reads vanilla's options anew for a page that goes back to {@code back}. */
	public static void read(Screen back) {
		finish();
		parent = back;
		MinecraftClient mc = MinecraftClient.getInstance();
		int w = mc.getWindow().getScaledWidth(), h = mc.getWindow().getScaledHeight();
		OptionsScreen options = new OptionsScreen(back, mc.options);
		Compat.initScreen(options, mc, w, h);
		JsonArray general = new JsonArray();
		JsonArray pages = new JsonArray();
		for (Element e : options.children()) {
			if (!(e instanceof ClickableWidget widget) || !widget.visible) continue;
			if (widget instanceof CyclingButtonWidget<?> || widget instanceof SliderWidget) general.add(row(widget));
			else if (widget instanceof LockButtonWidget lock) general.add(lock(lock));
			else if (widget instanceof PressableWidget) {
				JsonObject page = page(widget, w, h, pages.size());
				if (page != null) pages.add(page);
			}
		}
		JsonObject out = new JsonObject();
		out.add("general", general);
		out.add("pages", pages);
		sections = out;
	}

	/** The page a button of the options screen opens: its own options, the key binds, the languages, or a screen to open. */
	private static JsonObject page(ClickableWidget button, int w, int h, int index) {
		if (!button.active || button.getMessage().getString().isBlank() || button instanceof LockButtonWidget) return null;
		JsonObject p = new JsonObject();
		p.addProperty("id", "p" + index);
		p.addProperty("title", label(button.getMessage()));
		// screens that do real work when built (the resource packs list scans every pack) and are no list of options anyway: a card
		// that opens them, without building them first
		String known = button.getMessage().getContent() instanceof net.minecraft.text.TranslatableTextContent t ? switch (t.getKey()) {
			case "options.resourcepack" -> "packs";
			case "options.telemetry" -> "telemetry";
			case "options.credits_and_attribution" -> "credits";
			default -> null;
		} : null;
		if (known != null) {
			p.addProperty("icon", known);
			p.addProperty("kind", "link");
			p.addProperty("link", link(button).get("id").getAsString());
			return p;
		}
		Screen target = catchScreen(button);
		if (target == null || target == parent) return null;
		p.addProperty("icon", icon(target));
		JsonArray rows = new JsonArray();
		if (target instanceof LanguageOptionsScreen g) {
			p.addProperty("kind", "language");
			// its own options (unicode font and the like) sit under the list
			if (vanilla(target)) options(g, rows, w, h, 1);
		} else if (target instanceof KeybindsScreen) {
			p.addProperty("kind", "keys");
		} else if (target instanceof GameOptionsScreen g && vanilla(target) && options(g, rows, w, h, 0)) {
			p.addProperty("kind", "options");
		} else {
			p.addProperty("kind", "link");
			p.addProperty("link", link(button).get("id").getAsString());
			return p;
		}
		p.add("rows", rows);
		return p;
	}

	private static boolean vanilla(Screen s) {
		return s.getClass().getName().startsWith("net.minecraft.");
	}

	/** An options screen's rows into {@code rows}; false when it has no option list. A screen inside it adds its rows under a heading. */
	private static boolean options(GameOptionsScreen g, JsonArray rows, int w, int h, int depth) {
		if (seen.contains(g.getClass())) return true;
		Compat.initScreen(g, MinecraftClient.getInstance(), w, h);
		OptionListWidget body = ((GameOptionsScreenAccessor) g).mangoconfig$body();
		if (body == null) return false;
		seen.add(g.getClass());
		read.add(g);
		readSet.add(g);
		for (Element e : body.children()) {
			if (e instanceof HeaderView hv) {
				JsonObject r = new JsonObject();
				r.addProperty("kind", "heading");
				r.addProperty("label", hv.mangoconfig$title().getString());
				rows.add(r);
			} else if (e instanceof RowView rv) {
				for (ClickableWidget cw : rv.mangoconfig$widgets()) {
					if (cw instanceof CyclingButtonWidget<?> || cw instanceof SliderWidget) rows.add(row(cw));
					else if (cw instanceof PressableWidget && cw.active && !cw.getMessage().getString().isBlank()) nested(cw, rows, w, h, depth);
				}
			}
		}
		return true;
	}

	/** A button inside an options screen: the key binds as their page, another options screen inline, anything else to open. */
	private static void nested(ClickableWidget button, JsonArray rows, int w, int h, int depth) {
		Screen target = catchScreen(button);
		if (target == null || target == parent || seen.contains(target.getClass())) return;
		if (target instanceof KeybindsScreen) {
			JsonObject r = new JsonObject();
			r.addProperty("kind", "page");
			r.addProperty("page", "keys");
			r.addProperty("label", label(button.getMessage()));
			rows.add(r);
			return;
		}
		if (target instanceof GameOptionsScreen g && vanilla(target) && depth < 1) {
			JsonObject head = new JsonObject();
			head.addProperty("kind", "heading");
			head.addProperty("label", label(button.getMessage()));
			int at = rows.size();
			rows.add(head);
			if (options(g, rows, w, h, depth + 1)) return;
			rows.remove(at);
		}
		rows.add(link(button));
	}

	/** The icon of a page's card (mapped to Phosphor glyphs in Vanilla.svelte). */
	private static String icon(Screen s) {
		if (s instanceof SkinOptionsScreen) return "skin";
		if (s instanceof SoundOptionsScreen) return "sound";
		if (s instanceof VideoOptionsScreen) return "video";
		if (s instanceof ControlsOptionsScreen || s instanceof KeybindsScreen) return "controls";
		if (s instanceof LanguageOptionsScreen) return "language";
		if (s instanceof ChatOptionsScreen) return "chat";
		if (s instanceof PackScreen) return "packs";
		if (s instanceof AccessibilityOptionsScreen) return "accessibility";
		if (s instanceof TelemetryInfoScreen) return "telemetry";
		if (s instanceof CreditsAndAttributionScreen) return "credits";
		if (s instanceof OnlineOptionsScreen) return "online";
		if (s instanceof FontOptionsScreen) return "font";
		return vanilla(s) ? "other" : "mod";
	}

	/** Presses {@code button} and catches the screen it would open (null when it opens none). */
	private static Screen catchScreen(ClickableWidget button) {
		capturing = true;
		caught = null;
		try {
			Compat.press(button);
		} catch (RuntimeException e) {
			caught = null;
		} finally {
			capturing = false;
		}
		return caught;
	}

	private static JsonObject row(ClickableWidget w) {
		String id = "w" + widgets.size();
		widgets.put(id, w);
		JsonObject r = new JsonObject();
		r.addProperty("id", id);
		fill(r, w);
		return r;
	}

	/** A row's kind, label and current value from its widget. */
	private static void fill(JsonObject r, ClickableWidget w) {
		r.addProperty("active", w.active);
		if (w instanceof CyclingButtonWidget<?> c) cycling(r, c);
		else if (w instanceof SliderWidget s) {
			Text[] split = OptionRows.split(s.getMessage());
			r.addProperty("kind", "slider");
			r.addProperty("label", split != null ? split[0].getString() : s.getMessage().getString());
			r.addProperty("display", split != null ? split[1].getString() : "");
			r.addProperty("progress", Math.round(((SliderAccessor) s).mangoconfig$value() * 1000));
		}
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	private static void cycling(JsonObject r, CyclingButtonWidget c) {
		CyclingButtonAccessor acc = (CyclingButtonAccessor) c;
		List<Object> values = acc.mangoconfig$values().getCurrent();
		Object value = c.getValue();
		r.addProperty("label", acc.mangoconfig$name().getString());
		Function<Object, Text> text = acc.mangoconfig$valueToText();
		// a switch only for on/off; a yes/no option with its own words (sneak: hold/toggle) is a choice of those words
		boolean bool = values.size() == 2 && values.contains(Boolean.TRUE) && values.contains(Boolean.FALSE)
			&& text.apply(Boolean.TRUE).getString().equals(ScreenTexts.ON.getString())
			&& text.apply(Boolean.FALSE).getString().equals(ScreenTexts.OFF.getString());
		if (bool) {
			r.addProperty("kind", "bool");
			r.addProperty("value", Boolean.TRUE.equals(value));
			return;
		}
		r.addProperty("kind", "choice");
		JsonArray labels = new JsonArray();
		for (Object v : values) labels.add(text.apply(v).getString());
		r.add("values", labels);
		r.addProperty("index", Math.max(0, values.indexOf(value)));
	}

	/**
	 * The difficulty lock beside the difficulty (in a world): a row named as what it does, not a card. Pressing it asks first, as
	 * in vanilla; once the world is locked the row (and the difficulty) can no longer change.
	 */
	private static JsonObject lock(LockButtonWidget lock) {
		JsonObject r = link(lock);
		r.addProperty("label", Text.translatable("difficulty.lock.title").getString());
		r.addProperty("active", lock.active && !lock.isLocked());
		r.addProperty("lock", true);
		return r;
	}

	private static JsonObject link(ClickableWidget button) {
		String id = "w" + widgets.size();
		widgets.put(id, button);
		JsonObject r = new JsonObject();
		r.addProperty("id", id);
		r.addProperty("kind", "link");
		r.addProperty("label", label(button.getMessage()));
		r.addProperty("active", button.active);
		return r;
	}

	// --- changes ------------------------------------------------------------------------------------------------------

	/** Sets an option from the page as the widget's own click or drag would. */
	@SuppressWarnings({"unchecked", "rawtypes"})
	public static void set(String id, JsonElement value) {
		ClickableWidget w = widgets.get(id);
		boolean debug = Boolean.getBoolean("mangoconfig.webDebug");
		if (debug) System.out.println("[MangoConfig] vset " + id + " = " + value + " -> " + (w == null ? "no widget" : w.getClass().getSimpleName() + " active=" + w.active));
		if (w == null || value == null || value.isJsonNull() || !w.active) return;
		if (w instanceof CyclingButtonWidget c) {
			CyclingButtonAccessor acc = (CyclingButtonAccessor) c;
			List<Object> values = acc.mangoconfig$values().getCurrent();
			Object v;
			if (value.getAsJsonPrimitive().isBoolean()) v = value.getAsBoolean();
			else {
				int i = value.getAsInt();
				if (i < 0 || i >= values.size()) return;
				v = values.get(i);
			}
			if (debug) System.out.println("[MangoConfig] vset " + v + " of " + values + ", was " + c.getValue());
			if (!values.contains(v) || v.equals(c.getValue())) return;
			c.setValue(v);
			acc.mangoconfig$callback().onValueChange(c, v);
		} else if (w instanceof SliderWidget s) {
			((SliderAccessor) s).mangoconfig$setValue(Math.max(0, Math.min(1000, value.getAsInt())) / 1000.0);
			if (s instanceof SimpleOption.OptionSliderWidgetImpl<?> impl) impl.applyPendingValue();
		}
	}

	/** A row or card that opens something: its button, pressed for real. */
	public static void open(String id) {
		ClickableWidget w = widgets.get(id);
		if (w != null && w.active) Compat.press(w);
	}

	/** The page closes: what vanilla's screens do when they close (save, apply video changes), then forget them. */
	public static void finish() {
		for (GameOptionsScreen g : read) {
			try {
				OptionListWidget body = ((GameOptionsScreenAccessor) g).mangoconfig$body();
				if (body != null) body.applyAllPendingValues();
				g.removed();
			} catch (RuntimeException ignored) {
				// one screen's closing work failing must not stop the others'
			}
		}
		read.clear();
		readSet.clear();
		seen.clear();
		widgets.clear();
		sections = null;
		listening = null;
		MinecraftClient.getInstance().options.write();
	}

	/** True when the options must be read (again: a language switch renamed everything). */
	public static boolean stale() {
		return sections == null;
	}

	/** The page's state: the values as the widgets have them now (one option can change others), the key binds and the languages. */
	public static JsonObject refreshed() {
		if (sections == null) return new JsonObject();
		refresh(sections.getAsJsonArray("general"));
		for (JsonElement p : sections.getAsJsonArray("pages")) {
			JsonObject po = p.getAsJsonObject();
			if (po.has("rows")) refresh(po.getAsJsonArray("rows"));
		}
		sections.add("keys", keys());
		sections.add("languages", languages());
		return sections;
	}

	private static void refresh(JsonArray rows) {
		for (JsonElement e : rows) {
			JsonObject r = e.getAsJsonObject();
			if (!r.has("id") || "link".equals(r.get("kind").getAsString())) continue;
			ClickableWidget w = widgets.get(r.get("id").getAsString());
			if (w != null) fill(r, w);
		}
	}

	// --- key binds ------------------------------------------------------------------------------------------------------

	private static KeyBinding listening;

	public static boolean listening() {
		return listening != null;
	}

	/** Every key bind by category, in the order vanilla's key binds screen lists them, with the ones that clash. */
	private static JsonArray keys() {
		MinecraftClient mc = MinecraftClient.getInstance();
		KeyBinding[] all = mc.options.allKeys.clone();
		java.util.Arrays.sort(all);
		Map<String, Integer> uses = new HashMap<>();
		for (KeyBinding k : all) if (!k.isUnbound()) uses.merge(k.getBoundKeyTranslationKey(), 1, Integer::sum);
		JsonArray cats = new JsonArray();
		JsonObject cat = null;
		KeyBinding.Category current = null;
		for (KeyBinding k : all) {
			if (cat == null || !k.getCategory().equals(current)) {
				current = k.getCategory();
				cat = new JsonObject();
				cat.addProperty("title", current.getLabel().getString());
				cat.add("rows", new JsonArray());
				cats.add(cat);
			}
			JsonObject r = new JsonObject();
			r.addProperty("id", k.getId());
			r.addProperty("label", Text.translatable(k.getId()).getString());
			r.addProperty("key", k.isUnbound() ? "" : k.getBoundKeyLocalizedText().getString());
			r.addProperty("changed", !k.isDefault());
			r.addProperty("conflict", !k.isUnbound() && uses.getOrDefault(k.getBoundKeyTranslationKey(), 0) > 1);
			r.addProperty("listening", k == listening);
			cat.getAsJsonArray("rows").add(r);
		}
		return cats;
	}

	/** Waits for the next key for this bind (again: stops waiting). */
	public static void listen(String id) {
		KeyBinding k = KeyBinding.byId(id);
		listening = k == null || k == listening ? null : k;
	}

	public static void stopListening() {
		listening = null;
	}

	/** The key pressed while waiting: Escape leaves the bind unbound, as in vanilla's screen. */
	public static void bindKey(int key) {
		if (listening == null) return;
		bind(listening, key == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE ? InputUtil.UNKNOWN_KEY : InputUtil.Type.KEYSYM.createFromCode(key));
		listening = null;
	}

	/** A mouse button pressed while waiting (0 left, 1 right, 2 middle, 3 and 4 the side buttons, ...), as vanilla's screen takes it. */
	public static void bindMouse(int button) {
		if (listening == null) return;
		bind(listening, InputUtil.Type.MOUSE.createFromCode(button));
		listening = null;
	}

	public static void resetKey(String id) {
		KeyBinding k = KeyBinding.byId(id);
		if (k != null) bind(k, k.getDefaultKey());
	}

	public static void resetAllKeys() {
		for (KeyBinding k : MinecraftClient.getInstance().options.allKeys) k.setBoundKey(k.getDefaultKey());
		KeyBinding.updateKeysByCode();
		MinecraftClient.getInstance().options.write();
	}

	private static void bind(KeyBinding k, InputUtil.Key key) {
		k.setBoundKey(key);
		KeyBinding.updateKeysByCode();
		MinecraftClient.getInstance().options.write();
	}

	// --- languages ----------------------------------------------------------------------------------------------------

	private static JsonArray languages() {
		MinecraftClient mc = MinecraftClient.getInstance();
		String now = mc.getLanguageManager().getLanguage();
		JsonArray out = new JsonArray();
		mc.getLanguageManager().getAllLanguages().forEach((code, def) -> {
			JsonObject l = new JsonObject();
			l.addProperty("code", code);
			l.addProperty("name", def.name());
			l.addProperty("region", def.region());
			l.addProperty("current", code.equals(now));
			out.add(l);
		});
		return out;
	}

	/** Switches the game's language as vanilla's language screen does (a resource reload); the options are read again after. */
	public static void language(String code) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (code == null || code.equals(mc.getLanguageManager().getLanguage()) || mc.getLanguageManager().getLanguage(code) == null) return;
		mc.getLanguageManager().setLanguage(code);
		mc.options.language = code;
		mc.options.write();
		mc.reloadResources().thenRun(() -> mc.execute(VanillaOptions::finish));
	}

	// --- helpers --------------------------------------------------------------------------------------------------------

	/** A button's label without the trailing ellipsis vanilla puts on buttons that open a screen. */
	private static String label(Text message) {
		return message.getString().replaceAll("\\s*(\\.\\.\\.|…)$", "");
	}
}
