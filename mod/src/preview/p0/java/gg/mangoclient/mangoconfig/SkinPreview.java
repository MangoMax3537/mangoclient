package gg.mangoclient.mangoconfig;

/** (Object, not DrawContext: before 1.20 the GUI draws on mangoconfig's own stand-in.) No 3D player on this Minecraft version yet; the Cosmetics page shows its cards full width. */
public final class SkinPreview {
	public static boolean supported() {
		return false;
	}

	public void render(Object ctx, float x, float y, float width, float height, int mx, int my) {
	}

	public void drag(double dx, double dy) {
	}

	public static Boolean exportSkin(java.nio.file.Path file) {
		return null;
	}

	public static void reset() {
	}
}
