package gg.mangoclient.mangoconfig;

import gg.mangoclient.mangoconfig.compat.CompatScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * Drag the HUD into place.
 *
 * Every enabled module is drawn where it really sits, with a frame around it,
 * so what is arranged here is exactly what shows up in game. Edges snap, since
 * hand-aligning a corner by pixel is nobody's idea of a good time. Hovering a
 * module offers a small settings button straight into its options, and the
 * scroll wheel resizes it on the spot.
 */
public class HudEditorScreen extends CompatScreen {
	/** How close to an edge, in pixels, before it sticks. */
	private static final int SNAP = 6;
	/** The settings button hovering over a module's corner. */
	private static final int GEAR = 12;

	private final Screen parent;

	private HudModule dragging;
	private int grabX;
	private int grabY;

	public HudEditorScreen(Screen parent) {
		super(Text.literal("Arrange HUD"));
		this.parent = parent;
	}

	/** The module under the mouse; the one drawn last wins, as when dragging. */
	private HudModule hovered(MinecraftClient mc, double mx, double my) {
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

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		MinecraftClient mc = MinecraftClient.getInstance();
		ctx.fill(0, 0, this.width, this.height, Ui.withAlpha(Ui.SCRIM, 0x66));

		MangoConfig.renderModules(ctx, mc, true);

		HudModule hover = dragging != null ? dragging : hovered(mc, mouseX, mouseY);
		for (HudModule module : MangoConfig.modules()) {
			if (!module.enabled) continue;
			int[] b = MangoConfig.bounds(mc, module);
			boolean hot = module == hover;
			outline(ctx, b[0], b[1], b[2], b[3], hot ? (Ui.minecraft() ? 0xFFFFFFFF : Ui.ACCENT_HOVER) : Ui.ACCENT);
			if (hot && dragging == null) drawGear(ctx, gearRect(b), mouseX, mouseY);
		}

		String hint = hover != null
			? hover.name + " · " + hover.scale.value + "% · Scroll to resize"
			: "Drag to move · Scroll to resize · Esc to go back";
		int w = Ui.width(this.textRenderer, hint);
		int hx = (this.width - w) / 2;
		Ui.plate(ctx, hx - 7, this.height - 25, w + 14, 16);
		Ui.text(ctx, this.textRenderer, hint, hx, this.height - 21, Ui.TEXT_2);

		super.render(ctx, mouseX, mouseY, delta);
	}

	/** A tiny sliders icon drawn from fills, so no font has to carry a gear. */
	private void drawGear(DrawContext ctx, int[] r, int mouseX, int mouseY) {
		boolean hot = inside(mouseX, mouseY, r);
		if (Ui.minecraft()) {
			Ui.vanillaButton(ctx, r[0] - 1, r[1] - 1, r[2] + 2, r[3] + 2, hot, true);
		} else {
			Ui.rect(ctx, r[0] - 1, r[1] - 1, r[2] + 2, r[3] + 2, Ui.RAISED);
			Ui.outline(ctx, r[0] - 1, r[1] - 1, r[2] + 2, r[3] + 2, hot ? Ui.ACCENT : Ui.LINE);
		}
		int x = r[0] + 2;
		int w = r[2] - 4;
		int fg = hot ? Ui.ACCENT_HOVER : Ui.TEXT_2;
		for (int i = 0; i < 3; i++) {
			int y = r[1] + 3 + i * 3;
			ctx.fill(x, y, x + w, y + 1, fg);
			int knob = x + (i == 1 ? w - 3 : i == 0 ? 1 : 3);
			ctx.fill(knob, y - 1, knob + 2, y + 2, fg);
		}
	}

	private void outline(DrawContext ctx, int x, int y, int w, int h, int colour) {
		ctx.fill(x, y, x + w, y + 1, colour);
		ctx.fill(x, y + h - 1, x + w, y + h, colour);
		ctx.fill(x, y, x + 1, y + h, colour);
		ctx.fill(x + w - 1, y, x + w, y + h, colour);
	}

	@Override
	protected boolean onMouseDown(double mx, double my) {
		MinecraftClient mc = MinecraftClient.getInstance();

		// The gear outranks a drag: it may hang over a neighbouring module.
		HudModule hover = hovered(mc, mx, my);
		if (hover != null && inside(mx, my, gearRect(MangoConfig.bounds(mc, hover)))) {
			MangoConfig.save();
			mc.setScreen(new MangoConfigScreen(hover));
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

		MinecraftClient mc = MinecraftClient.getInstance();
		int[] b = MangoConfig.bounds(mc, dragging);
		int screenW = mc.getWindow().getScaledWidth();
		int screenH = mc.getWindow().getScaledHeight();

		int px = (int) mx - grabX;
		int py = (int) my - grabY;

		px = snap(px, b[2], screenW);
		py = snap(py, b[3], screenH);

		dragging.x = clamp01(px / (float) screenW);
		dragging.y = clamp01(py / (float) screenH);
		return true;
	}

	/** The wheel resizes whatever is under the mouse, 5% a notch. */
	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
		HudModule hover = dragging != null ? dragging
			: hovered(MinecraftClient.getInstance(), mouseX, mouseY);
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
		if (key == GLFW.GLFW_KEY_ESCAPE) {
			this.close();
			return true;
		}
		return false;
	}

	@Override
	public void close() {
		MangoConfig.save();
		MinecraftClient.getInstance().setScreen(parent);
	}
}
