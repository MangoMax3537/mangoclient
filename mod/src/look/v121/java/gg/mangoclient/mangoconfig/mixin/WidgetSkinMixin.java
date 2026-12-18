package gg.mangoclient.mangoconfig.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import gg.mangoclient.mangoconfig.VanillaSkin;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Vanilla's widget sprites and menu backgrounds, drawn the launcher's way instead (see VanillaSkin). Every vanilla widget draws
 * through these calls, so every screen built from them changes, other mods' too. 1.21-1.21.1: sprites carry no colour, a widget
 * fades through the shader colour (setShaderColor) around the call, so that alpha is handed to VanillaSkin and the shader colour is
 * white while it draws (its fills and icons would be faded twice otherwise), then put back. The plain sprite overload hands on to
 * the one with a z; menu backgrounds come through the two whole-texture drawTexture overloads (Screen's with a z, the lists' and
 * tab bar's without), which do not call each other.
 */
@Mixin(DrawContext.class)
public class WidgetSkinMixin {
	@Inject(method = "drawGuiTexture(Lnet/minecraft/util/Identifier;IIIII)V", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$skinSprite(Identifier sprite, int x, int y, int z, int w, int h, CallbackInfo ci) {
		if (!sprite.getNamespace().equals("minecraft")) return;
		float[] c = RenderSystem.getShaderColor();
		float r = c[0], g = c[1], b = c[2], a = c[3];
		RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
		boolean drawn = VanillaSkin.sprite((DrawContext) (Object) this, sprite.getPath(), x, y, w, h, a);
		RenderSystem.setShaderColor(r, g, b, a);
		if (drawn) ci.cancel();
	}

	@Inject(method = "drawTexture(Lnet/minecraft/util/Identifier;IIIFFIIII)V", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$skinScreenBackground(Identifier texture, int x, int y, int z, float u, float v, int w, int h, int tw, int th, CallbackInfo ci) {
		if (mangoconfig$background(texture, x, y, w, h)) ci.cancel();
	}

	@Inject(method = "drawTexture(Lnet/minecraft/util/Identifier;IIFFIIII)V", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$skinBackground(Identifier texture, int x, int y, float u, float v, int w, int h, int tw, int th, CallbackInfo ci) {
		if (mangoconfig$background(texture, x, y, w, h)) ci.cancel();
	}

	@Unique
	private boolean mangoconfig$background(Identifier texture, int x, int y, int w, int h) {
		if (!texture.getNamespace().equals("minecraft")) return false;
		float[] c = RenderSystem.getShaderColor();
		float r = c[0], g = c[1], b = c[2], a = c[3];
		RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
		boolean drawn = VanillaSkin.background((DrawContext) (Object) this, texture.getPath(), x, y, w, h);
		RenderSystem.setShaderColor(r, g, b, a);
		return drawn;
	}
}
