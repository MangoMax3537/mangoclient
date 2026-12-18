package gg.mangoclient.mangoconfig;

import com.mojang.blaze3d.platform.InputConstants;
import gg.mangoclient.mangoconfig.compat.Mc;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Drag the HUD into place.
 *
 * Every enabled module is drawn where it really sits, with a frame around it,
 * so what is arranged here is exactly what shows up in game. Edges snap, since
 * hand-aligning a corner by pixel is nobody's idea of a good time. Hovering a
 * module offers a small settings button straight into its options; its corner
 * handle (or the scroll wheel) resizes it on the spot.
 */
public class HudEditorScreen extends UiScreen {
	/** How close to an edge, in pixels, before it sticks. */
	private static final int SNAP = 6;
	/** The settings button in a module's top right corner: small, as the handle opposite it. */
	private static final int GEAR = 8;

	private final Screen parent;

	private HudModule dragging;
	/** The module being resized by its corner handle, with its size and width when the drag began. */
	private HudModule resizing;
	private int startScale;
	private int startW;
	/** The corner handle's size. */
	private static final int HANDLE = 6;
	private int grabX;
	private int grabY;

	public HudEditorScreen(Screen parent) {
		super(Component.literal("Arrange HUD"));
		this.parent = parent;
	}

	/** The module under the mouse; the one drawn last wins, as when dragging. */
	private HudModule hovered(Minecraft mc, double mx, double my) {
		List<HudModule> all = MangoConfig.modules();
		for (int i = all.size() - 1; i >= 0; i--) {
			HudModule module = all.get(i);
			if (!module.enabled) continue;
			int[] b = MangoConfig.bounds(mc, module);
			if (inside(mx, my, b) || inside(mx, my, gearRect(b)) || inside(mx, my, handleRect(b))) return module;
		}
		return null;
	}

	/** Inside the frame's top right corner; above it (below at the screen's top) when the module is too small to hold it. */
	private int[] gearRect(int[] b) {
		boolean fits = b[2] >= GEAR * 2 + 6 && b[3] >= GEAR + 6;
		int x = fits ? b[0] + b[2] - GEAR - 2 : b[0] + b[2] - GEAR;
		int y = fits ? b[1] + 2 : b[1] - GEAR - 3;
		if (y < 2) y = b[1] + b[3] + 3;
		x = Math.max(2, Math.min(this.width - GEAR - 2, x));
		return new int[]{x, y, GEAR, GEAR};
	}

	/** The resize handle on the frame's bottom right corner. */
	private static int[] handleRect(int[] b) {
		return new int[]{b[0] + b[2] - HANDLE / 2, b[1] + b[3] - HANDLE / 2, HANDLE, HANDLE};
	}

	private static boolean inside(double mx, double my, int[] r) {
		return mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + r[3];
	}

	/** Which centre lines the module being dragged is sitting on, for the guides. */
	private boolean snappedX;
	private boolean snappedY;

	private float[] doneRect() {
		return new float[]{this.width / 2f + 3, this.height - 24, 48, 15};
	}

	private float[] settingsRect() {
		return new float[]{this.width / 2f - 51, this.height - 24, 48, 15};
	}

	@Override
	protected void extractScreen(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
		// Vanilla's background first, so nothing it draws lands on top of the HUD.
		super.extractScreen(ctx, mouseX, mouseY, delta);
		tickFrame();
		Minecraft mc = Minecraft.getInstance();
		Ui.rect(ctx, 0, 0, this.width, this.height, 0x40000000);

		// A faint grid, so there is something to line things up against.
		for (int gx = 0; gx < this.width; gx += 20) Ui.vline(ctx, gx, 0, this.height, 0x0AFFFFFF);
		for (int gy = 0; gy < this.height; gy += 20) Ui.hline(ctx, 0, gy, this.width, 0x0AFFFFFF);
		if (dragging != null && snappedX) Ui.vline(ctx, this.width / 2f, 0, this.height, Ui.withAlpha(Ui.ACCENT, 0xB0));
		if (dragging != null && snappedY) Ui.hline(ctx, 0, this.height / 2f, this.width, Ui.withAlpha(Ui.ACCENT, 0xB0));

		MangoConfig.renderModules(ctx, mc, true);

		HudModule hover = resizing != null ? resizing : dragging != null ? dragging : hovered(mc, mouseX, mouseY);
		for (HudModule module : MangoConfig.modules()) {
			if (!module.enabled) continue;
			int[] b = MangoConfig.bounds(mc, module);
			boolean hot = module == hover;
			float h = Ui.ease(anim(module, hot, 10f));
			Ui.round(ctx, b[0] - 1, b[1] - 1, b[2] + 2, b[3] + 2, 3, Ui.withAlpha(Ui.ACCENT, Math.round(0x10 + 0x18 * h)));
			Ui.roundBorder(ctx, b[0] - 1, b[1] - 1, b[2] + 2, b[3] + 2, 3, 0.5f + 0.5f * h,
				Ui.withAlpha(Ui.ACCENT, Math.round(0x80 + 0x7F * h)));
			if (hot && dragging == null && resizing == null) drawGear(ctx, gearRect(b), mouseX, mouseY);
			if (hot) {
				// the corner handle: drag it to resize
				int[] r = handleRect(b);
				boolean onHandle = resizing == module || inside(mouseX, mouseY, r);
				Ui.rect(ctx, r[0], r[1], r[2], r[3], onHandle ? Ui.ACCENT : Ui.withAlpha(Ui.ACCENT, 0xC0));
			}
		}

		// The bar at the bottom: what to do, and the two ways out. Minecraft's font and small, the buttons the see-through grey of the
		// rest of the client (the title screen's), Done in the accent.
		String hint = hover != null
			? hover.name + "  ·  " + hover.scale.value + "%  ·  Drag the bottom right corner to resize"
			: "Drag to move  ·  Bottom right corner to resize  ·  Esc when done";
		int w = this.font.width(hint);
		float hx = (this.width - w) / 2f;
		Ui.round(ctx, hx - 6, this.height - 42, w + 12, 13, 0f, 0x8C16181C);
		Ui.roundBorder(ctx, hx - 6, this.height - 42, w + 12, 13, 0f, 0.5f, 0x1AFFFFFF);
		ctx.text(this.font, Component.literal(hint), Math.round(hx), this.height - 39, Ui.TEXT_2, false);

		float[] s = settingsRect();
		boolean sHot = inside(mouseX, mouseY, s);
		float sh = Ui.ease(anim("settings", sHot, 10f));
		Ui.round(ctx, s[0], s[1], s[2], s[3], 0f, Ui.mix(0x8C16181C, 0xB8262A31, sh));
		Ui.roundBorder(ctx, s[0], s[1], s[2], s[3], 0f, 0.5f, 0x1AFFFFFF);
		ctx.text(this.font, Component.literal("Settings"), Math.round(s[0] + (s[2] - this.font.width("Settings")) / 2f), Math.round(s[1] + 4), Ui.TEXT, false);
		float[] d = doneRect();
		boolean dHot = inside(mouseX, mouseY, d);
		Ui.accentButton(ctx, d[0], d[1], d[2], d[3], Ui.ease(anim("done", dHot, 10f)));
		ctx.text(this.font, Component.literal("Done"), Math.round(d[0] + (d[2] - this.font.width("Done")) / 2f), Math.round(d[1] + 4), Ui.ON_ACCENT, false);
	}

	private void drawGear(GuiGraphicsExtractor ctx, int[] r, int mouseX, int mouseY) {
		// see-through like the rest of the client's buttons, the accent under the cursor
		boolean hot = inside(mouseX, mouseY, r[0], r[1], r[2], r[3]);
		Ui.round(ctx, r[0] - 1, r[1] - 1, r[2] + 2, r[3] + 2, 0f, hot ? Ui.ACCENT : 0x8C16181C);
		Ui.roundBorder(ctx, r[0] - 1, r[1] - 1, r[2] + 2, r[3] + 2, 0f, 0.5f, hot ? Ui.ACCENT : 0x1AFFFFFF);
		Ui.icon(ctx, "gear", r[0], r[1], r[2], hot ? Ui.ON_ACCENT : Ui.TEXT);
	}

	@Override
	protected boolean onMouseDown(double mx, double my) {
		Minecraft mc = Minecraft.getInstance();

		if (inside(mx, my, doneRect())) {
			Ui.click();
			this.onClose();
			return true;
		}
		if (inside(mx, my, settingsRect())) {
			Ui.click();
			MangoConfig.save();
			Mc.setScreen(mc, WebMenuScreen.open());
			return true;
		}

		// The gear outranks a drag: it may hang over a neighbouring module.
		HudModule hover = hovered(mc, mx, my);
		if (hover != null && inside(mx, my, gearRect(MangoConfig.bounds(mc, hover)))) {
			MangoConfig.save();
			Mc.setScreen(mc, WebMenuScreen.open(this));
			return true;
		}

		if (hover != null && inside(mx, my, handleRect(MangoConfig.bounds(mc, hover)))) {
			int[] b = MangoConfig.bounds(mc, hover);
			resizing = hover;
			startScale = hover.scale.value;
			startW = Math.max(1, b[2]);
			return true;
		}

		if (hover != null && inside(mx, my, MangoConfig.bounds(mc, hover))) {
			int[] b = MangoConfig.bounds(mc, hover);
			dragging = hover;
			grabX = (int) mx - b[0];
			grabY = (int) my - b[1];
			return true;
		}
		return false;
	}

	@Override
	protected boolean onMouseDrag(double mx, double my, double dx, double dy) {
		if (resizing != null) {
			// the width follows the mouse from the frame's left edge; the size in 5 % steps, as the wheel does
			int[] b = MangoConfig.bounds(Minecraft.getInstance(), resizing);
			float wanted = Math.max(4f, (float) mx - b[0]);
			int value = Math.round(startScale * wanted / startW / 5f) * 5;
			resizing.scale.set(value);
			return true;
		}
		if (dragging == null) return false;

		Minecraft mc = Minecraft.getInstance();
		int[] b = MangoConfig.bounds(mc, dragging);
		int screenW = mc.getWindow().getGuiScaledWidth();
		int screenH = mc.getWindow().getGuiScaledHeight();

		int px = (int) mx - grabX;
		int py = (int) my - grabY;

		px = snap(px, b[2], screenW);
		py = snap(py, b[3], screenH);
		snappedX = px == (screenW - b[2]) / 2;
		snappedY = py == (screenH - b[3]) / 2;

		dragging.x = clamp01(px / (float) screenW);
		dragging.y = clamp01(py / (float) screenH);
		return true;
	}

	/** The wheel resizes whatever is under the mouse, 5% a notch. */
	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
		HudModule hover = dragging != null ? dragging
			: hovered(Minecraft.getInstance(), mouseX, mouseY);
		if (hover == null) return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
		hover.scale.set(hover.scale.value + (vertical > 0 ? 5 : -5));
		return true;
	}

	/** Stick to either edge, or to the middle, when close enough. */
	private static int snap(int pos, int size, int screen) {
		if (Math.abs(pos) <= SNAP) return 0;
		if (Math.abs(pos + size - screen) <= SNAP) return screen - size;
		int centre = (screen - size) / 2;
		if (Math.abs(pos - centre) <= SNAP) return centre;
		return Math.max(0, Math.min(screen - size, pos));
	}

	private static float clamp01(float v) {
		return Math.max(0f, Math.min(1f, v));
	}

	@Override
	protected boolean onMouseUp(double mx, double my) {
		if (resizing != null) {
			resizing = null;
			MangoConfig.save();
			return true;
		}
		if (dragging != null) {
			dragging = null;
			MangoConfig.save();
			return true;
		}
		return false;
	}

	@Override
	protected boolean onKeyDown(int key) {
		if (key == InputConstants.KEY_ESCAPE) {
			this.onClose();
			return true;
		}
		return false;
	}

	@Override
	public void onClose() {
		MangoConfig.save();
		Mc.setScreen(Minecraft.getInstance(), parent);
	}
}
