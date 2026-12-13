package gg.mangoclient.mangoconfig.compat;

import net.minecraft.SharedConstants;
import net.minecraft.client.gui.screen.Screen;
import gg.mangoclient.mangoconfig.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;

/**
 * A Screen with version-neutral input hooks.
 *
 * 1.21.9 rewrote every input override around Click/KeyInput/CharInput records;
 * before that they were loose doubles and ints. The screens implement the
 * on*() hooks once, and each compat family owns this translation instead.
 */
public abstract class CompatScreen extends Screen {
	protected CompatScreen(Text title) {
		super(title);
	}

	protected boolean onMouseDown(double x, double y) {
		return false;
	}

	protected boolean onMouseUp(double x, double y) {
		return false;
	}

	protected boolean onMouseDrag(double x, double y, double dx, double dy) {
		return false;
	}

	protected boolean onKeyDown(int key) {
		return false;
	}

	protected boolean onCharTyped(char chr) {
		return false;
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		return onMouseDown(mouseX, mouseY) || super.mouseClicked(mouseX, mouseY, button);
	}

	@Override
	public boolean mouseReleased(double mouseX, double mouseY, int button) {
		return onMouseUp(mouseX, mouseY) || super.mouseReleased(mouseX, mouseY, button);
	}

	@Override
	public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
		return onMouseDrag(mouseX, mouseY, dx, dy) || super.mouseDragged(mouseX, mouseY, button, dx, dy);
	}

	@Override
	public boolean keyPressed(int key, int scancode, int modifiers) {
		return onKeyDown(key) || super.keyPressed(key, scancode, modifiers);
	}

	@Override
	public boolean charTyped(char chr, int modifiers) {
		return (SharedConstants.isValidChar(chr) && onCharTyped(chr)) || super.charTyped(chr, modifiers);
	}

	/**
	 * 1.20.2 gave scrolling a horizontal axis. Screens here override the
	 * four-argument form; the three-argument one vanilla calls forwards to it,
	 * and the four-argument fallback goes back to vanilla's own.
	 */
	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
		return mouseScrolled(mouseX, mouseY, 0, amount);
	}

	public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
		return super.mouseScrolled(mouseX, mouseY, vertical);
	}

	/**
	 * Before 1.20 vanilla renders a screen with a MatrixStack. The screens here
	 * override the DrawContext form; vanilla's call is wrapped and forwarded,
	 * and the DrawContext fallback goes back to vanilla's own render.
	 */
	@Override
	public void render(MatrixStack matrices, int mouseX, int mouseY, float delta) {
		render(new DrawContext(matrices), mouseX, mouseY, delta);
	}

	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		super.render(ctx.getMatrices(), mouseX, mouseY, delta);
	}

	public void renderBackground(DrawContext ctx) {
		super.renderBackground(ctx.getMatrices());
	}
}
