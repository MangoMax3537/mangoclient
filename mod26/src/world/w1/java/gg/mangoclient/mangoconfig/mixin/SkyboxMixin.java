package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.lyrics.SkyBox;
import gg.mangoclient.mangoconfig.world.SkyboxDrawer;
import net.minecraft.client.renderer.SkyRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Custom Sky. The overworld sky is drawn in steps - the sky dome, the sunrise
 * glow, the sun, moon and stars, then the dark half below the horizon. The
 * skybox goes in right after the dome, so the sun and moon can still be drawn
 * on top of it, and the steps it replaces are skipped.
 */
@Mixin(SkyRenderer.class)
public class SkyboxMixin {
	@Inject(method = "renderSkyDisc", at = @At("TAIL"))
	private void mangoconfig$skybox(int color, CallbackInfo ci) {
		SkyboxDrawer.draw(color);
	}

	@Inject(method = "renderSunriseAndSunset", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$noGlow(CallbackInfo ci) {
		if (SkyBox.hideVanillaBodies()) ci.cancel();
	}

	@Inject(method = "renderSunMoonAndStars", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$noBodies(CallbackInfo ci) {
		if (SkyBox.hideVanillaBodies()) ci.cancel();
	}

	@Inject(method = "renderDarkDisc", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$noVoid(CallbackInfo ci) {
		if (SkyBox.hideVanillaVoid()) ci.cancel();
	}
}
