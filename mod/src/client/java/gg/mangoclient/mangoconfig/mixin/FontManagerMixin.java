package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.web.ChromiumView;
import net.minecraft.client.font.FontManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Once Chromium ran, the system's libharfbuzz is loaded (a dependency of libcef) and the game's FreeType (LWJGL) resolves
 * hb_face_destroy to it when the fonts are freed at exit, which crashes the JVM (SIGBUS) after the world is saved. The fonts are only
 * freed when the game closes, so they are left to the operating system then.
 */
@Mixin(FontManager.class)
public class FontManagerMixin {
	@Inject(method = "close", at = @At("HEAD"), cancellable = true, require = 0)
	private void mangoconfig$keepFontsAfterChromium(CallbackInfo ci) {
		if (ChromiumView.started()) ci.cancel();
	}
}
