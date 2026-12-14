package gg.mangoclient.mangoconfig.web;

/** No web UI on this Minecraft version yet: the screens draw themselves in Java. (Object: before 1.20 there is no DrawContext.) */
public final class WebTexture {
	public static boolean supported() {
		return false;
	}

	public void upload(WebFrame view) {
	}

	public void draw(Object ctx, float scale) {
	}

	public void release() {
	}
}
