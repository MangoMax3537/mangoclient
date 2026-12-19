package gg.mangoclient.mangoconfig;

import gg.mangoclient.mangoconfig.compat.Mc;
import com.mojang.realmsclient.RealmsMainScreen;
import gg.mangoclient.mangoconfig.Ui.Weight;
import gg.mangoclient.mangoconfig.compat.Compat;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.SafetyScreen;
import net.minecraft.client.gui.screens.options.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.Util;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * MangoClient's home screen, shown in place of vanilla's title screen.
 *
 * Laid out like vanilla's own title screen, drawn in the launcher's look: the pixel mango and the wordmark up top, then
 * Singleplayer, Multiplayer and Realms down the middle (with MangoClient and other mods' screens under them), and
 * Options and Quit side by side with the language and accessibility buttons at either end. The player and Discord sit top
 * right.
 *
 * It works two ways. Where {@link Compat#TITLE_IN_PLACE} is set (26.3+), vanilla's title screen stays the screen and this one is
 * only drawn on it ({@link #attachTo}, from the TitleScreen mixin of that compat family): vanilla's own buttons (the friends
 * button too) and Mod Menu's and Flashback's are hidden and drawn by us, everything other mods add stays theirs (drawn and
 * placed by them, moved only where it would sit under ours, see {@link #relocate}), so mods that hang their UI on the real title
 * screen keep working.
 *
 * Everywhere else it replaces vanilla's screen, and whatever other mods add to vanilla's title screen would never show up. Two of
 * them matter enough to get buttons of their own - Flashback's replays and Mod Menu's mod list - and every other mod's button is
 * taken over from an off-screen vanilla title screen (see {@link #init}).
 */
public class MangoTitleScreen extends UiScreen {
	private static final String DISCORD = "https://discord.gg/XWNvJTZEWB";
	private static final String WEB = "https://mangoclient.com";
	/** The mango's size in GUI pixels: the launcher's brand icon (64 px pixel art), drawn whole at real-pixel positions. */
	private static final float LOGO_SIZE = 60;

	private static final int BUTTON_W = 204;
	private static final int BUTTON_H = 24;
	private static final int BUTTON_GAP = 5;
	private static final int BAR = 22;
	private static final int EDGE = 10;
	/** What can be clicked this frame; rebuilt as it is drawn. */
	private record Hit(float x, float y, float w, float h, Runnable action) {
	}

	private final List<Hit> hits = new ArrayList<>();

	/**
	 * Text in Minecraft's own font (decided 2026-12-14: only MangoConfig's menu uses the launcher's typeface). The screen is drawn a size
	 * smaller and scaled; Minecraft's pixel font scaled like that blurs, so labels are only noted while drawing (in GUI pixels) and drawn
	 * afterwards at the GUI scale, on whole pixels.
	 */
	private record Label(String text, float x, float y, float scale, int argb, float clipL, float clipR) {
	}

	private final List<Label> labels = new ArrayList<>();

	/** The GUI scale this screen always looks like, whatever the game's setting (smaller only when the window is too small for it). */
	private static final int FIXED_SCALE = 3;

	/**
	 * The canvas zoom (in GUI pixels) of this frame: Ui.MENU_ZOOM at GUI scale {@link #FIXED_SCALE}, so the title screen keeps one size
	 * while every other screen follows the game's GUI scale. Set at the start of each frame, also used by the mouse.
	 */
	private float zoom = Ui.MENU_ZOOM;

	private static float fixedZoom() {
		var w = Minecraft.getInstance().getWindow();
		int gui = Math.max(1, w.getGuiScale());
		int[] fb = { w.getWidth(), w.getHeight() };
		// like vanilla's automatic scale: no larger than leaves a 320 x 240 GUI
		int fixed = Math.max(1, Math.min(FIXED_SCALE, Math.min(fb[0] / 320, fb[1] / 240)));
		return Ui.MENU_ZOOM * fixed / gui;
	}

	/**
	 * The scale (in GUI pixels) to draw Minecraft's font at, for a place drawn {@code wanted} times the GUI scale: the nearest one at which
	 * one pixel of the font is a whole number of real pixels, so it stays crisp (never under one real pixel).
	 */
	private static float crisp(float wanted) {
		int gui = Math.max(1, Minecraft.getInstance().getWindow().getGuiScale());
		return Math.max(1, Math.round(gui * wanted)) / (float) gui;
	}

	/** The crisp font size one step smaller than {@code wanted}'s (one real pixel less per font pixel, never under one). */
	private static float smaller(float wanted) {
		int gui = Math.max(1, Minecraft.getInstance().getWindow().getGuiScale());
		return Math.max(1, Math.round(gui * wanted) - 1) / (float) gui;
	}

	/** A label at canvas position ({@code x}, {@code y}) of the zoomed canvas (its top left), for a place drawn {@code wanted} times the GUI scale. */
	private void label(String text, float x, float y, float wanted, int argb) {
		int a = Math.round(((argb >>> 24) & 0xFF) * Math.max(0f, Math.min(1f, Ui.alpha)));
		if (a < 8) return;
		labels.add(new Label(text, x * zoom, y * zoom, crisp(wanted), (a << 24) | (argb & 0xFFFFFF), 0f, 0f));
	}

	/** A label shown only between canvas x {@code clipL} and {@code clipR}: too long for its place, it scrolls there, as vanilla's do. */
	private void label(String text, float x, float y, float wanted, int argb, float clipL, float clipR) {
		int a = Math.round(((argb >>> 24) & 0xFF) * Math.max(0f, Math.min(1f, Ui.alpha)));
		if (a < 8) return;
		labels.add(new Label(text, x * zoom, y * zoom, crisp(wanted), (a << 24) | (argb & 0xFFFFFF), clipL * zoom, clipR * zoom));
	}

	/** A text's width in canvas units, drawn for a place {@code wanted} times the GUI scale. */
	private float canvasWidth(String text, float wanted) {
		return this.font.width(text) * crisp(wanted) / zoom;
	}

	/** A text's height (Minecraft's font is 9 tall with its line gap, the letters 7) in canvas units. */
	private float canvasHeight(float wanted) {
		return 8 * crisp(wanted) / zoom;
	}

	/** A main-column button: its own icon, its label and what it does. */
	record Entry(String key, String icon, Component label, boolean primary, Runnable action) {
	}

	/** Vanilla's title screen this one is drawn on (in-place mode), or null when this is the screen itself. */
	private final Screen host;

	public MangoTitleScreen() {
		this(null);
	}

	private MangoTitleScreen(Screen host) {
		super(Component.literal("MangoClient"));
		this.host = host;
	}

	/** This screen as the renderer of vanilla's title screen {@code host} (in-place mode); it is never shown itself. */
	public static MangoTitleScreen attachTo(Screen host) {
		return new MangoTitleScreen(host);
	}

	/** The screen everything opened from here returns to: vanilla's title screen in in-place mode, else this one. */
	private Screen home() {
		return host != null ? host : this;
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return false;
	}

	// --- other mods ---------------------------------------------------------------

	/** What vanilla itself puts on its title screen; everything else came from a mod. */
	private static final Set<String> VANILLA_KEYS = Set.of(
		"menu.singleplayer", "menu.multiplayer", "menu.online", "menu.options", "menu.quit",
		"menu.playdemo", "menu.resetdemo", "options.language", "options.accessibility",
		"narrator.button.language", "narrator.button.accessibility", "title.credits");

	private static final boolean FLASHBACK = FabricLoader.getInstance().isModLoaded("flashback");
	private static final boolean MOD_MENU = FabricLoader.getInstance().isModLoaded("modmenu");

	/** Buttons with words on them from other mods: drawn in the column. */
	private final List<AbstractWidget> modButtons = new ArrayList<>();
	/** Icon buttons from other mods: drawn as they are, in the top bar. */
	private final List<AbstractWidget> modIcons = new ArrayList<>();
	/** Flashback's own button, if its hook put one on the off-screen title screen. */
	private AbstractWidget flashbackButton;
	private AbstractWidget modMenuButton;
	/** Minecraft's own friends button (26.3+), drawn as one of the top bar's. */
	AbstractWidget friendsButton;

	/**
	 * A vanilla title screen is built off screen - every mod's init hook runs
	 * on it as usual - and the buttons on it that vanilla does not make are
	 * taken over. Pressing one presses theirs, so each mod opens its own
	 * screen, with vanilla's title screen as the parent (which comes back here
	 * when it is shown).
	 */
	@Override
	protected void init() {
		modButtons.clear();
		modIcons.clear();
		flashbackButton = null;
		modMenuButton = null;
		friendsButton = null;
		try {
			TitleScreen vanilla = new TitleScreen();
			Compat.initScreen(vanilla, Minecraft.getInstance(), this.width, this.height);
			for (GuiEventListener element : vanilla.children()) {
				if (!(element instanceof AbstractWidget widget) || !Compat.visible(widget)) continue;
				if (ours(widget)) continue;
				if (widget.getWidth() <= 40) modIcons.add(widget);
				else modButtons.add(widget);
			}
		} catch (Throwable ignored) {
			// A mod whose hook cannot cope with this simply does not get a button here.
			modButtons.clear();
			modIcons.clear();
		}
	}

	/**
	 * Whether a title-screen widget is one this screen draws itself: vanilla's own (its friends button too), Flashback's and Mod
	 * Menu's button (noted for the Replays and Mods entries and the top bar). Everything else came from another mod.
	 */
	private boolean ours(AbstractWidget widget) {
		if (Compat.isFriends(widget)) {
			friendsButton = widget;
			return true;
		}
		String key = key(widget);
		if (key != null && VANILLA_KEYS.contains(key)) return true;
		if (owned(widget, key, "flashback")) {
			flashbackButton = widget;
			return true;
		}
		if (owned(widget, key, "modmenu")) {
			modMenuButton = widget;
			return true;
		}
		return false;
	}

	/** Minecraft's friends overlay: in place, vanilla's own (hidden) button does it, exactly as a click on it would. */
	private void openFriends() {
		if (host != null && friendsButton != null) Compat.press(friendsButton);
		else Compat.openFriends(this);
	}

	private static String key(AbstractWidget widget) {
		if (widget.getMessage().getContents() instanceof TranslatableContents t) return t.getKey();
		return null;
	}

	private static boolean owned(AbstractWidget widget, String key, String mod) {
		if (key != null && key.startsWith(mod + ".")) return true;
		String cls = widget.getClass().getName().toLowerCase(Locale.ROOT);
		return cls.contains("." + mod + ".") || cls.contains(mod);
	}

	/** A screen class of another mod, built with this screen as its parent; null if it is not there. */
	private Screen foreign(String... classes) {
		for (String name : classes) {
			try {
				Class<?> type = Class.forName(name);
				return (Screen) type.getConstructor(Screen.class).newInstance(home());
			} catch (Throwable ignored) {
				// Not this one; the next name is the same screen in another release.
			}
		}
		return null;
	}

	private void openReplays() {
		// Flashback's own button first: it warns about incompatible mods before opening.
		if (flashbackButton != null) {
			Compat.press(flashbackButton);
			return;
		}
		Screen screen = foreign("com.moulberry.flashback.screen.select_replay.SelectReplayScreen",
			"com.moulberry.flashback.screen.SelectReplayScreen");
		if (screen != null) Mc.setScreen(Minecraft.getInstance(), screen);
	}

	private void openModList() {
		Screen screen = foreign("com.terraformersmc.modmenu.gui.ModsScreen");
		if (screen != null) Mc.setScreen(Minecraft.getInstance(), screen);
		else if (modMenuButton != null) Compat.press(modMenuButton);
	}

	// --- rendering --------------------------------------------------------------------

	@Override
	protected void extractScreen(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
		// Vanilla's menu background first: up to 1.21.5 Screen.render draws it,
		// from 1.21.6 it has already been drawn before render is called.
		super.extractScreen(ctx, mouseX, mouseY, delta);
		// The page version of this screen (WebTitleScreen) draws instead, when Chromium is there.
		if (drawWeb(ctx, mouseX, mouseY)) return;
		drawOverlay(ctx, mouseX, mouseY);
	}

	/** The column, the top bar and the footer, over whatever background is already drawn. */
	private void drawOverlay(GuiGraphicsExtractor ctx, int mouseX, int mouseY) {
		// Everything of ours a size smaller than the GUI scale, like the MangoClient menu (see Ui.MENU_ZOOM).
		zoom = fixedZoom();
		int realW = this.width, realH = this.height;
		this.width = Math.round(realW / zoom);
		this.height = Math.round(realH / zoom);
		Ui.zoom = zoom;
		Compat.push(ctx);
		Compat.scale(ctx, zoom, zoom);
		labels.clear();
		try {
			draw(ctx, Math.round(mouseX / zoom), Math.round(mouseY / zoom));
		} finally {
			Compat.pop(ctx);
			Ui.zoom = 1f;
			this.width = realW;
			this.height = realH;
		}
		for (Label l : labels) {
			// on whole real pixels: the position rounded in real pixels, the font a whole number of them per pixel
			int gui = Math.max(1, Minecraft.getInstance().getWindow().getGuiScale());
			float x = l.x();
			boolean clip = l.clipR() > l.clipL();
			if (clip) {
				// back and forth over the part that does not fit, slowly (about 8 GUI pixels a second, eased), resting 2.5 s at each end
				float excess = this.font.width(l.text()) * l.scale() - (l.clipR() - l.clipL());
				double travel = Math.max(1.5, excess / 8.0), rest = 2.5;
				double cycle = 2 * (travel + rest);
				double t = (System.currentTimeMillis() / 1000.0) % cycle;
				double f;
				if (t < rest) f = 0;
				else if (t < rest + travel) f = (1 - Math.cos(Math.PI * (t - rest) / travel)) / 2;
				else if (t < 2 * rest + travel) f = 1;
				else f = (1 + Math.cos(Math.PI * (t - 2 * rest - travel) / travel)) / 2;
				x -= (float) (f * excess);
				ctx.enableScissor((int) Math.floor(l.clipL()), (int) Math.floor(l.y()) - 2, (int) Math.ceil(l.clipR()), (int) Math.ceil(l.y() + 9 * l.scale()) + 2);
			}
			Compat.push(ctx);
			Compat.translate(ctx, Math.round(x * gui) / (float) gui, Math.round(l.y() * gui) / (float) gui);
			Compat.scale(ctx, l.scale(), l.scale());
			ctx.text(this.font, Component.literal(l.text()), 0, 0, l.argb(), false);
			Compat.pop(ctx);
			if (clip) ctx.disableScissor();
		}
	}

	/** The page version's drawing (see WebTitleScreen); false draws this one. */
	protected boolean drawWeb(GuiGraphicsExtractor ctx, int mouseX, int mouseY) {
		return false;
	}

	protected boolean webMouseDown(double mx, double my) {
		return false;
	}

	/** What a button of the page does, by its key. */
	protected Runnable action(String key) {
		Minecraft mc = Minecraft.getInstance();
		for (Entry e : entries()) if (e.key().equals(key)) return e.action();
		return switch (key) {
			case "options" -> () -> Mc.setScreen(mc, Compat.optionsScreen(home(), mc));
			case "quit" -> mc::stop;
			case "language" -> () -> Mc.setScreen(mc, new LanguageSelectScreen(home(), mc.options, mc.getLanguageManager()));
			case "access" -> () -> Mc.setScreen(mc, new AccessibilityOptionsScreen(home(), mc.options));
			case "discord" -> () -> Compat.openUri(DISCORD);
			case "web" -> () -> Compat.openUri(WEB);
			case "account" -> AccountSwitch.available() ? () -> Mc.setScreen(mc, WebMenuScreen.openAccounts(home())) : null;
			case "friends" -> friendsButton == null ? null : this::openFriends;
			default -> null;
		};
	}

	private void draw(GuiGraphicsExtractor ctx, int mouseX, int mouseY) {
		tickFrame();
		hits.clear();
		footer.clear();
		// no entry animation (it slid up and faded in each time): the screen is simply there
		float fade = 1f;
		Ui.alpha = fade;

		// A soft vignette: darker at the sides, so the column reads over any panorama.
		Ui.gradient(ctx, 0, 0, this.width, this.height / 2, 0x40000000, 0x10000000);
		Ui.gradient(ctx, 0, this.height / 2, this.width, this.height - this.height / 2, 0x10000000, 0x70000000);

		drawCentre(ctx, mouseX, mouseY, fade);
		drawTopBar(ctx, mouseX, mouseY);
		drawFooter(ctx);
		Ui.alpha = 1f;
	}

	List<Entry> entries() {
		Minecraft mc = Minecraft.getInstance();
		List<Entry> list = new ArrayList<>();
		list.add(new Entry("single", "user", Component.translatable("menu.singleplayer"), false,
			() -> Mc.setScreen(mc, new SelectWorldScreen(home()))));
		list.add(new Entry("multi", "server", Component.translatable("menu.multiplayer"), false,
			() -> Mc.setScreen(mc, mc.options.skipMultiplayerWarning
				? new JoinMultiplayerScreen(home()) : new SafetyScreen(home()))));
		list.add(new Entry("realms", "star", Component.translatable("menu.online"), false, () -> Mc.setScreen(mc, new RealmsMainScreen(home()))));
		if (FLASHBACK || flashbackButton != null) {
			list.add(new Entry("replays", "replays", Component.literal("Replays"), false, this::openReplays));
		}
		if (MOD_MENU || modMenuButton != null) {
			list.add(new Entry("modlist", "modlist", Component.literal("Mods"), false, this::openModList));
		}
		for (int i = 0; i < modButtons.size(); i++) {
			AbstractWidget widget = modButtons.get(i);
			list.add(new Entry("mod:" + i, "modlist", widget.getMessage(), false, () -> Compat.press(widget)));
		}
		list.add(new Entry("mangoconfig", "gear", Component.literal("MangoConfig"), true,
			() -> Mc.setScreen(mc, WebMenuScreen.open(home()))));
		return list;
	}

	private void drawCentre(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float fade) {
		Minecraft mc = Minecraft.getInstance();
		List<Entry> list = entries();

		int logoBlock = Math.round(LOGO_SIZE) + 8 + 22;
		int columnH = logoBlock + 16 + list.size() * (BUTTON_H + BUTTON_GAP) + 4 + BUTTON_H;
		// A short window shrinks the whole column rather than letting it run
		// under the bars at the top and the version line at the bottom.
		float fit = Math.min(0.66f, (this.height - 2 * (BAR + EDGE + 6)) / (float) columnH);
		float cx = this.width / 2f;
		float top = (this.height - columnH * fit) / 2f;
		// the column's origin on a whole real pixel, and Ui told about the column's scale (Ui.zoom): its "one real pixel" lines
		// (the buttons' outlines) were thinner than a pixel otherwise and partly vanished
		float real = Ui.px();
		cx = Math.round(cx * real) / real;
		top = Math.round(top * real) / real;

		// the whole column, mango to last row, is ours: nothing of another mod's may sit on it (in-place mode, see relocate)
		column = new float[] {cx - BUTTON_W / 2f * fit, top, BUTTON_W * fit, columnH * fit};

		Compat.push(ctx);
		Compat.translate(ctx, cx, top);
		Compat.scale(ctx, fit, fit);
		float canvasZoom = Ui.zoom;
		Ui.zoom = canvasZoom * fit;
		// From here on, x is relative to the centre line and y to the column top.
		float mx = (mouseX - cx) / fit;
		float my = (mouseY - top) / fit;

		// The mango, the real image, floating slowly up and down. It is placed in real pixels as one picture, so it glides instead of
		// stepping row by row; animations off keeps it still.
		float t = (System.currentTimeMillis() % 4000L) / 4000f;
		float bob = ClientTheme.speed() == 0f ? 0f : (float) Math.sin(t * Math.PI * 2) * 3f;
		float lh = LOGO_SIZE;
		// moved by the matrix, not by its position: a position is rounded to whole pixels and the mango stepped; this glides
		Compat.push(ctx);
		Compat.translate(ctx, 0f, bob);
		Ui.texture(ctx, Icons.LOGO, -LOGO_SIZE / 2f, 0f, LOGO_SIZE, 0xFFFFFFFF);
		Compat.pop(ctx);

		// The wordmark in Minecraft's font (as everything but MangoConfig's menu), in the accent, on the mango's centre line: noted
		// here and drawn after the zoomed canvas, at a crisp size about twice the buttons' (see label)
		float wordK = fit * zoom * 2f;
		float wordW = canvasWidth("MangoClient", wordK);
		float wy = lh + 8;
		label("MangoClient", cx - wordW / 2f, top + wy * fit, wordK, Ui.ACCENT);

		float y = logoBlock + 16;
		for (Entry entry : list) {
			drawButton(ctx, entry, -BUTTON_W / 2f, y, BUTTON_W, BUTTON_H, mx, my, cx, top, fit);
			y += BUTTON_H + BUTTON_GAP;
		}

		// Options and Quit share the last row, with vanilla's language and accessibility buttons at its ends.
		y += 4;
		// the row is exactly the column's width: language and accessibility squares at its ends, Options and Quit share the rest
		float left = -BUTTON_W / 2f + BUTTON_H + BUTTON_GAP;
		float half = (BUTTON_W - 2 * BUTTON_H - 3 * BUTTON_GAP) / 2f;
		drawButton(ctx, new Entry("options", "sliders", Component.translatable("menu.options"), false,
				() -> Mc.setScreen(mc, Compat.optionsScreen(home(), mc))),
			left, y, half, BUTTON_H, mx, my, cx, top, fit);
		drawButton(ctx, new Entry("quit", "power", Component.literal(WebMenuScreen.tr("Quit")), false, mc::stop),
			left + half + BUTTON_GAP, y, half, BUTTON_H, mx, my, cx, top, fit);
		drawSquare(ctx, "language", "language", -BUTTON_W / 2f, y,
			() -> Mc.setScreen(mc, new LanguageSelectScreen(home(), mc.options, mc.getLanguageManager())), mx, my, cx, top, fit);
		drawSquare(ctx, "access", "access", BUTTON_W / 2f - BUTTON_H, y,
			() -> Mc.setScreen(mc, new AccessibilityOptionsScreen(home(), mc.options)), mx, my, cx, top, fit);

		Ui.zoom = canvasZoom;
		Compat.pop(ctx);
	}

	/** An icon-only square button in the column's local space (vanilla's language and accessibility buttons). */
	private void drawSquare(GuiGraphicsExtractor ctx, String key, String icon, float x, float y, Runnable action, float mx, float my,
			float cx, float top, float fit) {
		boolean hot = inside(mx, my, x, y, BUTTON_H, BUTTON_H);
		float e = Ui.ease(anim(key, hot, 10f));
		glass(ctx, x, y, BUTTON_H, BUTTON_H, e);
		float isz = 11;
		Ui.icon(ctx, icon, x + (BUTTON_H - isz) / 2f, y + (BUTTON_H - isz) / 2f, isz, Ui.mix(Ui.TEXT_2, Ui.TEXT, e));
		hits.add(new Hit(cx + x * fit, top + y * fit, BUTTON_H * fit, BUTTON_H * fit, action));
	}

	/** A button in the column's local space; its hit area is mapped back to the screen. */
	private void drawButton(GuiGraphicsExtractor ctx, Entry entry, float x, float y, float w, float h, float mx, float my,
			float cx, float top, float fit) {
		boolean hot = inside(mx, my, x, y, w, h);
		float e = Ui.ease(anim(entry.key(), hot, 10f));
		boolean quit = entry.key().equals("quit");

		// the launcher's buttons: the notched accent one, or a square grey .btn (--ink-3, --line border, --ink-4 under the cursor)
		if (entry.primary()) Ui.accentButton(ctx, x, y, w, h, e);
		else glass(ctx, x, y, w, h, e);

		// vanilla's "..." on buttons that open a screen: dropped, it pushed "Options" past its small button
		String label = entry.label().getString().replaceAll("\\s*(\\.\\.\\.|\u2026)$", "");
		Weight weight = entry.primary() ? Weight.BOLD : Weight.REGULAR;
		// the label's width in this column's units (the column is scaled by fit inside the zoomed canvas)
		float k = fit * zoom;
		float textW = canvasWidth(label, k) / fit;
		float iconSize = 11, gap = 6;
		// the icon always stays (a half button in German, "Optionen", "Beenden", lost it before); a label too long for the rest scrolls
		// back and forth in its place at the normal size, as vanilla's do (and the pause menu's)
		float room = w - 12;
		float avail = room - iconSize - gap;
		// a tight fit first takes a smaller gap and edge (German "Optionen", "Beenden" on the half buttons), only then it scrolls
		if (textW > avail) {
			gap = 4;
			room = w - 6;
			avail = room - iconSize - gap;
		}
		boolean scroll = textW > avail;
		float shown = Math.min(textW, avail);
		boolean withIcon = true;
		float contentW = (withIcon ? iconSize + gap : 0) + shown;
		float ix = x + (w - contentW) / 2f;
		float iy = y + (h - iconSize) / 2f;
		int fg = entry.primary() ? Ui.ON_ACCENT : quit ? Ui.mix(Ui.TEXT, Ui.DANGER, e) : Ui.TEXT;
		int iconColour = entry.primary() ? Ui.ON_ACCENT : quit ? Ui.mix(Ui.TEXT_2, Ui.DANGER, e) : Ui.mix(Ui.TEXT_2, Ui.TEXT, e);
		if (withIcon) Ui.icon(ctx, entry.icon(), ix, iy, iconSize, iconColour);
		float lx = withIcon ? ix + iconSize + gap : ix;
		float ly = top + (y + h / 2f) * fit - canvasHeight(k) / 2f;
		if (scroll) label(label, cx + lx * fit, ly, k, fg, cx + lx * fit, cx + (lx + avail) * fit);
		else label(label, cx + lx * fit, ly, k, fg);

		hits.add(new Hit(cx + x * fit, top + y * fit, w * fit, h * fit, entry.action()));
	}

	private void drawTopBar(GuiGraphicsExtractor ctx, int mouseX, int mouseY) {
		Minecraft mc = Minecraft.getInstance();
		float y = EDGE;
		float x = this.width - EDGE;
		String hover = null;
		float hoverX = 0;

		// Right to left: the small screens, other mods' icon buttons, then the player.
		Object[][] buttons = {
			{"Discord", "discord", (Runnable) () -> Compat.openUri(DISCORD)},
			{"mangoclient.com", "web", (Runnable) () -> Compat.openUri(WEB)},
			friendsButton == null ? null : new Object[] {friendsButton.getMessage().getString(), "multi", (Runnable) this::openFriends},
		};
		for (Object[] b : buttons) {
			if (b == null) continue;
			String name = (String) b[0];
			x -= BAR;
			boolean hot = inside(mouseX, mouseY, x, y, BAR, BAR);
			float e = Ui.ease(anim("bar:" + name, hot, 10f));
			glass(ctx, x, y, BAR, BAR, e);
			if (name.equals("Discord")) Ui.texture(ctx, Icons.homeIcon("discord", hot), x + 5, y + 5, 12, 0xFFFFFFFF);
			else Ui.icon(ctx, (String) b[1], x + 5, y + 5, 12, Ui.mix(Ui.TEXT_2, Ui.TEXT, e));
			if (b[1].equals("multi")) {
				// incoming friend requests, as the game's own button shows them
				int n = Compat.friendRequests(friendsButton);
				if (n > 0) {
					String c = n > 9 ? "9+" : String.valueOf(n);
					float bw = Math.max(8, Ui.width(this.font, c, Weight.BOLD) * 0.7f + 4);
					Ui.round(ctx, x + BAR - bw + 2, y - 2, bw, 8, 0f, Ui.ACCENT);
					Compat.push(ctx);
					Compat.translate(ctx, x + BAR - bw + 4, y - 0.5f);
					Compat.scale(ctx, 0.7f, 0.7f);
					Ui.text(ctx, this.font, c, 0, 0, Ui.ON_ACCENT, Weight.BOLD);
					Compat.pop(ctx);
				}
			}
			hits.add(new Hit(x, y, BAR, BAR, (Runnable) b[2]));
			if (hot) {
				hover = name;
				hoverX = x + BAR / 2f;
			}
			x -= 4;
		}

		// Icon buttons from other mods, drawn as the mod draws them, so its own
		// icon shows; pressing one presses theirs.
		for (AbstractWidget widget : modIcons) {
			x -= BAR;
			// The mod draws its own button; only its inside is shown (its vanilla frame is cut away), framed as one of ours.
			boolean wHot = inside(mouseX, mouseY, x, y, BAR, BAR);
			glass(ctx, x, y, BAR, BAR, Ui.ease(anim("mod:" + System.identityHashCode(widget), wHot, 10f)));
			widget.setX(Math.round(x));
			widget.setY(Math.round(y));
			widget.setSize(BAR, BAR);
			ctx.enableScissor(Math.round(x) + 3, Math.round(y) + 3, Math.round(x + BAR) - 3, Math.round(y + BAR) - 3);
			Compat.extractWidget(widget, ctx, mouseX, mouseY);
			ctx.disableScissor();
			Ui.roundBorder(ctx, x, y, BAR, BAR, 0f, 0.5f, Ui.BORDER);
			hits.add(new Hit(x, y, BAR, BAR, () -> Compat.press(widget)));
			if (inside(mouseX, mouseY, x, y, BAR, BAR)) {
				hover = widget.getMessage().getString();
				hoverX = x + BAR / 2f;
			}
			x -= 4;
		}

		// The player: face and name.
		String user = mc.getUser().getName();
		float nameW = canvasWidth(user, zoom * 0.66f);
		float chipW = 6 + 12 + 6 + nameW + 9;
		x -= chipW;
		// the account chip opens the account switcher (when the launcher started the game with its bridge)
		boolean chipHot = AccountSwitch.available() && inside(mouseX, mouseY, x, y, chipW, BAR);
		glass(ctx, x, y, chipW, BAR, Ui.ease(anim("bar:account", chipHot, 10f)));
		if (AccountSwitch.available()) hits.add(new Hit(x, y, chipW, BAR, () -> Mc.setScreen(mc, WebMenuScreen.openAccounts(home()))));
		if (Ui.alpha > 0.5f) {
			try {
				Compat.drawFace(ctx, mc, Math.round(x + 6), Math.round(y + (BAR - 12) / 2f), 12);
			} catch (Throwable ignored) {
				// A skin that cannot be fetched leaves just the name.
			}
		}
		label(user, x + 24, y + BAR / 2f - canvasHeight(zoom * 0.66f) / 2f, zoom * 0.66f, Ui.TEXT);
		bar = new float[] {x, y, this.width - EDGE - x, BAR};

		if (hover != null) {
			float w = canvasWidth(hover, zoom * 0.66f) + 12;
			float tx = Math.min(this.width - EDGE - w, hoverX - w / 2f);
			Ui.round(ctx, tx, y + BAR + 5, w, 15, 0f, Ui.TEXT);
			label(hover, tx + 6, y + BAR + 5 + 7.5f - canvasHeight(zoom * 0.66f) / 2f, zoom * 0.66f, 0xFF0B0C0E);
		}
	}

	/** A square grey button over the panorama (the launcher's `.btn`, a touch translucent so the panorama shows). */
	private void glass(GuiGraphicsExtractor ctx, float x, float y, float w, float h, float hover) {
		// translucent over the blurred panorama, like the page's buttons (title.html .btn)
		Ui.round(ctx, x, y, w, h, 0f, Ui.mix(0x8C16181C, 0xB8262A31, hover));
		Ui.roundBorder(ctx, x, y, w, h, 0f, 0.5f, 0x1AFFFFFF);
	}

	private void drawFooter(GuiGraphicsExtractor ctx) {
		String mc = FabricLoader.getInstance().getModContainer("minecraft")
			.map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("");
		String mod = FabricLoader.getInstance().getModContainer("mangoconfig")
			.map(m -> m.getMetadata().getVersion().getFriendlyString().split("\\+")[0]).orElse("");
		String left = "Minecraft " + mc + "  -  MangoConfig " + mod;
		// the footer small: two thirds of the canvas scale
		float k = zoom * 0.67f;
		float base = this.height - 5 - canvasHeight(k);
		label(left, EDGE, base, k, Ui.withAlpha(Ui.TEXT_2, 0xB0));
		String right = "Not affiliated with Mojang or Microsoft";
		label(right, this.width - EDGE - canvasWidth(right, k), base, k, Ui.withAlpha(Ui.TEXT_3, 0x90));
		// the two lines' own boxes, not the whole strip: other mods often put things in the bottom corners
		footer.add(new float[] {EDGE, base - 1, canvasWidth(left, k), canvasHeight(k) + 2});
		footer.add(new float[] {this.width - EDGE - canvasWidth(right, k), base - 1, canvasWidth(right, k), canvasHeight(k) + 2});
	}

	// --- in-place mode ------------------------------------------------------------------

	/** Our parts of this frame in canvas units (x, y, w, h): the column, the top bar and the footer lines. */
	private float[] column;
	private float[] bar;
	private final List<float[]> footer = new ArrayList<>();

	/** The host's widgets already looked at since its last init, and those of them drawn by us (hidden on the host). */
	private final Set<AbstractWidget> seen = Collections.newSetFromMap(new IdentityHashMap<>());
	private final Set<AbstractWidget> restyled = Collections.newSetFromMap(new IdentityHashMap<>());

	/**
	 * After vanilla's init (TitleScreen.init TAIL). Other mods add their widgets before or after this (Fabric API's AFTER_INIT runs
	 * later still), so the widgets are looked at again on every frame too ({@link #adopt}).
	 */
	public void hostInit() {
		seen.clear();
		restyled.clear();
		flashbackButton = null;
		modMenuButton = null;
		friendsButton = null;
		this.width = host.width;
		this.height = host.height;
		adopt();
	}

	/**
	 * Sorts the host's widgets not seen yet: vanilla's own (its friends button too), Mod Menu's and Flashback's are ours, the rest stay their mods'. Ours
	 * are hidden and switched off on every call, should anything have shown them again.
	 */
	private void adopt() {
		for (GuiEventListener element : host.children()) {
			if (!(element instanceof AbstractWidget widget) || !seen.add(widget)) continue;
			if (ours(widget)) restyled.add(widget);
		}
		for (AbstractWidget widget : restyled) {
			Compat.setVisible(widget, false);
			widget.active = false;
		}
	}

	/**
	 * Draws this screen on vanilla's title screen, after its panorama and before its widgets (Screen.render), so other mods'
	 * widgets and what they draw in Screen.render's hooks come on top. Their widgets that would sit on ours are moved first.
	 */
	public void hostRender(GuiGraphicsExtractor ctx, int mouseX, int mouseY) {
		this.width = host.width;
		this.height = host.height;
		adopt();
		drawOverlay(ctx, mouseX, mouseY);
		try {
			relocate();
		} catch (RuntimeException e) {
			// a widget that cannot be moved stays where its mod put it; the menu itself must not break
		}
	}

	/** A click on vanilla's title screen (mouseClicked HEAD), in GUI pixels: true when it hit one of ours. */
	public boolean hostClick(double x, double y) {
		return onMouseDown(x, y);
	}

	/** A rectangle in GUI pixels (x0, y0, x1, y1) of one of our canvas boxes, a little larger so nothing touches it. */
	private int[] gui(float[] r) {
		return new int[] {(int) Math.floor(r[0] * zoom) - 2, (int) Math.floor(r[1] * zoom) - 2,
			(int) Math.ceil((r[0] + r[2]) * zoom) + 2, (int) Math.ceil((r[1] + r[3]) * zoom) + 2};
	}

	private static boolean overlaps(int[] a, int[] b) {
		return a[0] < b[2] && b[0] < a[2] && a[1] < b[3] && b[1] < a[3];
	}

	private static boolean free(int[] r, List<int[]> taken) {
		for (int[] t : taken) if (overlaps(r, t)) return false;
		return true;
	}

	/**
	 * Other mods' widgets that would sit on our column, top bar or footer move into free space, keeping their size: into rows
	 * centred under the column first (4 px apart, wrapping), and where those are full, into a column at the left edge under the top
	 * bar. Run every frame: a mod that places its widgets late (Essential lays its out while drawing) is caught a frame later.
	 * Moved widgets no longer overlap anything of ours, so they stay where they were put until the screen is built again.
	 */
	private void relocate() {
		if (column == null || bar == null) return;
		final int gap = 4;
		List<int[]> ours = new ArrayList<>();
		ours.add(gui(column));
		ours.add(gui(bar));
		for (float[] f : footer) ours.add(gui(f));

		List<AbstractWidget> movers = new ArrayList<>();
		List<int[]> taken = new ArrayList<>(ours);
		for (GuiEventListener element : host.children()) {
			if (!(element instanceof AbstractWidget widget) || restyled.contains(widget) || !Compat.visible(widget)) continue;
			int[] r = {widget.getX(), widget.getY(), widget.getX() + widget.getWidth(), widget.getY() + widget.getHeight()};
			if (r[2] <= r[0] || r[3] <= r[1]) continue;
			if (free(r, ours)) taken.add(r);
			else movers.add(widget);
		}
		if (movers.isEmpty()) return;

		int[] col = gui(column);
		int floor = this.height - gap;
		for (float[] f : footer) floor = Math.min(floor, gui(f)[1] - gap);
		int centre = (col[0] + col[2]) / 2;
		int limit = Math.max(col[2] - col[0], this.width - 16);

		// rows under the column
		List<AbstractWidget> left = new ArrayList<>();
		int y = col[3] + gap;
		int i = 0;
		while (i < movers.size()) {
			List<AbstractWidget> row = new ArrayList<>();
			int rowW = 0, rowH = 0;
			for (; i < movers.size(); i++) {
				AbstractWidget w = movers.get(i);
				if (w.getHeight() > floor - y) {
					left.add(w);
					continue;
				}
				int next = rowW == 0 ? w.getWidth() : rowW + gap + w.getWidth();
				if (rowW > 0 && next > limit) break;
				row.add(w);
				rowW = next;
				rowH = Math.max(rowH, w.getHeight());
			}
			if (row.isEmpty()) break;
			int at = -1;
			for (int yy = y; yy + rowH <= floor && at < 0; yy++) {
				int x = centre - rowW / 2;
				boolean fits = true;
				for (AbstractWidget w : row) {
					int wy = yy + (rowH - w.getHeight()) / 2;
					if (!free(new int[] {x, wy, x + w.getWidth(), wy + w.getHeight()}, taken)) {
						fits = false;
						break;
					}
					x += w.getWidth() + gap;
				}
				if (fits) at = yy;
			}
			if (at < 0) {
				left.addAll(row);
				continue;
			}
			int x = centre - rowW / 2;
			for (AbstractWidget w : row) {
				int wy = at + (rowH - w.getHeight()) / 2;
				w.setPosition(x, wy);
				taken.add(new int[] {x, wy, x + w.getWidth(), wy + w.getHeight()});
				x += w.getWidth() + gap;
			}
			y = at + rowH + gap;
		}

		// what did not fit: a column at the left edge, under the top bar, left of ours
		int top = gui(bar)[3] + gap;
		int x = gap, colW = 0, yy = top;
		for (AbstractWidget w : left) {
			int ww = w.getWidth(), wh = w.getHeight();
			boolean placed = false;
			while (!placed && x + ww <= col[0] - gap) {
				for (; yy + wh <= floor; yy++) {
					int[] r = {x, yy, x + ww, yy + wh};
					if (free(r, taken)) {
						w.setPosition(x, yy);
						taken.add(r);
						yy += wh + gap;
						colW = Math.max(colW, ww);
						placed = true;
						break;
					}
				}
				if (!placed) {
					// this column is full: the next one to its right
					x += Math.max(colW, ww) + gap;
					colW = 0;
					yy = top;
				}
			}
			// no room anywhere: it stays where its mod put it
		}
	}

	// --- input --------------------------------------------------------------------------

	@Override
	protected boolean onMouseDown(double mx, double my) {
		if (webMouseDown(mx, my)) return true;
		mx /= zoom;
		my /= zoom;
		for (int i = hits.size() - 1; i >= 0; i--) {
			Hit hit = hits.get(i);
			if (inside(mx, my, hit.x(), hit.y(), hit.w(), hit.h())) {
				Ui.click();
				hit.action().run();
				return true;
			}
		}
		return false;
	}
}
