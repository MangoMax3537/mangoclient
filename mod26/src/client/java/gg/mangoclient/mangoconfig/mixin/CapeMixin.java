package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.Cosmetics;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A picked cape replaces the skin's own, on the back and on an elytra. */
@Mixin(AbstractClientPlayer.class)
public abstract class CapeMixin {
	@Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
	private void mangoconfig$cape(CallbackInfoReturnable<PlayerSkin> cir) {
		Cosmetics.Loadout look = Cosmetics.of(((Entity) (Object) this).getUUID());
		if (look == null || look.cape().isEmpty()) return;
		PlayerSkin skin = cir.getReturnValue();
		Identifier id = Cosmetics.capeTexture(look.cape());
		ClientAsset.Texture cape = new ClientAsset.ResourceTexture(id, id);
		cir.setReturnValue(new PlayerSkin(skin.body(), cape, cape, skin.model(), skin.secure()));
	}
}
