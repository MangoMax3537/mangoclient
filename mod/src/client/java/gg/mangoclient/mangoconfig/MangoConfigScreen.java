package gg.mangoclient.mangoconfig;

import gg.mangoclient.mangoconfig.Ui.Weight;
import gg.mangoclient.mangoconfig.compat.Compat;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * MangoClient's settings: a window with the pages down a side bar, and on
 * the right either a grid of mod cards or a list of setting rows.
 *
 * A card is the mod's face: icon, name, a line about it and an
 * Enabled/Disabled pill. The pill switches it; the rest of the card (or its
 * gear) opens the mod's own settings in place. The search box filters the
 * cards of every page at once, and typing anywhere starts a search.
 *
 * Everything clickable is recorded as a {@link Hit} while it is drawn, so
 * what is drawn and what is clicked can never drift apart. Dropdowns and the
 * colour picker are popovers drawn over everything else, and they get the
 * mouse first while open.
 */
public class MangoConfigScreen extends UiScreen {
	private static final float SIDEBAR = 122;
	private static final float HEAD = 48;
	private static final float PAD = 12;
	private static final float GAP = 8;
	private static final int QUERY_MAX = 32;
	private static final String[] FILTERS = {"All", "Enabled", "Disabled"};

	/** The window, laid out every frame. */
	private float px;
	private float py;
	private float pw;
	private float ph;

	private int category;
	/** The card whose settings fill the page; null while the grid shows. */
	private ModEntry detail;
	private final StringBuilder query = new StringBuilder();
	private boolean searchFocused;
	private int filter;
	private float filterPos;
	private float scroll;
	private float scrollPos;
	private float contentH;
	private float navPos = -1;
	private long viewSince = System.currentTimeMillis();
	private Object lastView;

	private Option.Range dragging;
	private float[] dragTrack;
	private Option.Key listening;
	private Popover popover;
	private String tooltip;

	/** Something clickable, recorded as it is drawn; {@code clip} confines it to the scrolling view. */
	private record Hit(float x, float y, float w, float h, boolean clip, Runnable action) {
	}

	private final List<Hit> hits = new ArrayList<>();

	/** Where Escape and Done go back to: Mod Menu's list, say; null for the game. */
	private final net.minecraft.client.gui.screen.Screen parent;

	public MangoConfigScreen() {
		this((net.minecraft.client.gui.screen.Screen) null);
	}

	public MangoConfigScreen(net.minecraft.client.gui.screen.Screen parent) {
		super(Text.literal(MangoConfig.NAME));
		this.parent = parent;
	}

	/** Opens straight onto one module's settings - the HUD editor's gear. */
	public MangoConfigScreen(HudModule target) {
		this();
		List<Category> all = MangoConfig.categories();
		for (int i = 0; i < all.size(); i++) {
			for (ModEntry entry : all.get(i).entries) {
				if (entry.module == target) {
					category = i;
					detail = entry;
					return;
				}
			}
		}
	}

	// --- model --------------------------------------------------------------

	private List<Category> categories() {
		return MangoConfig.categories();
	}

	private Category current() {
		List<Category> all = categories();
		return all.get(Math.max(0, Math.min(all.size() - 1, category)));
	}

	private boolean searching() {
		return query.length() > 0;
	}

	private boolean gridShowing() {
		return detail == null && (searching() || current().grid());
	}

	private boolean wardrobeShowing() {
		return detail == null && !searching() && current().wardrobe;
	}

	/** What the grid shows: every page's matches while searching, then the filter. */
	private List<ModEntry> gridEntries() {
		List<ModEntry> source = new ArrayList<>();
		if (searching()) {
			String q = query.toString();
			for (Category cat : categories()) {
				for (ModEntry entry : cat.entries) {
					if (entry.matches(q) && !source.contains(entry)) source.add(entry);
				}
			}
		} else {
			source.addAll(current().entries);
		}
		if (filter == 0) return source;
		List<ModEntry> out = new ArrayList<>();
		for (ModEntry entry : source) {
			if (entry.enabled() == (filter == 1)) out.add(entry);
		}
		return out;
	}

	private List<Option> rowOptions() {
		if (detail != null) return detail.options;
		return current().options;
	}

	// --- layout -------------------------------------------------------------

	private void layout() {
		pw = Math.min(800, this.width - (this.width < 500 ? 12 : 40));
		ph = Math.min(470, this.height - (this.height < 300 ? 12 : 36));
		px = (this.width - pw) / 2f;
		py = (this.height - ph) / 2f;
	}

	private float contentX() {
		return px + SIDEBAR;
	}

	private float contentW() {
		return pw - SIDEBAR;
	}

	private float viewTop() {
		return py + HEAD;
	}

	private float viewBottom() {
		return py + ph;
	}

	private float maxScroll() {
		return Math.max(0, contentH - (viewBottom() - viewTop()));
	}

	// --- rendering ----------------------------------------------------------

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		// Vanilla's menu background (and blur) first, at the real size; see CompatScreen.
		super.render(ctx, mouseX, mouseY, delta);
		// Then the menu, a size smaller than the GUI scale: everything is laid out on a canvas 1/ZOOM as large and drawn scaled.
		int realW = this.width, realH = this.height;
		this.width = Math.round(realW / ZOOM);
		this.height = Math.round(realH / ZOOM);
		Ui.zoom = ZOOM;
		Compat.push(ctx);
		Compat.scale(ctx, ZOOM, ZOOM);
		try {
			draw(ctx, Math.round(mouseX / ZOOM), Math.round(mouseY / ZOOM), delta);
		} finally {
			Compat.pop(ctx);
			Ui.zoom = 1f;
			this.width = realW;
			this.height = realH;
		}
	}

	/** How much smaller than the GUI scale the menu is drawn (input coordinates are divided by it). */
	static final float ZOOM = 0.85f;

	/** A scissor in canvas units: from 1.21.6 the game maps it through the matrix itself, before that it is mapped here. */
	private static void scissor(DrawContext ctx, int x1, int y1, int x2, int y2) {
		if (Compat.scissorFollowsMatrix()) ctx.enableScissor(x1, y1, x2, y2);
		else ctx.enableScissor(Math.round(x1 * ZOOM), Math.round(y1 * ZOOM), Math.round(x2 * ZOOM), Math.round(y2 * ZOOM));
	}

	private void draw(DrawContext ctx, int mouseX, int mouseY, float delta) {
		tickFrame();
		layout();
		hits.clear();
		tooltip = null;

		Object view = List.of(category, detail == null ? "" : detail, searching());
		if (!view.equals(lastView)) {
			if (lastView != null) viewSince = System.currentTimeMillis();
			lastView = view;
			scroll = 0;
			scrollPos = 0;
		}
		scroll = Math.max(0, Math.min(scroll, maxScroll()));
		scrollPos = approach(scrollPos, scroll, 16f);

		float open = since(openedAt, 220f);
		Ui.alpha = open;
		Ui.backdrop(ctx, this.width, this.height);

		// The window grows in from 96%.
		Compat.push(ctx);
		float grow = 0.96f + 0.04f * open;
		Compat.translate(ctx, this.width / 2f, this.height / 2f);
		Compat.scale(ctx, grow, grow);
		Compat.translate(ctx, -this.width / 2f, -this.height / 2f);

		Ui.shadow(ctx, px, py, pw, ph, Ui.N, 1f);
		Ui.round(ctx, px, py, pw, ph, Ui.N, Ui.PANEL);
		drawSidebar(ctx, mouseX, mouseY);
		drawHeader(ctx, mouseX, mouseY);

		// The view slides in from the right a touch whenever it changes.
		float in = since(viewSince, 180f);
		scissor(ctx, Math.round(contentX()), Math.round(viewTop()) + 1,
			Math.round(px + pw), Math.round(viewBottom() - 2));
		Compat.push(ctx);
		Compat.translate(ctx, (1f - in) * 10f, 0f);
		float baseAlpha = Ui.alpha;
		Ui.alpha = baseAlpha * (0.25f + 0.75f * in);
		if (gridShowing()) drawGrid(ctx, mouseX, mouseY);
		else if (wardrobeShowing()) drawWardrobe(ctx, mouseX, mouseY);
		else drawRows(ctx, mouseX, mouseY);
		Ui.alpha = baseAlpha;
		Compat.pop(ctx);
		ctx.disableScissor();
		drawScrollbar(ctx, mouseX, mouseY);

		Ui.roundBorder(ctx, px, py, pw, ph, Ui.N, 0.5f, Ui.BORDER);
		Compat.pop(ctx);

		if (popover != null) popover.render(ctx, mouseX, mouseY);
		else if (tooltip != null) Ui.tooltip(ctx, this.textRenderer, tooltip, mouseX, mouseY, this.width, this.height);
		Ui.alpha = 1f;
	}

	private boolean hot(int mx, int my, float x, float y, float w, float h, boolean clip) {
		if (popover != null) return false;
		if (clip && (my < viewTop() || my >= viewBottom())) return false;
		return inside(mx, my, x, y, w, h);
	}

	private void hit(float x, float y, float w, float h, boolean clip, Runnable action) {
		hits.add(new Hit(x, y, w, h, clip, action));
	}

	// --- side bar -----------------------------------------------------------

	private void drawSidebar(DrawContext ctx, int mx, int my) {
		float x = px;
		float y = py;
		// The launcher's rail: --ink-0 behind the pages, a --line rule to its right.
		scissor(ctx, Math.round(px), Math.round(py), Math.round(px + SIDEBAR), Math.round(py + ph));
		Ui.round(ctx, px, py, SIDEBAR + 20, ph, Ui.N, Ui.SIDEBAR);
		ctx.disableScissor();
		Ui.vline(ctx, px + SIDEBAR, py, ph, Ui.BORDER);

		// Brand: the pixel mango and the wordmark in --brand-gold, as in the launcher's title bar.
		Ui.texture(ctx, Icons.LOGO, x + 12, y + 14, 16, 0xFFFFFFFF);
		Ui.text(ctx, this.textRenderer, "MangoClient", x + 33, y + 18, Ui.BRAND_GOLD, Weight.BOLD);

		// Pages. The items give up height rather than scroll.
		List<Category> all = categories();
		float top = y + 46;
		float bottomRoom = 36;
		float itemH = Math.max(14, Math.min(22, (ph - 46 - bottomRoom) / Math.max(1, all.size())));
		if (navPos < 0) navPos = category;
		navPos = approach(navPos, category, 14f);
		if (!searching()) {
			// the chosen page: --ink-3, notched, and the 3 px accent bar at the rail's edge (it glides between pages)
			float hy = top + navPos * itemH;
			Ui.round(ctx, x + 8, hy, SIDEBAR - 16, itemH - 2, Ui.NS, Ui.CARD_HOVER);
			Ui.round(ctx, x, hy + 3, 1.5f, itemH - 8, 0f, Ui.ACCENT);
		}
		for (int i = 0; i < all.size(); i++) {
			Category cat = all.get(i);
			float iy = top + i * itemH;
			boolean active = i == category && !searching();
			boolean hot = hot(mx, my, x + 8, iy, SIDEBAR - 16, itemH - 2, false);
			float h = Ui.ease(anim(Map.entry("nav", i), hot && !active, 10f));
			if (h > 0f) Ui.round(ctx, x + 8, iy, SIDEBAR - 16, itemH - 2, Ui.NS,
				Ui.withAlpha(Ui.CARD_HOVER, Math.round(0xFF * h)));
			float textY = iy + (itemH - 2 - 8) / 2f;
			int fg = active ? Ui.ACCENT : Ui.mix(Ui.TEXT_2, Ui.TEXT, h);
			Ui.icon(ctx, cat.id, x + 16, iy + (itemH - 2 - 11) / 2f, 11, fg);
			Ui.text(ctx, this.textRenderer, Ui.trim(this.textRenderer, cat.name, (int) (SIDEBAR - 52), Weight.REGULAR),
				Math.round(x + 33), Math.round(textY), fg, Weight.REGULAR);
			final int index = i;
			hit(x + 8, iy, SIDEBAR - 16, itemH - 2, false, () -> openCategory(index));
		}

		// Who is playing (Edit HUD is on the HUD page).
		MinecraftClient mc = MinecraftClient.getInstance();
		float fy = py + ph - 28;
		Ui.hline(ctx, x + 10, fy - 5, SIDEBAR - 20, Ui.BORDER);
		if (Ui.alpha > 0.6f) {
			try {
				Compat.drawFace(ctx, mc, Math.round(x + 12), Math.round(fy + 2), 14);
			} catch (Throwable ignored) {
				// No skin yet: just the name.
			}
		}
		String name = mc.getSession().getUsername();
		Ui.text(ctx, this.textRenderer, Ui.trim(this.textRenderer, name, (int) (SIDEBAR - 46), Weight.REGULAR),
			Math.round(x + 32), Math.round(fy + 5), Ui.TEXT, Weight.REGULAR);
	}

	private void openCategory(int index) {
		boolean same = index == category && detail == null && !searching();
		category = index;
		detail = null;
		query.setLength(0);
		searchFocused = false;
		if (!same) Ui.click();
	}

	// --- header -------------------------------------------------------------

	private float[] searchRect() {
		float w = Math.min(150, contentW() * 0.34f);
		return new float[]{contentX() + contentW() - PAD - w, py + 15, w, 18};
	}

	private void drawHeader(DrawContext ctx, int mx, int my) {
		float x = contentX() + PAD;
		float right = contentX() + contentW() - PAD;
		Ui.hline(ctx, contentX(), viewTop(), contentW(), Ui.BORDER);

		if (detail != null) {
			drawDetailHeader(ctx, mx, my, x, right);
			return;
		}

		float[] s = searchRect();
		float titleRoom = s[0] - x - 10;
		float slotRight = s[0];
		// The HUD page's one action, the launcher's notched accent button, right of the title.
		if (!searching() && "hud".equals(current().id)) {
			String edit = "Edit HUD";
			float ew = 10 + 10 + 6 + Ui.width(this.textRenderer, edit, Weight.BOLD) + 10;
			float ex = s[0] - 8 - ew;
			boolean editHot = hot(mx, my, ex, s[1], ew, s[3], false);
			Ui.accentButton(ctx, ex, s[1], ew, s[3], Ui.ease(anim("editHud", editHot, 10f)));
			Ui.icon(ctx, "move", ex + 10, s[1] + (s[3] - 10) / 2f, 10, Ui.ON_ACCENT);
			Ui.text(ctx, this.textRenderer, edit, Math.round(ex + 26), Math.round(s[1] + (s[3] - 8) / 2f), Ui.ON_ACCENT, Weight.BOLD);
			hit(ex, s[1], ew, s[3], false, () -> MinecraftClient.getInstance().setScreen(new HudEditorScreen(this)));
			slotRight = ex;
			titleRoom = ex - x - 10;
		}
		if (gridShowing()) {
			float fw = Ui.segmentsWidth(this.textRenderer, FILTERS);
			float fx = slotRight - 8 - fw;
			if (fx - x > 120) {
				titleRoom = fx - x - 10;
				filterPos = approach(filterPos, filter, 16f);
				int hovered = -1;
				float cx = fx;
				for (int i = 0; i < FILTERS.length; i++) {
					int w = Ui.segmentWidth(this.textRenderer, FILTERS[i]);
					if (hot(mx, my, cx, s[1], w, s[3], false)) hovered = i;
					final int index = i;
					hit(cx, s[1], w, s[3], false, () -> {
						if (filter != index) Ui.click();
						filter = index;
						scroll = 0;
					});
					cx += w;
				}
				Ui.segments(ctx, this.textRenderer, fx, s[1], s[3], FILTERS, filterPos, hovered);
			}
		}

		// the page's name in the display face, nothing under it (the launcher's page heads)
		String title = searching() ? "Search" : current().name;
		Ui.text(ctx, this.textRenderer, Ui.trim(this.textRenderer, title, (int) (titleRoom / 1.4f), Weight.BOLD),
			x, py + (HEAD - 11.2f) / 2f, 1.4f, Ui.TEXT, Weight.BOLD);

		drawSearch(ctx, mx, my, s);
	}

	private String matchLine() {
		int n = gridEntries().size();
		return n == 1 ? "1 mod matches \"" + query + "\"" : n + " mods match \"" + query + "\"";
	}

	private void drawSearch(DrawContext ctx, int mx, int my, float[] s) {
		boolean hot = hot(mx, my, s[0], s[1], s[2], s[3], false);
		float h = Ui.ease(anim("search", hot, 10f));
		Ui.field(ctx, s[0], s[1], s[2], s[3], searchFocused, h);
		Ui.icon(ctx, "search", s[0] + 6, s[1] + 4.5f, 9, searchFocused ? Ui.ACCENT : Ui.TEXT_3);
		int tx = Math.round(s[0] + 19);
		int ty = Math.round(s[1] + 5);
		if (query.length() == 0 && !searchFocused) {
			Ui.text(ctx, this.textRenderer, Ui.trim(this.textRenderer, "Search", (int) s[2] - 24), tx, ty, Ui.TEXT_3);
		} else {
			String text = query.toString();
			String shown = text;
			// Keep the end of a long query in view, where the caret is.
			while (shown.length() > 0 && Ui.width(this.textRenderer, shown) > s[2] - 36) shown = shown.substring(1);
			Ui.text(ctx, this.textRenderer, shown, tx, ty, Ui.TEXT);
			if (searchFocused && (System.currentTimeMillis() / 530) % 2 == 0) {
				Ui.rect(ctx, tx + Ui.width(this.textRenderer, shown) + 1, ty - 1, 1, 10, Ui.ACCENT);
			}
		}
		hit(s[0], s[1], s[2], s[3], false, () -> searchFocused = true);
		if (query.length() > 0) {
			float cx = s[0] + s[2] - 15;
			boolean xHot = hot(mx, my, cx, s[1] + 2, 13, 14, false);
			Ui.icon(ctx, "close", cx + 2, s[1] + 4.5f, 9, xHot ? Ui.TEXT : Ui.TEXT_3);
			hit(cx, s[1] + 2, 13, 14, false, () -> {
				query.setLength(0);
				searchFocused = true;
			});
		}
	}

	private void drawDetailHeader(DrawContext ctx, int mx, int my, float x, float right) {
		ModEntry entry = detail;
		boolean on = entry.enabled();

		// Back.
		boolean backHot = hot(mx, my, x, py + 14, 20, 20, false);
		Ui.button(ctx, x, py + 14, 20, 20, Ui.ease(anim("back", backHot, 10f)));
		Ui.icon(ctx, "back", x + 4, py + 18, 12, backHot ? Ui.TEXT : Ui.TEXT_2);
		hit(x, py + 14, 20, 20, false, this::closeDetail);

		// Its face.
		float onA = Ui.ease(anim(Map.entry(entry, "on"), on, 8f));
		float ix = x + 28;
		Ui.box(ctx, ix, py + 12, 24, 24, 0f, Ui.CARD_HOVER, Ui.BORDER);
		if (entry.icon != null) Ui.modIcon(ctx, entry.icon, ix + 5, py + 17, 14, Ui.mix(Ui.TEXT_2, Ui.ACCENT, onA));
		else Ui.centred(ctx, this.textRenderer, entry.name.substring(0, 1), Math.round(ix + 12), Math.round(py + 20), Ui.ACCENT, Weight.BOLD);

		// The switch, and Reset left of it when there is anything to reset.
		float tw = 30;
		float tx = right - tw;
		boolean toggleHot = hot(mx, my, tx - 4, py + 12, tw + 8, 24, false);
		Ui.toggle(ctx, tx, py + 16, tw, 16, onA, Ui.ease(anim("detailToggle", toggleHot, 10f)));
		hit(tx - 4, py + 12, tw + 8, 24, false, () -> {
			entry.toggle();
			Ui.click();
		});
		float textRight = tx - 10;
		if (entry.changed()) {
			String reset = "Reset";
			float rw = 10 + 4 + Ui.width(this.textRenderer, reset, Weight.SEMIBOLD) + 14;
			float rx = tx - 10 - rw;
			boolean rHot = hot(mx, my, rx, py + 15, rw, 18, false);
			Ui.button(ctx, rx, py + 15, rw, 18, Ui.ease(anim("reset", rHot, 10f)));
			Ui.icon(ctx, "reset", rx + 7, py + 19.5f, 9, rHot ? Ui.TEXT : Ui.TEXT_2);
			Ui.text(ctx, this.textRenderer, reset, Math.round(rx + 20), Math.round(py + 20), rHot ? Ui.TEXT : Ui.TEXT_2, Weight.SEMIBOLD);
			hit(rx, py + 15, rw, 18, false, () -> {
				entry.reset();
				Ui.click();
			});
			textRight = rx - 8;
		}

		float nx = ix + 32;
		int room = (int) (textRight - nx);
		Ui.text(ctx, this.textRenderer, Ui.trim(this.textRenderer, entry.name, (int) (room / 1.4f), Weight.BOLD),
			nx, py + (HEAD - 11.2f) / 2f, 1.4f, Ui.TEXT, Weight.BOLD);
	}

	// --- the grid -------------------------------------------------------------

	/** Card width floor and height for the chosen card size. */
	private float[] cardMetrics() {
		return new float[]{120, 52};
	}

	private void drawGrid(DrawContext ctx, int mx, int my) {
		List<ModEntry> entries = gridEntries();
		float x0 = contentX() + PAD;
		float avail = contentW() - PAD * 2 - 4;
		float top = viewTop() + PAD - scrollPos;
		if (entries.isEmpty()) {
			contentH = 0;
			String empty = searching() ? "Nothing matches \"" + query + "\"." : filter != 0 ? "No mods here." : "Nothing here yet.";
			Ui.icon(ctx, "search", contentX() + contentW() / 2f - 10, viewTop() + 40, 20, Ui.TEXT_3);
			Ui.centred(ctx, this.textRenderer, empty, Math.round(contentX() + contentW() / 2f), Math.round(viewTop() + 68), Ui.TEXT_3);
			return;
		}
		float[] m = cardMetrics();
		int cols = Math.max(2, (int) ((avail + GAP) / (m[0] + GAP)));
		float cw = (avail - GAP * (cols - 1)) / cols;
		float ch = m[1];
		int rowsN = (entries.size() + cols - 1) / cols;
		contentH = PAD * 2 + rowsN * (ch + GAP) - GAP;

		for (int i = 0; i < entries.size(); i++) {
			float cx = x0 + (i % cols) * (cw + GAP);
			float cy = top + (i / cols) * (ch + GAP);
			if (cy + ch < viewTop() - 4 || cy > viewBottom() + 4) continue;
			drawCard(ctx, entries.get(i), cx, cy, cw, ch, mx, my);
		}
	}

	/**
	 * A mod card, the launcher's notched `.nb` box: --ink-2 with a --line border, --ink-3 under the cursor. The icon top left (accent
	 * while on), the gear top right when there are settings, the name bottom left and the launcher's switch bottom right. No state label:
	 * the switch says it.
	 */
	private void drawCard(DrawContext ctx, ModEntry entry, float x, float y, float w, float h, int mx, int my) {
		boolean on = entry.enabled();
		boolean hot = hot(mx, my, x, y, w, h, true);
		float hov = Ui.ease(anim(Map.entry(entry, "hover"), hot, 9f));
		float onA = Ui.ease(anim(Map.entry(entry, "on"), on, 8f));

		// The card itself first: hits are tested newest first, so the gear and the switch, recorded after, win where they overlap it.
		hit(x, y, w, h, true, () -> {
			if (entry.hasSettings()) openDetail(entry);
			else {
				entry.toggle();
				Ui.click();
			}
		});

		Ui.box(ctx, x, y, w, h, Ui.N, Ui.mix(Ui.CARD, Ui.CARD_HOVER, hov), Ui.BORDER);

		float pad = 9;
		float isz = 14;
		if (entry.icon != null) Ui.modIcon(ctx, entry.icon, x + pad, y + pad, isz, Ui.mix(Ui.mix(Ui.TEXT_2, Ui.TEXT, hov), Ui.ACCENT, onA));

		// The gear, top right, straight into the settings.
		if (entry.hasSettings()) {
			float gx = x + w - pad - 14;
			float gy = y + pad - 2;
			boolean gHot = hot(mx, my, gx, gy, 14, 14, true);
			float gh = Ui.ease(anim(Map.entry(entry, "gear"), gHot, 10f));
			if (gh > 0f) Ui.round(ctx, gx, gy, 14, 14, 0f, Ui.withAlpha(Ui.BUTTON_HOVER, Math.round(0xFF * gh)));
			Ui.icon(ctx, "gear", gx + 2.5f, gy + 2.5f, 9, Ui.mix(Ui.TEXT_3, Ui.TEXT, Math.max(gh, hov * 0.5f)));
			hit(gx, gy, 14, 14, true, () -> openDetail(entry));
		}

		// Name and switch on the bottom line.
		float tw = 22, th = 12;
		float tx = x + w - pad - tw;
		float ty = y + h - pad - th;
		Ui.text(ctx, this.textRenderer, Ui.trim(this.textRenderer, entry.name, (int) (tx - x - pad - 6), Weight.REGULAR),
			Math.round(x + pad), Math.round(ty + (th - 8) / 2f), Ui.TEXT, Weight.REGULAR);
		boolean tHot = hot(mx, my, tx - 3, ty - 3, tw + 6, th + 6, true);
		Ui.toggle(ctx, tx, ty, tw, th, onA, Ui.ease(anim(Map.entry(entry, "switch"), tHot, 10f)));
		hit(tx - 3, ty - 3, tw + 6, th + 6, true, () -> {
			entry.toggle();
			Ui.click();
		});
	}

	private void openDetail(ModEntry entry) {
		detail = entry;
		searchFocused = false;
		Ui.click();
	}

	private void closeDetail() {
		detail = null;
		popover = null;
		stopListening();
		Ui.click();
	}

	// --- the wardrobe -------------------------------------------------------------

	private static final List<Option> WARDROBE_OPTIONS = List.of(new Option.Section("Options"),
		Cosmetics.enabled, Cosmetics.showOthers, Cosmetics.flap);

	/** The 3D player beside the cards (vanilla's skin model with your real skin), where the version has one. */
	private final SkinPreview preview = new SkinPreview();
	private float[] previewRect;
	private boolean turning;

	private void drawWardrobe(DrawContext ctx, int mx, int my) {
		float x = contentX() + PAD;
		float w = contentW() - PAD * 2 - 4;
		float y = viewTop() + PAD - scrollPos;
		float start = y;

		// The player stands left of the cards and stays put while they scroll.
		previewRect = null;
		if (SkinPreview.supported() && w > 260) {
			float pw = Math.min(120, w * 0.3f);
			float ph = viewBottom() - viewTop() - PAD * 2;
			float pyy = viewTop() + PAD;
			Ui.box(ctx, x, pyy, pw, ph, Ui.N, Ui.CARD, Ui.BORDER);
			previewRect = new float[]{x, pyy, pw, ph};
			// vanilla places the model in GUI pixels and ignores the matrix, so it gets real GUI coordinates (the zoom undone)
			Compat.push(ctx);
			Compat.scale(ctx, 1f / ZOOM, 1f / ZOOM);
			preview.render(ctx, (x + 6) * ZOOM, (pyy + 6) * ZOOM, (pw - 12) * ZOOM, (ph - 12) * ZOOM,
				Math.round(mx * ZOOM), Math.round(my * ZOOM));
			Compat.pop(ctx);
			hit(x, pyy, pw, ph, false, () -> turning = true);
			x += pw + GAP * 2;
			w -= pw + GAP * 2;
		}

		int cols = Math.max(3, (int) ((w + GAP) / (84 + GAP)));
		float cw = (w - GAP * (cols - 1)) / cols;
		float ch = cw + 20;
		for (Cosmetics.Slot slot : Cosmetics.Slot.values()) {
			Ui.text(ctx, this.textRenderer, slot.title, x + 2, y + 1, 1.05f, Ui.TEXT, Weight.BOLD);
			y += 14;
			List<Cosmetics.Item> items = Cosmetics.items(slot);
			// "None" first, then the catalogue.
			for (int i = 0; i <= items.size(); i++) {
				float cx = x + (i % cols) * (cw + GAP);
				float cy = y + (i / cols) * (ch + GAP);
				if (cy + ch < viewTop() - 4 || cy > viewBottom() + 4) continue;
				if (i == 0) drawNoneCard(ctx, slot, cx, cy, cw, ch, mx, my);
				else drawItemCard(ctx, items.get(i - 1), cx, cy, cw, ch, mx, my);
			}
			int rowsN = (items.size() + 1 + cols - 1) / cols;
			y += rowsN * (ch + GAP) + 8;
		}

		for (Option option : WARDROBE_OPTIONS) {
			float h = rowHeight(option);
			if (y + h >= viewTop() - 4 && y <= viewBottom() + 4) drawRow(ctx, option, x, y, w, h, mx, my, false);
			y += h + (option instanceof Option.Section ? 0 : ROW_GAP);
		}
		contentH = y - start + PAD;
	}

	private void drawNoneCard(DrawContext ctx, Cosmetics.Slot slot, float x, float y, float w, float h, int mx, int my) {
		boolean on = Cosmetics.mine().get(slot).isEmpty();
		boolean hot = hot(mx, my, x, y, w, h, true);
		float hov = Ui.ease(anim(Map.entry(slot, "none"), hot, 9f));
		float onA = Ui.ease(anim(Map.entry(slot, "noneOn"), on, 8f));
		hit(x, y, w, h, true, () -> {
			if (!Cosmetics.mine().get(slot).isEmpty()) {
				Cosmetics.clear(slot);
				Ui.click();
			}
		});
		float cy = y;
		cardFrame(ctx, x, cy, w, h, hov, onA);
		float isz = w - 12;
		Ui.round(ctx, x + 6, cy + 6, isz, isz, 0f, Ui.FIELD);
		Ui.icon(ctx, "close", x + 6 + isz / 2f - 8, cy + 6 + isz / 2f - 8, 16, Ui.mix(Ui.TEXT_3, Ui.TEXT_2, hov));
		Ui.centred(ctx, this.textRenderer, "None", Math.round(x + w / 2f), Math.round(cy + h - 13), on ? Ui.ACCENT : Ui.TEXT_2, Weight.REGULAR);
	}

	private void drawItemCard(DrawContext ctx, Cosmetics.Item item, float x, float y, float w, float h, int mx, int my) {
		boolean on = Cosmetics.wearing(item);
		boolean locked = !item.unlocked();
		boolean hot = hot(mx, my, x, y, w, h, true);
		float hov = Ui.ease(anim(Map.entry(item, "hover"), hot, 9f));
		float onA = Ui.ease(anim(Map.entry(item, "on"), on, 8f));
		hit(x, y, w, h, true, () -> {
			if (locked && !on) return;
			Cosmetics.toggle(item);
			Ui.click();
		});
		if (hot) tooltip = locked && !on ? item.lockText() + " only" : on ? "Click to take it off" : null;

		float cy = y;
		cardFrame(ctx, x, cy, w, h, hov, onA);
		float isz = w - 12;
		Ui.round(ctx, x + 6, cy + 6, isz, isz, 0f, Ui.FIELD);
		float pad = isz * 0.08f;
		Ui.texture(ctx, item.preview(), x + 6 + pad, cy + 6 + pad, isz - pad * 2, locked ? 0x59FFFFFF : 0xFFFFFFFF);
		Ui.centred(ctx, this.textRenderer, Ui.trim(this.textRenderer, item.name(), (int) (w - 10), Weight.REGULAR),
			Math.round(x + w / 2f), Math.round(cy + h - 13), on ? Ui.ACCENT : locked ? Ui.TEXT_3 : Ui.TEXT, Weight.REGULAR);
		if (!item.need().isEmpty()) {
			String tag = item.lockText();
			float tw = Ui.width(this.textRenderer, tag, Weight.BOLD) * 0.66f + 8;
			Ui.round(ctx, x + 9, cy + 9, tw, 10, 0f, locked ? 0xEE0B0C0E : Ui.ACCENT);
			Ui.text(ctx, this.textRenderer, tag, x + 13, cy + 11.5f, 0.66f, locked ? Ui.TEXT_2 : Ui.ON_ACCENT, Weight.BOLD);
		}
	}

	private void cardFrame(DrawContext ctx, float x, float y, float w, float h, float hov, float onA) {
		// the launcher's cosmetics card: notched, the accent outline on what you wear
		Ui.round(ctx, x, y, w, h, Ui.N, Ui.mix(Ui.CARD, Ui.CARD_HOVER, hov));
		Ui.roundBorder(ctx, x, y, w, h, Ui.N, onA > 0.5f ? 1f : 0.5f, Ui.mix(Ui.BORDER, Ui.ACCENT, onA));
	}

	// --- rows -------------------------------------------------------------------

	private static final float ROW_H = 28;
	private static final float HINT_ROW_H = 36;
	private static final float ROW_GAP = 4;
	private static final float SECTION_H = 22;

	private float rowHeight(Option option) {
		if (option instanceof Option.Section) return SECTION_H;
		return ROW_H;
	}

	private void drawRows(DrawContext ctx, int mx, int my) {
		List<Option> options = rowOptions();
		float x = contentX() + PAD;
		float w = contentW() - PAD * 2 - 4;
		float y = viewTop() + PAD - scrollPos;
		float start = y;
		for (int i = 0; i < options.size(); i++) {
			Option option = options.get(i);
			float h = rowHeight(option);
			if (y + h >= viewTop() - 4 && y <= viewBottom() + 4) drawRow(ctx, option, x, y, w, h, mx, my, i == 0);
			y += h + (option instanceof Option.Section ? 0 : ROW_GAP);
		}
		if (options.isEmpty()) {
			Ui.centred(ctx, this.textRenderer, "Nothing to set here.", Math.round(contentX() + contentW() / 2f),
				Math.round(viewTop() + 40), Ui.TEXT_3);
		}
		contentH = y - start + PAD;
	}

	private void drawRow(DrawContext ctx, Option option, float x, float y, float w, float h, int mx, int my, boolean first) {
		if (option instanceof Option.Section) {
			// a group heading, like the launcher's settings groups: the display face, no capitals, no colour
			Ui.text(ctx, this.textRenderer, option.label, x + 2, y + (first ? 4 : 10), 1.05f, Ui.TEXT, Weight.BOLD);
			return;
		}
		// a settings row: no box, --ink-3 under the cursor, a --line-soft rule under it
		boolean hot = hot(mx, my, x, y, w, h, true);
		float hov = Ui.ease(anim(Map.entry(option, "row"), hot, 10f));
		if (hov > 0f) Ui.round(ctx, x, y, w, h, 0f, Ui.withAlpha(Ui.CARD_HOVER, Math.round(0xFF * hov)));
		Ui.hline(ctx, x, y + h, w, Ui.LINE_SOFT);

		float right = x + w - 10;
		float mid = y + h / 2f;
		float controlLeft = drawControl(ctx, option, right, mid, mx, my, hov);

		// Reset, left of the control, while the row is under the mouse.
		if (option.changed() && !(option instanceof Option.Readout)) {
			float rx = controlLeft - 18;
			boolean rHot = hot(mx, my, rx, mid - 7, 14, 14, true);
			if (hov > 0f) {
				Ui.icon(ctx, "reset", rx + 2.5f, mid - 4.5f, 9, Ui.withAlpha(rHot ? Ui.ACCENT : Ui.TEXT_3, Math.round(255 * hov)));
				hit(rx, mid - 7, 14, 14, true, () -> {
					option.reset();
					MangoConfig.save();
					Ui.click();
				});
				if (rHot) tooltip = "Reset to default";
			}
			controlLeft = rx;
		}

		int labelRoom = (int) (controlLeft - x - 20);
		Ui.text(ctx, this.textRenderer, Ui.trim(this.textRenderer, option.label, labelRoom), Math.round(x + 10),
			Math.round(mid - 4), Ui.TEXT);
		// the hint only on demand, never as a line of text under every row
		if (!option.hint.isEmpty() && hot && tooltip == null) tooltip = option.hint;
	}

	/** Draws the row's control flush right of {@code right}; returns its left edge. */
	private float drawControl(DrawContext ctx, Option option, float right, float mid, int mx, int my, float rowHov) {
		if (option instanceof Option.Bool b) {
			float w = 24;
			float x = right - w;
			float p = Ui.ease(anim(Map.entry(b, "switch"), b.get(), 9f));
			Ui.toggle(ctx, x, mid - 6.5f, w, 13, p, rowHov);
			// The whole row is the switch.
			hit(contentX() + PAD, mid - 14, contentW() - PAD * 2, 28, true, () -> {
				b.toggle();
				MangoConfig.save();
				Ui.click();
			});
			return x;
		}
		if (option instanceof Option.Range r) {
			float vw = Math.max(38, Ui.width(this.textRenderer, r.min + r.suffix) + 12);
			vw = Math.max(vw, Ui.width(this.textRenderer, r.max + r.suffix) + 12);
			float vx = right - vw;
			Ui.field(ctx, vx, mid - 8, vw, 16, false, 0f);
			Ui.centred(ctx, this.textRenderer, r.display(), Math.round(vx + vw / 2f), Math.round(mid - 4), Ui.TEXT_2);
			float sw = Math.min(120, Math.max(60, contentW() * 0.22f));
			float sx = vx - 10 - sw;
			boolean sHot = dragging == r || hot(mx, my, sx - 5, mid - 8, sw + 10, 16, true);
			float sh = Ui.ease(anim(Map.entry(r, "slider"), sHot, 12f));
			Ui.slider(ctx, sx, mid - 6, sw, 12, r.fraction(), sh);
			float[] track = {sx, mid - 8, sw, 16};
			hit(sx - 5, mid - 8, sw + 10, 16, true, () -> {
				dragging = r;
				dragTrack = track;
			});
			return sx - 4;
		}
		if (option instanceof Option.Colour c) {
			float w = 36;
			float x = right - w;
			boolean cHot = hot(mx, my, x, mid - 8, w, 16, true);
			Ui.round(ctx, x - 1, mid - 9, w + 2, 18, 0f, cHot ? Ui.BORDER_HI : Ui.BORDER);
			Ui.checker(ctx, Math.round(x + 1), Math.round(mid - 7), Math.round(w - 2), 14, 3);
			Ui.round(ctx, x + 1, mid - 7, w - 2, 14, 0f, c.get());
			String hex = String.format("#%06X", c.get() & 0xFFFFFF);
			int hw = Ui.width(this.textRenderer, hex);
			Ui.text(ctx, this.textRenderer, hex, Math.round(x - 8 - hw), Math.round(mid - 4), Ui.TEXT_3);
			float[] anchor = {x, mid - 8, w, 16};
			hit(x - 8 - hw, mid - 8, w + 8 + hw, 16, true, () -> {
				popover = new ColourPopover(c, anchor);
				Ui.click();
			});
			return x - 8 - hw;
		}
		if (option instanceof Option.Choice ch) {
			int segW = Ui.segmentsWidth(this.textRenderer, ch.values);
			if (ch.values.length <= 3 && segW <= Math.min(190, contentW() * 0.42f)) {
				float x = right - segW;
				float pos = approachKey(Map.entry(ch, "seg"), ch.get());
				int hovered = -1;
				float cx = x;
				for (int i = 0; i < ch.values.length; i++) {
					int w = Ui.segmentWidth(this.textRenderer, ch.values[i]);
					if (hot(mx, my, cx, mid - 8, w, 16, true)) hovered = i;
					final int index = i;
					hit(cx, mid - 8, w, 16, true, () -> {
						if (ch.get() != index) Ui.click();
						ch.set(index);
						MangoConfig.save();
					});
					cx += w;
				}
				Ui.segments(ctx, this.textRenderer, x, mid - 8, 16, ch.values, pos, hovered);
				return x;
			}
			int widest = 0;
			for (String v : ch.values) widest = Math.max(widest, Ui.width(this.textRenderer, v));
			float w = Math.min(Math.max(80, widest + 30), Math.min(170, contentW() * 0.42f));
			float x = right - w;
			boolean dHot = hot(mx, my, x, mid - 8, w, 16, true);
			boolean open = popover instanceof ChoicePopover cp && cp.option == ch;
			Ui.field(ctx, x, mid - 8, w, 16, open, Ui.ease(anim(Map.entry(ch, "drop"), dHot, 10f)));
			Ui.text(ctx, this.textRenderer, Ui.trim(this.textRenderer, ch.value(), (int) (w - 24)), Math.round(x + 7),
				Math.round(mid - 4), Ui.TEXT);
			Ui.icon(ctx, "down", x + w - 14, mid - 4.5f, 9, open ? Ui.ACCENT : Ui.TEXT_3);
			float[] anchor = {x, mid - 8, w, 16};
			hit(x, mid - 8, w, 16, true, () -> {
				popover = new ChoicePopover(ch, anchor);
				Ui.click();
			});
			return x;
		}
		if (option instanceof Option.Key k) {
			String shown = k.display();
			float w = Math.max(64, Ui.width(this.textRenderer, shown, Weight.SEMIBOLD) + 18);
			float x = right - w;
			boolean kHot = hot(mx, my, x, mid - 8, w, 16, true);
			if (k.listening) {
				Ui.field(ctx, x, mid - 8, w, 16, true, 1f);
			} else {
				Ui.button(ctx, x, mid - 8, w, 16, Ui.ease(anim(Map.entry(k, "key"), kHot, 10f)));
			}
			Ui.centred(ctx, this.textRenderer, shown, Math.round(x + w / 2f), Math.round(mid - 4),
				k.listening ? Ui.ACCENT : Ui.TEXT, Weight.REGULAR);
			hit(x, mid - 8, w, 16, true, () -> {
				startListening(k);
				Ui.click();
			});
			return x;
		}
		if (option instanceof Option.Readout ro) {
			String value = ro.value.get();
			int w = Ui.width(this.textRenderer, value, Weight.SEMIBOLD);
			Ui.text(ctx, this.textRenderer, value, Math.round(right - w), Math.round(mid - 4), Ui.TEXT_2, Weight.SEMIBOLD);
			return right - w;
		}
		return right;
	}

	private final Map<Object, Float> positions = new java.util.HashMap<>();

	/** A value that glides toward a whole-number target: a segmented control's highlight. */
	private float approachKey(Object key, int target) {
		float v = positions.getOrDefault(key, (float) target);
		v = approach(v, target, 16f);
		positions.put(key, v);
		return v;
	}

	private void drawScrollbar(DrawContext ctx, int mx, int my) {
		float max = maxScroll();
		if (max <= 0) return;
		float viewH = viewBottom() - viewTop() - 8;
		float barH = Math.max(24, viewH * (viewH / contentH));
		float barY = viewTop() + 4 + (viewH - barH) * Math.max(0f, Math.min(1f, scrollPos / max));
		float x = px + pw - 7;
		boolean near = popover == null && mx >= x - 6 && mx < px + pw && my >= viewTop() && my < viewBottom();
		Ui.scrollbar(ctx, x, viewTop(), viewBottom(), barY, barH, Ui.ease(anim("scrollbar", near, 8f)));
	}

	// --- popovers -------------------------------------------------------------

	/** Something floating over the screen that takes the mouse first while open. */
	private abstract class Popover {
		float x;
		float y;
		float w;
		float h;
		final long since = System.currentTimeMillis();

		/** Below the anchor if it fits, above it if not, and on screen either way. */
		void place(float[] anchor, float width, float height) {
			w = width;
			h = height;
			x = Math.max(4, Math.min(width() - w - 4, anchor[0] + anchor[2] - w));
			y = anchor[1] + anchor[3] + 4;
			if (y + h > height() - 4) y = Math.max(4, anchor[1] - 4 - h);
		}

		int width() {
			return MangoConfigScreen.this.width;
		}

		int height() {
			return MangoConfigScreen.this.height;
		}

		void frame(DrawContext ctx) {
			float t = since(since, 140f);
			Ui.alpha = t;
			// the launcher's menus: notched --ink-2 with a --line border
			Ui.shadow(ctx, x, y, w, h, Ui.NS, 1f);
			Ui.box(ctx, x, y, w, h, Ui.NS, 0xFF16181C, Ui.BORDER);
		}

		abstract void render(DrawContext ctx, int mx, int my);

		/** True if the click was the popover's; a click elsewhere closes it. */
		abstract boolean mouseDown(double mx, double my);

		boolean mouseDrag(double mx, double my) {
			return false;
		}

		void mouseUp() {
		}

		boolean scroll(double amount) {
			return true;
		}
	}

	private final class ChoicePopover extends Popover {
		final Option.Choice option;
		static final float ITEM = 16;
		float listScroll;

		ChoicePopover(Option.Choice option, float[] anchor) {
			this.option = option;
			int widest = 0;
			for (String v : option.values) widest = Math.max(widest, Ui.width(textRenderer, v));
			float width = Math.max(anchor[2], widest + 34);
			float height = Math.min(option.values.length, 9) * ITEM + 8;
			place(anchor, width, height);
			// Open with the chosen value in view.
			listScroll = Math.max(0, Math.min(maxListScroll(), (option.get() - 4) * ITEM));
		}

		float maxListScroll() {
			return Math.max(0, option.values.length * ITEM + 8 - h);
		}

		@Override
		void render(DrawContext ctx, int mx, int my) {
			frame(ctx);
			scissor(ctx, Math.round(x), Math.round(y + 2), Math.round(x + w), Math.round(y + h - 2));
			for (int i = 0; i < option.values.length; i++) {
				float iy = y + 4 + i * ITEM - listScroll;
				if (iy + ITEM < y || iy > y + h) continue;
				boolean chosen = i == option.get();
				boolean hot = inside(mx, my, x + 4, iy, w - 8, ITEM) && my >= y && my < y + h;
				if (hot || chosen) Ui.round(ctx, x + 4, iy, w - 8, ITEM, Ui.NS, Ui.BUTTON_HOVER);
				Ui.text(ctx, textRenderer, Ui.trim(textRenderer, option.values[i], (int) (w - 30)), Math.round(x + 10),
					Math.round(iy + 4), chosen ? Ui.ACCENT : hot ? Ui.TEXT : Ui.TEXT_2, chosen ? Weight.SEMIBOLD : Weight.REGULAR);
				if (chosen) Ui.icon(ctx, "check", x + w - 18, iy + 3.5f, 9, Ui.ACCENT);
			}
			ctx.disableScissor();
			Ui.alpha = 1f;
		}

		@Override
		boolean mouseDown(double mx, double my) {
			if (!inside(mx, my, x, y, w, h)) return false;
			int i = (int) Math.floor((my - y - 4 + listScroll) / ITEM);
			if (i >= 0 && i < option.values.length) {
				option.set(i);
				MangoConfig.save();
				Ui.click();
				popover = null;
			}
			return true;
		}

		@Override
		boolean scroll(double amount) {
			listScroll = Math.max(0, Math.min(maxListScroll(), listScroll - (float) amount * ITEM));
			return true;
		}
	}

	/** The colour picker: saturation and value in a square, hue and opacity in bars, and presets. */
	private final class ColourPopover extends Popover {
		static final int[] PRESETS = {
			0xFFFFFFFF, 0xFFFFA62B, 0xFFFF5C5C, 0xFFFF6FB5, 0xFFB68CFF,
			0xFF5B8CFF, 0xFF4CC9F0, 0xFF3DDC84, 0xFFF2E14C, 0xFF16171B,
		};
		final Option.Colour option;
		float hue;
		float sat;
		float val;
		/** 0 none, 1 the square, 2 hue, 3 alpha. */
		int drag;

		ColourPopover(Option.Colour option, float[] anchor) {
			this.option = option;
			float[] hsv = Ui.toHsv(option.get());
			hue = hsv[0];
			sat = hsv[1];
			val = hsv[2];
			place(anchor, 152, option.alpha ? 162 : 148);
		}

		float sqX() {
			return x + 8;
		}

		float sqY() {
			return y + 8;
		}

		float sqW() {
			return w - 16;
		}

		float sqH() {
			return 80;
		}

		float hueY() {
			return sqY() + sqH() + 7;
		}

		float alphaY() {
			return hueY() + 14;
		}

		float presetY() {
			return (option.alpha ? alphaY() : hueY()) + 15;
		}

		int alphaValue() {
			return (option.get() >>> 24) & 0xFF;
		}

		void commit(int alphaByte) {
			int rgb = Ui.hsv(hue, sat, val) & 0x00FFFFFF;
			option.set((alphaByte << 24) | rgb);
		}

		@Override
		void render(DrawContext ctx, int mx, int my) {
			frame(ctx);
			float r = 4;
			// The square, with its handle.
			Ui.svSquare(ctx, sqX(), sqY(), sqW(), sqH(), hue);
			Ui.roundBorder(ctx, sqX(), sqY(), sqW(), sqH(), 0, 0.5f, Ui.BORDER_HI);
			float hx = sqX() + sat * sqW();
			float hy = sqY() + (1 - val) * sqH();
			Ui.circle(ctx, hx, hy, 4.5f, 0xFFFFFFFF);
			Ui.circle(ctx, hx, hy, 3f, Ui.hsv(hue, sat, val));

			// Hue.
			Ui.hueBar(ctx, sqX(), hueY(), sqW(), 8);
			float kx = sqX() + hue * sqW();
			Ui.round(ctx, kx - 2.5f, hueY() - 2, 5, 12, 0f, 0xFFFFFFFF);
			Ui.round(ctx, kx - 1.5f, hueY() - 1, 3, 10, 0f, Ui.hsv(hue, 1, 1));

			// Opacity.
			if (option.alpha) {
				Ui.alphaBar(ctx, Math.round(sqX()), Math.round(alphaY()), Math.round(sqW()), 8, Ui.hsv(hue, sat, val));
				float ax = sqX() + alphaValue() / 255f * sqW();
				Ui.round(ctx, ax - 2.5f, alphaY() - 2, 5, 12, 0f, 0xFFFFFFFF);
			}

			// Presets.
			float sw = (sqW() - (PRESETS.length - 1) * 3) / PRESETS.length;
			for (int i = 0; i < PRESETS.length; i++) {
				float sx = sqX() + i * (sw + 3);
				boolean hot = inside(mx, my, sx, presetY(), sw, sw);
				Ui.round(ctx, sx, presetY(), sw, sw, 0f, PRESETS[i]);
				Ui.roundBorder(ctx, sx, presetY(), sw, sw, 0f, hot ? 1f : 0.5f, hot ? Ui.TEXT : Ui.BORDER);
			}

			// The value, and the way back.
			float by = presetY() + sw + 7;
			int c = option.get();
			Ui.round(ctx, sqX(), by, 14, 14, r, c);
			Ui.roundBorder(ctx, sqX(), by, 14, 14, r, 0.5f, Ui.BORDER_HI);
			String hex = option.alpha ? String.format("#%08X", c) : String.format("#%06X", c & 0xFFFFFF);
			Ui.text(ctx, textRenderer, hex, Math.round(sqX() + 20), Math.round(by + 3), Ui.TEXT_2, Weight.SEMIBOLD);
			String reset = "Reset";
			int rw = Ui.width(textRenderer, reset, Weight.SEMIBOLD) + 12;
			float rx = sqX() + sqW() - rw;
			boolean rHot = inside(mx, my, rx, by, rw, 14);
			Ui.button(ctx, rx, by, rw, 14, rHot ? 1f : 0f);
			Ui.centred(ctx, textRenderer, reset, Math.round(rx + rw / 2f), Math.round(by + 3), rHot ? Ui.TEXT : Ui.TEXT_2, Weight.SEMIBOLD);
			Ui.alpha = 1f;
		}

		@Override
		boolean mouseDown(double mx, double my) {
			if (!inside(mx, my, x, y, w, h)) return false;
			if (inside(mx, my, sqX() - 3, sqY() - 3, sqW() + 6, sqH() + 6)) drag = 1;
			else if (inside(mx, my, sqX() - 3, hueY() - 3, sqW() + 6, 14)) drag = 2;
			else if (option.alpha && inside(mx, my, sqX() - 3, alphaY() - 3, sqW() + 6, 14)) drag = 3;
			if (drag != 0) {
				mouseDrag(mx, my);
				return true;
			}
			float sw = (sqW() - (PRESETS.length - 1) * 3) / PRESETS.length;
			for (int i = 0; i < PRESETS.length; i++) {
				float sx = sqX() + i * (sw + 3);
				if (inside(mx, my, sx, presetY(), sw, sw)) {
					float[] hsv = Ui.toHsv(PRESETS[i]);
					hue = hsv[0];
					sat = hsv[1];
					val = hsv[2];
					commit(alphaValue());
					MangoConfig.save();
					Ui.click();
					return true;
				}
			}
			float by = presetY() + sw + 7;
			String reset = "Reset";
			int rw = Ui.width(textRenderer, reset, Weight.SEMIBOLD) + 12;
			if (inside(mx, my, sqX() + sqW() - rw, by, rw, 14)) {
				option.reset();
				float[] hsv = Ui.toHsv(option.get());
				hue = hsv[0];
				sat = hsv[1];
				val = hsv[2];
				MangoConfig.save();
				Ui.click();
			}
			return true;
		}

		@Override
		boolean mouseDrag(double mx, double my) {
			float fx = (float) Math.max(0, Math.min(1, (mx - sqX()) / sqW()));
			switch (drag) {
				case 1 -> {
					sat = fx;
					val = 1f - (float) Math.max(0, Math.min(1, (my - sqY()) / sqH()));
					commit(alphaValue());
				}
				case 2 -> {
					hue = Math.min(0.999f, fx);
					commit(alphaValue());
				}
				case 3 -> commit(Math.round(fx * 255));
				default -> {
					return false;
				}
			}
			return true;
		}

		@Override
		void mouseUp() {
			if (drag != 0) MangoConfig.save();
			drag = 0;
		}
	}

	// --- input ----------------------------------------------------------------

	@Override
	protected boolean onMouseDown(double mx, double my) {
		mx /= ZOOM;
		my /= ZOOM;
		if (popover != null) {
			if (!popover.mouseDown(mx, my)) popover = null;
			return true;
		}
		stopListening();
		boolean wasFocused = searchFocused;
		searchFocused = false;
		for (int i = hits.size() - 1; i >= 0; i--) {
			Hit h = hits.get(i);
			if (h.clip() && (my < viewTop() || my >= viewBottom())) continue;
			if (inside(mx, my, h.x(), h.y(), h.w(), h.h())) {
				h.action().run();
				if (dragging != null) mouseDragged0(mx);
				return true;
			}
		}
		return wasFocused;
	}

	private void mouseDragged0(double mx) {
		if (dragging == null || dragTrack == null) return;
		dragging.setFraction((mx - dragTrack[0]) / dragTrack[2]);
	}

	@Override
	protected boolean onMouseDrag(double mx, double my, double dx, double dy) {
		mx /= ZOOM;
		my /= ZOOM;
		dx /= ZOOM;
		dy /= ZOOM;
		if (turning) {
			preview.drag(dx, dy);
			return true;
		}
		if (popover != null) return popover.mouseDrag(mx, my);
		if (dragging != null) {
			mouseDragged0(mx);
			return true;
		}
		return false;
	}

	@Override
	protected boolean onMouseUp(double mx, double my) {
		mx /= ZOOM;
		my /= ZOOM;
		turning = false;
		if (popover != null) popover.mouseUp();
		if (dragging != null) {
			dragging = null;
			MangoConfig.save();
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
		if (popover != null) return popover.scroll(vertical);
		mouseX /= ZOOM;
		mouseY /= ZOOM;
		if (mouseX >= contentX() && mouseX < px + pw && mouseY >= viewTop() && mouseY < viewBottom()) {
			scroll = Math.max(0, Math.min(maxScroll(), scroll - (float) vertical * 24));
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
	}

	@Override
	protected boolean onCharTyped(char chr) {
		if (listening != null) return true;
		// Typing anywhere starts a search, as long as nothing else wants the keys.
		if (!searchFocused && popover == null && detail == null && chr > ' ') searchFocused = true;
		if (searchFocused && query.length() < QUERY_MAX) {
			query.append(chr);
			detail = null;
			return true;
		}
		return false;
	}

	@Override
	protected boolean onKeyDown(int key) {
		if (listening != null) {
			// Escape backs out of rebinding; it is the one press nobody means as a key.
			if (key != GLFW.GLFW_KEY_ESCAPE) {
				listening.value = key;
				MangoConfig.save();
			}
			stopListening();
			return true;
		}
		if (popover != null && key == GLFW.GLFW_KEY_ESCAPE) {
			popover = null;
			return true;
		}
		if (searchFocused) {
			switch (key) {
				case GLFW.GLFW_KEY_BACKSPACE -> {
					if (query.length() > 0) query.setLength(query.length() - 1);
				}
				case GLFW.GLFW_KEY_ESCAPE -> {
					query.setLength(0);
					searchFocused = false;
				}
				case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
					searchFocused = false;
					// Enter opens the only match straight away.
					List<ModEntry> found = gridEntries();
					if (found.size() == 1 && found.get(0).hasSettings()) openDetail(found.get(0));
				}
				default -> {
				}
			}
			// Swallow everything while typing.
			return true;
		}
		if (key == GLFW.GLFW_KEY_ESCAPE) {
			// Escape peels back one layer at a time.
			if (detail != null) {
				closeDetail();
				return true;
			}
			if (searching()) {
				query.setLength(0);
				return true;
			}
			this.close();
			return true;
		}
		if (detail == null && (key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_DOWN)) {
			int n = categories().size();
			openCategory((category + (key == GLFW.GLFW_KEY_DOWN ? 1 : n - 1)) % n);
			return true;
		}
		return false;
	}

	private void startListening(Option.Key key) {
		stopListening();
		listening = key;
		key.listening = true;
	}

	private void stopListening() {
		if (listening != null) listening.listening = false;
		listening = null;
	}

	@Override
	public void close() {
		stopListening();
		MangoConfig.save();
		// Half these rows write straight into Minecraft's options; make them stick.
		GameSettings.persist();
		if (parent != null) MinecraftClient.getInstance().setScreen(parent);
		else super.close();
	}
}
