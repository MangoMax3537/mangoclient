package gg.mangoclient.mangoconfig.web;

import gg.mangoclient.mangoconfig.compat.Compat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

/**
 * A {@link WebView}'s frame as a Minecraft texture (1.21.11), drawn over the whole screen at one texel per real pixel. Only the part
 * of the page that changed is copied into the image before the upload.
 */
public final class WebTexture {
	private static int next;

	private NativeImageBackedTexture texture;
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
			texture = new NativeImageBackedTexture(() -> "mangoconfig web", w, h, true);
			id = Identifier.of("mangoconfig", "dynamic/web_" + next++);
			MinecraftClient.getInstance().getTextureManager().registerTexture(id, texture);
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
		if (rw <= 0 || rh <= 0 || texture.getGlTexture() == null) return;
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
		com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder()
			.writeToTexture(texture.getGlTexture(), buf, NativeImage.Format.RGBA, 0, 0, l, t, rw, rh);
	}

	/** Draws the frame over the screen; {@code scale} is real pixels per GUI pixel. */
	public void draw(DrawContext ctx, float scale) {
		if (id == null) return;
		Compat.push(ctx);
		Compat.scale(ctx, 1f / scale, 1f / scale);
		ctx.drawTexture(RenderPipelines.GUI_TEXTURED, id, 0, 0, 0f, 0f, width, height, width, height);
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
		if (id != null) MinecraftClient.getInstance().getTextureManager().destroyTexture(id);
		texture = null;
		id = null;
	}
}
