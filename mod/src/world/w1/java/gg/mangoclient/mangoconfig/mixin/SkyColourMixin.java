package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.lyrics.SkyBox;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeInterpolator;
import net.minecraft.world.attribute.EnvironmentAttributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The fog colour at the horizon, read for the camera through this
 * interpolator every frame (an environment attribute since 1.21.11). While a
 * skybox shows, distant terrain fades into the skybox's own horizon instead of
 * vanilla's blue. Every other attribute passes straight through.
 */
@Mixin(EnvironmentAttributeInterpolator.class)
public class SkyColourMixin {
	@Inject(method = "get", at = @At("RETURN"), cancellable = true)
	private void mangoconfig$fog(EnvironmentAttribute<?> attribute, float tickProgress, CallbackInfoReturnable<Object> cir) {
		if (attribute != EnvironmentAttributes.FOG_COLOR_VISUAL) return;
		if (!(cir.getReturnValue() instanceof Integer v)) return;
		int out = SkyBox.horizon(v);
		if (out != v) cir.setReturnValue(out);
	}
}
