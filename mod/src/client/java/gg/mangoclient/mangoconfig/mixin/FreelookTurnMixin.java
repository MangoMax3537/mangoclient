package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.Freelook;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While freelook is on, the mouse turns the camera, not the player (see Freelook). */
@Mixin(Entity.class)
public class FreelookTurnMixin {
	@Inject(method = "changeLookDirection", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$freelook(double dx, double dy, CallbackInfo ci) {
		if ((Object) this == MinecraftClient.getInstance().player && Freelook.look(dx, dy)) ci.cancel();
	}
}
