package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.web.VanillaOptions;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Two things around opening a screen (see VanillaOptions): while the options page reads vanilla's options, a button's screen is
 * caught instead of shown; and vanilla's own options screen opens as the launcher-style options page. 26.3 (the Gui holds the screen).
 */
@Mixin(Gui.class)
public class SetScreenMixin {
	@Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$optionsPage(Screen screen, CallbackInfo ci) {
		if (VanillaOptions.capture(screen)) {
			ci.cancel();
			return;
		}
		Screen page = VanillaOptions.replace(screen);
		if (page != null) {
			ci.cancel();
			((Gui) (Object) this).setScreen(page);
		}
	}
}
