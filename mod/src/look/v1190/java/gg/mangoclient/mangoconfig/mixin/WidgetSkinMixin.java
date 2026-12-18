package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.ClientTheme;
import gg.mangoclient.mangoconfig.VanillaSkin;
import gg.mangoclient.mangoconfig.gui.DrawContext;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Vanilla's buttons (and the sliders' track) the launcher's way (see VanillaSkin). Before 1.19.4 a widget draws itself from
 * textures/gui/widgets.png in two halves, the row picked by its state (46: disabled, 66: normal, 86: hovered; sliders always 46):
 * the first half draws the whole box as VanillaSkin's widget/button sprite of that state, the second nothing. Every widget that
 * keeps vanilla's renderButton changes, other mods' too. 1.19-1.19.3.
 */
@Mixin(ClickableWidget.class)
public abstract class WidgetSkinMixin {
	@Shadow
	protected int width;

	@Shadow
	protected int height;

	@Shadow
	public abstract boolean isHovered();

	@Redirect(method = "renderButton", require = 0, at = @At(value = "INVOKE", ordinal = 0,
		target = "Lnet/minecraft/client/gui/widget/ClickableWidget;drawTexture(Lnet/minecraft/client/util/math/MatrixStack;IIIIII)V"))
	private void mangoconfig$skinBox(ClickableWidget self, MatrixStack matrices, int x, int y, int u, int v, int w, int h) {
		if (ClientTheme.vanillaSkin.get()) {
			String sprite = (Object) this instanceof SliderWidget ? (isHovered() ? "widget/slider_highlighted" : "widget/slider")
				: v <= 46 ? "widget/button_disabled" : v >= 86 ? "widget/button_highlighted" : "widget/button";
			// the widget's alpha is already the shader colour vanilla set for its texture: it fades the fills the same way
			if (VanillaSkin.sprite(new DrawContext(matrices), sprite, x, y, width, height, 1f)) return;
		}
		self.drawTexture(matrices, x, y, u, v, w, h);
	}

	@Redirect(method = "renderButton", require = 0, at = @At(value = "INVOKE", ordinal = 1,
		target = "Lnet/minecraft/client/gui/widget/ClickableWidget;drawTexture(Lnet/minecraft/client/util/math/MatrixStack;IIIIII)V"))
	private void mangoconfig$skinBoxRight(ClickableWidget self, MatrixStack matrices, int x, int y, int u, int v, int w, int h) {
		if (!ClientTheme.vanillaSkin.get()) self.drawTexture(matrices, x, y, u, v, w, h);
	}
}
