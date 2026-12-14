package gg.mangoclient.mangoconfig.web;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * 26.4 has no DynamicTexture to put Chromium's frames into: no web screens there (the menu is the Java one, as without Chromium).
 * The 26.1 to 26.3 version is in the c1 and c2 compat folders.
 */
public final class WebTexture {
	public static boolean supported() {
		return false;
	}

	public void upload(WebFrame view) {
	}

	public void draw(GuiGraphicsExtractor ctx, float scale) {
	}

	public void release() {
	}
}
