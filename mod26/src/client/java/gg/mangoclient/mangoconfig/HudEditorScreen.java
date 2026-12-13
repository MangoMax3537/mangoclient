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
 * module offers a small settings button straight into its options, and the
 * scroll wheel resizes it on the spot.
 */
public class HudEditorScreen extends UiScreen {
	/** How close to an edge, in pixels, before it sticks. */
	private static final int SNAP = 6;
	/** The settings button hovering over a module's corner. */
	private static final int GEAR = 12;

	private final Screen parent;

	private HudModule dragging;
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
			if (inside(mx, my, b) || inside(mx, my, gearRect(b))) return module;
		}
		return null;
	}

	/** Above the frame's right corner, or below it when there is no room. */
	private int[] gearRect(int[] b) {
		int x = Math.max(2, Math.min(this.width - GEAR - 2, b[0] + b[2] - GEAR));
		int y = b[1] - GEAR - 2;
		if (y < 2) y = b[1] + b[3] + 2;
		return new int[]{x, y, GEAR, GEAR};
	}

	private static boolean inside(double mx, double my, int[] r) {
		return mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + r[3];
	}

	/** Which centre lines the module being dragged is sitting on, for the guides. */
	private boolean snappedX;
	private boolean snappedY;

	private float[] doneRect() {
		return new float[]{this.width / 2f + 4, this.height - 30, 70, 20};
	}

	private float[] settingsRect() {
		return new float[]{this.width / 2f - 74, this.height - 30, 70, 20};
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

		HudModule hover = dragging != null ? dragging : hovered(mc, mouseX, mouseY);
		for (HudModule module : MangoConfig.modules()) {
			if (!module.enabled) continue;
			int[] b = MangoConfig.bounds(mc, module);
			boolean hot = module == hover;
			float h = Ui.ease(anim(module, hot, 10f));
			Ui.round(ctx, b[0] - 1, b[1] - 1, b[2] + 2, b[3] + 2, 3, Ui.withAlpha(Ui.ACCENT, Math.round(0x10 + 0x18 * h)));
			Ui.roundBorder(ctx, b[0] - 1, b[1] - 1, b[2] + 2, b[3] + 2, 3, 0.5f + 0.5f * h,
				Ui.withAlpha(Ui.ACCENT, Math.round(0x80 + 0x7F * h)));
			if (hot && dragging == null) drawGear(ctx, gearRect(b), mouseX, mouseY);
		}

		// The bar at the bottom: what to do, and the two ways out.
		String hint = hover != null
			? hover.name + "  ·  " + hover.scale.value + "%  ·  Scroll to resize"
			: "Drag to move  ·  Scroll to resize  ·  Esc when done";
		int w = Ui.width(this.font, hint);
		float hx = (this.width - w) / 2f;
		Ui.plate(ctx, hx - 9, this.height - 56, w + 18, 18);
		Ui.text(ctx, this.font, hint, Math.round(hx), this.height - 51, Ui.TEXT_2);

		float[] s = settingsRect();
		boolean sHot = inside(mouseX, mouseY, s);
		Ui.button(ctx, s[0], s[1], s[2], s[3], Ui.ease(anim("settings", sHot, 10f)));
		Ui.centred(ctx, this.font, "Settings", Math.round(s[0] + s[2] / 2f), Math.round(s[1] + 6), Ui.TEXT, Ui.Weight.SEMIBOLD);
		float[] d = doneRect();
		boolean dHot = inside(mouseX, mouseY, d);
		Ui.accentButton(ctx, d[0], d[1], d[2], d[3], Ui.ease(anim("done", dHot, 10f)));
		Ui.centred(ctx, this.font, "Done", Math.round(d[0] + d[2] / 2f), Math.round(d[1] + 6), Ui.ON_ACCENT, Ui.Weight.SEMIBOLD);
	}

	private void drawGear(GuiGraphicsExtractor ctx, int[] r, int mouseX, int mouseY) {
		boolean hot = inside(mouseX, mouseY, r[0], r[1], r[2], r[3]);
		Ui.round(ctx, r[0] - 2, r[1] - 2, r[2] + 4, r[3] + 4, 4, hot ? Ui.ACCENT : 0xF0202228);
		Ui.icon(ctx, "gear", r[0] + 1, r[1] + 1, r[2] - 2, hot ? Ui.ON_ACCENT : Ui.TEXT);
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
			Mc.setScreen(mc, new MangoConfigScreen());
			return true;
		}

		// The gear outranks a drag: it may hang over a neighbouring module.
		HudModule hover = hovered(mc, mx, my);
		if (hover != null && inside(mx, my, gearRect(MangoConfig.bounds(mc, hover)))) {
			MangoConfig.save();
			Mc.setScreen(mc, new MangoConfigScreen(hover));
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
