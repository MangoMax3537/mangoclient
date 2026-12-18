package gg.mangoclient.mangoconfig.look;

import com.mojang.blaze3d.systems.RenderSystem;
import gg.mangoclient.mangoconfig.ClientTheme;
import gg.mangoclient.mangoconfig.Ui;
import gg.mangoclient.mangoconfig.VanillaSkin;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;

/**
 * VanillaSkin for 1.20-1.20.1, which have no GUI sprite atlas yet: their widgets are regions of a few sheets (widgets.png,
 * slider.png, checkbox.png, tab_button.png), named here after the sprite each became in 1.20.2, so VanillaSkin draws them as on
 * 1.21.11. Their menus are dirt (options_background.png), which becomes the launcher's surfaces. A widget's fade is the shader
 * colour's alpha on these versions: it is taken for VanillaSkin's alpha and set back to white while the launcher's shapes are drawn.
 */
public final class LookSkin {
	private LookSkin() {
	}

	/** The behind-the-list and the around-the-list dirt, opaque (vanilla hides scrolled rows under the latter). */
	private static final int SURFACE = 0xFF16181C, LIST = 0xFF0B0C0E;

	/** A nine-sliced sheet region (buttons, sliders, tabs); false leaves it to vanilla. */
	public static boolean nineSliced(DrawContext ctx, Identifier texture, int x, int y, int w, int h, int u, int v) {
		if (!ClientTheme.vanillaSkin.get() || !texture.getNamespace().equals("minecraft")) return false;
		String sprite = switch (texture.getPath()) {
			// PressableWidget: v 46 + 20 * (disabled 0, normal 1, hovered 2)
			case "textures/gui/widgets.png" -> u != 0 ? null : v == 46 ? "widget/button_disabled" : v == 66 ? "widget/button" : v == 86 ? "widget/button_highlighted" : null;
			// SliderWidget: the track at v 0 / 20 (focused), the handle at v 40 / 60 (hovered or dragged)
			case "textures/gui/slider.png" -> v == 0 ? "widget/slider" : v == 20 ? "widget/slider_highlighted" : v == 40 ? "widget/slider_handle"
				: v == 60 ? "widget/slider_handle_highlighted" : null;
			// TabButtonWidget: v 24 * (current 0, current hovered 1, other 2, other hovered 3)
			case "textures/gui/tab_button.png" -> v == 0 ? "widget/tab_selected" : v == 24 ? "widget/tab_selected_highlighted" : v == 48 ? "widget/tab"
				: v == 72 ? "widget/tab_highlighted" : null;
			default -> null;
		};
		return sprite != null && sprite(ctx, sprite, x, y, w, h);
	}

	/** A plain texture region: the checkbox (u 20: focused, v 20: checked); false leaves it to vanilla. */
	public static boolean region(DrawContext ctx, Identifier texture, int x, int y, int w, int h, float u, float v) {
		if (!ClientTheme.vanillaSkin.get() || !texture.getNamespace().equals("minecraft")) return false;
		if (texture.getPath().equals("textures/gui/checkbox.png")) {
			String sprite = "widget/checkbox" + (v > 0 ? "_selected" : "") + (u > 0 ? "_highlighted" : "");
			return sprite(ctx, sprite, x, y, w, h);
		}
		return background(ctx, texture, x, y, w, h);
	}

	/** Draws a 1.20.2+ GUI sprite through VanillaSkin, the shader colour's alpha as its fade. */
	public static boolean sprite(DrawContext ctx, String sprite, int x, int y, int w, int h) {
		if (!ClientTheme.vanillaSkin.get()) return false;
		float[] c = RenderSystem.getShaderColor();
		float r = c[0], g = c[1], b = c[2], a = c[3];
		RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
		try {
			return VanillaSkin.sprite(ctx, sprite, x, y, w, h, a);
		} finally {
			RenderSystem.setShaderColor(r, g, b, a);
			RenderSystem.enableBlend();
		}
	}

	/** Menu backgrounds: the dirt as the launcher's surfaces (darker behind a list, as vanilla dims it there), the rest as VanillaSkin has them. */
	public static boolean background(DrawContext ctx, Identifier texture, int x, int y, int w, int h) {
		if (!ClientTheme.vanillaSkin.get() || !texture.getNamespace().equals("minecraft")) return false;
		float[] c = RenderSystem.getShaderColor();
		float r = c[0], g = c[1], b = c[2], a = c[3];
		RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
		try {
			if (texture.getPath().equals("textures/gui/options_background.png")) {
				// vanilla dims the dirt to 0.125 behind a list and to 0.25 elsewhere
				Ui.round(ctx, x, y, w, h, 0f, r < 0.2f ? LIST : SURFACE);
				return true;
			}
			return VanillaSkin.background(ctx, texture.getPath(), x, y, w, h);
		} finally {
			RenderSystem.setShaderColor(r, g, b, a);
		}
	}
}
