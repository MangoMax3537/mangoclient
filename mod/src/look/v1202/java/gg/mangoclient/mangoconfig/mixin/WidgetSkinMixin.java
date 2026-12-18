package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.look.LookSkin;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Vanilla's widget sprites and menu backgrounds, drawn the launcher's way instead (see VanillaSkin, LookSkin). Every vanilla widget
 * draws through these calls, so every screen built from them changes, other mods' too. 1.20.2-1.20.6: GUI sprites by name as on
 * 1.21.11 (the plain overload passes on to the one with a z), their fade in the shader colour; backgrounds through the two region
 * overloads.
 */
@Mixin(DrawContext.class)
public class WidgetSkinMixin {
	@Inject(method = "drawGuiTexture(Lnet/minecraft/util/Identifier;IIIII)V", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$skinSprite(Identifier sprite, int x, int y, int z, int w, int h, CallbackInfo ci) {
		if (sprite.getNamespace().equals("minecraft") && LookSkin.sprite((DrawContext) (Object) this, sprite.getPath(), x, y, w, h)) ci.cancel();
	}

	@Inject(method = "drawTexture(Lnet/minecraft/util/Identifier;IIFFIIII)V", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$skinBackground(Identifier texture, int x, int y, float u, float v, int w, int h, int tw, int th, CallbackInfo ci) {
		if (LookSkin.background((DrawContext) (Object) this, texture, x, y, w, h)) ci.cancel();
	}

	@Inject(method = "drawTexture(Lnet/minecraft/util/Identifier;IIIFFIIII)V", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$skinBackgroundZ(Identifier texture, int x, int y, int z, float u, float v, int w, int h, int tw, int th, CallbackInfo ci) {
		if (LookSkin.background((DrawContext) (Object) this, texture, x, y, w, h)) ci.cancel();
	}
}
