package gg.mangoclient.mangoconfig.modules;

import com.mojang.blaze3d.platform.InputConstants;
import gg.mangoclient.mangoconfig.ClickCounter;
import gg.mangoclient.mangoconfig.HudModule;
import gg.mangoclient.mangoconfig.Option;
import gg.mangoclient.mangoconfig.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * WASD and the mouse buttons, lighting up as they are pressed.
 *
 * The keys are read straight from the window rather than from Minecraft's
 * bindings, so a rebound layout still shows what the fingers are doing.
 */
public class KeystrokesModule extends HudModule {
	private static final int KEY = 20;
	private static final int GAP = 2;

	private final Option.Bool showMouse = new Option.Bool("mouse", "Show mouse buttons", true);
	private final Option.Bool showSpace = new Option.Bool("space", "Show space bar", true);
	private final Option.Colour pressed = new Option.Colour("pressed", "Pressed colour", Theme.BRAND);

	public KeystrokesModule() {
		super("keystrokes", "Keys", "Keystrokes in the HUD", false, 0.02f, 0.62f);
		options.add(showMouse);
		options.add(showSpace);
		options.add(pressed);
	}

	private int rows() {
		return 2 + (showMouse.value ? 1 : 0) + (showSpace.value ? 1 : 0);
	}

	@Override
	public int width(Minecraft mc, Font font) {
		return KEY * 3 + GAP * 2;
	}

	@Override
	public int height(Minecraft mc, Font font) {
		return rows() * KEY + (rows() - 1) * GAP;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor ctx, Minecraft mc, Font font, boolean preview) {
		int step = KEY + GAP;

		key(ctx, mc, font, "W", step, 0, KEY, InputConstants.KEY_W, preview);
		key(ctx, mc, font, "A", 0, step, KEY, InputConstants.KEY_A, preview);
		key(ctx, mc, font, "S", step, step, KEY, InputConstants.KEY_S, preview);
		key(ctx, mc, font, "D", step * 2, step, KEY, InputConstants.KEY_D, preview);

		int y = step * 2;
		if (showMouse.value) {
			int half = (KEY * 3 + GAP * 2 - GAP) / 2;
			plate(ctx, font, "LMB", 0, y, half, ClickCounter.leftCps() > 0);
			plate(ctx, font, "RMB", half + GAP, y, half, ClickCounter.rightCps() > 0);
			y += step;
		}
		if (showSpace.value) {
			boolean down = !preview && ClickCounter.isDown(mc, InputConstants.KEY_SPACE);
			plate(ctx, font, "___", 0, y, KEY * 3 + GAP * 2, down);
		}
	}

	private void key(GuiGraphicsExtractor ctx, Minecraft mc, Font font,
			String label, int x, int y, int w, int glfw, boolean preview) {
		plate(ctx, font, label, x, y, w, !preview && ClickCounter.isDown(mc, glfw));
	}

	/** A key: its plate and its letter, without a shadow (on the small plates it read as a second, offset letter). */
	private void plate(GuiGraphicsExtractor ctx, Font font, String label, int x, int y, int w, boolean down) {
		ctx.fill(x, y, x + w, y + KEY, down ? pressed.value : backgroundColour.value);
		int tw = font.width(label);
		ctx.text(font, label, x + (w - tw) / 2, y + (KEY - font.lineHeight) / 2,
			down ? Theme.BRAND_FG : colour.value, false);
	}

	/** The plates are the background, so the shared one would double up. */
	@Override
	public void extractBackground(GuiGraphicsExtractor ctx, int w, int h) {
	}
}
