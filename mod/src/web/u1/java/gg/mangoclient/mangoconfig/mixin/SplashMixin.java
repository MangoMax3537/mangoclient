package gg.mangoclient.mangoconfig.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.SplashOverlay;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.texture.TextureManager;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.InputStream;
import java.util.function.IntSupplier;

/**
 * The loading screen (game start, F3+T, a language or pack change) in MangoClient's look instead of Mojang's: the launcher's dark
 * surface instead of Mojang red, the MangoClient icon, large, instead of the Mojang logo, a thin mango progress line instead of the white
 * bar. Vanilla keeps running its fades and its finishing; only what it draws is swapped. 1.21.11.
 */
@Mixin(SplashOverlay.class)
public class SplashMixin {
	/** The launcher's window surface (--ink-0). */
	@Unique
	private static final int INK = 0x0B0C0E;
	@Unique
	private static final int MANGO = 0xFFAD32;
	@Unique
	private static final Identifier ICON = Identifier.of("mangoconfig", "splash_icon");
	@Unique
	private static boolean iconReady;

	@Shadow
	private float progress;

	/**
	 * The icon and the wordmark, read from the mod's own jar: at the first loading screen the game has not loaded any mod's resources
	 * (nor fonts) yet. The wordmark is the title's, rendered from Bricolage Grotesque into textures/brand/wordmark.png.
	 */
	@Inject(method = "init", at = @At("TAIL"))
	private static void mangoconfig$loadIcon(TextureManager textures, CallbackInfo ci) {
		try (InputStream in = SplashMixin.class.getResourceAsStream("/assets/mangoconfig/icon.png")) {
			if (in == null) return;
			textures.registerTexture(ICON, new NativeImageBackedTexture(() -> "mangoconfig splash icon", NativeImage.read(in)));
			iconReady = true;
		} catch (Exception e) {
			iconReady = false;
		}
	}

	@Redirect(method = "render", at = @At(value = "INVOKE", target = "Ljava/util/function/IntSupplier;getAsInt()I"))
	private int mangoconfig$surface(IntSupplier brand) {
		return INK;
	}

	/**
	 * Vanilla draws its logo in two halves: the first call draws the MangoClient icon in the logo's place (centred, as tall as the logo
	 * area allows, with the logo's fade), the second draws nothing.
	 */
	@Redirect(method = "render", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/DrawContext;drawTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIFFIIIIIII)V", ordinal = 0))
	private void mangoconfig$icon(DrawContext ctx, RenderPipeline pipeline, Identifier logo, int x, int y, float u, float v, int w, int h,
		int rw, int rh, int tw, int th, int color) {
		if (!iconReady) return;
		// just the MangoClient icon, large, centred where Mojang's logo was
		int size = Math.max(16, Math.round(h * 2.2f));
		int cx = ctx.getScaledWindowWidth() / 2;
		int top = y + h / 2 - size / 2;
		ctx.drawTexture(RenderPipelines.GUI_TEXTURED, ICON, cx - size / 2, top, 0f, 0f, size, size, size, size, size, size, color);
	}

	@Redirect(method = "render", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/DrawContext;drawTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIFFIIIIIII)V", ordinal = 1))
	private void mangoconfig$noSecondHalf(DrawContext ctx, RenderPipeline pipeline, Identifier logo, int x, int y, float u, float v, int w, int h,
		int rw, int rh, int tw, int th, int color) {
	}

	/** A thin line: a faint track, the loaded part in mango, both with the screen's fade. */
	@Inject(method = "renderProgressBar", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$bar(DrawContext ctx, int minX, int minY, int maxX, int maxY, float opacity, CallbackInfo ci) {
		ci.cancel();
		int a = Math.round(Math.max(0f, Math.min(1f, opacity)) * 255);
		int mid = (minY + maxY) / 2;
		int top = mid - 1, bottom = mid + 1;
		int fill = minX + Math.round((maxX - minX) * Math.max(0f, Math.min(1f, progress)));
		ctx.fill(minX, top, maxX, bottom, (Math.round(a * 0.12f) << 24) | 0xFFFFFF);
		if (fill > minX) ctx.fill(minX, top, fill, bottom, (a << 24) | MANGO);
	}
}
