package gg.mangoclient.mangoconfig.compat;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** 26.2+: the screen and overlay moved to Gui; the old Gui is now Hud. */
public final class Mc {
	private Mc() {
	}

	public static Screen screen(Minecraft mc) {
		return mc.gui.screen();
	}

	public static void setScreen(Minecraft mc, Screen screen) {
		mc.gui.setScreen(screen);
	}

	public static boolean hasOverlay(Minecraft mc) {
		return mc.gui.overlay() != null;
	}

	public static Camera camera(Minecraft mc) {
		return mc.gameRenderer.mainCamera();
	}

}
