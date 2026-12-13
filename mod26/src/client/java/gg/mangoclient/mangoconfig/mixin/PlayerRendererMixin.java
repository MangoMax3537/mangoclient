package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.CosmeticsFeature;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Gives every player renderer the wings-and-hats layer, last, over the cape. */
@Mixin(AvatarRenderer.class)
public abstract class PlayerRendererMixin {
	@SuppressWarnings({"rawtypes", "unchecked"})
	@Inject(method = "<init>", at = @At("TAIL"))
	private void mangoconfig$cosmetics(CallbackInfo ci) {
		((LivingRendererInvoker) this).mangoconfig$addFeature(new CosmeticsFeature((RenderLayerParent) (Object) this));
	}
}
