package gg.mangoclient.mangoconfig.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import gg.mangoclient.mangoconfig.compat.Bridge;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/**
 * Before 1.20 there is no DrawContext: GUI code draws on a MatrixStack with
 * DrawableHelper's statics and the text renderer. This stand-in has the
 * shape of the part of 1.20's DrawContext the shared code uses, so that code
 * compiles unchanged for 1.19 (the build swaps the import), and the version
 * hooks wrap vanilla's MatrixStack in one of these.
 *
 * The colour/shadow theming of vanilla's HUD text (Visuals scopes) happens in
 * the pre-1.20 DrawContextMixin on DrawableHelper and TextRenderer, which
 * this class draws through too.
 */
public final class DrawContext {
	private final MinecraftClient client;
	private final MatrixStack matrices;

	public DrawContext(MatrixStack matrices) {
		this.client = MinecraftClient.getInstance();
		this.matrices = matrices;
	}

	public MatrixStack getMatrices() {
		return matrices;
	}

	public int getScaledWindowWidth() {
		return client.getWindow().getScaledWidth();
	}

	public int getScaledWindowHeight() {
		return client.getWindow().getScaledHeight();
	}

	// --- rectangles ---------------------------------------------------------

	public void fill(int x1, int y1, int x2, int y2, int color) {
		DrawableHelper.fill(matrices, x1, y1, x2, y2, color);
	}

	public void fillGradient(int x1, int y1, int x2, int y2, int top, int bottom) {
		HELPER.gradient(matrices, x1, y1, x2, y2, top, bottom);
	}

	public void enableScissor(int x1, int y1, int x2, int y2) {
		Bridge.enableScissor(x1, y1, x2, y2);
	}

	public void disableScissor() {
		Bridge.disableScissor();
	}

	// --- text ---------------------------------------------------------------

	public int drawText(TextRenderer font, String text, int x, int y, int color, boolean shadow) {
		if (text == null) return 0;
		return drawText(font, Text.literal(text).asOrderedText(), x, y, color, shadow);
	}

	public int drawText(TextRenderer font, Text text, int x, int y, int color, boolean shadow) {
		return drawText(font, text.asOrderedText(), x, y, color, shadow);
	}

	public int drawText(TextRenderer font, OrderedText text, int x, int y, int color, boolean shadow) {
		return shadow
			? font.drawWithShadow(matrices, text, x, y, color)
			: font.draw(matrices, text, x, y, color);
	}

	public int drawTextWithShadow(TextRenderer font, Text text, int x, int y, int color) {
		return drawText(font, text, x, y, color, true);
	}

	public int drawTextWithShadow(TextRenderer font, String text, int x, int y, int color) {
		return drawText(font, text, x, y, color, true);
	}

	// --- textures -----------------------------------------------------------

	public void drawTexture(Identifier texture, int x, int y, float u, float v, int w, int h, int texW, int texH) {
		RenderSystem.setShaderTexture(0, texture);
		RenderSystem.enableBlend();
		DrawableHelper.drawTexture(matrices, x, y, u, v, w, h, texW, texH);
	}

	public void drawTexture(Identifier texture, int x, int y, int w, int h, float u, float v, int rw, int rh, int texW, int texH) {
		RenderSystem.setShaderTexture(0, texture);
		RenderSystem.enableBlend();
		DrawableHelper.drawTexture(matrices, x, y, w, h, u, v, rw, rh, texW, texH);
	}

	public void setShaderColor(float r, float g, float b, float a) {
		RenderSystem.setShaderColor(r, g, b, a);
	}

	// --- items --------------------------------------------------------------

	public void drawItem(ItemStack stack, int x, int y) {
		Bridge.drawItem(this, stack, x, y);
	}

	public void drawItemInSlot(TextRenderer font, ItemStack stack, int x, int y) {
		Bridge.drawItemOverlay(this, font, stack, x, y);
	}

	private static final Helper HELPER = new Helper();

	/** DrawableHelper keeps fillGradient protected (and static only from 1.19.4); a subclass may call it. */
	private static final class Helper extends DrawableHelper {
		void gradient(MatrixStack m, int x1, int y1, int x2, int y2, int top, int bottom) {
			fillGradient(m, x1, y1, x2, y2, top, bottom);
		}
	}
}
