package gg.mangoclient.mangoconfig.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import gg.mangoclient.mangoconfig.Mods;
import net.minecraft.client.renderer.ScreenEffectRenderer;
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
@Mixin(ScreenEffectRenderer.class)
public class ScreenOverlayMixin {
	@Unique
	private static boolean mangoconfig$firePushed;

	@Inject(method = {"renderFire", "submitFire"}, at = @At("HEAD"), cancellable = true)
	private static void mangoconfig$lowFire(CallbackInfo ci, @Local(argsOnly = true) PoseStack matrices) {
		mangoconfig$firePushed = false;
		float drop = Mods.fireDrop();
		if (drop <= 0f) return;
		if (Mods.fireHeight.get() >= 100) {
			ci.cancel();
			return;
		}
		matrices.pushPose();
		matrices.translate(0f, -drop, 0f);
		mangoconfig$firePushed = true;
	}

	@Inject(method = {"renderFire", "submitFire"}, at = @At("RETURN"))
	private static void mangoconfig$lowFireEnd(CallbackInfo ci, @Local(argsOnly = true) PoseStack matrices) {
		if (mangoconfig$firePushed) matrices.popPose();
		mangoconfig$firePushed = false;
	}

	@Inject(method = {"renderWater", "submitWater"}, at = @At("HEAD"), cancellable = true)
	private static void mangoconfig$underwater(CallbackInfo ci) {
		if (Mods.hideUnderwater.value) ci.cancel();
	}
}
