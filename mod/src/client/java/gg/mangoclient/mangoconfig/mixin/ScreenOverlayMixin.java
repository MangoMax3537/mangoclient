package gg.mangoclient.mangoconfig.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import gg.mangoclient.mangoconfig.Mods;
import net.minecraft.client.gui.hud.InGameOverlayRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Low Fire and Hide Underwater: the textures drawn over the view itself.
 *
 * Both methods have taken three different argument lists since 1.20.5, but
 * always exactly one MatrixStack, so the handlers ask for nothing else.
 */
@Mixin(InGameOverlayRenderer.class)
public class ScreenOverlayMixin {
	@Unique
	private static boolean mangoconfig$firePushed;

	@Inject(method = "renderFireOverlay", at = @At("HEAD"), cancellable = true)
	private static void mangoconfig$lowFire(CallbackInfo ci, @Local(argsOnly = true) MatrixStack matrices) {
		mangoconfig$firePushed = false;
		float drop = Mods.fireDrop();
		if (drop <= 0f) return;
		if (Mods.fireHeight.get() >= 100) {
			ci.cancel();
			return;
		}
		matrices.push();
		matrices.translate(0f, -drop, 0f);
		mangoconfig$firePushed = true;
	}

	@Inject(method = "renderFireOverlay", at = @At("RETURN"))
	private static void mangoconfig$lowFireEnd(CallbackInfo ci, @Local(argsOnly = true) MatrixStack matrices) {
		if (mangoconfig$firePushed) matrices.pop();
		mangoconfig$firePushed = false;
	}

	@Inject(method = "renderUnderwaterOverlay", at = @At("HEAD"), cancellable = true)
	private static void mangoconfig$underwater(CallbackInfo ci) {
		if (Mods.hideUnderwater.value) ci.cancel();
	}
}
