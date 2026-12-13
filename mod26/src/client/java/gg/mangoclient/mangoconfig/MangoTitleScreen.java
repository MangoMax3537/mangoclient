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

import java.io.DataInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * MangoClient's home screen, shown in place of vanilla's title screen.
 *
 * Vanilla's blurred panorama sits behind it; on top, the pixel mango and the
 * wordmark, the main buttons down the middle, the small screens and the
 * player top right, and the Discord card top left.
 *
 * Because this screen replaces vanilla's, whatever other mods add to vanilla's
 * title screen would never show up. Two of them matter enough to get buttons
 * of their own - Flashback's replays and Mod Menu's mod list - and every other
 * mod's button is taken over from an off-screen vanilla title screen (see
 * {@link #init}).
 */
public class MangoTitleScreen extends UiScreen {
	private static final String DISCORD = "https://discord.gg/XWNvJTZEWB";

	private static final int BUTTON_W = 204;
	private static final int BUTTON_H = 24;
	private static final int BUTTON_GAP = 5;
	private static final int BAR = 22;
	private static final int EDGE = 10;
	/** GUI pixels per pixel of the mango: big, but still on the pixel grid. */
	private static final int LOGO_SCALE = 2;

	/** The mango as runs of {x, y, length, argb}, read once from logo.bin. */
	private static int[][] logo;
	private static int logoW;
	private static int logoH;

	/** What can be clicked this frame; rebuilt as it is drawn. */
	private record Hit(float x, float y, float w, float h, Runnable action) {
	}

	private final List<Hit> hits = new ArrayList<>();

	/** A main-column button: its own icon, its label and what it does. */
	private record Entry(String key, String icon, Component label, boolean primary, Runnable action) {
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
		try {
			TitleScreen vanilla = new TitleScreen();
			Compat.initScreen(vanilla, Minecraft.getInstance(), this.width, this.height);
			for (GuiEventListener element : vanilla.children()) {
				if (!(element instanceof AbstractWidget widget) || !Compat.visible(widget)) continue;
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

	// --- logo -----------------------------------------------------------------------

	private static void loadLogo() {
		if (logo != null) return;
		List<int[]> runs = new ArrayList<>();
		try (InputStream raw = MangoTitleScreen.class.getResourceAsStream("/assets/mangoconfig/logo.bin")) {
			if (raw != null) {
				DataInputStream in = new DataInputStream(raw);
				logoW = in.readInt();
				logoH = in.readInt();
				for (int y = 0; y < logoH; y++) {
					int start = 0;
					int colour = 0;
					for (int x = 0; x <= logoW; x++) {
						int c = x < logoW ? in.readInt() : 0;
						if (x == 0) {
							colour = c;
							continue;
						}
						if (c != colour) {
							if ((colour >>> 24) >= 0x80) runs.add(new int[]{start, y, x - start, colour | 0xFF000000});
							start = x;
							colour = c;
						}
					}
				}
			}
		} catch (Exception e) {
			// No mango, then; the wordmark still says whose screen this is.
		}
		logo = runs.toArray(new int[0][]);
	}

	// --- rendering --------------------------------------------------------------------

	@Override
	protected void extractScreen(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
		// Vanilla's menu background first: up to 1.21.5 Screen.render draws it,
		// from 1.21.6 it has already been drawn before render is called.
		super.extractScreen(ctx, mouseX, mouseY, delta);
		tickFrame();
		hits.clear();
		float fade = since(openedAt, 500f);
		Ui.alpha = fade;

		// A soft vignette: darker at the sides, so the column reads over any panorama.
		Ui.gradient(ctx, 0, 0, this.width, this.height / 2, 0x40000000, 0x10000000);
		Ui.gradient(ctx, 0, this.height / 2, this.width, this.height - this.height / 2, 0x10000000, 0x70000000);

		drawCentre(ctx, mouseX, mouseY, fade);
		drawTopBar(ctx, mouseX, mouseY);
		drawDiscord(ctx, mouseX, mouseY);
		drawFooter(ctx);
		Ui.alpha = 1f;
	}

	private List<Entry> entries() {
		Minecraft mc = Minecraft.getInstance();
		List<Entry> list = new ArrayList<>();
		list.add(new Entry("single", "user", Component.translatable("menu.singleplayer"), false,
			() -> Mc.setScreen(mc, new SelectWorldScreen(this))));
		list.add(new Entry("multi", "server", Component.translatable("menu.multiplayer"), false,
			() -> Mc.setScreen(mc, mc.options.skipMultiplayerWarning
				? new JoinMultiplayerScreen(this) : new SafetyScreen(this))));
		if (FLASHBACK || flashbackButton != null) {
			list.add(new Entry("replays", "replays", Component.literal("Replays"), false, this::openReplays));
		}
		if (MOD_MENU || modMenuButton != null) {
			list.add(new Entry("modlist", "modlist", Component.literal("Mods"), false, this::openModList));
		}
		for (int i = 0; i < modButtons.size(); i++) {
			AbstractWidget widget = modButtons.get(i);
			list.add(new Entry("mod:" + i, "external", widget.getMessage(), false, () -> Compat.press(widget)));
		}
		list.add(new Entry("mangoconfig", "sparkles", Component.literal("MangoClient Settings"), true,
			() -> Mc.setScreen(mc, new MangoConfigScreen(this))));
		return list;
	}

	private void drawCentre(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float fade) {
		loadLogo();
		Minecraft mc = Minecraft.getInstance();
		List<Entry> list = entries();

		int logoBlock = logoH * LOGO_SCALE + 8 + 22;
		int columnH = logoBlock + 16 + list.size() * (BUTTON_H + BUTTON_GAP) + 4 + BUTTON_H;
		// A short window shrinks the whole column rather than letting it run
		// under the bars at the top and the version line at the bottom.
		float fit = Math.min(1f, (this.height - 2 * (BAR + EDGE + 6)) / (float) columnH);
		float cx = this.width / 2f;
		float slide = (1f - fade) * 10f;
		float top = (this.height - columnH * fit) / 2f + slide;

		Compat.push(ctx);
		Compat.translate(ctx, cx, top);
		Compat.scale(ctx, fit, fit);
		// From here on, x is relative to the centre line and y to the column top.
		float mx = (mouseX - cx) / fit;
		float my = (mouseY - top) / fit;

		// The mango, gently bobbing, with a warm glow behind it.
		float bob = (float) Math.sin(System.currentTimeMillis() / 900.0) * 1.5f;
		float lw = logoW * LOGO_SCALE;
		float lh = logoH * LOGO_SCALE;
		for (int i = 3; i >= 1; i--) {
			float g = i * 7f;
			Ui.round(ctx, -lw / 2f - g, bob - g + 4, lw + g * 2, lh + g * 2, lh / 2f + g, Ui.withAlpha(Ui.ACCENT, 6 + 3 * (4 - i)));
		}
		Compat.push(ctx);
		Compat.translate(ctx, -lw / 2f, bob);
		Compat.scale(ctx, LOGO_SCALE, LOGO_SCALE);
		for (int[] run : logo) Ui.rect(ctx, run[0], run[1], run[2], 1, run[3]);
		Compat.pop(ctx);

		// The wordmark: MANGO in the accent, CLIENT in white.
		float scale = 2.1f;
		int mangoW = Ui.width(this.font, "MANGO", Weight.BOLD);
		int clientW = Ui.width(this.font, "CLIENT", Weight.BOLD);
		float wordW = (mangoW + 3 + clientW) * scale;
		float wy = lh + 8;
		Ui.shadowed(ctx, this.font, Component.literal("MANGO"), -wordW / 2f, wy, scale, Ui.ACCENT, Weight.BOLD);
		Ui.shadowed(ctx, this.font, Component.literal("CLIENT"), -wordW / 2f + (mangoW + 3) * scale, wy, scale, Ui.TEXT, Weight.BOLD);

		float y = logoBlock + 16;
		for (Entry entry : list) {
			drawButton(ctx, entry, -BUTTON_W / 2f, y, BUTTON_W, BUTTON_H, mx, my, cx, top, fit);
			y += BUTTON_H + BUTTON_GAP;
		}

		// Options and Quit share the last row.
		y += 4;
		float half = (BUTTON_W - BUTTON_GAP) / 2f;
		drawButton(ctx, new Entry("options", "client", Component.translatable("menu.options"), false,
				() -> Mc.setScreen(mc, Compat.optionsScreen(this, mc))),
			-BUTTON_W / 2f, y, half, BUTTON_H, mx, my, cx, top, fit);
		drawButton(ctx, new Entry("quit", "power", Component.translatable("menu.quit"), false, mc::stop),
			-BUTTON_W / 2f + half + BUTTON_GAP, y, half, BUTTON_H, mx, my, cx, top, fit);

		Compat.pop(ctx);
	}

	/** A glass button in the column's local space; its hit area is mapped back to the screen. */
	private void drawButton(GuiGraphicsExtractor ctx, Entry entry, float x, float y, float w, float h, float mx, float my,
			float cx, float top, float fit) {
		boolean hot = inside(mx, my, x, y, w, h);
		float e = Ui.ease(anim(entry.key(), hot, 10f));
		boolean quit = entry.key().equals("quit");

		if (entry.primary()) {
			Ui.accentButton(ctx, x, y - e, w, h, e);
		} else {
			if (e > 0f) Ui.glow(ctx, x, y - e, w, h, Ui.R, quit ? Ui.DANGER : Ui.ACCENT, e * 0.6f);
			Ui.round(ctx, x, y - e, w, h, Ui.R, Ui.mix(0xA6101116, 0xD0181A20, e));
			Ui.roundBorder(ctx, x, y - e, w, h, Ui.R, 0.5f,
				Ui.mix(0x2EFFFFFF, Ui.withAlpha(quit ? Ui.DANGER : Ui.ACCENT, 0xC0), e));
		}

		String label = entry.label().getString();
		int textW = Ui.width(this.font, label, Weight.SEMIBOLD);
		float iconSize = 11;
		float contentW = iconSize + 7 + textW;
		float ix = x + (w - contentW) / 2f;
		float iy = y - e + (h - iconSize) / 2f;
		int fg = entry.primary() ? Ui.ON_ACCENT : Ui.mix(Ui.TEXT_2, Ui.TEXT, e);
		int iconColour = entry.primary() ? Ui.ON_ACCENT : Ui.mix(Ui.TEXT_3, quit ? Ui.DANGER : Ui.ACCENT, e);
		Ui.icon(ctx, entry.icon(), ix, iy, iconSize, iconColour);
		Ui.text(ctx, this.font, label, ix + iconSize + 7, y - e + (h - 8) / 2f, fg, Weight.SEMIBOLD);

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
			{"Realms", "star", (Runnable) () -> Mc.setScreen(mc, new RealmsMainScreen(this))},
			{"Accessibility", "info",
				(Runnable) () -> Mc.setScreen(mc, new AccessibilityOptionsScreen(this, mc.options))},
			{"Language", "globe",
				(Runnable) () -> Mc.setScreen(mc, new LanguageSelectScreen(this, mc.options, mc.getLanguageManager()))},
		};
		for (Object[] b : buttons) {
			String name = (String) b[0];
			x -= BAR;
			boolean hot = inside(mouseX, mouseY, x, y, BAR, BAR);
			float e = Ui.ease(anim("bar:" + name, hot, 10f));
			glass(ctx, x, y, BAR, BAR, e);
			Ui.icon(ctx, (String) b[1], x + 5.5f, y + 5.5f, 11, Ui.mix(Ui.TEXT_2, Ui.ACCENT, e));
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
			widget.setX(Math.round(x));
			widget.setY(Math.round(y));
			widget.setSize(BAR, BAR);
			Compat.extractWidget(widget, ctx, mouseX, mouseY);
			hits.add(new Hit(x, y, BAR, BAR, () -> Compat.press(widget)));
			if (inside(mouseX, mouseY, x, y, BAR, BAR)) {
				hover = widget.getMessage().getString();
				hoverX = x + BAR / 2f;
			}
			x -= 4;
		}

		// The player: face and name.
		String user = mc.getUser().getName();
		int nameW = Ui.width(this.font, user, Weight.SEMIBOLD);
		float chipW = 6 + 12 + 6 + nameW + 9;
		x -= chipW;
		glass(ctx, x, y, chipW, BAR, 0f);
		if (Ui.alpha > 0.5f) {
			try {
				Compat.drawFace(ctx, mc, Math.round(x + 6), Math.round(y + (BAR - 12) / 2f), 12);
			} catch (Throwable ignored) {
				// A skin that cannot be fetched leaves just the name.
			}
		}
		Ui.text(ctx, this.font, user, x + 24, y + 7, Ui.TEXT, Weight.SEMIBOLD);

		if (hover != null) {
			int w = Ui.width(this.font, hover) + 12;
			float tx = Math.min(this.width - EDGE - w, hoverX - w / 2f);
			Ui.plate(ctx, tx, y + BAR + 5, w, 15);
			Ui.text(ctx, this.font, hover, tx + 6, y + BAR + 9, Ui.TEXT_2, Weight.REGULAR);
		}
	}

	private void glass(GuiGraphicsExtractor ctx, float x, float y, float w, float h, float hover) {
		Ui.round(ctx, x, y, w, h, Math.min(Ui.R, h / 2f), Ui.mix(0xA6101116, 0xD0181A20, hover));
		Ui.roundBorder(ctx, x, y, w, h, Math.min(Ui.R, h / 2f), 0.5f, Ui.mix(0x2EFFFFFF, Ui.withAlpha(Ui.ACCENT, 0xC0), hover));
	}

	private void drawDiscord(GuiGraphicsExtractor ctx, int mouseX, int mouseY) {
		String title = "Join our Discord";
		String link = DISCORD.replace("https://", "");
		float iconSize = 16;
		float w = 9 + iconSize + 9 + Math.max(Ui.width(this.font, title, Weight.SEMIBOLD),
			Ui.width(this.font, link) * 0.8f) + 12;
		float h = 30;
		float x = EDGE;
		float y = EDGE;
		boolean hot = inside(mouseX, mouseY, x, y, w, h);
		float e = Ui.ease(anim("discord", hot, 10f));
		glass(ctx, x, y, w, h, e);
		Compat.push(ctx);
		Ui.texture(ctx, Icons.homeIcon("discord", hot), x + 9, y + (h - iconSize) / 2f, iconSize, 0xFFFFFFFF);
		Compat.pop(ctx);
		float tx = x + 9 + iconSize + 9;
		Ui.text(ctx, this.font, title, tx, y + 6, Ui.TEXT, Weight.SEMIBOLD);
		Ui.text(ctx, this.font, link, tx, y + 17, 0.8f, Ui.mix(Ui.TEXT_3, Ui.ACCENT_HOVER, e), Weight.REGULAR);
		hits.add(new Hit(x, y, w, h, () -> Compat.openUri(DISCORD)));
	}

	private void drawFooter(GuiGraphicsExtractor ctx) {
		String mc = FabricLoader.getInstance().getModContainer("minecraft")
			.map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("");
		String mod = FabricLoader.getInstance().getModContainer("mangoconfig")
			.map(m -> m.getMetadata().getVersion().getFriendlyString().split("\\+")[0]).orElse("");
		String left = "MangoClient " + mod + "  ·  Minecraft " + mc;
		Ui.text(ctx, this.font, left, EDGE, this.height - 13, 0.8f, Ui.withAlpha(Ui.TEXT_2, 0xB0), Weight.REGULAR);
		String right = "Not affiliated with Mojang or Microsoft";
		float rw = Ui.width(this.font, right) * 0.8f;
		Ui.text(ctx, this.font, right, this.width - EDGE - rw, this.height - 13, 0.8f, Ui.withAlpha(Ui.TEXT_3, 0x90), Weight.REGULAR);
	}

	// --- input --------------------------------------------------------------------------

	@Override
	protected boolean onMouseDown(double mx, double my) {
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
