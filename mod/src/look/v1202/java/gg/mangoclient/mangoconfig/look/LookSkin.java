package gg.mangoclient.mangoconfig.look;

import com.mojang.blaze3d.systems.RenderSystem;
import gg.mangoclient.mangoconfig.ClientTheme;
import gg.mangoclient.mangoconfig.Ui;
import gg.mangoclient.mangoconfig.VanillaSkin;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;

/**
 * VanillaSkin for 1.20.2-1.20.6: a widget's fade is the shader colour's alpha on these versions, so it is taken for VanillaSkin's
 * alpha and set back to white while the launcher's shapes are drawn. Before 1.20.5 the menus are dirt (options_background.png),
 * which becomes the launcher's surfaces; from 1.20.5 they are the menu textures VanillaSkin knows.
 */
public final class LookSkin {
	private LookSkin() {
	}

	/** The behind-the-list and the around-the-list dirt, opaque (vanilla hides scrolled rows under the latter). */
	private static final int SURFACE = 0xFF16181C, LIST = 0xFF0B0C0E;

	/** Draws a GUI sprite through VanillaSkin, the shader colour's alpha as its fade. */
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
