package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.ClientTheme;
import gg.mangoclient.mangoconfig.VanillaSkin;
import gg.mangoclient.mangoconfig.gui.DrawContext;
import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Text fields the launcher's way (VanillaSkin's widget/text_field sprites): vanilla fills a 1 px frame (white when focused, grey
 * otherwise) and a black inside; the frame's fill draws the field, the inside's nothing. 1.19-1.19.4.
 */
@Mixin(TextFieldWidget.class)
public abstract class TextFieldSkinMixin {
	@Redirect(method = "renderButton", require = 0, at = @At(value = "INVOKE", ordinal = 0,
		target = "Lnet/minecraft/client/gui/widget/TextFieldWidget;fill(Lnet/minecraft/client/util/math/MatrixStack;IIIII)V"))
	private void mangoconfig$skinField(MatrixStack matrices, int x1, int y1, int x2, int y2, int colour) {
		if (ClientTheme.vanillaSkin.get() && VanillaSkin.sprite(new DrawContext(matrices),
			colour == -1 ? "widget/text_field_highlighted" : "widget/text_field", x1, y1, x2 - x1, y2 - y1, 1f)) return;
		DrawableHelper.fill(matrices, x1, y1, x2, y2, colour);
	}

	@Redirect(method = "renderButton", require = 0, at = @At(value = "INVOKE", ordinal = 1,
		target = "Lnet/minecraft/client/gui/widget/TextFieldWidget;fill(Lnet/minecraft/client/util/math/MatrixStack;IIIII)V"))
	private void mangoconfig$skinFieldInside(MatrixStack matrices, int x1, int y1, int x2, int y2, int colour) {
		if (!ClientTheme.vanillaSkin.get()) DrawableHelper.fill(matrices, x1, y1, x2, y2, colour);
	}
}
