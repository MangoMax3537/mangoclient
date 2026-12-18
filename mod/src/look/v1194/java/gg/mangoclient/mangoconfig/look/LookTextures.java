package gg.mangoclient.mangoconfig.look;

import gg.mangoclient.mangoconfig.ClientTheme;
import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

/**
 * Vanilla's dirt menu background (screens without a world, every list's panel and its top and bottom strips) in the launcher's ink
 * instead: one texel stands in for the dirt texture whenever it is bound (it is only ever used for these backgrounds). Vanilla tints
 * the dirt with 64 (the screen and the strips) and 32 (the list panel), so the texel is chosen to give the launcher's window surface
 * (--ink-0, #0B0C0E) under the 64 tint; the list panel comes out darker, as on 1.21.11 where the list's scrim lies over the menu's.
 * Pre-1.20 look (MenuBackgroundMixin).
 */
public final class LookTextures {
	private LookTextures() {
	}

	/** #0B0C0E * 255 / 64, ABGR as NativeImage keeps it. */
	private static final int TEXEL = 0xFF38302C;
	private static AbstractTexture ink;
	private static boolean failed;

	/** The texture to use for {@code id}: the ink texel for the dirt while the look is on, otherwise null (vanilla's own). */
	public static AbstractTexture background(Identifier id) {
		if (failed || !DrawableHelper.OPTIONS_BACKGROUND_TEXTURE.equals(id) || !ClientTheme.vanillaSkin.get()) return null;
		if (ink == null) {
			try {
				NativeImage img = new NativeImage(1, 1, false);
				img.setColor(0, 0, TEXEL);
				ink = new NativeImageBackedTexture(img);
			} catch (Throwable t) {
				failed = true;
				return null;
			}
		}
		return ink;
	}
}
