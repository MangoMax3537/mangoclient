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
 * Because this screen replaces vanilla's, whatever other mods add to vanilla's
 * title screen would never show up. Two of them matter enough to get buttons
 * of their own - Flashback's replays and Mod Menu's mod list - and every other
 * mod's button is taken over from an off-screen vanilla title screen (see
 * {@link #init}).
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

	public MangoTitleScreen() {
		super(Component.literal("MangoClient"));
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
				if (Compat.isFriends(widget)) {
					friendsButton = widget;
					continue;
				}
				String key = key(widget);
				if (key != null && VANILLA_KEYS.contains(key)) continue;
				if (owned(widget, key, "flashback")) {
					flashbackButton = widget;
					continue;
				}
				if (owned(widget, key, "modmenu")) {
					modMenuButton = widget;
					continue;
				}
				if (widget.getWidth() <= 40) modIcons.add(widget);
				else modButtons.add(widget);
			}
		} catch (Throwable ignored) {
			// A mod whose hook cannot cope with this simply does not get a button here.
			modButtons.clear();
			modIcons.clear();
		}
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
				return (Screen) type.getConstructor(Screen.class).newInstance(this);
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
			case "options" -> () -> Mc.setScreen(mc, Compat.optionsScreen(this, mc));
			case "quit" -> mc::stop;
			case "language" -> () -> Mc.setScreen(mc, new LanguageSelectScreen(this, mc.options, mc.getLanguageManager()));
			case "access" -> () -> Mc.setScreen(mc, new AccessibilityOptionsScreen(this, mc.options));
			case "discord" -> () -> Compat.openUri(DISCORD);
			case "web" -> () -> Compat.openUri(WEB);
			case "account" -> AccountSwitch.available() ? () -> Mc.setScreen(mc, WebMenuScreen.openAccounts(this)) : null;
			case "friends" -> friendsButton == null ? null : () -> Compat.openFriends(this);
			default -> null;
		};
	}

	private void draw(GuiGraphicsExtractor ctx, int mouseX, int mouseY) {
		tickFrame();
		hits.clear();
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
			() -> Mc.setScreen(mc, new SelectWorldScreen(this))));
		list.add(new Entry("multi", "server", Component.translatable("menu.multiplayer"), false,
			() -> Mc.setScreen(mc, mc.options.skipMultiplayerWarning
				? new JoinMultiplayerScreen(this) : new SafetyScreen(this))));
		list.add(new Entry("realms", "star", Component.translatable("menu.online"), false, () -> Mc.setScreen(mc, new RealmsMainScreen(this))));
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
			() -> Mc.setScreen(mc, WebMenuScreen.open(this))));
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
				() -> Mc.setScreen(mc, Compat.optionsScreen(this, mc))),
			left, y, half, BUTTON_H, mx, my, cx, top, fit);
		drawButton(ctx, new Entry("quit", "power", Component.literal(WebMenuScreen.tr("Quit")), false, mc::stop),
			left + half + BUTTON_GAP, y, half, BUTTON_H, mx, my, cx, top, fit);
		drawSquare(ctx, "language", "language", -BUTTON_W / 2f, y,
			() -> Mc.setScreen(mc, new LanguageSelectScreen(this, mc.options, mc.getLanguageManager())), mx, my, cx, top, fit);
		drawSquare(ctx, "access", "access", BUTTON_W / 2f - BUTTON_H, y,
			() -> Mc.setScreen(mc, new AccessibilityOptionsScreen(this, mc.options)), mx, my, cx, top, fit);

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
			friendsButton == null ? null : new Object[] {friendsButton.getMessage().getString(), "multi", (Runnable) () -> Compat.openFriends(this)},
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
		if (AccountSwitch.available()) hits.add(new Hit(x, y, chipW, BAR, () -> Mc.setScreen(mc, WebMenuScreen.openAccounts(this))));
		if (Ui.alpha > 0.5f) {
			try {
				Compat.drawFace(ctx, mc, Math.round(x + 6), Math.round(y + (BAR - 12) / 2f), 12);
			} catch (Throwable ignored) {
				// A skin that cannot be fetched leaves just the name.
			}
		}
		label(user, x + 24, y + BAR / 2f - canvasHeight(zoom * 0.66f) / 2f, zoom * 0.66f, Ui.TEXT);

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
