package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.web.ChromiumView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The FreeType library itself is freed at exit too (from 1.20.5), with the same harfbuzz clash as {@link FontManagerMixin}: left to
 * the operating system once Chromium ran. Pseudo: older versions have no such class.
 */
@Pseudo
@Mixin(targets = "net.minecraft.client.font.FreeTypeUtil")
public class FreeTypeUtilMixin {
	@Inject(method = "release", at = @At("HEAD"), cancellable = true, require = 0, remap = true)
	private static void mangoconfig$keepFreeTypeAfterChromium(CallbackInfo ci) {
		if (ChromiumView.started()) ci.cancel();
	}
}
