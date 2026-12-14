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
	/** How much smaller than the GUI scale our own screens (the title screen) are drawn; input coordinates are divided by it. */
	public static final float MENU_ZOOM = 0.85f;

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
	public static final int OK = 0xFF86B86B; // --leaf
	public static final int DANGER = 0xFFED665C; // --tomato
	public static final int WARN = 0xFFFFAD32; // --mango

	/** Corners are square, like the launcher's (its --r-* tokens are all 0). Kept for the few shapes that still ask for one. */
	public static float R = 0f;
	/**
	 * The launcher's notch: windows, cards, menus and the primary button lose their top-right and bottom-left corner to a 45 degree
	 * cut. {@link #N} is the launcher's --notch-m, {@link #NS} its --notch-s, in GUI pixels.
	 */
	public static final float N = 4f;
	public static final float NS = 2.5f;

	/** Multiplies the alpha of everything drawn, for screens that fade in. */
	public static float alpha = 1f;

	static {
		refresh();
	}

	/**
	 * The launcher's colour tokens (ui/src/app.css), as ARGB. Only the background dim is the player's; everything else is fixed, so the
	 * game and the launcher are one product.
	 */
	public static void refresh() {
		SCRIM = withAlpha(0xFF050607, Math.round(ClientTheme.backgroundDim.get() * 2.55f));
		PANEL = 0xF5111316; // --ink-1
		SIDEBAR = 0xF50B0C0E; // --ink-0
		CARD = 0xFF16181C; // --ink-2
		CARD_HOVER = 0xFF1C1F24; // --ink-3
		FIELD = 0xFF111316; // --ink-1
		BORDER = 0xFF2F333B; // --line
		BORDER_HI = 0xFF9A978E; // --paper-mute (a field under the cursor)
		TRACK = 0xFF262A31; // --ink-4
		TEXT = 0xFFF4F1EA; // --paper
		TEXT_2 = 0xFFB8B4A9; // --paper-dim
		TEXT_3 = 0xFF9A978E; // --paper-mute
		ACCENT = ClientTheme.DEFAULT_ACCENT;
		ACCENT_HOVER = 0xFFFFBD57;
		ACCENT_DEEP = ACCENT;
		ACCENT_QUIET = withAlpha(ACCENT, 0x24);
		ON_ACCENT = 0xFF1A1100;
	}

	/** --ink-3 and --ink-4: a grey button at rest and under the cursor. */
	public static final int BUTTON = 0xFF1C1F24;
	public static final int BUTTON_HOVER = 0xFF262A31;
	/** The wordmark's colour, the launcher's --brand-gold. */
	public static final int BRAND_GOLD = 0xFFFBA103;
	/** --line-soft: rules between rows. */
	public static final int LINE_SOFT = 0xFF1F2328;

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
		return (scaled <= 0 ? 1f : mc.getWindow().getWidth() / (float) scaled) * zoom;
	}

	/**
	 * A screen drawn smaller than the GUI scale (the MangoClient menu, see Ui.MENU_ZOOM) sets this while it draws, under a
	 * matching scale on the matrix: real pixels per drawing unit are then the GUI scale times this, so shapes stay pixel-exact.
	 */
	public static float zoom = 1f;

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

	/** A rounded rectangle, anti-aliased (only circles still use it). */
	private static void rounded(GuiGraphicsExtractor ctx, float x, float y, float w, float h, float r, int argb) {
		roundedGradient(ctx, x, y, w, h, r, argb, argb);
	}

	private static void roundedGradient(GuiGraphicsExtractor ctx, float x, float y, float w, float h, float r, int top, int bottom) {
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

	// --- notched shapes (the launcher's look) -----------------------------------------------------

	/**
	 * A box whose top-right and bottom-left corners are cut at 45 degrees by {@code n} GUI pixels ({@code n} = 0: a plain square box),
	 * the launcher's `.notch`. Drawn per real pixel; the diagonal's edge pixels are half covered, so the cut is smooth.
	 */
	public static void round(GuiGraphicsExtractor ctx, float x, float y, float w, float h, float n, int argb) {
		roundGradient(ctx, x, y, w, h, n, argb, argb);
	}

	/** {@link #round} with a vertical gradient from {@code top} to {@code bottom}. */
	public static void roundGradient(GuiGraphicsExtractor ctx, float x, float y, float w, float h, float n, int top, int bottom) {
		if (w <= 0 || h <= 0) return;
		top = a(top);
		bottom = a(bottom);
		if ((top >>> 24) == 0 && (bottom >>> 24) == 0) return;
		float s = beginPhysical(ctx);
		int X = Math.round(x * s);
		int Y = Math.round(y * s);
		int W = Math.round((x + w) * s) - X;
		int H = Math.round((y + h) * s) - Y;
		int nn = Math.max(0, Math.min(Math.round(n * s), Math.min(W, H) / 2));
		boolean flat = top == bottom;
		if (nn == 0) {
			if (flat) quad(X, Y, X + W, Y + H, top);
			else quad(X, Y, X + W, Y + H, top, bottom);
		} else {
			if (H - 2 * nn > 0) {
				if (flat) quad(X, Y + nn, X + W, Y + H - nn, top);
				else quad(X, Y + nn, X + W, Y + H - nn, colourAt(top, bottom, nn, H), colourAt(top, bottom, H - nn, H));
			}
			for (int i = 0; i < nn; i++) {
				// top rows: the right end is cut; the pixel the diagonal crosses is half covered
				int ct = flat ? top : colourAt(top, bottom, i, H);
				int r = W - nn + i;
				quad(X, Y + i, X + r, Y + i + 1, ct);
				quad(X + r, Y + i, X + r + 1, Y + i + 1, times(ct, 0.5f));
				// bottom rows: the left end is cut
				int row = H - 1 - i;
				int cb = flat ? top : colourAt(top, bottom, row, H);
				int l = nn - i;
				quad(X + l, Y + row, X + W, Y + row + 1, cb);
				quad(X + l - 1, Y + row, X + l, Y + row + 1, times(cb, 0.5f));
			}
		}
		flushQuads(ctx);
		endPhysical(ctx);
	}

	/** The outline of a {@link #round} box, {@code thickness} GUI pixels (never thinner than one real pixel), drawn along the cuts too. */
	public static void roundBorder(GuiGraphicsExtractor ctx, float x, float y, float w, float h, float n, float thickness, int argb) {
		if (w <= 0 || h <= 0) return;
		argb = a(argb);
		if ((argb >>> 24) == 0) return;
		float s = beginPhysical(ctx);
		int X = Math.round(x * s);
		int Y = Math.round(y * s);
		int W = Math.round((x + w) * s) - X;
		int H = Math.round((y + h) * s) - Y;
		int t = Math.max(1, Math.round(thickness * s));
		int nn = Math.max(0, Math.min(Math.round(n * s), Math.min(W, H) / 2));
		float diag = t * 1.4142f; // the band along a 45 degree cut is t * sqrt(2) wide in a row
		for (int i = 0; i < H; i++) {
			// outer span of the row
			int L = 0, R = W;
			if (i < nn) R = W - nn + i + 1;
			if (H - 1 - i < nn) L = nn - (H - 1 - i) - 1;
			// inner span (the fill area): none on the top and bottom bands
			if (i < t || i >= H - t) {
				quad(X + L, Y + i, X + R, Y + i + 1, argb);
				continue;
			}
			float li = t, ri = W - t;
			if (i < nn + t) ri = Math.min(ri, W - nn + i - diag + 1);
			if (H - 1 - i < nn + t) li = Math.max(li, nn - (H - 1 - i) + diag - 1);
			int Li = Math.max(L, Math.round(li));
			int Ri = Math.min(R, Math.round(ri));
			if (Ri <= Li) {
				quad(X + L, Y + i, X + R, Y + i + 1, argb);
			} else {
				quad(X + L, Y + i, X + Li, Y + i + 1, argb);
				quad(X + Ri, Y + i, X + R, Y + i + 1, argb);
			}
		}
		flushQuads(ctx);
		endPhysical(ctx);
	}

	private static int colourAt(int top, int bottom, int row, int height) {
		return mix(top, bottom, height <= 1 ? 0f : row / (float) (height - 1));
	}

	/** A rounded outline (unused by the launcher look, kept for circles' rings). */
	@SuppressWarnings("unused")
	private static void roundedBorder(GuiGraphicsExtractor ctx, float x, float y, float w, float h, float r, float thickness, int argb) {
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
		rounded(ctx, cx - radius, cy - radius, radius * 2, radius * 2, radius, argb);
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

		public final Identifier font;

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
		// Big headings come from the large cut of the display face (ui_bold_xl, rasterised at 21 px) scaled down, never from the
		// 10 px one scaled up: blown-up glyphs are the blocky edges the menus used to have.
		if (weight == Weight.BOLD && scale > 1.15f) {
			float k = scale * BOLD_SIZE / XL_SIZE;
			Compat.scale(ctx, k, k);
			ctx.text(tr, Component.literal(s).setStyle(Compat.withFont(Style.EMPTY, XL)), 0, 0, c, false);
		} else {
			Compat.scale(ctx, scale, scale);
			ctx.text(tr, styled(s, weight), 0, 0, c, false);
		}
		Compat.pop(ctx);
	}

	/** Pixel sizes of ui_bold.json and ui_bold_xl.json. */
	private static final float BOLD_SIZE = 10f;
	private static final float XL_SIZE = 21f;
	private static final Identifier XL = Identifier.fromNamespaceAndPath("mangoconfig", "ui_bold_xl");

	public static void centred(GuiGraphicsExtractor ctx, Font tr, String s, int cx, int y, int argb, Weight weight) {
		text(ctx, tr, s, cx - width(tr, s, weight) / 2, y, argb, weight);
	}

	public static void centred(GuiGraphicsExtractor ctx, Font tr, String s, int cx, int y, int argb) {
		centred(ctx, tr, s, cx, y, argb, Weight.REGULAR);
	}

	/** Text with a soft shadow under it, for text over the panorama or the world. */
	/** Text over the panorama: a soft dark halo under it (no hard 1 px offset copy, that read as doubled text). */
	public static void shadowed(GuiGraphicsExtractor ctx, Font tr, Component t, float x, float y, float scale, int argb, Weight weight) {
		int halo = times(0xFF000000, ((argb >>> 24) & 0xFF) / 255f * 0.18f);
		float d = 0.5f * scale;
		text(ctx, tr, t.getString(), x - d, y, scale, halo, weight);
		text(ctx, tr, t.getString(), x + d, y, scale, halo, weight);
		text(ctx, tr, t.getString(), x, y - d, scale, halo, weight);
		text(ctx, tr, t.getString(), x, y + d, scale, halo, weight);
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
		Compat.drawTextureTinted(ctx, sized(id, S), X, Y, S, S, c);
		endPhysical(ctx);
	}

	/** The icon sizes tools/generate-icons.js renders next to every 64 px icon, smallest first. */
	private static final int[] ICON_SIZES = {16, 24, 32, 48};
	private static final Map<Identifier, Identifier[]> SIZED = new HashMap<>();

	/**
	 * The variant of one of our icons that is drawn {@code px} real pixels wide: the smallest rendered size at least that large, so it
	 * is only ever shrunk a little (with linear filtering, see the .mcmeta files). Other textures (the pixel mango, skins) as they are.
	 */
	private static Identifier sized(Identifier id, int px) {
		String path = id.getPath();
		if (!id.getNamespace().equals("mangoconfig") || !(path.startsWith("textures/ui/") || path.startsWith("textures/icons/"))
			|| path.endsWith("_logo.png") || path.contains("loader_")) return id;
		Identifier[] variants = SIZED.computeIfAbsent(id, k -> {
			Identifier[] v = new Identifier[ICON_SIZES.length];
			String base = path.substring(0, path.length() - ".png".length());
			for (int i = 0; i < ICON_SIZES.length; i++) v[i] = Identifier.fromNamespaceAndPath("mangoconfig", base + "_s" + ICON_SIZES[i] + ".png");
			return v;
		});
		for (int i = 0; i < ICON_SIZES.length; i++) if (ICON_SIZES[i] >= px) return variants[i];
		return id;
	}

	// --- controls ---------------------------------------------------------------

	/**
	 * The launcher's switch (Toggle.svelte): a square --ink-4 track with a --line border and a square --paper-dim thumb; on, the track
	 * is the accent and the thumb --on-fill. {@code p} is how far on it is (0..1, eased), so the thumb glides.
	 */
	public static void toggle(GuiGraphicsExtractor ctx, float x, float y, float w, float h, float p, float hover) {
		int track = mix(TRACK, ACCENT, p);
		round(ctx, x, y, w, h, 0f, track);
		roundBorder(ctx, x, y, w, h, 0f, 0.5f, mix(mix(BORDER, BORDER_HI, hover), ACCENT, p));
		float k = h - 4f;
		float kx = x + 2f + (w - h) * p;
		round(ctx, kx, y + 2f, k, k, 0f, mix(TEXT_2, ON_ACCENT, p));
	}

	/** A slider: a square --ink-4 track filled with the accent up to {@code f}, and a square --paper thumb. */
	public static void slider(GuiGraphicsExtractor ctx, float x, float y, float w, float h, float f, float hover) {
		f = Math.max(0f, Math.min(1f, f));
		float th = 3f;
		float ty = y + (h - th) / 2f;
		round(ctx, x, ty, w, th, 0f, TRACK);
		if (f > 0f) round(ctx, x, ty, w * f, th, 0f, ACCENT);
		float k = 7f + hover;
		float kx = x + w * f - k / 2f;
		round(ctx, kx, y + (h - k) / 2f, k, k, 0f, mix(TEXT_2, TEXT, hover));
	}

	/** A text field or dropdown face: --ink-1 with a --line border, --paper-mute under the cursor, the accent while typing. */
	public static void field(GuiGraphicsExtractor ctx, float x, float y, float w, float h, boolean focused, float hover) {
		round(ctx, x, y, w, h, 0f, FIELD);
		roundBorder(ctx, x, y, w, h, 0f, focused ? 1f : 0.5f, focused ? ACCENT : mix(BORDER, BORDER_HI, hover));
	}

	/** The launcher's `.btn`: a square --ink-3 button with a --line border, --ink-4 under the cursor. */
	public static void button(GuiGraphicsExtractor ctx, float x, float y, float w, float h, float hover) {
		round(ctx, x, y, w, h, 0f, mix(BUTTON, BUTTON_HOVER, hover));
		roundBorder(ctx, x, y, w, h, 0f, 0.5f, BORDER);
	}

	/** The launcher's `.btn.accent`: the one primary action, notched and filled with the accent. */
	public static void accentButton(GuiGraphicsExtractor ctx, float x, float y, float w, float h, float hover) {
		round(ctx, x, y, w, h, NS, mix(ACCENT, ACCENT_HOVER, hover));
	}

	public static void scrollbar(GuiGraphicsExtractor ctx, float x, float top, float bottom, float barY, float barH, float hover) {
		float w = 3f;
		round(ctx, x, barY, w, barH, 0f, mix(BORDER, BORDER_HI, hover));
	}

	/** A floating plate (hint, small popover): --ink-2, notched, with a --line border. */
	public static void plate(GuiGraphicsExtractor ctx, float x, float y, float w, float h) {
		shadow(ctx, x, y, w, h, NS, 0.6f);
		box(ctx, x, y, w, h, NS, 0xFF16181C, BORDER);
	}

	/** A tooltip at the mouse, kept on screen: the launcher's, a square --paper plate with --ink-0 text; long text wraps (3 lines). */
	public static void tooltip(GuiGraphicsExtractor ctx, Font tr, String s, int mx, int my, int screenW, int screenH) {
		List<String> lines = wrap(tr, s, 200, 3, Weight.REGULAR);
		int w = 0;
		for (String line : lines) w = Math.max(w, width(tr, line));
		w += 12;
		int h = 8 + lines.size() * 10;
		int x = Math.min(mx + 10, screenW - w - 4);
		int y = Math.max(4, Math.min(my - h - 6, screenH - h - 4));
		round(ctx, x, y, w, h, 0f, TEXT);
		for (int i = 0; i < lines.size(); i++) text(ctx, tr, lines.get(i), x + 6, y + 5 + i * 10, 0xFF0B0C0E);
	}

	/**
	 * The launcher's segmented control (Seg.svelte): a notched --ink-1 frame with a --line border, segments split by --line-soft, the
	 * chosen one --ink-4 with a 2 px accent bar at its foot that slides between segments. Hit-test with {@link #segmentWidth}.
	 */
	public static void segments(GuiGraphicsExtractor ctx, Font tr, float x, float y, float h, String[] labels,
			float chosenPos, int hovered) {
		float total = segmentsWidth(tr, labels);
		box(ctx, x, y, total, h, NS, FIELD, BORDER);
		int lo = (int) Math.floor(chosenPos);
		int hi = Math.min(labels.length - 1, lo + 1);
		float t = chosenPos - lo;
		float sx = x + offset(tr, labels, lo) * (1 - t) + offset(tr, labels, hi) * t;
		float sw = segmentWidth(tr, labels[lo]) * (1 - t) + segmentWidth(tr, labels[hi]) * t;
		round(ctx, sx + 0.5f, y + 0.5f, sw - 1f, h - 1f, 0f, TRACK);
		round(ctx, sx + 4f, y + h - 1.5f, sw - 8f, 1f, 0f, ACCENT);
		float cx = x;
		for (int i = 0; i < labels.length; i++) {
			int w = segmentWidth(tr, labels[i]);
			if (i > 0) vline(ctx, cx, y + 1, h - 2, LINE_SOFT);
			boolean on = Math.round(chosenPos) == i;
			int colour = on ? TEXT : i == hovered ? TEXT : TEXT_2;
			centred(ctx, tr, labels[i], Math.round(cx + w / 2f), Math.round(y + (h - 8) / 2f), colour, Weight.REGULAR);
			cx += w;
		}
	}

	private static float offset(Font tr, String[] labels, int index) {
		float o = 0;
		for (int i = 0; i < index; i++) o += segmentWidth(tr, labels[i]);
		return o;
	}

	public static int segmentWidth(Font tr, String label) {
		return width(tr, label, Weight.REGULAR) + 18;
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
