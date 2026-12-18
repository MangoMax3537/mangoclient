package gg.mangoclient.mangoconfig.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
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
 * The loading screen (game start, F3+T, a language or pack change) in MangoClient's look instead of Mojang's: one of the launcher's
 * wallpapers under a dark scrim instead of Mojang red, the MangoClient icon, large, instead of the Mojang logo, and Mojang's framed bar
 * (an outline, the bar inside it with a little room) in mango. Vanilla keeps running its fades and its finishing; only what it draws is
 * swapped. 1.21-1.21.1: textures take no colour, the fade is the shader colour vanilla sets around its logo (with additive blending
 * for the logo), so ours is drawn with normal blending and the shader colour carrying each part's tint, and vanilla's state is put
 * back afterwards.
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
	/** Minecraft's font, read from the game's own jar (assets/minecraft/textures/font/ascii.png): the first loading screen comes before
	 * the game has loaded its fonts, so the wordmark is drawn from the glyph sheet directly. */
	@Unique
	private static final Identifier FONT = Identifier.of("mangoconfig", "splash_font");
	/** Each ASCII glyph's advance in sheet pixels (its width and the 1 px gap, as vanilla measures it); the sheet's cell size. */
	@Unique
	private static final int[] GLYPH = new int[128];
	@Unique
	private static int fontCell, fontSheet;
	@Unique
	private static final Identifier WALL = Identifier.of("mangoconfig", "splash_wall");
	/** The wallpaper's size in pixels, 0 without one. */
	@Unique
	private static int wallW, wallH;
	/** How much of the scrim darkens the wallpaper (the icon and the bar stay readable on any of them). */
	@Unique
	private static final float SCRIM = 0.55f;

	@Shadow
	private float progress;

	/**
	 * The icon and the wordmark, read from the mod's own jar: at the first loading screen the game has not loaded any mod's resources
	 * (nor fonts) yet. The wordmark is the title's, rendered from Bricolage Grotesque into textures/brand/wordmark.png.
	 */
	@Inject(method = "init", at = @At("TAIL"))
	private static void mangoconfig$loadIcon(CallbackInfo ci) {
		TextureManager textures = MinecraftClient.getInstance().getTextureManager();
		if (textures == null) return;
		try (InputStream in = SplashMixin.class.getResourceAsStream("/assets/mangoconfig/icon.png")) {
			if (in == null) return;
			textures.registerTexture(ICON, new NativeImageBackedTexture(NativeImage.read(in)));
			iconReady = true;
		} catch (Exception e) {
			iconReady = false;
		}
		mangoconfig$loadWall(textures);
		mangoconfig$loadFont(textures);
	}

	@Unique
	private static void mangoconfig$loadFont(TextureManager textures) {
		fontCell = 0;
		try (InputStream in = SplashMixin.class.getResourceAsStream("/assets/minecraft/textures/font/ascii.png")) {
			if (in == null) return;
			byte[] png = in.readAllBytes();
			java.awt.image.BufferedImage img = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(png));
			if (img == null || img.getWidth() < 16 || img.getWidth() != img.getHeight()) return;
			int cell = img.getWidth() / 16;
			for (int c = 0; c < 128; c++) {
				int gx = (c % 16) * cell, gy = (c / 16) * cell, width = 0;
				for (int x = cell - 1; x >= 0 && width == 0; x--) {
					for (int y = 0; y < cell; y++) {
						if ((img.getRGB(gx + x, gy + y) >>> 24) != 0) {
							width = x + 1;
							break;
						}
					}
				}
				GLYPH[c] = c == ' ' ? cell / 2 : width + Math.max(1, cell / 8);
			}
			textures.registerTexture(FONT, new NativeImageBackedTexture(NativeImage.read(new java.io.ByteArrayInputStream(png))));
			fontSheet = img.getWidth();
			fontCell = cell;
		} catch (Throwable t) {
			fontCell = 0;
		}
	}

	/** Draws ASCII text in Minecraft's font from the glyph sheet, {@code k} GUI pixels per font pixel, centred on {@code cx}. */
	@Unique
	private static void mangoconfig$word(DrawContext ctx, String text, int cx, int y, int k, int argb) {
		int cell = fontCell;
		if (cell == 0) return;
		int w = 0;
		for (int i = 0; i < text.length(); i++) w += GLYPH[text.charAt(i) & 127] * 8 * k / cell;
		w -= Math.max(1, cell / 8) * 8 * k / cell;
		int x = cx - w / 2;
		for (int i = 0; i < text.length(); i++) {
			int c = text.charAt(i) & 127;
			int size = 8 * k;
			mangoconfig$blit(ctx, FONT, x, y, size, size, (c % 16) * cell, (c / 16) * cell, cell, cell, fontSheet, fontSheet, argb);
			x += GLYPH[c] * 8 * k / cell;
		}
	}

	/**
	 * A wallpaper from the mod's jar (the launcher's, see assets/backgrounds): the one the launcher shows when it has said so (a reload
	 * in game), otherwise one at random. JPEG, read with ImageIO (the game runs headless AWT) and taken every few pixels down to about
	 * 960 wide: it sits under a scrim, sharpness does not matter, memory does.
	 */
	@Unique
	private static void mangoconfig$loadWall(TextureManager textures) {
		wallW = wallH = 0;
		try {
			java.util.List<String> ids = new java.util.ArrayList<>();
			try (InputStream in = SplashMixin.class.getResourceAsStream("/assets/mangoconfig/splash/backgrounds.json")) {
				if (in == null) return;
				var json = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
				for (var e : json.getAsJsonArray("wallpapers")) ids.add(e.getAsJsonObject().get("file").getAsString());
			}
			if (ids.isEmpty()) return;
			String want = gg.mangoclient.mangoconfig.AccountSwitch.wallpaperId();
			String id = want != null && ids.contains(want) ? want : ids.get(java.util.concurrent.ThreadLocalRandom.current().nextInt(ids.size()));
			java.awt.image.BufferedImage img;
			try (InputStream in = SplashMixin.class.getResourceAsStream("/assets/mangoconfig/splash/" + id + ".jpg")) {
				if (in == null) return;
				img = javax.imageio.ImageIO.read(in);
			}
			if (img == null) return;
			int step = Math.max(1, (int) Math.ceil(img.getWidth() / 960.0));
			int w = img.getWidth() / step, h = img.getHeight() / step;
			NativeImage pixels = new NativeImage(w, h, false);
			for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) pixels.setColor(x, y, mangoconfig$abgr(0xFF000000 | img.getRGB(x * step, y * step)));
			textures.registerTexture(WALL, new NativeImageBackedTexture(pixels));
			wallW = w;
			wallH = h;
		} catch (Throwable t) {
			wallW = wallH = 0;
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
		target = "Lnet/minecraft/client/gui/DrawContext;drawTexture(Lnet/minecraft/util/Identifier;IIIIFFIIII)V", ordinal = 0))
	private void mangoconfig$icon(DrawContext ctx, Identifier logo, int x, int y, int w, int h, float u, float v, int rw, int rh, int tw, int th) {
		// vanilla's fade, as the shader colour it set for the logo (white, alpha), and its additive blending: normal blending for ours
		int color = (Math.round(Math.max(0f, Math.min(1f, RenderSystem.getShaderColor()[3])) * 255f) << 24) | 0xFFFFFF;
		RenderSystem.defaultBlendFunc();
		RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
		try {
			mangoconfig$draw(ctx, h, color);
		} finally {
			RenderSystem.blendFunc(770, 1);
			RenderSystem.setShaderColor(1f, 1f, 1f, (color >>> 24) / 255f);
		}
	}

	@Unique
	private static void mangoconfig$draw(DrawContext ctx, int h, int color) {
		// the wallpaper under everything, with the logo's fade: vanilla clears the screen to the surface colour while it loads and only
		// fills it while fading, so this (drawn every frame) is where the wallpaper goes
		int sw = ctx.getScaledWindowWidth(), sh = ctx.getScaledWindowHeight();
		int a = color >>> 24;
		if (wallW > 0 && a > 0) {
			float scale = Math.max(sw / (float) wallW, sh / (float) wallH);
			int cw = Math.max(1, Math.round(sw / scale)), ch = Math.max(1, Math.round(sh / scale));
			mangoconfig$blit(ctx, WALL, 0, 0, sw, sh, (wallW - cw) / 2f, (wallH - ch) / 2f, cw, ch, wallW, wallH, (a << 24) | 0xFFFFFF);
			ctx.fill(0, 0, sw, sh, (Math.round(a * SCRIM) << 24) | INK);
		}
		if (!iconReady) return;
		// the MangoClient icon with the wordmark under it in Minecraft's font, the two centred as one between the top and the bar, as much
		// room above them as between them and the bar (vanilla's bar sits at 83.25 % of the height)
		int barTop = (int) (sh * 0.8325) - 5;
		int k = Math.max(2, Math.round(sh / 110f));
		int textH = 7 * k;
		int size = Math.max(16, Math.min(Math.round(h * 1.6f), Math.round(barTop * 0.42f)));
		int gap = Math.max(4, Math.round(size * 0.14f));
		int cx = sw / 2;
		int top = (barTop - (size + (fontCell > 0 ? gap + textH : 0))) / 2;
		// floating slowly up and down together, as on the title screen: moved by the matrix, so it glides instead of stepping
		float t = (System.currentTimeMillis() % 4000L) / 4000f;
		float bob = (float) Math.sin(t * Math.PI * 2) * 3f;
		gg.mangoclient.mangoconfig.compat.Compat.push(ctx);
		gg.mangoclient.mangoconfig.compat.Compat.translate(ctx, 0f, bob);
		mangoconfig$blit(ctx, ICON, cx - size / 2, top, size, size, 0f, 0f, size, size, size, size, color);
		mangoconfig$word(ctx, "MangoClient", cx, top + size + gap, k, (a << 24) | MANGO);
		gg.mangoclient.mangoconfig.compat.Compat.pop(ctx);
	}

	@Redirect(method = "render", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/DrawContext;drawTexture(Lnet/minecraft/util/Identifier;IIIIFFIIII)V", ordinal = 1))
	private void mangoconfig$noSecondHalf(DrawContext ctx, Identifier logo, int x, int y, int w, int h, float u, float v, int rw, int rh, int tw, int th) {
	}

	/** A texture region tinted by {@code argb} through the shader colour (1.21's textures take no colour); the shader colour white after. */
	@Unique
	private static void mangoconfig$blit(DrawContext ctx, Identifier id, int x, int y, int w, int h, float u, float v, int rw, int rh, int tw, int th, int argb) {
		RenderSystem.setShaderColor(((argb >> 16) & 0xFF) / 255f, ((argb >> 8) & 0xFF) / 255f, (argb & 0xFF) / 255f, (argb >>> 24) / 255f);
		ctx.drawTexture(id, x, y, w, h, u, v, rw, rh, tw, th);
		RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
	}

	/** ARGB to the ABGR NativeImage.setColor takes before 1.21.2. */
	@Unique
	private static int mangoconfig$abgr(int argb) {
		return (argb & 0xFF00FF00) | ((argb & 0xFF) << 16) | ((argb >> 16) & 0xFF);
	}

	/**
	 * Mojang's bar in the launcher's colours: a 1 px mango outline, inside it, 1 px in, the loaded part in mango; both with the screen's fade.
	 */
	@Inject(method = "renderProgressBar", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$bar(DrawContext ctx, int minX, int minY, int maxX, int maxY, float opacity, CallbackInfo ci) {
		ci.cancel();
		int a = Math.round(Math.max(0f, Math.min(1f, opacity)) * 255);
		int line = (a << 24) | MANGO;
		ctx.fill(minX, minY, maxX, minY + 1, line);
		ctx.fill(minX, maxY - 1, maxX, maxY, line);
		ctx.fill(minX, minY + 1, minX + 1, maxY - 1, line);
		ctx.fill(maxX - 1, minY + 1, maxX, maxY - 1, line);
		int inL = minX + 2, inR = maxX - 2;
		int fill = inL + Math.round((inR - inL) * Math.max(0f, Math.min(1f, progress)));
		if (fill > inL) ctx.fill(inL, minY + 2, fill, maxY - 2, (a << 24) | MANGO);
	}
}
