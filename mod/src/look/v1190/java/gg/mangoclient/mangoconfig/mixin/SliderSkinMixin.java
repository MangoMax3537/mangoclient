package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.ClientTheme;
import gg.mangoclient.mangoconfig.VanillaSkin;
import gg.mangoclient.mangoconfig.gui.DrawContext;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * The sliders' handle the launcher's way (VanillaSkin's widget/slider_handle): vanilla draws it in two 4 px halves from widgets.png,
 * the row picked by hover (66 or 86); the first half draws the whole 8 px handle, the second nothing. 1.19-1.19.3.
 */
@Mixin(SliderWidget.class)
public abstract class SliderSkinMixin {
	@Redirect(method = "renderBackground", require = 0, at = @At(value = "INVOKE", ordinal = 0,
		target = "Lnet/minecraft/client/gui/widget/SliderWidget;drawTexture(Lnet/minecraft/client/util/math/MatrixStack;IIIIII)V"))
	private void mangoconfig$skinHandle(SliderWidget self, MatrixStack matrices, int x, int y, int u, int v, int w, int h) {
		if (ClientTheme.vanillaSkin.get()
			&& VanillaSkin.sprite(new DrawContext(matrices), v >= 86 ? "widget/slider_handle_highlighted" : "widget/slider_handle", x, y, 8, h, 1f)) return;
		self.drawTexture(matrices, x, y, u, v, w, h);
	}

	@Redirect(method = "renderBackground", require = 0, at = @At(value = "INVOKE", ordinal = 1,
		target = "Lnet/minecraft/client/gui/widget/SliderWidget;drawTexture(Lnet/minecraft/client/util/math/MatrixStack;IIIIII)V"))
	private void mangoconfig$skinHandleRight(SliderWidget self, MatrixStack matrices, int x, int y, int u, int v, int w, int h) {
		if (!ClientTheme.vanillaSkin.get()) self.drawTexture(matrices, x, y, u, v, w, h);
	}
}
