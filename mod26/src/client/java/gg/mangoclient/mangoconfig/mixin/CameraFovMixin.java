package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.Mods;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Zoom: from 26.1 the world FOV is worked out by the camera, not GameRenderer. */
@Mixin(Camera.class)
public class CameraFovMixin {
	@Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
	private void mangoconfig$zoom(float tickDelta, CallbackInfoReturnable<Float> cir) {
		float factor = Mods.zoomFactor();
		if (factor > 1.0001f) cir.setReturnValue(cir.getReturnValue() / factor);
		gg.mangoclient.mangoconfig.lyrics.SkyLyricsRenderer.captureFov(cir.getReturnValue());
	}
}
