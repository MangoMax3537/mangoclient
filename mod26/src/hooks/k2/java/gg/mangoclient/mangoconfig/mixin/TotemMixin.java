package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.Pvp;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** No totem animation, 26.3+: the local player keeps the item activation. */
@Mixin(net.minecraft.client.player.LocalPlayer.class)
public class TotemMixin {
	// The totem flash is the item vanilla floats across the screen; never
	// handing it over means no flash, while the sound and particles stay.
	@Inject(method = "displayItemActivation", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$noTotemPop(ItemStack stack, CallbackInfo ci) {
		if (Pvp.noTotemAnimation.value && stack.is(Items.TOTEM_OF_UNDYING)) ci.cancel();
	}
}
