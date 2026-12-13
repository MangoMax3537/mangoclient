package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.Mods;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Screen-wide textures vanilla lays over the HUD: the pumpkin's view, the
 * powder snow frost and the vignette. Their methods have kept the same shape
 * since 1.20.5, so one class serves every version.
 */
@Mixin(InGameHud.class)
public class HudExtrasMixin {
	@Inject(method = "renderOverlay", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$overlay(CallbackInfo ci, @Local(argsOnly = true) Identifier texture) {
		String path = texture.getPath();
		if (Mods.hidePumpkin.value && path.endsWith("pumpkinblur.png")) ci.cancel();
		else if (Mods.hidePowderSnow.value && path.endsWith("powder_snow_outline.png")) ci.cancel();
	}

	@Inject(method = "renderVignetteOverlay", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$vignette(CallbackInfo ci) {
		if (Mods.hideVignette.value) ci.cancel();
	}
}
