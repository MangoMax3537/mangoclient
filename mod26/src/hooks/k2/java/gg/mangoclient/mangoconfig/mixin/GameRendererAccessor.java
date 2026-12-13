package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.compat.Compat;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 26.3+: there is no single post effect slot any more; the game rebuilds a
 * list of requested effects every frame, and the saturation chain joins it
 * at the end.
 */
@Mixin(GameRenderer.class)
public class GameRendererAccessor {
	@Shadow @Final private List<Identifier> requestedPostEffects;
	@Shadow @Final private List<Identifier> failedPostEffects;

	@Inject(method = "update", at = @At("TAIL"))
	private void mangoconfig$saturation(DeltaTracker delta, CallbackInfo ci) {
		Identifier id = Compat.extraPostEffect;
		if (id == null) return;
		if (failedPostEffects.contains(id)) {
			Compat.extraPostEffectFailed = true;
			return;
		}
		if (!requestedPostEffects.contains(id)) requestedPostEffects.add(id);
	}
}
