package gg.mangoclient.mangoconfig.compat;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * A Screen with version-neutral input hooks.
 *
 * 1.21.9 rewrote every input override around Click/KeyInput/CharInput records;
 * before that they were loose doubles and ints. The screens implement the
 * on*() hooks once, and each compat family owns this translation instead.
 */
public abstract class CompatScreen extends Screen {
	protected CompatScreen(Component title) {
		super(title);
	}

	/**
	 * The screen's own drawing, with the mouse position and frame time the
	 * game hands over; subclasses call super first for vanilla's background.
	 */
	protected void extractScreen(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
		super.extractRenderState(ctx, mouseX, mouseY, delta);
	}

	@Override
	public final void extractRenderState(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
		extractScreen(ctx, mouseX, mouseY, delta);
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
	public boolean mouseClicked(MouseButtonEvent click, boolean doubled) {
		return onMouseDown(click.x(), click.y()) || super.mouseClicked(click, doubled);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent click) {
		return onMouseUp(click.x(), click.y()) || super.mouseReleased(click);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent click, double dx, double dy) {
		return onMouseDrag(click.x(), click.y(), dx, dy) || super.mouseDragged(click, dx, dy);
	}

	@Override
	public boolean keyPressed(KeyEvent input) {
		return onKeyDown(input.key()) || super.keyPressed(input);
	}

	@Override
	public boolean charTyped(CharacterEvent input) {
		if (input.isAllowedChatCharacter()) {
			String s = input.codepointAsString();
			if (!s.isEmpty() && onCharTyped(s.charAt(0))) return true;
		}
		return super.charTyped(input);
	}
}
