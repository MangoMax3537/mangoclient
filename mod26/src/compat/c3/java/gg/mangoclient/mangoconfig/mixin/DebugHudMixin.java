package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.Visuals;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.DebugScreenOverlay;

/** Custom F3: marks the text columns so DrawContextMixin restyles them. */
@Mixin(DebugScreenOverlay.class)
public class DebugHudMixin {
	@Inject(method = "extractRenderState", at = @At("HEAD"))
	private void mangoconfig$enter(CallbackInfo ci) {
		Visuals.scope = Visuals.Scope.F3;
	}

	@Inject(method = "extractRenderState", at = @At("RETURN"))
	private void mangoconfig$leave(CallbackInfo ci) {
		Visuals.scope = Visuals.Scope.NONE;
	}
}
