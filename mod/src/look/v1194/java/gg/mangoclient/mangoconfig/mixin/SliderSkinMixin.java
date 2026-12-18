package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.ClientTheme;
import gg.mangoclient.mangoconfig.VanillaSkin;
import gg.mangoclient.mangoconfig.gui.DrawContext;
import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Sliders the launcher's way (VanillaSkin's widget/slider and widget/slider_handle): on 1.19.4 both are nine-sliced from
 * textures/gui/slider.png, the track at v 0 (20 when focused), the handle at v 40 (60 when hovered or being moved). 1.19.4.
 */
@Mixin(SliderWidget.class)
public abstract class SliderSkinMixin {
	@Redirect(method = "renderButton", require = 0, at = @At(value = "INVOKE", ordinal = 0,
		target = "Lnet/minecraft/client/gui/widget/SliderWidget;drawNineSlicedTexture(Lnet/minecraft/client/util/math/MatrixStack;IIIIIIIIII)V"))
	private void mangoconfig$skinTrack(MatrixStack matrices, int x, int y, int w, int h, int border, int borderY, int tw, int th, int u, int v) {
		if (ClientTheme.vanillaSkin.get()
			&& VanillaSkin.sprite(new DrawContext(matrices), v >= 20 ? "widget/slider_highlighted" : "widget/slider", x, y, w, h, 1f)) return;
		DrawableHelper.drawNineSlicedTexture(matrices, x, y, w, h, border, borderY, tw, th, u, v);
	}

	@Redirect(method = "renderButton", require = 0, at = @At(value = "INVOKE", ordinal = 1,
		target = "Lnet/minecraft/client/gui/widget/SliderWidget;drawNineSlicedTexture(Lnet/minecraft/client/util/math/MatrixStack;IIIIIIIIII)V"))
	private void mangoconfig$skinHandle(MatrixStack matrices, int x, int y, int w, int h, int border, int borderY, int tw, int th, int u, int v) {
		if (ClientTheme.vanillaSkin.get()
			&& VanillaSkin.sprite(new DrawContext(matrices), v >= 60 ? "widget/slider_handle_highlighted" : "widget/slider_handle", x, y, w, h, 1f)) return;
		DrawableHelper.drawNineSlicedTexture(matrices, x, y, w, h, border, borderY, tw, th, u, v);
	}
}
