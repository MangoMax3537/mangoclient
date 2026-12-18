package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.VanillaSkin;
import gg.mangoclient.mangoconfig.web.MenuFont;
import net.minecraft.client.gui.Font;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Widths measured while a menu draws are those of the launcher's typeface, so centred text stays centred. 26.1-26.2. */
@Mixin(Font.class)
public abstract class MenuWidthMixin {
	@Shadow
	public abstract int width(FormattedCharSequence text);

	@ModifyVariable(method = "width(Lnet/minecraft/util/FormattedCharSequence;)I", at = @At("HEAD"), argsOnly = true)
	private FormattedCharSequence mangoconfig$launcherWidth(FormattedCharSequence text) {
		return VanillaSkin.inScreen ? MenuFont.of(text) : text;
	}

	@Inject(method = "width(Lnet/minecraft/network/chat/FormattedText;)I", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$launcherWidthText(FormattedText text, CallbackInfoReturnable<Integer> cir) {
		if (VanillaSkin.inScreen) cir.setReturnValue(width(Language.getInstance().getVisualOrder(text)));
	}

	@Inject(method = "width(Ljava/lang/String;)I", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$launcherWidthString(String text, CallbackInfoReturnable<Integer> cir) {
		if (VanillaSkin.inScreen && text != null) cir.setReturnValue(width(Language.getInstance().getVisualOrder(FormattedText.of(text))));
	}
}
