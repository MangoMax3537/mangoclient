package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.Cosmetics;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A picked cape replaces the skin's own, on the back and on an elytra.
 *
 * 1.20-1.20.1 variant: no SkinTextures record yet, the player hands out the
 * cape and the elytra texture one getter each.
 */
@Mixin(AbstractClientPlayerEntity.class)
public abstract class CapeMixin {
	@Inject(method = {"getCapeTexture", "getElytraTexture"}, at = @At("RETURN"), cancellable = true)
	private void mangoconfig$cape(CallbackInfoReturnable<Identifier> cir) {
		Cosmetics.Loadout look = Cosmetics.of(((Entity) (Object) this).getUuid());
		if (look == null || look.cape().isEmpty()) return;
		cir.setReturnValue(Cosmetics.capeTexture(look.cape()));
	}
}
