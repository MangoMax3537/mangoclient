package gg.mangoclient.mangoconfig.web;

import gg.mangoclient.mangoconfig.compat.Compat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/**
 * A web page's frame as a Minecraft texture, drawn over the whole screen at one texel per real pixel. Only the part of the page
 * that changed is copied into the image before the upload.
 */
public final class WebTexture {
	private static int next;

	private DynamicTexture texture;
	private Identifier id;
	private int width;
	private int height;

	public static boolean supported() {
		return true;
	}

	public void upload(WebFrame view) {
		int w = view.width(), h = view.height();
		if (texture == null || w != width || h != height) {
			release();
			texture = new DynamicTexture(() -> "mangoconfig web", w, h, true);
			id = Identifier.fromNamespaceAndPath("mangoconfig", "dynamic/web_" + next++);
			Minecraft.getInstance().getTextureManager().register(id, texture);
			width = w;
			height = h;
			view.dirty = true;
			view.dirtyLeft = 0;
			view.dirtyTop = 0;
			view.dirtyRight = w;
			view.dirtyBottom = h;
		}
		if (!view.dirty) return;
		// only the changed part goes to the GPU (a whole 1080p frame is 8 MB, the 3D viewer changes a small box of it)
		int l = view.dirtyLeft, t = view.dirtyTop, rw = view.dirtyRight - l, rh = view.dirtyBottom - t;
		view.dirty = false;
		if (rw <= 0 || rh <= 0 || texture.getTexture() == null) return;
		java.nio.ByteBuffer buf = buffer(rw * rh * 4);
		int[] px = view.pixels;
		for (int y = t; y < t + rh; y++) {
			int row = y * w;
			for (int x = l; x < l + rw; x++) {
				int c = px[row + x];
				// ARGB to the texture's RGBA bytes
				buf.putInt((c & 0xFF00FF00) | ((c >>> 16) & 0xFF) | ((c & 0xFF) << 16));
			}
		}
		buf.flip();
		upload(texture.getTexture(), buf, l, t, rw, rh);
	}

	/** Draws the frame over the screen; {@code scale} is real pixels per GUI pixel. */
	public void draw(GuiGraphicsExtractor ctx, float scale) {
		if (id == null) return;
		Compat.push(ctx);
		Compat.scale(ctx, 1f / scale, 1f / scale);
		Compat.drawTexture(ctx, id, 0, 0, width, height);
		Compat.pop(ctx);
	}

	private java.nio.ByteBuffer staging;

	private java.nio.ByteBuffer buffer(int bytes) {
		if (staging == null || staging.capacity() < bytes) {
			if (staging != null) org.lwjgl.system.MemoryUtil.memFree(staging);
			staging = org.lwjgl.system.MemoryUtil.memAlloc(bytes).order(java.nio.ByteOrder.LITTLE_ENDIAN);
		}
		staging.clear();
		return staging;
	}

	public void release() {
		if (id != null) Minecraft.getInstance().getTextureManager().release(id);
		texture = null;
		id = null;
	}

	private static java.lang.reflect.Method write;
	private static boolean withFormat;

	/**
	 * The partial upload: 26.1 takes a pixel format, 26.2 does not, and one source serves both; the method is found by its
	 * (unobfuscated since 26.1) name and shape once.
	 */
	private static void upload(Object gpu, java.nio.ByteBuffer buf, int x, int y, int w, int h) {
		Object encoder = com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder();
		try {
			if (write == null) {
				for (java.lang.reflect.Method m : encoder.getClass().getMethods()) {
					Class<?>[] p = m.getParameterTypes();
					if (!m.getName().equals("writeToTexture") || p.length < 2 || p[1] != java.nio.ByteBuffer.class) continue;
					if (p.length == 8) {
						write = m;
						withFormat = false;
					} else if (p.length == 9 && p[2].isEnum()) {
						write = m;
						withFormat = true;
					}
				}
				if (write == null) return;
			}
			if (withFormat) {
				Object rgba = null;
				for (Object c : write.getParameterTypes()[2].getEnumConstants()) if (c.toString().equals("RGBA")) rgba = c;
				write.invoke(encoder, gpu, buf, rgba, 0, 0, x, y, w, h);
			} else {
				write.invoke(encoder, gpu, buf, 0, 0, x, y, w, h);
			}
		} catch (ReflectiveOperationException e) {
			write = null;
		}
	}
}
