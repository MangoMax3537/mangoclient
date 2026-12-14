package gg.mangoclient.mangoconfig.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import gg.mangoclient.mangoconfig.VanillaSkin;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Vanilla's widget sprites and menu backgrounds, drawn the launcher's way instead (see VanillaSkin). Every vanilla widget draws
 * through these calls, so every screen built from them changes, other mods' too. 1.21.11 only (the web u1 builds).
 */
@Mixin(DrawContext.class)
public class WidgetSkinMixin {
	@Inject(method = "drawGuiTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIIII)V", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$skinSprite(RenderPipeline pipeline, Identifier sprite, int x, int y, int w, int h, int colour, CallbackInfo ci) {
		if (sprite.getNamespace().equals("minecraft") && VanillaSkin.sprite((DrawContext) (Object) this, sprite.getPath(), x, y, w, h, (colour >>> 24) / 255f)) ci.cancel();
	}

	@Inject(method = "drawGuiTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIII)V", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$skinSpritePlain(RenderPipeline pipeline, Identifier sprite, int x, int y, int w, int h, CallbackInfo ci) {
		if (sprite.getNamespace().equals("minecraft") && VanillaSkin.sprite((DrawContext) (Object) this, sprite.getPath(), x, y, w, h, 1f)) ci.cancel();
	}

	@Inject(method = "drawGuiTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIIIF)V", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$skinSpriteAlpha(RenderPipeline pipeline, Identifier sprite, int x, int y, int w, int h, float alpha, CallbackInfo ci) {
		if (sprite.getNamespace().equals("minecraft") && VanillaSkin.sprite((DrawContext) (Object) this, sprite.getPath(), x, y, w, h, alpha)) ci.cancel();
	}

	@Inject(method = "drawTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIFFIIII)V", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$skinBackground(RenderPipeline pipeline, Identifier texture, int x, int y, float u, float v, int w, int h, int tw, int th, CallbackInfo ci) {
		if (texture.getNamespace().equals("minecraft") && VanillaSkin.background((DrawContext) (Object) this, texture.getPath(), x, y, w, h)) ci.cancel();
	}
}
