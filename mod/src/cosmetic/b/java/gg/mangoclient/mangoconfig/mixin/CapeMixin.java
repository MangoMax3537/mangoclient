package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.Cosmetics;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A picked cape replaces the skin's own, on the back and on an elytra. */
@Mixin(AbstractClientPlayerEntity.class)
public abstract class CapeMixin {
	@Inject(method = "getSkinTextures", at = @At("RETURN"), cancellable = true)
	private void mangoconfig$cape(CallbackInfoReturnable<SkinTextures> cir) {
		Cosmetics.Loadout look = Cosmetics.of(((Entity) (Object) this).getUuid());
		if (look == null || look.cape().isEmpty()) return;
		SkinTextures skin = cir.getReturnValue();
		Identifier cape = Cosmetics.capeTexture(look.cape());
		cir.setReturnValue(new SkinTextures(skin.texture(), skin.textureUrl(), cape, cape, skin.model(), skin.secure()));
	}
}
