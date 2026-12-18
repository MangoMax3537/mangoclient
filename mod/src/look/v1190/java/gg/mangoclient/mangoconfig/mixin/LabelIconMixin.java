package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.LabelIcons;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * A button that shows an icon before its label (the pause menu's, see PauseMenuMixin): its label is centred in the button's room
 * right of the icon, so icon and label sit centred together. Vanilla centres the label in the whole button. 1.19-1.19.3, where the
 * label is drawn centred by ClickableWidget.renderButton.
 */
@Mixin(ClickableWidget.class)
public abstract class LabelIconMixin {
	@Redirect(method = "renderButton", require = 0, at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/widget/ClickableWidget;drawCenteredText(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/text/Text;III)V"))
	private void mangoconfig$roomForIcon(MatrixStack matrices, TextRenderer tr, Text text, int cx, int y, int colour) {
		// vanilla centres on x + width / 2; with the icon, on the middle of the room right of it
		if (LabelIcons.ICONS.containsKey(this)) cx += LabelIcons.ROOM / 2;
		DrawableHelper.drawCenteredText(matrices, tr, text, cx, y, colour);
	}
}
