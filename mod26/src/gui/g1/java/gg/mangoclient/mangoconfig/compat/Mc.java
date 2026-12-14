package gg.mangoclient.mangoconfig.compat;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** 26.1: the client itself holds the screen, the overlay and the camera. */
public final class Mc {
	private Mc() {
	}

	public static Screen screen(Minecraft mc) {
		return mc.screen;
	}

	public static void setScreen(Minecraft mc, Screen screen) {
		mc.setScreen(screen);
	}

	public static boolean hasOverlay(Minecraft mc) {
		return mc.getOverlay() != null;
	}

	public static Camera camera(Minecraft mc) {
		return mc.gameRenderer.getMainCamera();
	}

}
