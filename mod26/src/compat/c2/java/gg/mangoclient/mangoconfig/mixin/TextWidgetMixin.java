package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.ClientTheme;
import gg.mangoclient.mangoconfig.Ui;
import gg.mangoclient.mangoconfig.compat.Compat;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Screen titles and labels (StringWidgets) in the launcher's typeface; styled where set, so they are measured in it too. */
@Mixin(StringWidget.class)
public class TextWidgetMixin {
	@ModifyArg(method = "<init>(IIIILnet/minecraft/network/chat/Component;Lnet/minecraft/client/gui/Font;)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/AbstractStringWidget;<init>(IIIILnet/minecraft/network/chat/Component;Lnet/minecraft/client/gui/Font;)V"), index = 4)
	private static Component mangoconfig$launcherFont(Component text) {
		return styled(text);
	}

	@ModifyVariable(method = "setMessage", at = @At("HEAD"), argsOnly = true)
	private Component mangoconfig$launcherFontSet(Component text) {
		return styled(text);
	}

	private static Component styled(Component text) {
		if (text == null || !ClientTheme.vanillaSkin.get()) return text;
		return Component.empty().setStyle(Compat.withFont(Style.EMPTY, Ui.Weight.SEMIBOLD.font)).append(text);
	}
}
