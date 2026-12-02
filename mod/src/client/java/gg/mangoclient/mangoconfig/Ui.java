package gg.mangoclient.mangoconfig;

import gg.mangoclient.mangoconfig.compat.Compat;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.Locale;

/**
 * The two looks of MangoConfig's screens, and everything they draw with.
 *
 * CLIENT is MangoClient 2.0 itself: the tokens of ui/src/app.css (cool ink
 * surfaces, paper text, the #ffad32 accent), notched corners with a hard 1px
 * line, square switches and an accent bar on the active rail entry. Keep the
 * values in step with that file.
 *
 * MINECRAFT is the game itself: vanilla's own sprites (widget/button, the
 * slider, the text field, the scroller), its list background and header and
 * footer separators, white labels with their drop shadow, and gold
 * (Formatting.GOLD) where MangoConfig marks something as its own.
 *
 * The screens never pick colours or shapes themselves; they ask this class, so
 * one switch (the Look control in the footer, or L) changes all of them.
 * The HUD is not part of this: its colours are the player's own settings.
 */
public final class Ui {
	private Ui() {
	}

	public enum Look {
		CLIENT, MINECRAFT;

		public String id() {
			return name().toLowerCase(Locale.ROOT);
		}

		public static Look of(String id) {
			for (Look look : values()) {
				if (look.id().equalsIgnoreCase(id)) return look;
			}
			return CLIENT;
		}
	}

	private static Look look = Look.CLIENT;

	/** Behind the window: the world dimmed. */
	public static int SCRIM;
	/** The window itself. */
	public static int WINDOW;
	/** Header, rail and footer. */
	public static int BAND;
	/** A card or button at rest, and under the cursor. */
	public static int RAISED;
	public static int RAISED_HOVER;
	public static int LINE;
	public static int LINE_SOFT;
	public static int TEXT;
	public static int TEXT_2;
	public static int TEXT_3;
	public static int ACCENT;
	public static int ACCENT_HOVER;
	/** Text and the switch knob on an accent fill. */
	public static int ON_ACCENT;
	/** The accent at low opacity: an enabled card's icon plate. */
	public static int ACCENT_QUIET;
	public static int TRACK;
	public static int KNOB;
	public static int FIELD;

	/** Multiplies the alpha of everything drawn, for screens that fade in. */
	public static float alpha = 1f;

	static {
		apply(Look.CLIENT);
	}

	public static Look look() {
		return look;
	}

	public static boolean minecraft() {
		return look == Look.MINECRAFT;
	}

	/** Labels carry vanilla's drop shadow in the Minecraft look, none in the client's. */
	public static boolean shadow() {
		return minecraft();
	}

	/** Reads the saved look; called once the config file is loaded. */
	public static void load(ConfigFile config) {
		apply(config == null ? Look.CLIENT : Look.of(config.look));
	}

	/** Flips to the other look and remembers it. */
	public static void toggle() {
		set(minecraft() ? Look.CLIENT : Look.MINECRAFT);
	}

	public static void set(Look next) {
		apply(next);
		ConfigFile config = MangoConfig.config();
		if (config != null) {
			config.look = next.id();
			MangoConfig.save();
		}
	}

	private static void apply(Look next) {
		look = next;
		if (next == Look.MINECRAFT) {
			SCRIM = 0xB0000000;
			WINDOW = 0xD8101010;
			BAND = 0x70000000;
			RAISED = 0xFF6F6F6F;
			RAISED_HOVER = 0xFF7C7C7C;
			LINE = 0xFF000000;
			LINE_SOFT = 0x40FFFFFF;
			TEXT = 0xFFFFFFFF;
			TEXT_2 = 0xFFE0E0E0;
			TEXT_3 = 0xFFA0A0A0;
			ACCENT = 0xFFFFAA00;
			ACCENT_HOVER = 0xFFFFFF55;
			ON_ACCENT = 0xFF3F2A00;
			ACCENT_QUIET = 0xFF8B8B8B;
			TRACK = 0xFF8B8B8B;
			KNOB = 0xFF6F6F6F;
			FIELD = 0xFF000000;
		} else {
			// ui/src/app.css, dark theme
			SCRIM = 0xB80B0C0E;       // --ink-0
			WINDOW = 0xF20B0C0E;      // --ink-0
			BAND = 0xFF111316;        // --ink-1
			RAISED = 0xFF16181C;      // --ink-2
			RAISED_HOVER = 0xFF1C1F24; // --ink-3
			LINE = 0xFF2F333B;        // --line
			LINE_SOFT = 0xFF1F2328;   // --line-soft
			TEXT = 0xFFF4F1EA;        // --paper
			TEXT_2 = 0xFFB8B4A9;      // --paper-dim
			TEXT_3 = 0xFF9A978E;      // --paper-mute
			ACCENT = 0xFFFFAD32;      // --accent-fill
			ACCENT_HOVER = 0xFFFFBD57; // --accent-fill-hover
			ON_ACCENT = 0xFF1A1100;   // --on-fill
			ACCENT_QUIET = 0x33FFAD32;
			TRACK = 0xFF262A31;       // --ink-4
			KNOB = 0xFFB8B4A9;        // --paper-dim
			FIELD = 0xFF111316;       // --ink-1
		}
	}

	// --- primitives ------------------------------------------------------------

	private static int a(int argb) {
		if (alpha >= 1f) return argb;
		int in = (argb >>> 24) & 0xFF;
		return (argb & 0x00FFFFFF) | (Math.round(in * alpha) << 24);
	}

	public static void fill(DrawContext ctx, int x1, int y1, int x2, int y2, int argb) {
		if (x2 <= x1 || y2 <= y1) return;
		ctx.fill(x1, y1, x2, y2, a(argb));
	}

	public static void rect(DrawContext ctx, int x, int y, int w, int h, int argb) {
		fill(ctx, x, y, x + w, y + h, argb);
	}

	/** A 1px frame on the inside of the rectangle. */
	public static void outline(DrawContext ctx, int x, int y, int w, int h, int argb) {
		rect(ctx, x, y, w, 1, argb);
		rect(ctx, x, y + h - 1, w, 1, argb);
		rect(ctx, x, y + 1, 1, h - 2, argb);
		rect(ctx, x + w - 1, y + 1, 1, h - 2, argb);
	}

	/**
	 * The launcher's signature shape: top-right and bottom-left corners cut by
	 * {@code n} pixels. Drawn as rows, so it stays on the pixel grid.
	 */
	public static void notch(DrawContext ctx, int x, int y, int w, int h, int n, int argb) {
		n = Math.max(0, Math.min(n, Math.min(w, h) / 2));
		for (int i = 0; i < n; i++) {
			rect(ctx, x, y + i, w - (n - i), 1, argb);            // top rows, cut on the right
			rect(ctx, x + (n - i), y + h - 1 - i, w - (n - i), 1, argb); // bottom rows, cut on the left
		}
		rect(ctx, x, y + n, w, h - 2 * n, argb);
	}

	/** The 1px line around a notched shape, diagonals included. */
	public static void notchRing(DrawContext ctx, int x, int y, int w, int h, int n, int argb) {
		n = Math.max(0, Math.min(n, Math.min(w, h) / 2));
		rect(ctx, x, y, w - n, 1, argb);               // top
		rect(ctx, x + n, y + h - 1, w - n, 1, argb);   // bottom
		rect(ctx, x, y + 1, 1, h - n - 1, argb);       // left
		rect(ctx, x + w - 1, y + n, 1, h - n - 1, argb); // right
		for (int i = 0; i < n; i++) {
			rect(ctx, x + w - n + i, y + i, 1, 1, argb);     // top-right diagonal
			rect(ctx, x + i, y + h - n + i, 1, 1, argb);     // bottom-left diagonal
		}
	}

	/** The notch of {@link #window} in the client look. */
	public static final int WINDOW_NOTCH = 8;

	/**
	 * Fills a rectangle inside the window, minus whatever falls outside the
	 * window's notched corners or on its 1px ring: a band along an edge never
	 * squares off a cut corner. In the Minecraft look the window is square and
	 * this is a plain fill.
	 */
	public static void inside(DrawContext ctx, int rx, int ry, int rw, int rh,
			int wx, int wy, int ww, int wh, int argb) {
		if (minecraft()) {
			rect(ctx, rx, ry, rw, rh, argb);
			return;
		}
		int n = WINDOW_NOTCH;
		int x1 = Math.max(rx, wx + 1);
		int x2 = Math.min(rx + rw, wx + ww - 1);
		int y1 = Math.max(ry, wy + 1);
		int y2 = Math.min(ry + rh, wy + wh - 1);
		int midTop = Math.max(y1, wy + n);
		int midBottom = Math.min(y2, wy + wh - n);
		for (int y = y1; y < y2; y++) {
			if (y >= midTop && y < midBottom) {
				fill(ctx, x1, midTop, x2, midBottom, argb);
				y = midBottom - 1;
				continue;
			}
			int start = x1;
			int end = x2;
			int fromTop = y - wy;
			int fromBottom = wy + wh - 1 - y;
			if (fromTop < n) end = Math.min(end, wx + ww - (n - fromTop) - 1);
			if (fromBottom < n) start = Math.max(start, wx + (n - fromBottom) + 1);
			fill(ctx, start, y, end, y + 1, argb);
		}
	}

	/** A notched box with a hard border, the launcher's `.nb`. */
	public static void notchBox(DrawContext ctx, int x, int y, int w, int h, int n, int fill, int border) {
		notch(ctx, x, y, w, h, n, fill);
		notchRing(ctx, x, y, w, h, n, border);
	}

	/** Vanilla's header and footer separator: a light hairline over a black one. */
	public static void separator(DrawContext ctx, int x, int y, int w) {
		if (minecraft()) {
			rect(ctx, x, y, w, 1, 0x40FFFFFF);
			rect(ctx, x, y + 1, w, 1, 0xFF000000);
		} else {
			rect(ctx, x, y, w, 1, LINE_SOFT);
		}
	}

	public static int mix(int base, int overlay, float t) {
		t = Math.max(0f, Math.min(1f, t));
		int aa = Math.round(((base >>> 24) & 0xFF) * (1 - t) + ((overlay >>> 24) & 0xFF) * t);
		int r = Math.round(((base >> 16) & 0xFF) * (1 - t) + ((overlay >> 16) & 0xFF) * t);
		int g = Math.round(((base >> 8) & 0xFF) * (1 - t) + ((overlay >> 8) & 0xFF) * t);
		int b = Math.round((base & 0xFF) * (1 - t) + (overlay & 0xFF) * t);
		return (aa << 24) | (r << 16) | (g << 8) | b;
	}

	public static int withAlpha(int argb, int alpha) {
		return (argb & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
	}

	// --- text ------------------------------------------------------------------

	/** The launcher's UI face (Inter Medium) and its display face (Bricolage Grotesque Bold). */
	private static final Identifier FONT = Identifier.of("mangoconfig", "client");
	private static final Identifier DISPLAY = Identifier.of("mangoconfig", "client_display");

	/**
	 * The string as it is drawn: in the launcher's typeface in the client look,
	 * in Minecraft's own otherwise. Every width is measured on this, never on
	 * the bare string, or layouts would be sized for the wrong font.
	 */
	public static Text styled(String s) {
		return styled(s, false);
	}

	public static Text styled(String s, boolean display) {
		if (minecraft()) return Text.literal(s);
		return Text.literal(s).setStyle(Compat.withFont(Style.EMPTY, display ? DISPLAY : FONT));
	}

	/** A Text in the current look; in the client look its own formatting gives way to the typeface. */
	public static Text styled(Text t, boolean display) {
		if (minecraft()) return t;
		return styled(t.getString(), display);
	}

	public static int width(TextRenderer tr, String s) {
		return tr.getWidth(styled(s));
	}

	public static int width(TextRenderer tr, Text t) {
		return tr.getWidth(styled(t, false));
	}

	public static int displayWidth(TextRenderer tr, String s) {
		return tr.getWidth(styled(s, true));
	}

	/** Cuts {@code s} to {@code max} pixels in the current font, with an ellipsis when it had to cut. */
	public static String trim(TextRenderer tr, String s, int max) {
		if (max <= 0) return "";
		if (width(tr, s) <= max) return s;
		int ell = width(tr, "…");
		int lo = 0;
		int hi = s.length();
		while (lo < hi) {
			int mid = (lo + hi + 1) / 2;
			if (width(tr, s.substring(0, mid)) + ell <= max) lo = mid;
			else hi = mid - 1;
		}
		return s.substring(0, lo).stripTrailing() + "…";
	}

	/** Older versions draw near-transparent text fully opaque, so it is skipped. */
	private static boolean textVisible() {
		return alpha > 0.04f;
	}

	public static void text(DrawContext ctx, TextRenderer tr, String s, int x, int y, int argb) {
		if (textVisible()) draw(ctx, tr, styled(s), x, y, a(argb), shadow());
	}

	public static void text(DrawContext ctx, TextRenderer tr, Text s, int x, int y, int argb) {
		if (textVisible()) draw(ctx, tr, styled(s, false), x, y, a(argb), shadow());
	}

	/** A heading: the launcher's display face in the client look. */
	public static void title(DrawContext ctx, TextRenderer tr, String s, int x, int y, int argb) {
		if (textVisible()) draw(ctx, tr, styled(s, true), x, y, a(argb), shadow());
	}

	public static void title(DrawContext ctx, TextRenderer tr, Text s, int x, int y, int argb, boolean shadow) {
		if (textVisible()) draw(ctx, tr, styled(s, true), x, y, a(argb), shadow);
	}

	/**
	 * Draws text with the right shadow for its face. Vanilla's shadow is a full
	 * copy one font pixel down and right: the classic look on the pixel font,
	 * but under the thin strokes of Inter or Bricolage it reads as the text
	 * printed twice. The client's faces get a soft half-pixel shadow instead.
	 */
	public static void draw(DrawContext ctx, TextRenderer tr, Text text, int x, int y, int argb, boolean shadow) {
		if (shadow && !minecraft()) {
			int alpha = Math.round(((argb >>> 24) & 0xFF) * 0.4f);
			if (alpha >= 6) {
				Compat.push(ctx);
				Compat.translate(ctx, 0.5f, 0.5f);
				ctx.drawText(tr, text, x, y, alpha << 24, false);
				Compat.pop(ctx);
			}
			shadow = false;
		}
		ctx.drawText(tr, text, x, y, argb, shadow);
	}

	public static void centred(DrawContext ctx, TextRenderer tr, String s, int cx, int y, int argb) {
		text(ctx, tr, s, cx - width(tr, s) / 2, y, argb);
	}

	// --- vanilla's own art (Minecraft look) -----------------------------------

	private static Identifier sprite(String path) {
		return Identifier.of("minecraft", path);
	}

	private static final Identifier BUTTON = sprite("widget/button");
	private static final Identifier BUTTON_HOT = sprite("widget/button_highlighted");
	private static final Identifier BUTTON_OFF = sprite("widget/button_disabled");
	private static final Identifier SLIDER = sprite("widget/slider");
	private static final Identifier SLIDER_HOT = sprite("widget/slider_highlighted");
	private static final Identifier HANDLE = sprite("widget/slider_handle");
	private static final Identifier HANDLE_HOT = sprite("widget/slider_handle_highlighted");
	private static final Identifier TEXT_FIELD = sprite("widget/text_field");
	private static final Identifier TEXT_FIELD_HOT = sprite("widget/text_field_highlighted");
	private static final Identifier SCROLLER = sprite("widget/scroller");

	private static boolean inWorld() {
		return net.minecraft.client.MinecraftClient.getInstance().world != null;
	}

	private static Identifier gui(String name) {
		return Identifier.of("minecraft", "textures/gui/" + (inWorld() ? "inworld_" : "") + name + ".png");
	}

	/** Vanilla's button: plain, highlighted under the cursor, or the greyed disabled one. */
	public static void vanillaButton(DrawContext ctx, int x, int y, int w, int h, boolean hot, boolean enabled) {
		Compat.drawSprite(ctx, !enabled ? BUTTON_OFF : hot ? BUTTON_HOT : BUTTON, x, y, w, h);
	}

	/** White, light grey when disabled, as vanilla writes on its buttons. */
	public static int buttonText(boolean enabled) {
		return enabled ? 0xFFFFFFFF : 0xFFA0A0A0;
	}

	/** Vanilla's slider: the track, its handle, the value written across the middle. */
	public static void vanillaSlider(DrawContext ctx, TextRenderer tr, int x, int y, int w, int h, float f,
			boolean hot, String value) {
		f = Math.max(0f, Math.min(1f, f));
		Compat.drawSprite(ctx, hot ? SLIDER_HOT : SLIDER, x, y, w, h);
		int hx = x + Math.round((w - 8) * f);
		Compat.drawSprite(ctx, hot ? HANDLE_HOT : HANDLE, hx, y, 8, h);
		centred(ctx, tr, trim(tr, value, w - 8), x + w / 2, y + (h - 8) / 2, 0xFFFFFFFF);
	}

	/** The list background vanilla puts behind every scrolling list. */
	public static void listBackground(DrawContext ctx, int x, int y, int w, int h) {
		Compat.drawTiled(ctx, gui("menu_list_background"), x, y, w, h, x, y, 32);
	}

	public static void headerSeparator(DrawContext ctx, int x, int y, int w) {
		Compat.drawTiled(ctx, gui("header_separator"), x, y, w, 2, 0, 0, 32);
	}

	public static void footerSeparator(DrawContext ctx, int x, int y, int w) {
		Compat.drawTiled(ctx, gui("footer_separator"), x, y, w, 2, 0, 0, 32);
	}

	// --- widgets ---------------------------------------------------------------

	/** The whole screen's frame; Minecraft's screens have none, they fill the window. */
	public static void window(DrawContext ctx, int x, int y, int w, int h) {
		if (!minecraft()) notchBox(ctx, x, y, w, h, WINDOW_NOTCH, WINDOW, LINE);
	}

	/**
	 * A clickable surface: a card, a rail entry, a small button.
	 *
	 * @param hover  0..1, eased
	 * @param active selected (rail entry, chosen segment)
	 */
	public static void button(DrawContext ctx, int x, int y, int w, int h, float hover, boolean active) {
		if (minecraft()) {
			vanillaButton(ctx, x, y, w, h, hover > 0.5f, !active);
		} else {
			int fill = active ? RAISED_HOVER : mix(RAISED, RAISED_HOVER, hover);
			int border = active ? ACCENT : mix(LINE, TEXT_3, hover * 0.6f);
			notchBox(ctx, x, y, w, h, Math.min(6, h / 3), fill, border);
		}
	}

	/** The one primary action of a screen: filled accent in the client, a plain button in Minecraft. */
	public static void accentButton(DrawContext ctx, int x, int y, int w, int h, float hover) {
		if (minecraft()) {
			vanillaButton(ctx, x, y, w, h, hover > 0.5f, true);
		} else {
			notch(ctx, x, y, w, h, Math.min(6, h / 3), mix(ACCENT, ACCENT_HOVER, hover));
		}
	}

	/** Text colour for a label on {@link #accentButton}. */
	public static int onAccent(float hover) {
		return minecraft() ? 0xFFFFFFFF : ON_ACCENT;
	}

	/** A single-line text field. */
	public static void field(DrawContext ctx, int x, int y, int w, int h, boolean focused) {
		if (minecraft()) {
			Compat.drawSprite(ctx, focused ? TEXT_FIELD_HOT : TEXT_FIELD, x, y, w, h);
		} else {
			rect(ctx, x, y, w, h, FIELD);
			outline(ctx, x, y, w, h, focused ? ACCENT : LINE);
		}
	}

	/**
	 * The client's on/off switch, the launcher's square toggle; {@code p} is
	 * how far on it is (0..1, eased), so the knob glides. (The Minecraft look
	 * uses ON/OFF buttons instead, drawn by the screen.)
	 */
	public static void toggle(DrawContext ctx, int x, int y, int w, int h, float p) {
		int knobW = Math.max(4, h - 4);
		rect(ctx, x, y, w, h, mix(TRACK, ACCENT, p));
		outline(ctx, x, y, w, h, mix(LINE, ACCENT, p));
		int off = x + 2;
		int full = x + w - knobW - 2;
		int kx = Math.round(off + (full - off) * p);
		rect(ctx, kx, y + 2, knobW, h - 4, mix(KNOB, ON_ACCENT, p));
	}

	/** The client's slider: a flat bordered track and a square accent thumb, {@code f} from 0 to 1. */
	public static void slider(DrawContext ctx, int x, int y, int w, int h, float f, boolean hot) {
		f = Math.max(0f, Math.min(1f, f));
		int ty = y + h / 2 - 2;
		rect(ctx, x, ty, w, 4, TRACK);
		outline(ctx, x, ty, w, 4, LINE);
		rect(ctx, x + 1, ty + 1, Math.round((w - 2) * f), 2, ACCENT);
		int kw = 4;
		int kx = x + Math.round((w - kw) * f);
		rect(ctx, kx, y, kw, h, ON_ACCENT);
		rect(ctx, kx + 1, y + 1, kw - 2, h - 2, hot ? ACCENT_HOVER : ACCENT);
	}

	public static void scrollbar(DrawContext ctx, int x, int top, int bottom, int barY, int barH) {
		if (minecraft()) {
			rect(ctx, x, top, 6, bottom - top, 0xFF000000);
			Compat.drawSprite(ctx, SCROLLER, x, barY, 6, barH);
		} else {
			rect(ctx, x + 1, top, 2, bottom - top, LINE_SOFT);
			rect(ctx, x + 1, barY, 2, barH, LINE);
		}
	}

	/** A floating label (tooltip, hint plate). */
	public static void plate(DrawContext ctx, int x, int y, int w, int h) {
		if (minecraft()) {
			// Vanilla's tooltip: near-black, a purple rim fading to a darker one.
			rect(ctx, x + 1, y, w - 2, h, 0xF0100010);
			rect(ctx, x, y + 1, 1, h - 2, 0xF0100010);
			rect(ctx, x + w - 1, y + 1, 1, h - 2, 0xF0100010);
			ctx.fillGradient(x + 1, y + 1, x + 2, y + h - 1, a(0x505000FF), a(0x5028007F));
			ctx.fillGradient(x + w - 2, y + 1, x + w - 1, y + h - 1, a(0x505000FF), a(0x5028007F));
			rect(ctx, x + 1, y + 1, w - 2, 1, 0x505000FF);
			rect(ctx, x + 1, y + h - 2, w - 2, 1, 0x5028007F);
		} else {
			notchBox(ctx, x, y, w, h, 4, 0xF516181C, LINE);
		}
	}

	/** A tooltip at the mouse, kept on screen. */
	public static void tooltip(DrawContext ctx, TextRenderer tr, String s, int mx, int my, int screenW, int screenH) {
		int w = width(tr, s) + 8;
		int h = 14;
		int x = Math.min(mx + 12, screenW - w - 2);
		int y = Math.max(2, Math.min(my - 16, screenH - h - 2));
		plate(ctx, x, y, w, h);
		text(ctx, tr, s, x + 4, y + 3, minecraft() ? 0xFFFFFFFF : TEXT_2);
	}

	/** The client's segmented control of two or more labels; hit-test with {@link #segmentWidth}. */
	public static void segments(DrawContext ctx, TextRenderer tr, int x, int y, int h, String[] labels,
			int chosen, int hovered) {
		int cx = x;
		for (int i = 0; i < labels.length; i++) {
			int w = segmentWidth(tr, labels[i]);
			boolean on = i == chosen;
			boolean hot = i == hovered;
			int fill = on ? ACCENT : hot ? RAISED_HOVER : RAISED;
			rect(ctx, cx, y, w, h, fill);
			outline(ctx, cx, y, w, h, on ? ACCENT : LINE);
			centred(ctx, tr, labels[i], cx + w / 2, y + (h - 8) / 2, on ? ON_ACCENT : hot ? TEXT : TEXT_2);
			cx += w - 1;
		}
	}

	public static int segmentWidth(TextRenderer tr, String label) {
		return width(tr, label) + 12;
	}

	public static int segmentsWidth(TextRenderer tr, String[] labels) {
		int w = 0;
		for (String label : labels) w += segmentWidth(tr, label) - 1;
		return w + 1;
	}
}
