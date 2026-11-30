package gg.mangoclient.mangoconfig;

import gg.mangoclient.mangoconfig.compat.Compat;
import gg.mangoclient.mangoconfig.compat.CompatScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The settings screen: categories down the left, and on the right either a
 * grid of mod cards or a list of setting rows. It wears one of two looks
 * (see {@link Ui}):
 *
 * - CLIENT, a notched window in the middle of the screen that is MangoClient
 *   2.0 itself, with the launcher's typeface;
 * - MINECRAFT, laid out as vanilla's own options screens are: it fills the
 *   window, a title over a header separator, the scrolling list on vanilla's
 *   list background, ON/OFF buttons and vanilla sliders, and Done in the
 *   footer - all drawn with the game's own sprites, clicks included.
 *
 * A card is the mod's face: its icon, its name, its switch. Clicking the
 * switch toggles it; clicking anywhere else opens the mod's own settings in
 * place. The search box in the header filters the cards of every category at
 * once, so a mod can be found without knowing which page it lives on.
 *
 * Setting rows lay themselves out from the right: the control claims the width
 * it needs, and the label is trimmed to whatever is left. That is what keeps a
 * long name from running out of the panel, whatever the window size.
 */
public class MangoConfigScreen extends CompatScreen {
	private static final int PAD = 10;

	/** The grid: always four cards to a row, scrolling for the rest. */
	private static final int COLS = 4;
	private static final int GAP = 6;
	private static final int CARD_H = 56;

	/** Widths the client look's controls reserve on the right of a row. */
	private static final int SWITCH_W = 22;
	private static final int TRACK_W = 64;
	private static final int VALUE_W = 54;

	/** The Minecraft look's controls: vanilla's 20px buttons. */
	private static final int MC_BUTTON_H = 20;
	private static final int MC_TOGGLE_W = 44;
	private static final int MC_WIDE_W = 130;

	private static final int QUERY_MAX = 24;

	private int left;
	private int top;
	private int panelW;
	private int panelH;

	private int category;
	/** The card whose settings fill the panel; null while the grid shows. */
	private ModEntry detail;
	private final StringBuilder query = new StringBuilder();
	private boolean searchFocused;
	private int scroll;
	private Option.Range draggingRange;
	/** The key row waiting for a press, if any. */
	private Option.Key listeningKey;

	/**
	 * Everything that moves rather than jumps: each key eases toward 1 while
	 * its condition holds and back to 0 when it stops, and the draws read the
	 * eased value. A key seen for the first time starts at its target, so a
	 * freshly opened page does not animate every switch from off.
	 */
	private final Map<Object, Float> anims = new HashMap<>();
	private final long openedAt = System.currentTimeMillis();
	private long lastFrame;
	/** Seconds since the last frame, capped so a hitch cannot teleport things. */
	private float dt;
	/** Where the view is actually drawn; trails {@link #scroll}. */
	private float scrollPos;
	/** Where the rail highlight is actually drawn; trails the category index. */
	private float railPos;
	/** When the current view (category, detail, search) was entered. */
	private long contentSince = openedAt;
	private Object lastView;

	/** One drawn line: a card's on/off switch, or one of its settings. */
	private static final class Row {
		ModEntry entry;
		Option option;
		int height;
		int y;
	}

	private final List<Row> rows = new ArrayList<>();

	public MangoConfigScreen() {
		super(Text.literal(MangoConfig.NAME));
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

	@Override
	protected void init() {
		layout();
	}

	/** Where the panel sits; the look can change between frames, so this runs every frame. */
	private void layout() {
		if (mc()) {
			left = 0;
			top = 0;
			panelW = this.width;
			panelH = this.height;
		} else {
			panelW = Math.min(640, this.width - 16);
			panelH = Math.min(380, this.height - 16);
			left = (this.width - panelW) / 2;
			top = (this.height - panelH) / 2;
		}
	}

	private static boolean mc() {
		return Ui.minecraft();
	}

	private int railW() {
		return mc() ? 112 : 96;
	}

	private int headerH() {
		return mc() ? 33 : 40;
	}

	private int footerH() {
		return mc() ? 33 : 30;
	}

	private int rowH() {
		return mc() ? 24 : 22;
	}

	private int hintRowH() {
		return mc() ? 34 : 31;
	}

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

	/** What the grid shows: every category's matches while searching. */
	private List<ModEntry> gridEntries() {
		if (!searching()) return current().entries;
		List<ModEntry> out = new ArrayList<>();
		String q = query.toString();
		for (Category cat : categories()) {
			for (ModEntry entry : cat.entries) {
				if (entry.matches(q)) out.add(entry);
			}
		}
		return out;
	}

	private boolean gridShowing() {
		return detail == null && (searching() || current().grid());
	}

	/**
	 * Where the rail starts. In the Minecraft look rail and content are one
	 * column, capped and centred, as vanilla's lists are.
	 */
	private int railX() {
		if (!mc()) return left;
		return Math.max(4, (this.width - railW() - contentW()) / 2);
	}

	private int contentX() {
		return railX() + railW();
	}

	private int contentW() {
		if (!mc()) return panelW - railW();
		return Math.min(560, this.width - railW() - 20);
	}

	private int viewTop() {
		return top + headerH();
	}

	private int viewBottom() {
		return top + panelH - footerH();
	}

	private int cardW() {
		return (contentW() - PAD * 2 - GAP * (COLS - 1)) / COLS;
	}

	private int rowRight() {
		return contentX() + contentW() - PAD;
	}

	// --- rows (detail and plain-settings views) ------------------------------

	private void rebuildRows() {
		rows.clear();
		if (detail != null) {
			Row on = new Row();
			on.entry = detail;
			on.height = rowH();
			rows.add(on);
			for (Option option : detail.options) {
				Row row = new Row();
				row.option = option;
				row.height = option.hint.isEmpty() ? rowH() : hintRowH();
				rows.add(row);
			}
		} else if (!gridShowing()) {
			for (Option option : current().options) {
				Row row = new Row();
				row.option = option;
				row.height = option.hint.isEmpty() ? rowH() : hintRowH();
				rows.add(row);
			}
		}

		int y = viewTop() + 6 - Math.round(scrollPos);
		for (Row row : rows) {
			row.y = y;
			y += row.height;
		}
	}

	// --- animation helpers ---------------------------------------------------

	/** Eases `key` toward 1 while active, back toward 0 when not. */
	private float anim(Object key, boolean active, float speed) {
		float target = active ? 1f : 0f;
		Float held = anims.get(key);
		float v = held == null ? target : held;
		if (v != target) {
			v = Math.max(0f, Math.min(1f, v + (active ? 1f : -1f) * dt * speed));
		}
		anims.put(key, v);
		return v;
	}

	/** Ease-out cubic: fast off the mark, settling gently. */
	private static float ease(float t) {
		float u = 1f - Math.max(0f, Math.min(1f, t));
		return 1f - u * u * u;
	}

	private int contentHeight() {
		if (gridShowing()) {
			int count = gridEntries().size();
			int gridRows = (count + COLS - 1) / COLS;
			return gridRows == 0 ? 0 : PAD + gridRows * (CARD_H + GAP) - GAP + PAD;
		}
		int h = 12;
		for (Row row : rows) h += row.height;
		return h;
	}

	private int maxScroll() {
		return Math.max(0, contentHeight() - (viewBottom() - viewTop()));
	}

	// --- control geometry ----------------------------------------------------
	// One place for where each control sits, so drawing and clicking agree.

	private int[] boolRect(int rowY) {
		int right = rowRight();
		return mc() ? new int[]{right - MC_TOGGLE_W, rowY + 2, MC_TOGGLE_W, MC_BUTTON_H}
			: new int[]{right - SWITCH_W, rowY + 5, SWITCH_W, 12};
	}

	private int[] rangeRect(int rowY) {
		int right = rowRight();
		return mc() ? new int[]{right - MC_WIDE_W, rowY + 2, MC_WIDE_W, MC_BUTTON_H}
			: new int[]{right - VALUE_W - TRACK_W, rowY + 5, TRACK_W, 10};
	}

	/** Where a choice or key button may be clicked; the client's is as wide as its text. */
	private int[] valueRect(int rowY) {
		int right = rowRight();
		return mc() ? new int[]{right - MC_WIDE_W, rowY + 2, MC_WIDE_W, MC_BUTTON_H}
			: new int[]{right - 110, rowY + 4, 110, 14};
	}

	private int[] colourRect(int rowY) {
		int right = rowRight();
		return mc() ? new int[]{right - MC_BUTTON_H, rowY + 2, MC_BUTTON_H, MC_BUTTON_H}
			: new int[]{right - 16, rowY + 4, 16, 14};
	}

	private int controlWidth(Option option) {
		if (option instanceof Option.Bool) return mc() ? MC_TOGGLE_W : SWITCH_W;
		if (option instanceof Option.Range) return mc() ? MC_WIDE_W : TRACK_W + VALUE_W;
		if (option instanceof Option.Colour) return mc() ? MC_BUTTON_H : 16;
		return mc() ? MC_WIDE_W : 110;
	}

	// --- rendering -----------------------------------------------------------

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		layout();
		long now = System.currentTimeMillis();
		dt = lastFrame == 0 ? 0f : Math.min(0.1f, (now - lastFrame) / 1000f);
		lastFrame = now;

		// A change of view snaps the scroll and restarts the content slide.
		Object view = List.of(category, detail == null ? "" : detail, searching(), Ui.look());
		if (!view.equals(lastView)) {
			lastView = view;
			contentSince = now;
			scrollPos = scroll;
		}

		rebuildRows();
		scroll = Math.max(0, Math.min(scroll, maxScroll()));
		scrollPos += (scroll - scrollPos) * Math.min(1f, dt * 14f);
		if (Math.abs(scroll - scrollPos) < 0.5f) scrollPos = scroll;
		rebuildRows();

		// Vanilla's screens simply appear; the client's panel grows in from 92%
		// as the scrim fades up.
		float open = mc() ? 1f : ease(Math.min(1f, (now - openedAt) / 200f));
		if (!mc()) {
			int scrimAlpha = (Ui.SCRIM >>> 24) & 0xFF;
			ctx.fill(0, 0, this.width, this.height, Ui.withAlpha(Ui.SCRIM, Math.round(scrimAlpha * open)));
		}

		Compat.push(ctx);
		float grow = 0.92f + 0.08f * open;
		Compat.translate(ctx, this.width / 2f, this.height / 2f);
		Compat.scale(ctx, grow, grow);
		Compat.translate(ctx, -this.width / 2f, -this.height / 2f);

		if (mc()) {
			Ui.listBackground(ctx, 0, viewTop(), this.width, viewBottom() - viewTop());
		} else {
			Ui.window(ctx, left, top, panelW, panelH);
		}

		drawRail(ctx, mouseX, mouseY);
		drawHeader(ctx, mouseX, mouseY);

		// A freshly entered view slides in from the right a touch (client only).
		float in = mc() ? 1f : ease(Math.min(1f, (now - contentSince) / 160f));
		String hover = null;
		int clipRight = mc() ? contentX() + contentW() : left + panelW;
		ctx.enableScissor(contentX(), viewTop(), clipRight, viewBottom());
		Compat.push(ctx);
		Compat.translate(ctx, Math.round((1f - in) * 14f), 0f);
		if (gridShowing()) {
			hover = drawGrid(ctx, mouseX, mouseY);
		} else {
			for (int i = 0; i < rows.size(); i++) {
				Row row = rows.get(i);
				if (row.y + row.height < viewTop() || row.y > viewBottom()) continue;
				// One hairline between two neighbours, as the launcher's settings rows.
				if (i > 0 && !mc()) {
					Ui.rect(ctx, contentX() + PAD, row.y - 1, contentW() - PAD * 2, 1, Ui.LINE_SOFT);
				}
				if (row.entry != null) drawEnabledRow(ctx, row, mouseX, mouseY);
				else drawOptionRow(ctx, row, mouseX, mouseY);
			}
		}
		Compat.pop(ctx);
		ctx.disableScissor();

		drawScrollbar(ctx);
		drawFooter(ctx, mouseX, mouseY, hover);

		Compat.pop(ctx);
		super.render(ctx, mouseX, mouseY, delta);

		// Vanilla explains a button with a tooltip at the mouse.
		if (mc() && hover != null) Ui.tooltip(ctx, this.textRenderer, hover, mouseX, mouseY, this.width, this.height);
	}

	private String trim(String text, int width) {
		return Ui.trim(this.textRenderer, text, width);
	}

	private int width(String text) {
		return Ui.width(this.textRenderer, text);
	}

	private void label(DrawContext ctx, String s, int x, int y, int colour) {
		Ui.text(ctx, this.textRenderer, s, x, y, colour);
	}

	private void centred(DrawContext ctx, String s, int cx, int y, int colour) {
		Ui.centred(ctx, this.textRenderer, s, cx, y, colour);
	}

	// --- header --------------------------------------------------------------

	private int[] searchRect() {
		if (mc()) {
			int w = Math.min(140, this.width / 4);
			return new int[]{this.width - 8 - w, (headerH() - 18) / 2, w, 18};
		}
		int w = Math.min(150, contentW() - PAD * 2);
		return new int[]{left + panelW - PAD - w, top + (headerH() - 16) / 2, w, 16};
	}

	/** The view's name, as shown. */
	private String viewName() {
		if (detail != null) return "← " + detail.name;
		if (searching()) return "Search";
		return current().name;
	}

	private String viewDescription() {
		if (detail != null) return detail.description;
		if (searching()) {
			int count = gridEntries().size();
			return count == 1 ? "1 mod matches." : count + " mods match.";
		}
		return current().description;
	}

	/** Where the view's title sits; in the detail view it is the back button. */
	private int[] titleRect() {
		if (mc()) {
			int w = width(viewName());
			return new int[]{(this.width - w) / 2 - 2, 5, w + 4, 12};
		}
		return new int[]{contentX() + PAD, top + 4, searchRect()[0] - contentX() - PAD * 2, headerH() - 8};
	}

	private void drawHeader(DrawContext ctx, int mouseX, int mouseY) {
		String name = viewName();
		String description = viewDescription();
		boolean backHot = detail != null && inside(mouseX, mouseY, titleRect());

		if (mc()) {
			Ui.headerSeparator(ctx, 0, headerH() - 2, this.width);
			label(ctx, MangoConfig.NAME, 8, 13, Ui.ACCENT);
			// Vanilla's titles: centred, white, the subtitle grey beneath.
			int room = searchRect()[0] - 16 - 2 * Math.max(0, width(MangoConfig.NAME) + 8);
			int maxW = Math.max(60, Math.min(this.width - 2 * (searchRect()[2] + 16), room + 200));
			centred(ctx, trim(name, maxW), this.width / 2, 7, backHot ? Ui.ACCENT_HOVER : 0xFFFFFFFF);
			centred(ctx, trim(description, maxW), this.width / 2, 19, Ui.TEXT_3);
		} else {
			// The rail runs the full height in the launcher; the header only
			// covers the content side.
			Ui.inside(ctx, contentX(), top, contentW(), headerH() - 1, left, top, panelW, panelH, Ui.BAND);
			Ui.separator(ctx, left + railW(), top + headerH() - 1, panelW - railW() - 1);

			Ui.title(ctx, this.textRenderer, MangoConfig.NAME, left + PAD, top + 9, Ui.ACCENT);
			label(ctx, "MangoClient", left + PAD, top + 21, Ui.TEXT_3);

			int[] t = titleRect();
			if (detail != null) {
				label(ctx, trim(name, t[2]), t[0], top + 9, backHot ? Ui.ACCENT_HOVER : Ui.TEXT);
			} else {
				Ui.title(ctx, this.textRenderer, trim(name, t[2]), t[0], top + 9, Ui.TEXT);
			}
			label(ctx, trim(description, t[2]), t[0], top + 21, Ui.TEXT_3);
		}

		drawSearchBox(ctx);
	}

	private void drawSearchBox(DrawContext ctx) {
		int[] r = searchRect();
		Ui.field(ctx, r[0], r[1], r[2], r[3], searchFocused);

		int textX = r[0] + (mc() ? 4 : 5);
		int textY = r[1] + (r[3] - this.textRenderer.fontHeight) / 2 + 1;
		if (query.length() == 0 && !searchFocused) {
			label(ctx, trim("Search mods…", r[2] - 10), textX, textY, mc() ? 0xFF707070 : Ui.TEXT_3);
			return;
		}
		String text = query.toString();
		if (searchFocused && (System.currentTimeMillis() / 500) % 2 == 0) text += "_";
		label(ctx, trim(text, r[2] - 20), textX, textY, mc() ? 0xFFE0E0E0 : Ui.TEXT);
		if (query.length() > 0) {
			label(ctx, "×", r[0] + r[2] - 10, textY, Ui.TEXT_3);
		}
	}

	// --- rail ---------------------------------------------------------------

	/**
	 * Rail entries shrink rather than scroll or spill: there are few enough of
	 * them that they always fit if they are allowed to give up some padding,
	 * and a second scrolling list would be one too many.
	 */
	private int railItemH() {
		int available = viewBottom() - viewTop() - 6;
		return Math.max(12, Math.min(24, available / Math.max(1, categories().size())));
	}

	private int railItemY(int i) {
		return viewTop() + 6 + i * railItemH();
	}

	private void drawRail(DrawContext ctx, int mouseX, int mouseY) {
		List<Category> all = categories();
		int itemH = railItemH();
		int textY = (itemH - this.textRenderer.fontHeight) / 2 + 1;

		if (!mc()) {
			// The launcher's rail: ink-1, a soft line down its right edge.
			Ui.inside(ctx, left, top, railW() - 1, panelH, left, top, panelW, panelH, Ui.BAND);
			Ui.rect(ctx, left + railW() - 1, top + 1, 1, panelH - 2, Ui.LINE_SOFT);

			// One highlight that slides between entries rather than a fill that
			// jumps: the drawn position trails the chosen index.
			railPos += (category - railPos) * Math.min(1f, dt * 16f);
			if (Math.abs(category - railPos) < 0.01f) railPos = category;
			if (!searching()) {
				int hy = viewTop() + 6 + Math.round(railPos * itemH);
				Ui.rect(ctx, left + 1, hy, railW() - 2, itemH, Ui.RAISED_HOVER);
				Ui.rect(ctx, left + 1, hy + 3, 3, itemH - 6, Ui.ACCENT);
			}
		}

		for (int i = 0; i < all.size(); i++) {
			int y = railItemY(i);
			boolean active = i == category && !searching();
			boolean hot = mouseX >= railX() && mouseX < railX() + railW() && mouseY >= y && mouseY < y + itemH;
			String name = all.get(i).name;
			if (mc()) {
				// Each category is a vanilla button; the open one is greyed, as a
				// button for where you already are would be.
				int bh = Math.min(MC_BUTTON_H, itemH - 2);
				Ui.vanillaButton(ctx, railX() + 4, y + (itemH - bh) / 2, railW() - 8, bh, hot && !active, !active);
				centred(ctx, trim(name, railW() - 16), railX() + railW() / 2, y + textY, Ui.buttonText(!active));
			} else {
				float hovered = ease(anim(Map.entry("rail", i), hot && !active, 10f));
				if (hovered > 0f) {
					Ui.rect(ctx, left + 1, y, railW() - 2, itemH,
						Ui.withAlpha(Ui.RAISED_HOVER, Math.round(hovered * 255)));
				}
				// Written as named, not in capitals: Inter set in small caps-lock
				// at this size turns wide and blocky.
				label(ctx, trim(name, railW() - PAD * 2 - 4), left + PAD + 4, y + textY,
					active ? Ui.TEXT : Ui.mix(Ui.TEXT_2, Ui.TEXT, hovered));
			}
		}
	}

	// --- the grid ------------------------------------------------------------

	private int[] cardRect(int index) {
		int w = cardW();
		int col = index % COLS;
		int row = index / COLS;
		int x = contentX() + PAD + col * (w + GAP);
		int y = viewTop() + PAD + row * (CARD_H + GAP) - Math.round(scrollPos);
		return new int[]{x, y, w, CARD_H};
	}

	/** The switch at the bottom of a card, centred: the client's toggle, or an ON/OFF button. */
	private int[] cardSwitchRect(int[] card) {
		if (mc()) return new int[]{card[0] + (card[2] - 36) / 2, card[1] + CARD_H - 17, 36, 13};
		return new int[]{card[0] + (card[2] - 20) / 2, card[1] + CARD_H - 15, 20, 10};
	}

	/** Draws every visible card; returns the hovered card's description. */
	private String drawGrid(DrawContext ctx, int mouseX, int mouseY) {
		List<ModEntry> entries = gridEntries();
		if (entries.isEmpty()) {
			String empty = searching() ? "No mod matches \"" + query + "\"." : "Nothing here yet.";
			label(ctx, trim(empty, contentW() - PAD * 2), contentX() + PAD, viewTop() + PAD + 4, Ui.TEXT_3);
			return null;
		}

		String hover = null;
		boolean inView = mouseY >= viewTop() && mouseY < viewBottom();
		for (int i = 0; i < entries.size(); i++) {
			int[] r = cardRect(i);
			if (r[1] + r[3] < viewTop() || r[1] > viewBottom()) continue;
			ModEntry entry = entries.get(i);
			boolean hot = inView && inside(mouseX, mouseY, r);
			if (hot) hover = entry.description;
			drawCard(ctx, entry, r, hot, mouseX, mouseY);
		}
		return hover;
	}

	private void drawCard(DrawContext ctx, ModEntry entry, int[] r, boolean hot, int mouseX, int mouseY) {
		boolean on = entry.enabled();
		if (mc()) {
			int[] s = cardSwitchRect(r);
			boolean switchHot = hot && inside(mouseX, mouseY, s);
			// A list entry, as in vanilla's world and server lists: a dark sheer
			// plate, and the white selection frame under the cursor.
			Ui.rect(ctx, r[0], r[1], r[2], r[3], hot ? 0xA0000000 : 0x70000000);
			Ui.outline(ctx, r[0], r[1], r[2], r[3], hot ? 0xFFFFFFFF : 0x40FFFFFF);
			if (hot) Ui.outline(ctx, r[0] + 1, r[1] + 1, r[2] - 2, r[3] - 2, 0xFF000000);
			Icons.Icon icon = entry.icon;
			if (icon != null) icon.render(ctx, r[0] + (r[2] - 20) / 2, r[1] + 5, 20, 20, on, hot);
			String name = trim(entry.name, r[2] - 8);
			centred(ctx, name, r[0] + r[2] / 2, r[1] + 26, on ? 0xFFFFFFFF : 0xFFA0A0A0);
			Ui.vanillaButton(ctx, s[0], s[1], s[2], s[3], switchHot, true);
			centred(ctx, on ? "ON" : "OFF", s[0] + s[2] / 2, s[1] + 3, on ? 0xFFFFFFFF : 0xFFA0A0A0);
			return;
		}

		// Hovering lifts the card a pixel; it eases back when the mouse leaves.
		float hovered = ease(anim(Map.entry(entry, "hover"), hot, 9f));
		int y = r[1] - Math.round(hovered);

		Ui.button(ctx, r[0], y, r[2], r[3], hovered, false);

		// The mod's icon on a notched plate.
		int plate = 20;
		int px = r[0] + (r[2] - plate) / 2;
		int py = y + 6;
		Ui.notch(ctx, px, py, plate, plate, 4, on ? Ui.ACCENT_QUIET : Ui.TRACK);
		Icons.Icon icon = entry.icon;
		if (icon != null) {
			icon.render(ctx, px, py, plate, plate, on, hot);
		} else {
			String initial = entry.name.substring(0, 1);
			label(ctx, initial, px + (plate - width(initial)) / 2, py + (plate - this.textRenderer.fontHeight) / 2 + 1,
				on ? Ui.ACCENT : Ui.TEXT_3);
		}

		String name = trim(entry.name, r[2] - 8);
		label(ctx, name, r[0] + (r[2] - width(name)) / 2, y + 30, on ? Ui.TEXT : Ui.TEXT_2);

		int[] s = cardSwitchRect(new int[]{r[0], y, r[2], r[3]});
		drawSwitch(ctx, Map.entry(entry, "switch"), s[0], s[1], s[2], s[3], on);
	}

	// --- rows ---------------------------------------------------------------

	/** The faint highlight behind the row under the mouse (client only; vanilla rows do not light up). */
	private void rowHover(DrawContext ctx, Object key, Row row, int x, int w, int mouseX, int mouseY) {
		if (mc()) return;
		boolean hot = mouseX >= x - 4 && mouseX < x + w + 4
			&& mouseY >= row.y && mouseY < row.y + row.height
			&& mouseY >= viewTop() && mouseY < viewBottom();
		float hovered = ease(anim(Map.entry(key, "row"), hot, 10f));
		if (hovered > 0f) {
			Ui.rect(ctx, x - 4, row.y, w + 8, row.height - 1, Ui.withAlpha(Ui.RAISED_HOVER, Math.round(180 * hovered)));
		}
	}

	private boolean hot(int[] r, int mouseX, int mouseY) {
		return mouseY >= viewTop() && mouseY < viewBottom() && inside(mouseX, mouseY, r);
	}

	/** Vanilla's ON/OFF button. */
	private void drawOnOff(DrawContext ctx, int[] r, boolean on, int mouseX, int mouseY) {
		Ui.vanillaButton(ctx, r[0], r[1], r[2], r[3], hot(r, mouseX, mouseY), true);
		centred(ctx, on ? "ON" : "OFF", r[0] + r[2] / 2, r[1] + (r[3] - 8) / 2, 0xFFFFFFFF);
	}

	/** The first row of a detail view: the mod's own on/off switch. */
	private void drawEnabledRow(DrawContext ctx, Row row, int mouseX, int mouseY) {
		int x = contentX() + PAD;
		int w = contentW() - PAD * 2;
		rowHover(ctx, row.entry, row, x, w, mouseX, mouseY);
		label(ctx, "Enabled", x, row.y + (mc() ? 8 : 7), Ui.TEXT);
		int[] b = boolRect(row.y);
		if (mc()) drawOnOff(ctx, b, row.entry.enabled(), mouseX, mouseY);
		else drawSwitch(ctx, Map.entry(row.entry, "switch"), b[0], b[1], b[2], b[3], row.entry.enabled());
	}

	private void drawOptionRow(DrawContext ctx, Row row, int mouseX, int mouseY) {
		Option option = row.option;
		int x = contentX() + PAD;
		int w = contentW() - PAD * 2;
		int ty = row.y + (mc() ? 8 : 7);

		rowHover(ctx, option, row, x, w, mouseX, mouseY);

		int controlW = controlWidth(option);
		int labelW = w - controlW - 10;
		label(ctx, trim(option.label, labelW), x, mc() && !option.hint.isEmpty() ? row.y + 4 : ty,
			mc() ? 0xFFFFFFFF : Ui.TEXT_2);
		if (!option.hint.isEmpty()) {
			int hy = mc() ? row.y + 15 : ty + 10;
			label(ctx, trim(option.hint, mc() ? labelW : w), x, hy, Ui.TEXT_3);
		}

		int right = rowRight();
		if (option instanceof Option.Bool b) {
			int[] r = boolRect(row.y);
			if (mc()) drawOnOff(ctx, r, b.get(), mouseX, mouseY);
			else drawSwitch(ctx, Map.entry(b, "switch"), r[0], r[1], r[2], r[3], b.get());
		} else if (option instanceof Option.Range rg) {
			int[] r = rangeRect(row.y);
			boolean hot = draggingRange == rg || hot(new int[]{r[0] - 4, r[1], r[2] + 8, r[3]}, mouseX, mouseY);
			if (mc()) {
				Ui.vanillaSlider(ctx, this.textRenderer, r[0], r[1], r[2], r[3], (float) rg.fraction(), hot, rg.display());
			} else {
				String value = rg.display();
				label(ctx, value, right - width(value), ty, Ui.TEXT_3);
				Ui.slider(ctx, r[0], r[1], r[2], r[3], (float) rg.fraction(), hot);
			}
		} else if (option instanceof Option.Colour c) {
			int[] r = colourRect(row.y);
			int swatch = 0xFF000000 | (c.value & 0x00FFFFFF);
			if (mc()) {
				Ui.vanillaButton(ctx, r[0], r[1], r[2], r[3], hot(r, mouseX, mouseY), true);
				Ui.rect(ctx, r[0] + 4, r[1] + 4, r[2] - 8, r[3] - 8, 0xFF000000);
				Ui.rect(ctx, r[0] + 5, r[1] + 5, r[2] - 10, r[3] - 10, swatch);
			} else {
				Ui.rect(ctx, r[0], r[1], r[2], r[3], Ui.LINE);
				Ui.rect(ctx, r[0] + 1, r[1] + 1, r[2] - 2, r[3] - 2, swatch);
			}
		} else if (option instanceof Option.Choice ch) {
			drawValueButton(ctx, ch.value(), row.y, mouseX, mouseY, false);
		} else if (option instanceof Option.Key k) {
			drawValueButton(ctx, k.display(), row.y, mouseX, mouseY, k.listening);
		} else if (option instanceof Option.Readout ro) {
			String value = trim(ro.value.get(), controlW);
			label(ctx, value, right - width(value), ty, Ui.TEXT_3);
		}
	}

	/** A choice or a key binding: a button that reads its value. */
	private void drawValueButton(DrawContext ctx, String value, int rowY, int mouseX, int mouseY, boolean listening) {
		int[] area = valueRect(rowY);
		boolean hot = hot(area, mouseX, mouseY);
		if (mc()) {
			Ui.vanillaButton(ctx, area[0], area[1], area[2], area[3], hot || listening, true);
			// Vanilla marks a key being rebound with > < around it, in yellow.
			String shown = listening ? "> " + value + " <" : value;
			centred(ctx, trim(shown, area[2] - 8), area[0] + area[2] / 2, area[1] + 6,
				listening ? 0xFFFFFF55 : 0xFFFFFFFF);
			return;
		}
		String shown = trim(value, area[2] - 12);
		int w = width(shown) + 12;
		int x = area[0] + area[2] - w;
		int y = area[1];
		int h = area[3];
		Ui.rect(ctx, x, y, w, h, hot || listening ? Ui.RAISED_HOVER : Ui.RAISED);
		Ui.outline(ctx, x, y, w, h, listening ? Ui.ACCENT : hot ? Ui.TEXT_3 : Ui.LINE);
		label(ctx, shown, x + 6, y + 3, listening ? Ui.ACCENT_HOVER : Ui.ACCENT);
	}

	/** The knob glides between its ends; the track cross-fades behind it. */
	private void drawSwitch(DrawContext ctx, Object key, int x, int y, int w, int h, boolean on) {
		float p = ease(anim(key, on, 12f));
		Ui.toggle(ctx, x, y, w, h, p);
	}

	private void drawScrollbar(DrawContext ctx) {
		int max = maxScroll();
		if (max <= 0) return;
		int viewH = viewBottom() - viewTop();
		int barH = Math.max(20, Math.round(viewH * (viewH / (float) contentHeight())));
		int barY = viewTop() + Math.round((viewH - barH) * Math.max(0f, Math.min(1f, scrollPos / max)));
		int x = mc() ? contentX() + contentW() + 4 : left + panelW - 6;
		Ui.scrollbar(ctx, x, viewTop(), viewBottom(), barY, barH);
	}

	// --- footer -------------------------------------------------------------

	private static final String[] LOOKS = {"Client", "Minecraft"};

	/** Vanilla's footer row: Look, Arrange HUD, Done - centred, 20px tall. */
	private int[][] mcFooterButtons() {
		int w = Math.min(120, (this.width - 16 - 8) / 3);
		int total = w * 3 + 8;
		int x = (this.width - total) / 2;
		int y = this.height - footerH() + 7;
		return new int[][]{{x, y, w, MC_BUTTON_H}, {x + w + 4, y, w, MC_BUTTON_H}, {x + 2 * (w + 4), y, w, MC_BUTTON_H}};
	}

	private int[] editorRect() {
		if (mc()) return mcFooterButtons()[1];
		return new int[]{left + panelW - 128, top + panelH - 24, 116, 18};
	}

	/** The client's Client | Minecraft switch, left of Arrange HUD; in Minecraft a plain button. */
	private int[] lookRect() {
		if (mc()) return mcFooterButtons()[0];
		int w = Ui.segmentsWidth(this.textRenderer, LOOKS);
		int[] e = editorRect();
		return new int[]{e[0] - 8 - w, e[1], w, e[3]};
	}

	private int[] doneRect() {
		return mcFooterButtons()[2];
	}

	/** Which look a click on the look control asks for, or null. */
	private Ui.Look lookAt(double mx, double my) {
		int[] r = lookRect();
		if (!inside(mx, my, r)) return null;
		if (mc()) return Ui.Look.CLIENT;
		int x = r[0];
		for (int i = 0; i < LOOKS.length; i++) {
			int w = Ui.segmentWidth(this.textRenderer, LOOKS[i]);
			if (mx < x + w) return i == 1 ? Ui.Look.MINECRAFT : Ui.Look.CLIENT;
			x += w - 1;
		}
		return Ui.Look.MINECRAFT;
	}

	private void drawFooter(DrawContext ctx, int mouseX, int mouseY, String hover) {
		if (mc()) {
			Ui.footerSeparator(ctx, 0, viewBottom(), this.width);
			int[][] b = mcFooterButtons();
			String[] labels = {"Look: Minecraft", "Arrange HUD", detail != null ? "Back" : "Done"};
			for (int i = 0; i < 3; i++) {
				boolean hot = inside(mouseX, mouseY, b[i]);
				Ui.vanillaButton(ctx, b[i][0], b[i][1], b[i][2], b[i][3], hot, true);
				centred(ctx, trim(labels[i], b[i][2] - 8), b[i][0] + b[i][2] / 2, b[i][1] + 6, 0xFFFFFFFF);
			}
			return;
		}

		int fy = top + panelH - footerH();
		Ui.inside(ctx, contentX(), fy, contentW(), footerH(), left, top, panelW, panelH, Ui.BAND);
		Ui.separator(ctx, contentX(), fy, contentW() - 1);

		int[] look = lookRect();
		int noteX = contentX() + PAD;
		String note = hover != null ? hover : "Look  ·  L to switch";
		label(ctx, trim(note, look[0] - noteX - PAD), noteX, top + panelH - 19, Ui.TEXT_3);

		int hoveredSegment = -1;
		Ui.Look at = lookAt(mouseX, mouseY);
		if (at != null) hoveredSegment = at == Ui.Look.MINECRAFT ? 1 : 0;
		Ui.segments(ctx, this.textRenderer, look[0], look[1], look[3], LOOKS, 0, hoveredSegment);

		int[] r = editorRect();
		boolean hot = inside(mouseX, mouseY, r);
		float hovered = ease(anim("editorButton", hot, 10f));
		int by = r[1] - Math.round(hovered);
		Ui.accentButton(ctx, r[0], by, r[2], r[3], hovered);

		String label = "Arrange HUD";
		int iconW = 9;
		int textW = width(label);
		int cx = r[0] + (r[2] - textW - iconW - 5) / 2;
		int cy = by + r[3] / 2;
		int fg = Ui.onAccent(hovered);
		// A little move cross drawn from fills, so no font has to carry it.
		Ui.rect(ctx, cx, cy - 1, iconW, 2, fg);
		Ui.rect(ctx, cx + iconW / 2 - 1, cy - iconW / 2, 2, iconW + 1, fg);
		label(ctx, label, cx + iconW + 5, by + 5, fg);
	}

	// --- input --------------------------------------------------------------

	private static boolean inside(double mx, double my, int[] r) {
		return mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + r[3];
	}

	/** Vanilla's buttons click; the client's are silent, like the launcher. */
	private boolean clicked() {
		if (mc()) Compat.clickSound(MinecraftClient.getInstance());
		return true;
	}

	@Override
	protected boolean onMouseDown(double mx, double my) {
		layout();

		// A click anywhere gives up on a key that was being listened for; the
		// row itself starts listening again below if that is what was clicked.
		stopListening();

		int[] search = searchRect();
		if (inside(mx, my, search)) {
			if (query.length() > 0 && mx >= search[0] + search[2] - 14) {
				query.setLength(0);
				scroll = 0;
			}
			searchFocused = true;
			return true;
		}
		searchFocused = false;

		Ui.Look look = lookAt(mx, my);
		if (look != null) {
			if (mc()) clicked();
			Ui.set(look);
			return true;
		}

		if (inside(mx, my, editorRect())) {
			clicked();
			MinecraftClient.getInstance().setScreen(new HudEditorScreen(this));
			return true;
		}

		if (mc() && inside(mx, my, doneRect())) {
			clicked();
			if (detail != null) closeDetail();
			else this.close();
			return true;
		}

		if (detail != null && inside(mx, my, titleRect())) {
			closeDetail();
			return clicked();
		}

		List<Category> all = categories();
		if (mx >= railX() && mx < railX() + railW() && my >= viewTop() && my < viewBottom()) {
			int itemH = railItemH();
			for (int i = 0; i < all.size(); i++) {
				int y = railItemY(i);
				if (my >= y && my < y + itemH) {
					boolean already = i == category && detail == null && !searching();
					category = i;
					detail = null;
					query.setLength(0);
					scroll = 0;
					return already || clicked();
				}
			}
		}

		if (my < viewTop() || my > viewBottom() || mx < contentX()) {
			return false;
		}

		if (gridShowing()) {
			return clickGrid(mx, my);
		}

		rebuildRows();
		for (Row row : rows) {
			if (my < row.y || my >= row.y + row.height) continue;
			if (row.entry != null) {
				int[] b = boolRect(row.y);
				if (mx >= b[0] - 6) {
					row.entry.toggle();
					clicked();
				}
				return true;
			}
			return clickOption(row, mx, my);
		}
		return false;
	}

	private boolean clickGrid(double mx, double my) {
		List<ModEntry> entries = gridEntries();
		for (int i = 0; i < entries.size(); i++) {
			int[] r = cardRect(i);
			if (!inside(mx, my, r)) continue;
			ModEntry entry = entries.get(i);
			if (inside(mx, my, grow(cardSwitchRect(r), 3))) {
				entry.toggle();
			} else {
				detail = entry;
				scroll = 0;
			}
			return clicked();
		}
		return true;
	}

	/** A slightly larger target than the switch is drawn: it is small. */
	private static int[] grow(int[] r, int by) {
		return new int[]{r[0] - by, r[1] - by, r[2] + by * 2, r[3] + by * 2};
	}

	private void closeDetail() {
		detail = null;
		scroll = 0;
	}

	private boolean clickOption(Row row, double mx, double my) {
		Option option = row.option;

		if (option instanceof Option.Bool b) {
			if (mx >= boolRect(row.y)[0] - 6) {
				b.toggle();
				MangoConfig.save();
				clicked();
			}
			return true;
		}
		if (option instanceof Option.Range r) {
			int[] t = rangeRect(row.y);
			if (mx >= t[0] - 4 && mx <= t[0] + t[2] + 4) {
				draggingRange = r;
				r.setFraction(sliderFraction(t, mx));
			}
			return true;
		}
		if (option instanceof Option.Colour c) {
			if (mx >= colourRect(row.y)[0] - 4) {
				c.value = nextSwatch(c.value);
				MangoConfig.save();
				clicked();
			}
			return true;
		}
		if (option instanceof Option.Choice ch) {
			if (mx >= valueRect(row.y)[0]) {
				ch.next();
				MangoConfig.save();
				clicked();
			}
			return true;
		}
		if (option instanceof Option.Key k) {
			if (mx >= valueRect(row.y)[0]) {
				startListening(k);
				clicked();
			}
			return true;
		}
		return true;
	}

	/** Where along a slider the mouse is; vanilla's handle is 8px wide, so its travel is too. */
	private double sliderFraction(int[] track, double mx) {
		if (mc()) return (mx - track[0] - 4) / (double) (track[2] - 8);
		return (mx - track[0]) / (double) track[2];
	}

	private void startListening(Option.Key key) {
		stopListening();
		listeningKey = key;
		key.listening = true;
	}

	private void stopListening() {
		if (listeningKey != null) listeningKey.listening = false;
		listeningKey = null;
	}

	/** Colours cycle the palette; alpha is kept so background plates stay sheer. */
	private static int nextSwatch(int current) {
		int alpha = (current >>> 24) & 0xFF;
		int rgb = current & 0x00FFFFFF;
		for (int i = 0; i < Theme.SWATCHES.length; i++) {
			if ((Theme.SWATCHES[i] & 0x00FFFFFF) == rgb) {
				return (alpha << 24) | (Theme.SWATCHES[(i + 1) % Theme.SWATCHES.length] & 0x00FFFFFF);
			}
		}
		return (alpha << 24) | (Theme.SWATCHES[0] & 0x00FFFFFF);
	}

	@Override
	protected boolean onMouseDrag(double mx, double my, double dx, double dy) {
		if (draggingRange != null) {
			draggingRange.setFraction(sliderFraction(rangeRect(0), mx));
			return true;
		}
		return false;
	}

	@Override
	protected boolean onMouseUp(double mx, double my) {
		if (draggingRange != null) {
			draggingRange = null;
			MangoConfig.save();
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
		if (mouseX >= contentX() && mouseY >= viewTop() && mouseY <= viewBottom()) {
			scroll = Math.max(0, Math.min(maxScroll(), scroll - (int) Math.round(vertical * 18)));
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
	}

	@Override
	protected boolean onCharTyped(char chr) {
		if (searchFocused && query.length() < QUERY_MAX) {
			query.append(chr);
			detail = null;
			scroll = 0;
			return true;
		}
		return false;
	}

	@Override
	protected boolean onKeyDown(int key) {
		if (searchFocused) {
			switch (key) {
				case GLFW.GLFW_KEY_BACKSPACE -> {
					if (query.length() > 0) query.setLength(query.length() - 1);
					scroll = 0;
				}
				case GLFW.GLFW_KEY_ESCAPE -> {
					query.setLength(0);
					searchFocused = false;
					scroll = 0;
				}
				case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> searchFocused = false;
				default -> {
				}
			}
			// Swallow everything while typing, or "e" would close the screen.
			return true;
		}
		if (listeningKey != null) {
			// Escape backs out of rebinding rather than closing the screen,
			// which is the one press nobody means as a binding.
			if (key != GLFW.GLFW_KEY_ESCAPE) {
				listeningKey.value = key;
				MangoConfig.save();
			}
			stopListening();
			return true;
		}
		if (key == GLFW.GLFW_KEY_L) {
			Ui.toggle();
			return true;
		}
		if (key == GLFW.GLFW_KEY_ESCAPE) {
			// Escape peels back one layer at a time: settings, then the screen.
			if (detail != null) {
				closeDetail();
				return true;
			}
			this.close();
			return true;
		}
		return false;
	}

	@Override
	public void close() {
		stopListening();
		MangoConfig.save();
		// Half these rows write straight into Minecraft's options; make them stick.
		GameSettings.persist();
		super.close();
	}
}
