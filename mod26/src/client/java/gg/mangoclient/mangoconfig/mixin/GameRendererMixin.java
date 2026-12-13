package gg.mangoclient.mangoconfig.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import gg.mangoclient.mangoconfig.Mods;
import gg.mangoclient.mangoconfig.Pvp;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The two things that need the camera itself: zooming and holding the view
 * still when the player is hit.
 *
 * Both read a flag and nothing else, so a frame costs the same whether the mod
 * is on or off.
 */
@Mixin(GameRenderer.class)
public class GameRendererMixin {
	@Inject(method = "bobHurt", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$noHurtCam(net.minecraft.client.renderer.state.level.CameraRenderState camera, PoseStack matrices, CallbackInfo ci) {
		if (Mods.noHurtCam.value) ci.cancel();
	}
}
