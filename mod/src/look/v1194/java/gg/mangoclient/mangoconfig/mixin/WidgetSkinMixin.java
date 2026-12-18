package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.ClientTheme;
import gg.mangoclient.mangoconfig.VanillaSkin;
import gg.mangoclient.mangoconfig.gui.DrawContext;
import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.gui.widget.PressableWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Vanilla's buttons the launcher's way (see VanillaSkin). On 1.19.4 a button draws itself nine-sliced from textures/gui/widgets.png,
 * the row picked by its state (46: disabled, 66: normal, 86: hovered or focused): that draws VanillaSkin's widget/button sprite of
 * the state instead. Every button that keeps vanilla's renderButton changes, other mods' too. 1.19.4.
 */
@Mixin(PressableWidget.class)
public abstract class WidgetSkinMixin {
	@Redirect(method = "renderButton", require = 0, at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/widget/PressableWidget;drawNineSlicedTexture(Lnet/minecraft/client/util/math/MatrixStack;IIIIIIIIII)V"))
	private void mangoconfig$skinBox(MatrixStack matrices, int x, int y, int w, int h, int border, int borderY, int tw, int th, int u, int v) {
		if (ClientTheme.vanillaSkin.get()) {
			String sprite = v <= 46 ? "widget/button_disabled" : v >= 86 ? "widget/button_highlighted" : "widget/button";
			// the widget's alpha is already the shader colour vanilla set for its texture: it fades the fills the same way
			if (VanillaSkin.sprite(new DrawContext(matrices), sprite, x, y, w, h, 1f)) return;
		}
		DrawableHelper.drawNineSlicedTexture(matrices, x, y, w, h, border, borderY, tw, th, u, v);
	}
}
