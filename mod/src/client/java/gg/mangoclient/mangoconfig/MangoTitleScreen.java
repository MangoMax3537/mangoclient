package gg.mangoclient.mangoconfig;

import gg.mangoclient.mangoconfig.compat.Compat;
import gg.mangoclient.mangoconfig.compat.CompatScreen;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.text.TranslatableTextContent;
import net.minecraft.util.Identifier;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerWarningScreen;
import net.minecraft.client.gui.screen.option.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screen.option.LanguageOptionsScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.realms.gui.screen.RealmsMainScreen;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Util;

import java.io.DataInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * MangoClient's home screen, shown in place of vanilla's title screen.
 *
 * The blurred panorama behind it is vanilla's own menu background; on top sit
 * the pixel mango and wordmark, the main buttons down the middle, the player
 * and the small screens in a bar top right, and the Discord card top left.
 *
 * Icons are custom high-resolution minimalist Lucide icons rendered cleanly
 * via Compat.drawTexture across all supported Minecraft versions.
 */
public class MangoTitleScreen extends CompatScreen {
	private static final String DISCORD = "https://discord.gg/XWNvJTZEWB";

	private static final int BUTTON_W = 176;
	private static final int BUTTON_H = 24;
	private static final int BUTTON_GAP = 6;
	private static final int QUIT_W = 110;
	private static final int QUIT_H = 20;
	private static final int BAR_H = 22;
	private static final int EDGE = 8;
	/** GUI pixels per pixel of the mango: big, but still on the pixel grid. */
	private static final int LOGO_SCALE = 2;

	/** The mango as runs of {x, y, length, argb}, read once from logo.bin. */
	private static int[][] logo;
	private static int logoW;
	private static int logoH;

	private final long openedAt = System.currentTimeMillis();
	private long lastFrame;
	private float dt;
	private final Map<String, Float> anims = new HashMap<>();

	/** What can be clicked this frame; rebuilt as it is drawn. */
	private record Hit(int x, int y, int w, int h, Runnable action) {
	}

	private final List<Hit> hits = new ArrayList<>();
	/** Opacity of everything this frame, for the fade in. */
	private float alpha = 1f;

	public MangoTitleScreen() {
		super(Text.literal("MangoClient"));
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return false;
	}

	// --- buttons other mods put on the title screen ------------------------------

	/** What vanilla itself puts on its title screen; everything else came from a mod. */
	private static final Set<String> VANILLA_KEYS = Set.of(
		"menu.singleplayer", "menu.multiplayer", "menu.online", "menu.options", "menu.quit",
		"menu.playdemo", "menu.resetdemo", "options.language", "options.accessibility",
		"narrator.button.language", "narrator.button.accessibility", "title.credits");

	/** Buttons with words on them (Mod Menu's "Mods"): drawn in the column, in the current look. */
	private final List<ClickableWidget> modButtons = new ArrayList<>();
	/** Icon buttons (Flashback's replays, Mod Menu in its icon style): drawn as they are, in the top bar. */
	private final List<ClickableWidget> modIcons = new ArrayList<>();

	/**
	 * This screen replaces vanilla's, so whatever other mods add to vanilla's
	 * never shows up by itself. A vanilla title screen is therefore built off
	 * screen - every mod's init hook runs on it as usual - and the buttons on it
	 * that vanilla does not make are taken over. Pressing one presses theirs, so
	 * each mod opens its own screen, with vanilla's title screen as the parent
	 * (which comes back here when it is shown).
	 */
	@Override
	protected void init() {
		modButtons.clear();
		modIcons.clear();
		try {
			TitleScreen vanilla = new TitleScreen();
			Compat.initScreen(vanilla, MinecraftClient.getInstance(), this.width, this.height);
			for (Element element : vanilla.children()) {
				if (!(element instanceof ClickableWidget widget) || !widget.visible || isVanilla(widget)) continue;
				if (widget.getWidth() <= 40) modIcons.add(widget);
				else modButtons.add(widget);
			}
		} catch (Throwable ignored) {
			// A mod whose hook cannot cope with this simply does not get a button here.
			modButtons.clear();
			modIcons.clear();
		}
	}

	private static boolean isVanilla(ClickableWidget widget) {
		if (widget.getMessage().getContent() instanceof TranslatableTextContent t) {
			return VANILLA_KEYS.contains(t.getKey());
		}
		return false;
	}

	// --- logo ----------------------------------------------------------------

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

	// --- drawing helpers -----------------------------------------------------

	private int a(int argb) {
		int alphaIn = (argb >>> 24) & 0xFF;
		return Theme.withAlpha(argb, Math.round(alphaIn * alpha));
	}

	/** Text below this opacity would be drawn fully opaque by older versions, so it is skipped. */
	private boolean textVisible() {
		return alpha > 0.04f;
	}

	private void text(DrawContext ctx, Text text, int x, int y, int colour, boolean shadow) {
		if (textVisible()) ctx.drawText(this.textRenderer, Ui.styled(text, false), x, y, a(colour), shadow);
	}

	private void text(DrawContext ctx, String text, int x, int y, int colour, boolean shadow) {
		if (textVisible()) ctx.drawText(this.textRenderer, Ui.styled(text), x, y, a(colour), shadow);
	}

	/**
	 * A clickable surface over the panorama, in the current look: a see-through
	 * notched pane with a hard line (the launcher), or a stone button.
	 */
	private void surface(DrawContext ctx, int x, int y, int w, int h, float hover) {
		Ui.alpha = alpha;
		if (Ui.minecraft()) {
			Ui.vanillaButton(ctx, x, y, w, h, hover > 0.5f, true);
		} else {
			int fill = Ui.mix(0xB816181C, 0xE01C1F24, hover);
			Ui.notchBox(ctx, x, y, w, h, Math.min(6, h / 3), fill, Ui.mix(Ui.LINE, Ui.TEXT_3, hover * 0.6f));
		}
		Ui.alpha = 1f;
	}

	private boolean shadow() {
		return Ui.shadow();
	}



	private float anim(String key, boolean on, float speed) {
		float v = anims.getOrDefault(key, on ? 1f : 0f);
		v += ((on ? 1f : 0f) - v) * Math.min(1f, dt * speed);
		anims.put(key, v);
		return v;
	}

	private static float ease(float t) {
		float u = 1f - Math.max(0f, Math.min(1f, t));
		return 1f - u * u * u;
	}

	private static boolean inside(int mx, int my, int x, int y, int w, int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	// --- rendering -----------------------------------------------------------

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		// Vanilla's menu background first: up to 1.21.5 Screen.render draws it,
		// from 1.21.6 it has already been drawn before render is called.
		super.render(ctx, mouseX, mouseY, delta);

		long now = System.currentTimeMillis();
		dt = lastFrame == 0 ? 0f : Math.min(0.1f, (now - lastFrame) / 1000f);
		lastFrame = now;
		alpha = ease((now - openedAt) / 450f);
		hits.clear();

		drawCentre(ctx, mouseX, mouseY, now);
		drawTopBar(ctx, mouseX, mouseY);
		drawDiscord(ctx, mouseX, mouseY);
		drawVersion(ctx);
	}

	private void drawCentre(DrawContext ctx, int mouseX, int mouseY, long now) {
		loadLogo();
		MinecraftClient mc = MinecraftClient.getInstance();

		int logoBlock = logoH * LOGO_SCALE + 6 + 18;
		int count = 4 + modButtons.size();
		int columnH = logoBlock + 14 + count * BUTTON_H + (count - 1) * BUTTON_GAP + 16 + QUIT_H;
		// A short window shrinks the whole column rather than letting it run
		// under the bars at the top and the version line at the bottom.
		float fit = Math.min(1f, (this.height - 2 * (BAR_H + EDGE + 4)) / (float) columnH);
		int cx = this.width / 2;
		float slide = (1f - alpha) * 8f;
		int top = Math.round((this.height - columnH * fit) / 2f);

		Compat.push(ctx);
		Compat.translate(ctx, cx, top + slide);
		Compat.scale(ctx, fit, fit);
		// From here on, x is relative to the centre line and y to the column top.
		int mx = Math.round((mouseX - cx) / fit);
		int my = Math.round((mouseY - top - slide) / fit);

		// The mango, gently bobbing, then the wordmark under it.
		float bob = (float) Math.sin(now / 900.0) * 1.5f;
		Compat.push(ctx);
		Compat.translate(ctx, -logoW * LOGO_SCALE / 2f, bob);
		Compat.scale(ctx, LOGO_SCALE, LOGO_SCALE);
		for (int[] run : logo) ctx.fill(run[0], run[1], run[0] + run[2], run[1] + 1, a(run[3]));
		Compat.pop(ctx);

		Text mango = Text.literal("MANGO").formatted(Formatting.BOLD);
		Text client = Text.literal("CLIENT").formatted(Formatting.BOLD);
		// Measured in the face they are drawn in, the display face in the client look.
		int mangoW = this.textRenderer.getWidth(Ui.styled(mango, true));
		int wordW = mangoW + this.textRenderer.getWidth(Ui.styled(client, true));
		Compat.push(ctx);
		Compat.translate(ctx, 0, logoH * LOGO_SCALE + 6);
		Compat.scale(ctx, 2f, 2f);
		int wx = -wordW / 2;
		Ui.alpha = alpha;
		Ui.title(ctx, this.textRenderer, mango, wx, 0, Ui.ACCENT, true);
		Ui.title(ctx, this.textRenderer, client, wx + mangoW, 0, Ui.TEXT, true);
		Ui.alpha = 1f;
		Compat.pop(ctx);

		int y = logoBlock + 14;
		y = button(ctx, "single", Text.translatable("menu.singleplayer"), y, mx, my, false,
			() -> mc.setScreen(new SelectWorldScreen(this)));
		y = button(ctx, "multi", Text.translatable("menu.multiplayer"), y, mx, my, false,
			() -> mc.setScreen(mc.options.skipMultiplayerWarning
				? new MultiplayerScreen(this) : new MultiplayerWarningScreen(this)));
		y = button(ctx, "options", Text.translatable("menu.options"), y, mx, my, false,
			() -> mc.setScreen(new OptionsScreen(this, mc.options)));
		for (int i = 0; i < modButtons.size(); i++) {
			ClickableWidget widget = modButtons.get(i);
			y = button(ctx, "mod:" + i, widget.getMessage(), y, mx, my, false, () -> Compat.press(widget));
		}
		y = button(ctx, "mangoconfig", Text.literal("MANGOCONFIG").formatted(Formatting.BOLD), y, mx, my,
			true, () -> mc.setScreen(new MangoConfigScreen()));

		// Quit sits apart, quieter, so it is never the button a hand lands on.
		int qy = y - BUTTON_GAP + 16;
		boolean hot = inside(mx, my, -QUIT_W / 2, qy, QUIT_W, QUIT_H);
		float h = ease(anim("quit", hot, 12f));
		if (Ui.minecraft()) {
			surface(ctx, -QUIT_W / 2, qy, QUIT_W, QUIT_H, h);
		} else {
			Ui.alpha = alpha;
			Ui.notchBox(ctx, -QUIT_W / 2, qy, QUIT_W, QUIT_H, 5,
				Ui.withAlpha(Ui.ACCENT, Math.round(0x20 + 0x28 * h)), Ui.withAlpha(Ui.ACCENT, Math.round(0x60 + 0x60 * h)));
			Ui.alpha = 1f;
		}
		Text quit = Text.translatable("menu.quit").copy().formatted(Formatting.BOLD);
		String label = quit.getString().toUpperCase(Locale.ROOT);
		Text upper = Text.literal(label).formatted(Formatting.BOLD);
		text(ctx, upper, -Ui.width(this.textRenderer, upper) / 2, qy + (QUIT_H - 8) / 2,
			Ui.minecraft() ? 0xFFFFFFFF : Ui.mix(Ui.ACCENT, Ui.ACCENT_HOVER, h), shadow());
		hits.add(new Hit(Math.round(cx - QUIT_W / 2f * fit), Math.round(top + slide + qy * fit),
			Math.round(QUIT_W * fit), Math.round(QUIT_H * fit), mc::scheduleStop));

		Compat.pop(ctx);

		// The column's own clicks were recorded in its local space; map them back.
		for (int i = 0; i < pending.size(); i++) {
			Hit local = pending.get(i);
			hits.add(new Hit(Math.round(cx + local.x() * fit), Math.round(top + slide + local.y() * fit),
				Math.round(local.w() * fit), Math.round(local.h() * fit), local.action()));
		}
		pending.clear();
	}

	/** Column buttons, in the column's local space until drawCentre maps them. */
	private final List<Hit> pending = new ArrayList<>();

	private int button(DrawContext ctx, String key, Text label, int y, int mx, int my,
			boolean primary, Runnable action) {
		int x = -BUTTON_W / 2;
		boolean hot = inside(mx, my, x, y, BUTTON_W, BUTTON_H);
		float h = ease(anim(key, hot, 12f));

		if (primary) {
			// The one accent button, like the launcher's Play.
			Ui.alpha = alpha;
			Ui.accentButton(ctx, x, y, BUTTON_W, BUTTON_H, h);
			Ui.alpha = 1f;
		} else {
			surface(ctx, x, y, BUTTON_W, BUTTON_H, h);
			// An accent tick grows in on the left under the cursor.
			int tick = Math.round(h * (BUTTON_H - 8));
			if (tick > 0 && !Ui.minecraft()) {
				ctx.fill(x + 1, y + (BUTTON_H - tick) / 2, x + 4, y + (BUTTON_H + tick) / 2, a(Ui.ACCENT));
			}
		}

		int labelW = Ui.width(this.textRenderer, label);
		// A mod's button brings no icon of ours; it is just its label.
		Identifier icon = key.startsWith("mod:") ? null : Icons.homeIcon(key, primary || hot);
		int iconSize = icon == null ? 0 : 14;
		int contentW = iconSize + (icon == null ? 0 : 6) + labelW;
		int ix = -contentW / 2;
		int textColour;
		// Vanilla writes white on its buttons; MangoConfig's own stays gold.
		if (Ui.minecraft()) textColour = primary ? Ui.ACCENT : 0xFFFFFFFF;
		else textColour = primary ? Ui.ON_ACCENT : Ui.mix(Ui.TEXT_2, Ui.TEXT, h);
		if (icon != null) Compat.drawTexture(ctx, icon, ix, y + (BUTTON_H - iconSize) / 2, iconSize, iconSize);
		text(ctx, label, ix + contentW - labelW, y + (BUTTON_H - 8) / 2, textColour, shadow());

		pending.add(new Hit(x, y, BUTTON_W, BUTTON_H, action));
		return y + BUTTON_H + BUTTON_GAP;
	}

	private void drawTopBar(DrawContext ctx, int mouseX, int mouseY) {
		MinecraftClient mc = MinecraftClient.getInstance();
		int y = EDGE;
		int x = this.width - EDGE;
		String hover = null;
		int hoverX = 0;

		// Right to left: the small screens, then the player chip.
		Object[][] buttons = {
			{"Realms", "realms", (Runnable) () -> mc.setScreen(new RealmsMainScreen(this))},
			{"Accessibility", "access",
				(Runnable) () -> mc.setScreen(new AccessibilityOptionsScreen(this, mc.options))},
			{"Language", "globe",
				(Runnable) () -> mc.setScreen(new LanguageOptionsScreen(this, mc.options, mc.getLanguageManager()))},
			{"Options", "options", (Runnable) () -> mc.setScreen(new OptionsScreen(this, mc.options))},
			{"MangoConfig", "mangoconfig", (Runnable) () -> mc.setScreen(new MangoConfigScreen())},
		};
		for (Object[] b : buttons) {
			String name = (String) b[0];
			String iconKey = (String) b[1];
			x -= BAR_H;
			boolean hot = inside(mouseX, mouseY, x, y, BAR_H, BAR_H);
			float h = ease(anim("bar:" + name, hot, 12f));
			surface(ctx, x, y, BAR_H, BAR_H, h);
			int iconSize = 14;
			Compat.drawTexture(ctx, Icons.homeIcon(iconKey, hot), x + (BAR_H - iconSize) / 2, y + (BAR_H - iconSize) / 2, iconSize, iconSize);
			hits.add(new Hit(x, y, BAR_H, BAR_H, (Runnable) b[2]));
			if (hot) {
				hover = name;
				hoverX = x + BAR_H / 2;
			}
			x -= 4;
		}

		// Icon buttons from other mods, drawn as the mod draws them, so its own
		// icon shows; pressing one presses theirs.
		for (ClickableWidget widget : modIcons) {
			x -= BAR_H;
			widget.setX(x);
			widget.setY(y);
			widget.setDimensions(BAR_H, BAR_H);
			widget.render(ctx, mouseX, mouseY, 0f);
			hits.add(new Hit(x, y, BAR_H, BAR_H, () -> Compat.press(widget)));
			if (inside(mouseX, mouseY, x, y, BAR_H, BAR_H)) {
				hover = widget.getMessage().getString();
				hoverX = x + BAR_H / 2;
			}
			x -= 4;
		}

		// The player: face and name, the way the launcher's account chip reads.
		String user = mc.getSession().getUsername().toUpperCase(Locale.ROOT);
		Text name = Text.literal(user).formatted(Formatting.BOLD);
		int chipW = 6 + 12 + 6 + Ui.width(this.textRenderer, name) + 8;
		x -= chipW;
		surface(ctx, x, y, chipW, BAR_H, 0f);
		if (alpha > 0.5f) {
			try {
				Compat.drawFace(ctx, mc, x + 6, y + (BAR_H - 12) / 2, 12);
			} catch (Throwable ignored) {
				// A skin that cannot be fetched leaves just the name.
			}
		}
		text(ctx, name, x + 6 + 12 + 6, y + (BAR_H - 8) / 2, Ui.TEXT, shadow());

		if (hover != null) tooltip(ctx, hover, hoverX, y + BAR_H + 4);
	}

	private void tooltip(DrawContext ctx, String label, int centreX, int y) {
		int w = Ui.width(this.textRenderer, label) + 10;
		int x = Math.min(this.width - EDGE - w, centreX - w / 2);
		Ui.alpha = alpha;
		Ui.plate(ctx, x, y, w, 14);
		Ui.alpha = 1f;
		text(ctx, label, x + 5, y + 3, Ui.TEXT_2, shadow());
	}

	private void drawDiscord(DrawContext ctx, int mouseX, int mouseY) {
		String title = "Join our Discord";
		String link = DISCORD.replace("https://", "");
		int iconSize = 16;
		int w = 8 + iconSize + 8 + Math.max(Ui.width(this.textRenderer, title),
			Ui.width(this.textRenderer, link)) + 10;
		int h = 30;
		int x = EDGE;
		int y = EDGE;
		boolean hot = inside(mouseX, mouseY, x, y, w, h);
		float e = ease(anim("discord", hot, 12f));
		surface(ctx, x, y, w, h, e);
		Compat.drawTexture(ctx, Icons.homeIcon("discord", hot), x + 8, y + (h - iconSize) / 2, iconSize, iconSize);
		int tx = x + 8 + iconSize + 8;
		text(ctx, title, tx, y + 6, Ui.TEXT, shadow());
		text(ctx, link, tx, y + 16, Ui.mix(Ui.TEXT_3, Ui.ACCENT_HOVER, e), shadow());
		hits.add(new Hit(x, y, w, h, () -> Util.getOperatingSystem().open(DISCORD)));
	}

	private void drawVersion(DrawContext ctx) {
		String mc = FabricLoader.getInstance().getModContainer("minecraft")
			.map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("");
		String mod = FabricLoader.getInstance().getModContainer("mangoconfig")
			.map(m -> m.getMetadata().getVersion().getFriendlyString().split("\\+")[0]).orElse("");
		String line = "MangoClient  ·  Minecraft " + mc + "  ·  MangoConfig " + mod;
		text(ctx, line, (this.width - Ui.width(this.textRenderer, line)) / 2, this.height - 14, Ui.withAlpha(Ui.TEXT_3, 0xB0), shadow());
	}

	// --- input ---------------------------------------------------------------

	@Override
	protected boolean onMouseDown(double mx, double my) {
		for (Hit hit : hits) {
			if (inside((int) Math.floor(mx), (int) Math.floor(my), hit.x(), hit.y(), hit.w(), hit.h())) {
				Compat.clickSound(MinecraftClient.getInstance());
				hit.action().run();
				return true;
			}
		}
		return false;
	}
}
