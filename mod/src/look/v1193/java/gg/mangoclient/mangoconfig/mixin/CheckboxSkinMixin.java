package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.ClientTheme;
import gg.mangoclient.mangoconfig.VanillaSkin;
import gg.mangoclient.mangoconfig.gui.DrawContext;
import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.client.gui.widget.CheckboxWidget;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Checkboxes the launcher's way (VanillaSkin's widget/checkbox sprites): vanilla draws one cell of textures/gui/checkbox.png, u 20
 * when focused or hovered, v 20 when checked. 1.19-1.19.4.
 */
@Mixin(CheckboxWidget.class)
public abstract class CheckboxSkinMixin {
	@Redirect(method = "renderButton", require = 0, at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/widget/CheckboxWidget;drawTexture(Lnet/minecraft/client/util/math/MatrixStack;IIFFIIII)V"))
	private void mangoconfig$skinBox(MatrixStack matrices, int x, int y, float u, float v, int w, int h, int tw, int th) {
		if (ClientTheme.vanillaSkin.get()) {
			String sprite = (v >= 20 ? "widget/checkbox_selected" : "widget/checkbox") + (u >= 20 ? "_highlighted" : "");
			if (VanillaSkin.sprite(new DrawContext(matrices), sprite, x, y, w, h, 1f)) return;
		}
		DrawableHelper.drawTexture(matrices, x, y, u, v, w, h, tw, th);
	}
}
