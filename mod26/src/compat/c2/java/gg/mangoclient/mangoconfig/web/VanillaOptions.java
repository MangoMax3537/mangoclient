package gg.mangoclient.mangoconfig.web;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import gg.mangoclient.mangoconfig.ClientTheme;
import gg.mangoclient.mangoconfig.WebMenuScreen;
import gg.mangoclient.mangoconfig.compat.Compat;
import gg.mangoclient.mangoconfig.mixin.CycleButtonAccessor;
import gg.mangoclient.mangoconfig.mixin.OptionsSubScreenAccessor;
import gg.mangoclient.mangoconfig.mixin.SliderAccessor;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.LockIconButton;
import net.minecraft.client.gui.components.OptionsList;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.CreditsAndAttributionScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screens.options.ChatOptionsScreen;
import net.minecraft.client.gui.screens.options.FontOptionsScreen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.OnlineOptionsScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.client.gui.screens.options.SkinCustomizationScreen;
import net.minecraft.client.gui.screens.options.SoundOptionsScreen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.client.gui.screens.options.controls.ControlsScreen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.client.gui.screens.telemetry.TelemetryInfoScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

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
 * the widget exactly as a click would, so every callback vanilla or a mod hooked runs. 26.3.
 */
public final class VanillaOptions {
	private VanillaOptions() {
	}

	/** An option list's section heading (OptionHeaderMixin). */
	public interface HeaderView {
		Component mangoconfig$title();
	}

	/** An option list's row and its widgets (OptionRowMixin). */
	public interface RowView {
		List<AbstractWidget> mangoconfig$widgets();
	}

	private static boolean capturing;
	private static Screen caught;

	/** The current reading: where the page goes back to, its widgets by id, and the screens read (for their closing work). */
	private static Screen parent;
	private static final Map<String, AbstractWidget> widgets = new HashMap<>();
	private static final List<OptionsSubScreen> read = new ArrayList<>();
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
		if (screen.getClass() == OptionsScreen.class) back = ((OptionsScreen) screen).getLastScreen();
		else if (readSet.contains(screen) && parent != null) back = parent;
		else return null;
		return WebMenuScreen.openSettings(back);
	}

	// --- reading ------------------------------------------------------------------------------------------------------

	/** Reads vanilla's options anew for a page that goes back to {@code back}. */
	public static void read(Screen back) {
		finish();
		parent = back;
		Minecraft mc = Minecraft.getInstance();
		int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
		OptionsScreen options = new OptionsScreen(back, mc.options);
		Compat.initScreen(options, mc, w, h);
		JsonArray general = new JsonArray();
		JsonArray pages = new JsonArray();
		for (GuiEventListener e : options.children()) {
			if (!(e instanceof AbstractWidget widget) || !widget.visible) continue;
			if (widget instanceof CycleButton<?> || widget instanceof AbstractSliderButton) general.add(row(widget));
			else if (widget instanceof LockIconButton lock) general.add(lock(lock));
			else if (widget instanceof AbstractButton) {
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
	private static JsonObject page(AbstractWidget button, int w, int h, int index) {
		if (!button.active || button.getMessage().getString().isBlank() || button instanceof LockIconButton) return null;
		JsonObject p = new JsonObject();
		p.addProperty("id", "p" + index);
		p.addProperty("title", label(button.getMessage()));
		// screens that do real work when built (the resource packs list scans every pack) and are no list of options anyway: a card
		// that opens them, without building them first
		String known = button.getMessage().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t ? switch (t.getKey()) {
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
		if (target instanceof LanguageSelectScreen g) {
			p.addProperty("kind", "language");
			// its own options (unicode font and the like) sit under the list
			if (vanilla(target)) options(g, rows, w, h, 1);
		} else if (target instanceof KeyBindsScreen) {
			p.addProperty("kind", "keys");
		} else if (target instanceof OptionsSubScreen g && vanilla(target) && options(g, rows, w, h, 0)) {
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
	private static boolean options(OptionsSubScreen g, JsonArray rows, int w, int h, int depth) {
		if (seen.contains(g.getClass())) return true;
		Compat.initScreen(g, Minecraft.getInstance(), w, h);
		OptionsList body = ((OptionsSubScreenAccessor) g).mangoconfig$list();
		if (body == null) return false;
		seen.add(g.getClass());
		read.add(g);
		readSet.add(g);
		for (GuiEventListener e : body.children()) {
			if (e instanceof HeaderView hv) {
				JsonObject r = new JsonObject();
				r.addProperty("kind", "heading");
				r.addProperty("label", hv.mangoconfig$title().getString());
				rows.add(r);
			} else if (e instanceof RowView rv) {
				for (AbstractWidget cw : rv.mangoconfig$widgets()) {
					if (cw instanceof CycleButton<?> || cw instanceof AbstractSliderButton) rows.add(row(cw));
					else if (cw instanceof AbstractButton && cw.active && !cw.getMessage().getString().isBlank()) nested(cw, rows, w, h, depth);
				}
			}
		}
		return true;
	}

	/** A button inside an options screen: the key binds as their page, another options screen inline, anything else to open. */
	private static void nested(AbstractWidget button, JsonArray rows, int w, int h, int depth) {
		Screen target = catchScreen(button);
		if (target == null || target == parent || seen.contains(target.getClass())) return;
		if (target instanceof KeyBindsScreen) {
			JsonObject r = new JsonObject();
			r.addProperty("kind", "page");
			r.addProperty("page", "keys");
			r.addProperty("label", label(button.getMessage()));
			rows.add(r);
			return;
		}
		if (target instanceof OptionsSubScreen g && vanilla(target) && depth < 1) {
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
		if (s instanceof SkinCustomizationScreen) return "skin";
		if (s instanceof SoundOptionsScreen) return "sound";
		if (s instanceof VideoSettingsScreen) return "video";
		if (s instanceof ControlsScreen || s instanceof KeyBindsScreen) return "controls";
		if (s instanceof LanguageSelectScreen) return "language";
		if (s instanceof ChatOptionsScreen) return "chat";
		if (s instanceof PackSelectionScreen) return "packs";
		if (s instanceof AccessibilityOptionsScreen) return "accessibility";
		if (s instanceof TelemetryInfoScreen) return "telemetry";
		if (s instanceof CreditsAndAttributionScreen) return "credits";
		if (s instanceof OnlineOptionsScreen) return "online";
		if (s instanceof FontOptionsScreen) return "font";
		return vanilla(s) ? "other" : "mod";
	}

	/** Presses {@code button} and catches the screen it would open (null when it opens none). */
	private static Screen catchScreen(AbstractWidget button) {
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

	private static JsonObject row(AbstractWidget w) {
		String id = "w" + widgets.size();
		widgets.put(id, w);
		JsonObject r = new JsonObject();
		r.addProperty("id", id);
		fill(r, w);
		return r;
	}

	/** A row's kind, label and current value from its widget. */
	private static void fill(JsonObject r, AbstractWidget w) {
		r.addProperty("active", w.active);
		if (w instanceof CycleButton<?> c) cycling(r, c);
		else if (w instanceof AbstractSliderButton s) {
			Component[] split = OptionRows.split(s.getMessage());
			r.addProperty("kind", "slider");
			r.addProperty("label", split != null ? split[0].getString() : s.getMessage().getString());
			r.addProperty("display", split != null ? split[1].getString() : "");
			r.addProperty("progress", Math.round(((SliderAccessor) s).mangoconfig$value() * 1000));
		}
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	private static void cycling(JsonObject r, CycleButton c) {
		CycleButtonAccessor acc = (CycleButtonAccessor) c;
		List<Object> values = acc.mangoconfig$values().getSelectedList();
		Object value = c.getValue();
		r.addProperty("label", acc.mangoconfig$name().getString());
		Function<Object, Component> text = acc.mangoconfig$valueToText();
		// a switch only for on/off; a yes/no option with its own words (sneak: hold/toggle) is a choice of those words
		boolean bool = values.size() == 2 && values.contains(Boolean.TRUE) && values.contains(Boolean.FALSE)
			&& text.apply(Boolean.TRUE).getString().equals(CommonComponents.OPTION_ON.getString())
			&& text.apply(Boolean.FALSE).getString().equals(CommonComponents.OPTION_OFF.getString());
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
	private static JsonObject lock(LockIconButton lock) {
		JsonObject r = link(lock);
		r.addProperty("label", Component.translatable("difficulty.lock.title").getString());
		r.addProperty("active", lock.active && !lock.isLocked());
		r.addProperty("lock", true);
		return r;
	}

	private static JsonObject link(AbstractWidget button) {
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
		AbstractWidget w = widgets.get(id);
		boolean debug = Boolean.getBoolean("mangoconfig.webDebug");
		if (debug) System.out.println("[MangoConfig] vset " + id + " = " + value + " -> " + (w == null ? "no widget" : w.getClass().getSimpleName() + " active=" + w.active));
		if (w == null || value == null || value.isJsonNull() || !w.active) return;
		if (w instanceof CycleButton c) {
			CycleButtonAccessor acc = (CycleButtonAccessor) c;
			List<Object> values = acc.mangoconfig$values().getSelectedList();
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
		} else if (w instanceof AbstractSliderButton s) {
			((SliderAccessor) s).mangoconfig$setValue(Math.max(0, Math.min(1000, value.getAsInt())) / 1000.0);
			if (s instanceof OptionInstance.OptionInstanceSliderButton<?> impl) impl.applyUnsavedValue();
		}
	}

	/** A row or card that opens something: its button, pressed for real. */
	public static void open(String id) {
		AbstractWidget w = widgets.get(id);
		if (w != null && w.active) Compat.press(w);
	}

	/** The page closes: what vanilla's screens do when they close (save, apply video changes), then forget them. */
	public static void finish() {
		for (OptionsSubScreen g : read) {
			try {
				OptionsList body = ((OptionsSubScreenAccessor) g).mangoconfig$list();
				if (body != null) body.applyUnsavedChanges();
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
		Minecraft.getInstance().options.save();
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
			AbstractWidget w = widgets.get(r.get("id").getAsString());
			if (w != null) fill(r, w);
		}
	}

	// --- key binds ------------------------------------------------------------------------------------------------------

	private static KeyMapping listening;

	public static boolean listening() {
		return listening != null;
	}

	/** Every key bind by category, in the order vanilla's key binds screen lists them, with the ones that clash. */
	private static JsonArray keys() {
		Minecraft mc = Minecraft.getInstance();
		KeyMapping[] all = mc.options.keyMappings.clone();
		java.util.Arrays.sort(all);
		Map<String, Integer> uses = new HashMap<>();
		for (KeyMapping k : all) if (!k.isUnbound()) uses.merge(k.saveString(), 1, Integer::sum);
		JsonArray cats = new JsonArray();
		JsonObject cat = null;
		KeyMapping.Category current = null;
		for (KeyMapping k : all) {
			if (cat == null || !k.getCategory().equals(current)) {
				current = k.getCategory();
				cat = new JsonObject();
				cat.addProperty("title", current.label().getString());
				cat.add("rows", new JsonArray());
				cats.add(cat);
			}
			JsonObject r = new JsonObject();
			r.addProperty("id", k.getName());
			r.addProperty("label", Component.translatable(k.getName()).getString());
			r.addProperty("key", k.isUnbound() ? "" : k.getTranslatedKeyMessage().getString());
			r.addProperty("changed", !k.isDefault());
			r.addProperty("conflict", !k.isUnbound() && uses.getOrDefault(k.saveString(), 0) > 1);
			r.addProperty("listening", k == listening);
			cat.getAsJsonArray("rows").add(r);
		}
		return cats;
	}

	/** Waits for the next key for this bind (again: stops waiting). */
	public static void listen(String id) {
		KeyMapping k = KeyMapping.get(id);
		listening = k == null || k == listening ? null : k;
	}

	public static void stopListening() {
		listening = null;
	}

	/** The key pressed while waiting: Escape leaves the bind unbound, as in vanilla's screen. */
	public static void bindKey(int key) {
		if (listening == null) return;
		bind(listening, key == InputConstants.KEY_ESCAPE ? InputConstants.UNKNOWN : InputConstants.Type.KEYBOARD.getOrCreate(key));
		listening = null;
	}

	/** A mouse button pressed while waiting (0 left, 1 right, 2 middle, 3 and 4 the side buttons, ...), as vanilla's screen takes it. */
	public static void bindMouse(int button) {
		if (listening == null) return;
		bind(listening, InputConstants.Type.MOUSE.getOrCreate(button));
		listening = null;
	}

	public static void resetKey(String id) {
		KeyMapping k = KeyMapping.get(id);
		if (k != null) bind(k, k.getDefaultKey());
	}

	public static void resetAllKeys() {
		for (KeyMapping k : Minecraft.getInstance().options.keyMappings) k.setKey(k.getDefaultKey());
		KeyMapping.resetMapping();
		Minecraft.getInstance().options.save();
	}

	private static void bind(KeyMapping k, InputConstants.Key key) {
		k.setKey(key);
		KeyMapping.resetMapping();
		Minecraft.getInstance().options.save();
	}

	// --- languages ----------------------------------------------------------------------------------------------------

	private static JsonArray languages() {
		Minecraft mc = Minecraft.getInstance();
		String now = mc.getLanguageManager().getSelected();
		JsonArray out = new JsonArray();
		mc.getLanguageManager().getLanguages().forEach((code, def) -> {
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
		Minecraft mc = Minecraft.getInstance();
		if (code == null || code.equals(mc.getLanguageManager().getSelected()) || mc.getLanguageManager().getLanguage(code) == null) return;
		mc.getLanguageManager().setSelected(code);
		mc.options.languageCode = code;
		mc.options.save();
		mc.reloadResourcePacks().thenRun(() -> mc.execute(VanillaOptions::finish));
	}

	// --- helpers --------------------------------------------------------------------------------------------------------

	/** A button's label without the trailing ellipsis vanilla puts on buttons that open a screen. */
	private static String label(Component message) {
		return message.getString().replaceAll("\\s*(\\.\\.\\.|…)$", "");
	}
}
