package gg.mangoclient.mangoconfig;

import gg.mangoclient.mangoconfig.compat.Compat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

/**
 * Everything MangoClient's screens draw with: the colour tokens, the
 * typeface, and a small kit of shapes and controls.
 *
 * Shapes are drawn in real screen pixels, not GUI pixels: at GUI scale 3 a
 * rounded corner drawn on the GUI grid is a staircase of 3x3 blocks, while
 * drawn per physical pixel with an anti-aliased edge it is a curve. Every
 * shape here therefore steps out of the GUI scale for the time it takes to
 * draw itself.
 *
 * The screens never pick a colour or a radius themselves; they read the
 * tokens here, which {@link #refresh} rebuilds from {@link ClientTheme} once a
 * frame, so the theme settings apply live.
 */
public final class Ui {
	private Ui() {
	}

	// --- tokens ----------------------------------------------------------------

	/** Behind a screen: the world, dimmed. */
	public static int SCRIM;
	/** The main window. */
	public static int PANEL;
	/** The side bar, a shade deeper than the panel. */
	public static int SIDEBAR;
	/** A card or a grouped block of rows, at rest and under the cursor. */
	public static int CARD;
	public static int CARD_HOVER;
	/** Text fields and dropdowns. */
	public static int FIELD;
	public static int BORDER;
	public static int BORDER_HI;
	public static int TEXT = 0xFFF5F6F8;
	public static int TEXT_2 = 0xFFB4B7BF;
	public static int TEXT_3 = 0xFF7C808A;
	public static int ACCENT = ClientTheme.DEFAULT_ACCENT;
	public static int ACCENT_HOVER;
	/** The far end of the accent's gradient: a little darker and warmer. */
	public static int ACCENT_DEEP;
	/** The accent at low opacity: selected rows, icon plates. */
	public static int ACCENT_QUIET;
	/** Text and knobs that sit on an accent fill. */
	public static int ON_ACCENT;
	public static int TRACK;
	public static final int OK = 0xFF3DDC84;
	public static final int DANGER = 0xFFFF5C5C;
	public static final int WARN = 0xFFFFC24B;

	/** Corner radius of windows and cards, in GUI pixels. */
	public static float R = 7f;

	/** Multiplies the alpha of everything drawn, for screens that fade in. */
	public static float alpha = 1f;

	static {
		refresh();
	}

	/** Rebuilds the tokens from the theme settings; screens call this at the top of each frame. */
	public static void refresh() {
		int panelA = Math.round(ClientTheme.panelOpacity.get() * 2.55f);
		SCRIM = withAlpha(0xFF050608, Math.round(ClientTheme.backgroundDim.get() * 2.55f));
		PANEL = withAlpha(0xFF111216, panelA);
		SIDEBAR = withAlpha(0xFF0C0D10, Math.min(255, panelA + 6));
		CARD = 0xFF191A1F;
		CARD_HOVER = 0xFF202228;
		FIELD = 0xFF0D0E11;
		BORDER = 0x1AFFFFFF;
		BORDER_HI = 0x33FFFFFF;
		TRACK = 0xFF2A2C33;
		R = ClientTheme.radius.get();

		ACCENT = ClientTheme.accentNow();
		ACCENT_HOVER = mix(ACCENT, 0xFFFFFFFF, 0.18f);
		float[] hsv = toHsv(ACCENT);
		ACCENT_DEEP = hsv((hsv[0] - 0.025f + 1f) % 1f, Math.min(1f, hsv[1] * 1.08f), hsv[2] * 0.82f);
		ACCENT_QUIET = withAlpha(ACCENT, 0x2E);
		ON_ACCENT = luminance(ACCENT) > 0.55f ? 0xFF14110C : 0xFFFFFFFF;
	}

	// --- colour maths ----------------------------------------------------------

	public static int withAlpha(int argb, int alpha) {
		return (argb & 0x00FFFFFF) | ((Math.max(0, Math.min(255, alpha))) << 24);
	}

	/** Blends every channel, alpha included, from {@code base} to {@code overlay}. */
	public static int mix(int base, int overlay, float t) {
		t = Math.max(0f, Math.min(1f, t));
		int aa = Math.round(((base >>> 24) & 0xFF) * (1 - t) + ((overlay >>> 24) & 0xFF) * t);
		int r = Math.round(((base >> 16) & 0xFF) * (1 - t) + ((overlay >> 16) & 0xFF) * t);
		int g = Math.round(((base >> 8) & 0xFF) * (1 - t) + ((overlay >> 8) & 0xFF) * t);
		int b = Math.round((base & 0xFF) * (1 - t) + (overlay & 0xFF) * t);
		return (aa << 24) | (r << 16) | (g << 8) | b;
	}

	public static float luminance(int argb) {
		return (0.299f * ((argb >> 16) & 0xFF) + 0.587f * ((argb >> 8) & 0xFF) + 0.114f * (argb & 0xFF)) / 255f;
	}

	/** Opaque ARGB from hue, saturation and value, all 0..1. */
	public static int hsv(float h, float s, float v) {
		int rgb = java.awt.Color.HSBtoRGB(h, Math.max(0f, Math.min(1f, s)), Math.max(0f, Math.min(1f, v)));
		return 0xFF000000 | (rgb & 0x00FFFFFF);
	}

	/** Hue, saturation, value (0..1) of a colour; alpha is ignored. */
	public static float[] toHsv(int argb) {
		return java.awt.Color.RGBtoHSB((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, null);
	}

	private static int a(int argb) {
		if (alpha >= 1f) return argb;
		int in = (argb >>> 24) & 0xFF;
		return (argb & 0x00FFFFFF) | (Math.round(in * Math.max(0f, alpha)) << 24);
	}

	private static int times(int argb, float f) {
		int in = (argb >>> 24) & 0xFF;
		return (argb & 0x00FFFFFF) | (Math.round(in * Math.max(0f, Math.min(1f, f))) << 24);
	}

	// --- the physical pixel grid ----------------------------------------------

	/** Real screen pixels per GUI pixel. */
	public static float px() {
		Minecraft mc = Minecraft.getInstance();
		int scaled = mc.getWindow().getGuiScaledWidth();
		return scaled <= 0 ? 1f : mc.getWindow().getWidth() / (float) scaled;
	}

	// --- batching ---------------------------------------------------------------

	/**
	 * The quads of the shape being drawn (x0, y0, x1, y1, top, bottom each),
	 * handed to the game as one batch: an anti-aliased rounded box is hundreds
	 * of one-pixel fills, and each fill would be its own GUI element. Render
	 * thread only.
	 */
	private static int[] quads = new int[6 * 256];
	private static int quadCount;

	private static void quad(int x0, int y0, int x1, int y1, int top, int bottom) {
		if (x1 <= x0 || y1 <= y0) return;
		if (quadCount * 6 + 6 > quads.length) quads = java.util.Arrays.copyOf(quads, quads.length * 2);
		int o = quadCount++ * 6;
		quads[o] = x0;
		quads[o + 1] = y0;
		quads[o + 2] = x1;
		quads[o + 3] = y1;
		quads[o + 4] = top;
		quads[o + 5] = bottom;
	}

	private static void quad(int x0, int y0, int x1, int y1, int argb) {
		quad(x0, y0, x1, y1, argb, argb);
	}

	/** Hands the collected quads over, under the matrix they were made for. */
	private static void flushQuads(GuiGraphicsExtractor ctx) {
		if (quadCount == 0) return;
		int n = quadCount;
		quadCount = 0;
		Compat.quads(ctx, quads, n);
	}

	/** Steps into physical pixels; every call is paired with {@link #endPhysical}. */
	private static float beginPhysical(GuiGraphicsExtractor ctx) {
		float s = px();
		Compat.push(ctx);
		Compat.scale(ctx, 1f / s, 1f / s);
		return s;
	}

	private static void endPhysical(GuiGraphicsExtractor ctx) {
		Compat.pop(ctx);
	}

	// --- plain fills ----------------------------------------------------------

	public static void fill(GuiGraphicsExtractor ctx, int x1, int y1, int x2, int y2, int argb) {
		if (x2 <= x1 || y2 <= y1) return;
		int c = a(argb);
		if ((c >>> 24) == 0) return;
		ctx.fill(x1, y1, x2, y2, c);
	}

	public static void rect(GuiGraphicsExtractor ctx, int x, int y, int w, int h, int argb) {
		fill(ctx, x, y, x + w, y + h, argb);
	}

	/** A line one real pixel thick, however large the GUI scale. */
	public static void hline(GuiGraphicsExtractor ctx, float x, float y, float w, int argb) {
		int c = a(argb);
		if ((c >>> 24) == 0 || w <= 0) return;
		float s = beginPhysical(ctx);
		int X = Math.round(x * s);
		int Y = Math.round(y * s);
		ctx.fill(X, Y, Math.round((x + w) * s), Y + 1, c);
		endPhysical(ctx);
	}

	public static void vline(GuiGraphicsExtractor ctx, float x, float y, float h, int argb) {
		int c = a(argb);
		if ((c >>> 24) == 0 || h <= 0) return;
		float s = beginPhysical(ctx);
		int X = Math.round(x * s);
		int Y = Math.round(y * s);
		ctx.fill(X, Y, X + 1, Math.round((y + h) * s), c);
		endPhysical(ctx);
	}

	public static void gradient(GuiGraphicsExtractor ctx, int x, int y, int w, int h, int top, int bottom) {
		if (w <= 0 || h <= 0) return;
		ctx.fillGradient(x, y, x + w, y + h, a(top), a(bottom));
	}

	// --- rounded shapes ---------------------------------------------------------

	/**
	 * One quarter of a rounded corner, worked out once per radius: for each
	 * row from the top of the corner box, the first column that is fully
	 * inside, and the partly covered pixels before it with their coverage.
	 */
	private record Corner(int[] full, int[][] edgeX, float[][] edgeCov) {
	}

	private static final Map<Long, Corner> CORNERS = new HashMap<>();

	/** {@code inner} > 0 makes it a ring of that inner radius, for borders. */
	private static Corner corner(int r, float inner) {
		long key = ((long) r << 32) | Float.floatToIntBits(inner);
		Corner c = CORNERS.get(key);
		if (c != null) return c;
		int[] full = new int[r];
		int[][] ex = new int[r][];
		float[][] ec = new float[r][];
		for (int i = 0; i < r; i++) {
			List<Integer> xs = new ArrayList<>();
			List<Float> cs = new ArrayList<>();
			int first = r;
			for (int j = 0; j < r; j++) {
				double dx = r - (j + 0.5);
				double dy = r - (i + 0.5);
				double d = Math.sqrt(dx * dx + dy * dy);
				float cov = (float) Math.max(0, Math.min(1, r - d + 0.5));
				if (inner > 0) cov -= (float) Math.max(0, Math.min(1, inner - d + 0.5));
				if (inner <= 0 && cov >= 0.999f) {
					first = j;
					break;
				}
				if (cov > 0.01f) {
					xs.add(j);
					cs.add(Math.min(1f, cov));
				}
			}
			full[i] = first;
			ex[i] = xs.stream().mapToInt(Integer::intValue).toArray();
			float[] f = new float[cs.size()];
			for (int k = 0; k < f.length; k++) f[k] = cs.get(k);
			ec[i] = f;
		}
		c = new Corner(full, ex, ec);
		if (CORNERS.size() > 256) CORNERS.clear();
		CORNERS.put(key, c);
		return c;
	}

	/** A rounded rectangle, anti-aliased. Coordinates are GUI pixels and may be fractional. */
	public static void round(GuiGraphicsExtractor ctx, float x, float y, float w, float h, float r, int argb) {
		roundGradient(ctx, x, y, w, h, r, argb, argb);
	}

	/** A rounded rectangle with a vertical gradient from {@code top} to {@code bottom}. */
	public static void roundGradient(GuiGraphicsExtractor ctx, float x, float y, float w, float h, float r, int top, int bottom) {
		if (w <= 0 || h <= 0) return;
		top = a(top);
		bottom = a(bottom);
		if ((top >>> 24) == 0 && (bottom >>> 24) == 0) return;
		float s = beginPhysical(ctx);
		int X = Math.round(x * s);
		int Y = Math.round(y * s);
		int W = Math.round((x + w) * s) - X;
		int H = Math.round((y + h) * s) - Y;
		int rr = Math.max(0, Math.min(Math.round(r * s), Math.min(W, H) / 2));
		boolean flat = top == bottom;

		if (H - 2 * rr > 0) {
			if (flat) quad(X, Y + rr, X + W, Y + H - rr, top);
			else quad(X, Y + rr, X + W, Y + H - rr, colourAt(top, bottom, rr, H), colourAt(top, bottom, H - rr, H));
		}
		if (rr > 0) {
			Corner c = corner(rr, 0f);
			for (int i = 0; i < rr; i++) {
				int rowTop = Y + i;
				int rowBottom = Y + H - 1 - i;
				int ct = flat ? top : colourAt(top, bottom, i, H);
				int cb = flat ? top : colourAt(top, bottom, H - 1 - i, H);
				int inset = c.full[i];
				quad(X + inset, rowTop, X + W - inset, rowTop + 1, ct);
				quad(X + inset, rowBottom, X + W - inset, rowBottom + 1, cb);
				int[] ex = c.edgeX[i];
				float[] ec = c.edgeCov[i];
				for (int k = 0; k < ex.length; k++) {
					int lx = X + ex[k];
					int rx = X + W - 1 - ex[k];
					int at = times(ct, ec[k]);
					int ab = times(cb, ec[k]);
					quad(lx, rowTop, lx + 1, rowTop + 1, at);
					quad(rx, rowTop, rx + 1, rowTop + 1, at);
					quad(lx, rowBottom, lx + 1, rowBottom + 1, ab);
					quad(rx, rowBottom, rx + 1, rowBottom + 1, ab);
				}
			}
		}
		flushQuads(ctx);
		endPhysical(ctx);
	}

	private static int colourAt(int top, int bottom, int row, int height) {
		return mix(top, bottom, height <= 1 ? 0f : row / (float) (height - 1));
	}

	/** A rounded outline; {@code thickness} is in GUI pixels, and never thinner than one real pixel. */
	public static void roundBorder(GuiGraphicsExtractor ctx, float x, float y, float w, float h, float r, float thickness, int argb) {
		if (w <= 0 || h <= 0) return;
		argb = a(argb);
		if ((argb >>> 24) == 0) return;
		float s = beginPhysical(ctx);
		int X = Math.round(x * s);
		int Y = Math.round(y * s);
		int W = Math.round((x + w) * s) - X;
		int H = Math.round((y + h) * s) - Y;
		int t = Math.max(1, Math.round(thickness * s));
		int rr = Math.max(0, Math.min(Math.round(r * s), Math.min(W, H) / 2));

		// The straight edges between the corners.
		quad(X + rr, Y, X + W - rr, Y + t, argb);
		quad(X + rr, Y + H - t, X + W - rr, Y + H, argb);
		quad(X, Y + rr, X + t, Y + H - rr, argb);
		quad(X + W - t, Y + rr, X + W, Y + H - rr, argb);

		if (rr > 0) {
			Corner c = corner(rr, Math.max(0.001f, rr - t));
			for (int i = 0; i < rr; i++) {
				int rowTop = Y + i;
				int rowBottom = Y + H - 1 - i;
				int[] ex = c.edgeX[i];
				float[] ec = c.edgeCov[i];
				for (int k = 0; k < ex.length; k++) {
					int col = times(argb, ec[k]);
					int lx = X + ex[k];
					int rx = X + W - 1 - ex[k];
					quad(lx, rowTop, lx + 1, rowTop + 1, col);
					quad(rx, rowTop, rx + 1, rowTop + 1, col);
					quad(lx, rowBottom, lx + 1, rowBottom + 1, col);
					quad(rx, rowBottom, rx + 1, rowBottom + 1, col);
				}
			}
		}
		flushQuads(ctx);
		endPhysical(ctx);
	}

	/** A filled rounded box with a hairline border: the basic card. */
	public static void box(GuiGraphicsExtractor ctx, float x, float y, float w, float h, float r, int fill, int border) {
		round(ctx, x, y, w, h, r, fill);
		if ((border >>> 24) != 0) roundBorder(ctx, x, y, w, h, r, 0.5f, border);
	}

	public static void circle(GuiGraphicsExtractor ctx, float cx, float cy, float radius, int argb) {
		round(ctx, cx - radius, cy - radius, radius * 2, radius * 2, radius, argb);
	}

	/** A soft drop shadow under a rounded box: layers of fading rounded rectangles. */
	public static void shadow(GuiGraphicsExtractor ctx, float x, float y, float w, float h, float r, float strength) {
		int layers = 6;
		for (int i = layers; i >= 1; i--) {
			float grow = i * 1.6f;
			int al = Math.round(strength * 40f / i);
			round(ctx, x - grow, y - grow + i * 0.6f, w + grow * 2, h + grow * 2, r + grow, withAlpha(0xFF000000, al));
		}
	}

	/** A glow of the accent around a box: the selected-card halo. */
	public static void glow(GuiGraphicsExtractor ctx, float x, float y, float w, float h, float r, int colour, float strength) {
		for (int i = 4; i >= 1; i--) {
			float grow = i * 1.2f;
			int al = Math.round(strength * 34f / i);
			roundBorder(ctx, x - grow, y - grow, w + grow * 2, h + grow * 2, r + grow, 1.2f, withAlpha(colour, al));
		}
	}

	/** A checkerboard behind a colour, so its transparency can be seen. */
	public static void checker(GuiGraphicsExtractor ctx, int x, int y, int w, int h, int cell) {
		for (int cy = 0; cy < h; cy += cell) {
			for (int cx = 0; cx < w; cx += cell) {
				boolean dark = ((cx / cell) + (cy / cell)) % 2 == 0;
				rect(ctx, x + cx, y + cy, Math.min(cell, w - cx), Math.min(cell, h - cy), dark ? 0xFF3A3C44 : 0xFF6A6D76);
			}
		}
	}

	// --- colour picker pieces --------------------------------------------------

	/** Saturation across, value down, for one hue: the picker's square. */
	public static void svSquare(GuiGraphicsExtractor ctx, float x, float y, float w, float h, float hue) {
		float s = beginPhysical(ctx);
		int X = Math.round(x * s);
		int Y = Math.round(y * s);
		int W = Math.round(w * s);
		int H = Math.round(h * s);
		for (int i = 0; i < W; i++) {
			int top = a(hsv(hue, i / (float) Math.max(1, W - 1), 1f));
			quad(X + i, Y, X + i + 1, Y + H, top, a(0xFF000000));
		}
		flushQuads(ctx);
		endPhysical(ctx);
	}

	/** Every hue, left to right. */
	public static void hueBar(GuiGraphicsExtractor ctx, float x, float y, float w, float h) {
		float s = beginPhysical(ctx);
		int X = Math.round(x * s);
		int Y = Math.round(y * s);
		int W = Math.round(w * s);
		int H = Math.round(h * s);
		for (int i = 0; i < W; i++) quad(X + i, Y, X + i + 1, Y + H, a(hsv(i / (float) Math.max(1, W - 1), 1f, 1f)));
		flushQuads(ctx);
		endPhysical(ctx);
	}

	/** A colour from clear to solid, left to right, over a checkerboard. */
	public static void alphaBar(GuiGraphicsExtractor ctx, int x, int y, int w, int h, int rgb) {
		checker(ctx, x, y, w, h, 3);
		float s = beginPhysical(ctx);
		int X = Math.round(x * s);
		int Y = Math.round(y * s);
		int W = Math.round(w * s);
		int H = Math.round(h * s);
		for (int i = 0; i < W; i++) {
			quad(X + i, Y, X + i + 1, Y + H, a(withAlpha(rgb, Math.round(255f * i / Math.max(1, W - 1)))));
		}
		flushQuads(ctx);
		endPhysical(ctx);
	}

	// --- text ------------------------------------------------------------------

	/** Poppins in three weights; the medium one carries most of the UI. */
	public enum Weight {
		REGULAR("ui"), SEMIBOLD("ui_semibold"), BOLD("ui_bold");

		final Identifier font;

		Weight(String id) {
			this.font = Identifier.fromNamespaceAndPath("mangoconfig", id);
		}
	}

	public static Component styled(String s) {
		return styled(s, Weight.REGULAR);
	}

	public static Component styled(String s, Weight weight) {
		return Component.literal(s).setStyle(Compat.withFont(Style.EMPTY, weight.font));
	}

	/** A Text in the client's face; its own formatting gives way to the typeface. */
	public static Component styled(Component t, Weight weight) {
		return styled(t.getString(), weight);
	}

	public static int width(Font tr, String s) {
		return tr.width(styled(s));
	}

	public static int width(Font tr, String s, Weight weight) {
		return tr.width(styled(s, weight));
	}

	public static int width(Font tr, Component t) {
		return tr.width(styled(t, Weight.REGULAR));
	}

	/** Cuts {@code s} to {@code max} pixels in the given weight, with an ellipsis when it had to cut. */
	public static String trim(Font tr, String s, int max, Weight weight) {
		if (max <= 0) return "";
		if (width(tr, s, weight) <= max) return s;
		int ell = width(tr, "…", weight);
		int lo = 0;
		int hi = s.length();
		while (lo < hi) {
			int mid = (lo + hi + 1) / 2;
			if (width(tr, s.substring(0, mid), weight) + ell <= max) lo = mid;
			else hi = mid - 1;
		}
		return s.substring(0, lo).stripTrailing() + "…";
	}

	public static String trim(Font tr, String s, int max) {
		return trim(tr, s, max, Weight.REGULAR);
	}

	/** Splits {@code s} into lines no wider than {@code max}, at most {@code lines} of them. */
	public static List<String> wrap(Font tr, String s, int max, int lines, Weight weight) {
		List<String> out = new ArrayList<>();
		String[] words = s.split(" ");
		StringBuilder line = new StringBuilder();
		for (int i = 0; i < words.length; i++) {
			String next = line.length() == 0 ? words[i] : line + " " + words[i];
			if (width(tr, next, weight) <= max || line.length() == 0) {
				line.setLength(0);
				line.append(next);
				continue;
			}
			if (out.size() == lines - 1) {
				StringBuilder rest = new StringBuilder(line);
				for (int j = i; j < words.length; j++) rest.append(' ').append(words[j]);
				out.add(trim(tr, rest.toString(), max, weight));
				return out;
			}
			out.add(line.toString());
			line.setLength(0);
			line.append(words[i]);
		}
		if (line.length() > 0) out.add(trim(tr, line.toString(), max, weight));
		return out;
	}

	/** Text below this opacity is drawn fully opaque by Minecraft, so it is skipped instead. */
	private static boolean visible(int argb) {
		return ((argb >>> 24) & 0xFF) > 4;
	}

	public static void text(GuiGraphicsExtractor ctx, Font tr, String s, int x, int y, int argb) {
		text(ctx, tr, s, x, y, argb, Weight.REGULAR);
	}

	public static void text(GuiGraphicsExtractor ctx, Font tr, String s, int x, int y, int argb, Weight weight) {
		int c = a(argb);
		if (visible(c)) ctx.text(tr, styled(s, weight), x, y, c, false);
	}

	public static void text(GuiGraphicsExtractor ctx, Font tr, String s, float x, float y, int argb, Weight weight) {
		text(ctx, tr, s, Math.round(x), Math.round(y), argb, weight);
	}

	public static void text(GuiGraphicsExtractor ctx, Font tr, Component s, int x, int y, int argb, Weight weight) {
		int c = a(argb);
		if (visible(c)) ctx.text(tr, styled(s, weight), x, y, c, false);
	}

	/** Text at a scale, its top-left corner at (x, y). */
	public static void text(GuiGraphicsExtractor ctx, Font tr, String s, float x, float y, float scale, int argb, Weight weight) {
		int c = a(argb);
		if (!visible(c)) return;
		Compat.push(ctx);
		Compat.translate(ctx, x, y);
		Compat.scale(ctx, scale, scale);
		ctx.text(tr, styled(s, weight), 0, 0, c, false);
		Compat.pop(ctx);
	}

	public static void centred(GuiGraphicsExtractor ctx, Font tr, String s, int cx, int y, int argb, Weight weight) {
		text(ctx, tr, s, cx - width(tr, s, weight) / 2, y, argb, weight);
	}

	public static void centred(GuiGraphicsExtractor ctx, Font tr, String s, int cx, int y, int argb) {
		centred(ctx, tr, s, cx, y, argb, Weight.REGULAR);
	}

	/** Text with a soft shadow under it, for text over the panorama or the world. */
	public static void shadowed(GuiGraphicsExtractor ctx, Font tr, Component t, float x, float y, float scale, int argb, Weight weight) {
		text(ctx, tr, t.getString(), x + 0.6f * scale, y + 0.8f * scale, scale, times(0xFF000000, ((argb >>> 24) & 0xFF) / 255f * 0.45f), weight);
		text(ctx, tr, t.getString(), x, y, scale, argb, weight);
	}

	// --- icons -----------------------------------------------------------------

	private static final Map<String, Identifier> GLYPHS = new HashMap<>();

	/** One of the client's white glyphs (textures/ui), drawn in any colour. */
	public static void icon(GuiGraphicsExtractor ctx, String name, float x, float y, float size, int argb) {
		Identifier id = GLYPHS.computeIfAbsent(name, n -> Identifier.fromNamespaceAndPath("mangoconfig", "textures/ui/" + n + ".png"));
		texture(ctx, id, x, y, size, argb);
	}

	/** A mod's icon in any colour; its white (hover) variant is the one tinted. */
	public static void modIcon(GuiGraphicsExtractor ctx, Icons.Icon icon, float x, float y, float size, int argb) {
		if (icon != null) texture(ctx, icon.hover(), x, y, size, argb);
	}

	/** A texture at a fractional position and size, drawn at physical resolution. */
	public static void texture(GuiGraphicsExtractor ctx, Identifier id, float x, float y, float size, int argb) {
		int c = a(argb);
		if ((c >>> 24) == 0) return;
		float s = beginPhysical(ctx);
		int X = Math.round(x * s);
		int Y = Math.round(y * s);
		int S = Math.max(1, Math.round(size * s));
		Compat.drawTextureTinted(ctx, id, X, Y, S, S, c);
		endPhysical(ctx);
	}

	// --- controls ---------------------------------------------------------------

	/** A pill switch; {@code p} is how far on it is (0..1, eased), so the knob glides. */
	public static void toggle(GuiGraphicsExtractor ctx, float x, float y, float w, float h, float p, float hover) {
		int track = mix(mix(TRACK, 0xFF34363E, hover), ACCENT, p);
		round(ctx, x, y, w, h, h / 2f, track);
		float k = h - 4f;
		float kx = x + 2f + (w - h) * p;
		circle(ctx, kx + k / 2f + 0.2f, y + 2f + k / 2f + 0.4f, k / 2f, 0x40000000);
		circle(ctx, kx + k / 2f, y + 2f + k / 2f, k / 2f, mix(0xFFD9DBE0, 0xFFFFFFFF, p));
	}

	/** A slider: a rounded track filled up to {@code f}, and a round knob. */
	public static void slider(GuiGraphicsExtractor ctx, float x, float y, float w, float h, float f, float hover) {
		f = Math.max(0f, Math.min(1f, f));
		float th = 4f;
		float ty = y + (h - th) / 2f;
		round(ctx, x, ty, w, th, th / 2f, TRACK);
		if (f > 0f) roundGradient(ctx, x, ty, Math.max(th, w * f), th, th / 2f, ACCENT_HOVER, ACCENT);
		float kr = 4.5f + hover * 0.8f;
		float kx = x + w * f;
		if (hover > 0f) circle(ctx, kx, y + h / 2f, kr + 3f * hover, withAlpha(ACCENT, Math.round(0x40 * hover)));
		circle(ctx, kx, y + h / 2f + 0.4f, kr, 0x50000000);
		circle(ctx, kx, y + h / 2f, kr, 0xFFFFFFFF);
		circle(ctx, kx, y + h / 2f, kr - 2f, ACCENT);
	}

	/** A text field or dropdown face. */
	public static void field(GuiGraphicsExtractor ctx, float x, float y, float w, float h, boolean focused, float hover) {
		round(ctx, x, y, w, h, Math.min(R, h / 2f), FIELD);
		roundBorder(ctx, x, y, w, h, Math.min(R, h / 2f), focused ? 1f : 0.5f,
			focused ? ACCENT : mix(BORDER, BORDER_HI, hover));
	}

	/** A quiet button: a raised surface that lights up under the cursor. */
	public static void button(GuiGraphicsExtractor ctx, float x, float y, float w, float h, float hover) {
		round(ctx, x, y, w, h, Math.min(R, h / 2f), mix(0xFF1D1F25, 0xFF282A32, hover));
		roundBorder(ctx, x, y, w, h, Math.min(R, h / 2f), 0.5f, mix(BORDER, BORDER_HI, hover));
	}

	/** The one primary action: an accent gradient. */
	public static void accentButton(GuiGraphicsExtractor ctx, float x, float y, float w, float h, float hover) {
		float r = Math.min(R, h / 2f);
		if (hover > 0f) glow(ctx, x, y, w, h, r, ACCENT, hover * 0.8f);
		roundGradient(ctx, x, y, w, h, r, mix(ACCENT_HOVER, 0xFFFFFFFF, hover * 0.1f), mix(ACCENT, ACCENT_DEEP, 1f - hover * 0.5f));
	}

	public static void scrollbar(GuiGraphicsExtractor ctx, float x, float top, float bottom, float barY, float barH, float hover) {
		float w = 3f + hover;
		round(ctx, x, barY, w, barH, w / 2f, withAlpha(0xFFFFFFFF, Math.round(0x30 + 0x40 * hover)));
	}

	/** A floating label (tooltip, hint plate). */
	public static void plate(GuiGraphicsExtractor ctx, float x, float y, float w, float h) {
		shadow(ctx, x, y, w, h, 5f, 0.6f);
		box(ctx, x, y, w, h, 5f, 0xF2141519, BORDER_HI);
	}

	/** A tooltip at the mouse, kept on screen; long text wraps to a second and third line. */
	public static void tooltip(GuiGraphicsExtractor ctx, Font tr, String s, int mx, int my, int screenW, int screenH) {
		List<String> lines = wrap(tr, s, 200, 3, Weight.REGULAR);
		int w = 0;
		for (String line : lines) w = Math.max(w, width(tr, line));
		w += 12;
		int h = 8 + lines.size() * 10;
		int x = Math.min(mx + 10, screenW - w - 4);
		int y = Math.max(4, Math.min(my - h - 6, screenH - h - 4));
		plate(ctx, x, y, w, h);
		for (int i = 0; i < lines.size(); i++) text(ctx, tr, lines.get(i), x + 6, y + 5 + i * 10, TEXT_2);
	}

	/** A segmented control; returns nothing, hit-test with {@link #segmentWidth}. */
	public static void segments(GuiGraphicsExtractor ctx, Font tr, float x, float y, float h, String[] labels,
			float chosenPos, int hovered) {
		float total = segmentsWidth(tr, labels);
		round(ctx, x, y, total, h, Math.min(R, h / 2f), FIELD);
		roundBorder(ctx, x, y, total, h, Math.min(R, h / 2f), 0.5f, BORDER);
		// The highlight slides between segments.
		int lo = (int) Math.floor(chosenPos);
		int hi = Math.min(labels.length - 1, lo + 1);
		float t = chosenPos - lo;
		float sx = x + 2 + offset(tr, labels, lo) * (1 - t) + offset(tr, labels, hi) * t;
		float sw = segmentWidth(tr, labels[lo]) * (1 - t) + segmentWidth(tr, labels[hi]) * t;
		round(ctx, sx, y + 2, sw - 4, h - 4, Math.min(R - 1, (h - 4) / 2f), ACCENT_QUIET);
		float cx = x;
		for (int i = 0; i < labels.length; i++) {
			int w = segmentWidth(tr, labels[i]);
			boolean on = Math.round(chosenPos) == i;
			int colour = on ? ACCENT : i == hovered ? TEXT : TEXT_3;
			centred(ctx, tr, labels[i], Math.round(cx + w / 2f), Math.round(y + (h - 8) / 2f), colour, Weight.SEMIBOLD);
			cx += w;
		}
	}

	private static float offset(Font tr, String[] labels, int index) {
		float o = 0;
		for (int i = 0; i < index; i++) o += segmentWidth(tr, labels[i]);
		return o;
	}

	public static int segmentWidth(Font tr, String label) {
		return width(tr, label, Weight.SEMIBOLD) + 16;
	}

	public static int segmentsWidth(Font tr, String[] labels) {
		int w = 0;
		for (String label : labels) w += segmentWidth(tr, label);
		return w;
	}

	/** The panorama-friendly dimmer: a darker band at the edges than in the middle. */
	public static void backdrop(GuiGraphicsExtractor ctx, int w, int h) {
		rect(ctx, 0, 0, w, h, SCRIM);
		gradient(ctx, 0, 0, w, h / 3, withAlpha(0xFF000000, 0x40), 0x00000000);
		gradient(ctx, 0, h - h / 3, w, h / 3, 0x00000000, withAlpha(0xFF000000, 0x50));
	}

	/** The click sound, if the player wants one. */
	public static void click() {
		if (ClientTheme.clickSounds.get()) Compat.clickSound(Minecraft.getInstance());
	}

	/** Ease-out cubic: fast off the mark, settling gently. */
	public static float ease(float t) {
		float u = 1f - Math.max(0f, Math.min(1f, t));
		return 1f - u * u * u;
	}
}
