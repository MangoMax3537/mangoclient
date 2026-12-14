package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.web.ChromiumView;
import com.mojang.blaze3d.font.TrueTypeGlyphProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The same harfbuzz clash as {@link FontManagerMixin}, for one font: once Chromium ran, freeing a FreeType face crashes the JVM
 * (SIGBUS in hb_face_destroy), and the game frees its fonts on every resource reload (the end of loading, F3+T, a language or pack
 * change), not only at exit. Once Chromium ran, a replaced font is left in memory instead (a few KB a reload).
 */
@Mixin(TrueTypeGlyphProvider.class)
public class TrueTypeFontMixin {
	@Inject(method = "close", at = @At("HEAD"), cancellable = true, require = 0)
	private void mangoconfig$keepAfterChromium(CallbackInfo ci) {
		if (ChromiumView.started()) ci.cancel();
	}
}
