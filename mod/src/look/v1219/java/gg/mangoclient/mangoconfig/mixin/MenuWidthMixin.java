package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.VanillaSkin;
import gg.mangoclient.mangoconfig.web.MenuFont;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.text.OrderedText;
import net.minecraft.text.StringVisitable;
import net.minecraft.util.Language;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Widths measured while a menu draws are those of the launcher's typeface, so centred text stays centred. 1.21.9-1.21.10. */
@Mixin(TextRenderer.class)
public abstract class MenuWidthMixin {
	@Shadow
	public abstract int getWidth(OrderedText text);

	@ModifyVariable(method = "getWidth(Lnet/minecraft/text/OrderedText;)I", at = @At("HEAD"), argsOnly = true)
	private OrderedText mangoconfig$launcherWidth(OrderedText text) {
		return VanillaSkin.inScreen ? MenuFont.of(text) : text;
	}

	@Inject(method = "getWidth(Lnet/minecraft/text/StringVisitable;)I", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$launcherWidthVisitable(StringVisitable text, CallbackInfoReturnable<Integer> cir) {
		if (VanillaSkin.inScreen) cir.setReturnValue(getWidth(Language.getInstance().reorder(text)));
	}

	@Inject(method = "getWidth(Ljava/lang/String;)I", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$launcherWidthString(String text, CallbackInfoReturnable<Integer> cir) {
		if (VanillaSkin.inScreen && text != null) cir.setReturnValue(getWidth(Language.getInstance().reorder(StringVisitable.plain(text))));
	}
}
