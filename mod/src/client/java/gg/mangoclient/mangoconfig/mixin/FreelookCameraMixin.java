package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.Freelook;
import net.minecraft.client.render.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/** While freelook is on, the camera looks where the freelook turn says, not where the player looks; it then backs off from there. */
@Mixin(Camera.class)
public class FreelookCameraMixin {
	@ModifyArgs(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/Camera;setRotation(FF)V"), require = 0)
	private void mangoconfig$freelook(Args args) {
		if (!Freelook.active()) return;
		args.set(0, Freelook.yaw());
		args.set(1, Freelook.pitch());
	}
}
