package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.Mods;
import net.minecraft.client.gui.DrawContext;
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
	private void mangoconfig$overlay(DrawContext context, Identifier texture, float opacity, CallbackInfo ci) {
		String path = texture.getPath();
		if (Mods.hidePumpkin.value && path.endsWith("pumpkinblur.png")) ci.cancel();
		else if (Mods.hidePowderSnow.value && path.endsWith("powder_snow_outline.png")) ci.cancel();
	}

	@Inject(method = "renderVignetteOverlay", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$vignette(DrawContext context, Entity entity, CallbackInfo ci) {
		if (Mods.hideVignette.value) ci.cancel();
	}
}
