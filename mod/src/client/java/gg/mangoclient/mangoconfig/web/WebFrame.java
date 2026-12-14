package gg.mangoclient.mangoconfig.web;

/**
 * A page's current frame in real pixels, as straight-alpha ARGB, plus the rectangle that changed since {@link WebTexture} last took
 * it. Both engines (Ultralight's {@link WebView}, Chromium's {@link ChromiumView}) fill one.
 */
public abstract class WebFrame {
	public int[] pixels = new int[0];
	public boolean dirty;
	public int dirtyLeft, dirtyTop, dirtyRight, dirtyBottom;

	public abstract int width();

	public abstract int height();

	/** Marks a rectangle as changed, merged with what is still waiting to be uploaded. */
	protected void markDirty(int l, int t, int r, int b) {
		if (dirty) {
			dirtyLeft = Math.min(dirtyLeft, l);
			dirtyTop = Math.min(dirtyTop, t);
			dirtyRight = Math.max(dirtyRight, r);
			dirtyBottom = Math.max(dirtyBottom, b);
		} else {
			dirtyLeft = l;
			dirtyTop = t;
			dirtyRight = r;
			dirtyBottom = b;
		}
		dirty = true;
	}

	/** Premultiplied 0xAARRGGBB (what both engines paint) to straight alpha (what a Minecraft texture blends). */
	protected static int straight(int p) {
		int a = p >>> 24;
		if (a == 0) return 0;
		if (a == 255) return p;
		int r = Math.min(255, ((p >> 16) & 0xFF) * 255 / a);
		int g = Math.min(255, ((p >> 8) & 0xFF) * 255 / a);
		int b = Math.min(255, (p & 0xFF) * 255 / a);
		return (a << 24) | (r << 16) | (g << 8) | b;
	}
}
