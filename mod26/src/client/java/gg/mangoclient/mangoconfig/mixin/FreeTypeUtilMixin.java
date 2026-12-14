package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.web.ChromiumView;
import net.minecraft.client.gui.font.providers.FreeTypeUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The FreeType library itself is freed at exit too, with the same harfbuzz clash as {@link FontManagerMixin}. */
@Mixin(FreeTypeUtil.class)
public class FreeTypeUtilMixin {
	@Inject(method = "destroy", at = @At("HEAD"), cancellable = true, require = 0)
	private static void mangoconfig$keepFreeTypeAfterChromium(CallbackInfo ci) {
		if (ChromiumView.started()) ci.cancel();
	}
}
