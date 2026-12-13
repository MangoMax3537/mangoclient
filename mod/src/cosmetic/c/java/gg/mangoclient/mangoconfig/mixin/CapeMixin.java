package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.Cosmetics;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.AssetInfo;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A picked cape replaces the skin's own, on the back and on an elytra. */
@Mixin(AbstractClientPlayerEntity.class)
public abstract class CapeMixin {
	@Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
	private void mangoconfig$cape(CallbackInfoReturnable<SkinTextures> cir) {
		Cosmetics.Loadout look = Cosmetics.of(((Entity) (Object) this).getUuid());
		if (look == null || look.cape().isEmpty()) return;
		SkinTextures skin = cir.getReturnValue();
		Identifier id = Cosmetics.capeTexture(look.cape());
		AssetInfo.TextureAsset cape = new AssetInfo.TextureAssetInfo(id, id);
		cir.setReturnValue(new SkinTextures(skin.body(), cape, cape, skin.model(), skin.secure()));
	}
}
