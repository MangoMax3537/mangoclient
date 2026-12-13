package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.Visuals;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fullbright and Brightness: the raw gamma is swapped in only while vanilla
 * builds the lightmap, so the slider in its own options never moves.
 */
@Mixin(LightmapRenderStateExtractor.class)
public class LightmapTextureManagerMixin {
	@Unique private Object mangoconfig$normalGamma;
	@Unique private boolean mangoconfig$gammaInjected;

	@Inject(method = "extract", at = @At("HEAD"))
	private void mangoconfig$injectFullbright(LightmapRenderState state, float delta, CallbackInfo ci) {
		Double override = Visuals.gammaOverride();
		if (override == null) return;
		OptionInstance<Double> gamma = Minecraft.getInstance().options.gamma();
		SimpleOptionAccessor raw = (SimpleOptionAccessor) (Object) gamma;
		mangoconfig$normalGamma = raw.mangoconfig$getRawValue();
		raw.mangoconfig$setRawValue(override);
		mangoconfig$gammaInjected = true;
	}

	@Inject(method = "extract", at = @At("RETURN"))
	private void mangoconfig$restoreBrightness(LightmapRenderState state, float delta, CallbackInfo ci) {
		if (!mangoconfig$gammaInjected) return;
		OptionInstance<Double> gamma = Minecraft.getInstance().options.gamma();
		((SimpleOptionAccessor) (Object) gamma).mangoconfig$setRawValue(mangoconfig$normalGamma);
		mangoconfig$normalGamma = null;
		mangoconfig$gammaInjected = false;
	}
}
