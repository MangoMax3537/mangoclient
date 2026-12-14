package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.ClientTheme;
import gg.mangoclient.mangoconfig.Ui;
import gg.mangoclient.mangoconfig.compat.Compat;
import net.minecraft.client.gui.widget.TextWidget;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Screen titles and labels (vanilla builds them as TextWidgets) in the launcher's typeface, when vanilla's screens wear the
 * launcher's look (VanillaSkin). The text is styled where it is set, so its width is measured in that typeface too.
 */
@Mixin(TextWidget.class)
public class TextWidgetMixin {
	@ModifyArg(method = "<init>(IIIILnet/minecraft/text/Text;Lnet/minecraft/client/font/TextRenderer;)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/widget/AbstractTextWidget;<init>(IIIILnet/minecraft/text/Text;Lnet/minecraft/client/font/TextRenderer;)V"), index = 4)
	private static Text mangoconfig$launcherFont(Text text) {
		return styled(text);
	}

	@ModifyVariable(method = "setMessage", at = @At("HEAD"), argsOnly = true)
	private Text mangoconfig$launcherFontSet(Text text) {
		return styled(text);
	}

	private static Text styled(Text text) {
		if (text == null || !ClientTheme.vanillaSkin.get()) return text;
		return Text.empty().setStyle(Compat.withFont(Style.EMPTY, Ui.Weight.SEMIBOLD.font)).append(text);
	}
}
