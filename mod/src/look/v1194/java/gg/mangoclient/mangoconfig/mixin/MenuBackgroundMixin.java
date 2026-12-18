package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.look.LookTextures;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.TextureManager;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The dirt behind menus opened without a world and under every list, the launcher's ink instead (see LookTextures): binding a
 * texture by name goes through here (RenderSystem.setShaderTexture), so the dirt's name resolves to the ink texel. 1.19-1.19.4.
 */
@Mixin(TextureManager.class)
public abstract class MenuBackgroundMixin {
	@Inject(method = "getTexture(Lnet/minecraft/util/Identifier;)Lnet/minecraft/client/texture/AbstractTexture;", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$ink(Identifier id, CallbackInfoReturnable<AbstractTexture> cir) {
		AbstractTexture ink = LookTextures.background(id);
		if (ink != null) cir.setReturnValue(ink);
	}
}
