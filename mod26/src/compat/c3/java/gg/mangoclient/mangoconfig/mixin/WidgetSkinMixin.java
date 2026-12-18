package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.VanillaSkin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Vanilla's widget sprites and menu backgrounds, drawn the launcher's way instead (see VanillaSkin); 26.4 draws with GuiPipeline instead of RenderPipeline. 26.4 (compat c3) only. */
@Mixin(GuiGraphicsExtractor.class)
public class WidgetSkinMixin {
	@Inject(method = "blitSprite(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/resources/Identifier;IIIII)V", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$skinSprite(GuiPipeline pipeline, Identifier sprite, int x, int y, int w, int h, int colour, CallbackInfo ci) {
		if (sprite.getNamespace().equals("minecraft") && VanillaSkin.sprite((GuiGraphicsExtractor) (Object) this, sprite.getPath(), x, y, w, h, (colour >>> 24) / 255f)) ci.cancel();
	}

	@Inject(method = "blitSprite(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/resources/Identifier;IIII)V", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$skinSpritePlain(GuiPipeline pipeline, Identifier sprite, int x, int y, int w, int h, CallbackInfo ci) {
		if (sprite.getNamespace().equals("minecraft") && VanillaSkin.sprite((GuiGraphicsExtractor) (Object) this, sprite.getPath(), x, y, w, h, 1f)) ci.cancel();
	}

	@Inject(method = "blitSprite(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/resources/Identifier;IIIIF)V", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$skinSpriteAlpha(GuiPipeline pipeline, Identifier sprite, int x, int y, int w, int h, float alpha, CallbackInfo ci) {
		if (sprite.getNamespace().equals("minecraft") && VanillaSkin.sprite((GuiGraphicsExtractor) (Object) this, sprite.getPath(), x, y, w, h, alpha)) ci.cancel();
	}

	@Inject(method = "blit(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$skinBackground(GuiPipeline pipeline, Identifier texture, int x, int y, float u, float v, int w, int h, int tw, int th, CallbackInfo ci) {
		if (texture.getNamespace().equals("minecraft") && VanillaSkin.background((GuiGraphicsExtractor) (Object) this, texture.getPath(), x, y, w, h)) ci.cancel();
	}
}
