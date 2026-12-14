package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.web.VanillaOptions;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Two things around opening a screen (see VanillaOptions): while the settings page reads vanilla's options, a button's screen is
 * caught instead of shown; and vanilla's own options screen opens as the launcher-style settings page. 1.21.11.
 */
@Mixin(MinecraftClient.class)
public class SetScreenMixin {
	@Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$settingsPage(Screen screen, CallbackInfo ci) {
		if (VanillaOptions.capture(screen)) {
			ci.cancel();
			return;
		}
		Screen page = VanillaOptions.replace(screen);
		if (page != null) {
			ci.cancel();
			((MinecraftClient) (Object) this).setScreen(page);
		}
	}
}
