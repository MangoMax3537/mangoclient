package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.look.LookSkin;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Vanilla's widgets and menu backgrounds, drawn the launcher's way instead (see VanillaSkin, LookSkin). 1.20-1.20.1: no GUI sprites
 * yet, the widgets are nine-sliced regions of widgets.png and its siblings (every overload ends in the 12-int one) and the checkbox a
 * plain region; the dirt goes through the two region overloads.
 */
@Mixin(DrawContext.class)
public class WidgetSkinMixin {
	@Inject(method = "drawNineSlicedTexture(Lnet/minecraft/util/Identifier;IIIIIIIIIIII)V", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$skinWidget(Identifier texture, int x, int y, int w, int h, int left, int top, int right, int bottom, int tw, int th,
		int u, int v, CallbackInfo ci) {
		if (LookSkin.nineSliced((DrawContext) (Object) this, texture, x, y, w, h, u, v)) ci.cancel();
	}

	@Inject(method = "drawTexture(Lnet/minecraft/util/Identifier;IIFFIIII)V", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$skinRegion(Identifier texture, int x, int y, float u, float v, int w, int h, int tw, int th, CallbackInfo ci) {
		if (LookSkin.region((DrawContext) (Object) this, texture, x, y, w, h, u, v)) ci.cancel();
	}

	@Inject(method = "drawTexture(Lnet/minecraft/util/Identifier;IIIFFIIII)V", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$skinBackground(Identifier texture, int x, int y, int z, float u, float v, int w, int h, int tw, int th, CallbackInfo ci) {
		if (LookSkin.background((DrawContext) (Object) this, texture, x, y, w, h)) ci.cancel();
	}
}
