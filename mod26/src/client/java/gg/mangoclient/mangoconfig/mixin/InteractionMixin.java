package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.Combat;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The moment a hit lands, which is the one thing the HUD hook cannot see.
 *
 * Nothing is changed here - the swing goes out exactly as it always did - the
 * hit is only measured on the way past, for the reach and combo modules.
 */
@Mixin(MultiPlayerGameMode.class)
public class InteractionMixin {
	@Inject(method = "attack", at = @At("HEAD"))
	private void mangoconfig$onAttack(Player player, Entity target, CallbackInfo ci) {
		Combat.onAttack(player, target);
	}
}
