package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.WebTitleScreen;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The game is closing: the web menu's page and Chromium go first (its helper processes would otherwise keep the game alive). */
@Mixin(Minecraft.class)
public class MinecraftCloseMixin {
	@Inject(method = "close", at = @At("HEAD"))
	private void mangoconfig$closeChromium(CallbackInfo ci) {
		WebTitleScreen.shutdown();
	}
}
