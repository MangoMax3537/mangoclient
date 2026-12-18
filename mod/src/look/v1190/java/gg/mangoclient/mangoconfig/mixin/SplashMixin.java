package gg.mangoclient.mangoconfig.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import gg.mangoclient.mangoconfig.gui.DrawContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.client.gui.screen.SplashOverlay;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.texture.TextureManager;
import net.minecraft.client.util.math.MatrixStack;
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
 * swapped. The pre-1.20 copy of 1.21.11's: the fade is the shader colour vanilla sets for the logo, not a colour argument.
 * 1.19-1.19.4.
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
	 * The icon, the wallpaper and the font sheet, read from the jars: at the first loading screen the game has not loaded any mod's
	 * resources (nor fonts) yet.
	 */
	@Inject(method = "init", at = @At("TAIL"))
	private static void mangoconfig$loadIcon(MinecraftClient client, CallbackInfo ci) {
		TextureManager textures = client.getTextureManager();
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

	/** Draws ASCII text in Minecraft's font from the glyph sheet, {@code k} GUI pixels per font pixel, centred on {@code cx}, in the
	 * current shader colour. */
	@Unique
	private static void mangoconfig$word(DrawContext ctx, String text, int cx, int y, int k) {
		int cell = fontCell;
		if (cell == 0) return;
		int w = 0;
		for (int i = 0; i < text.length(); i++) w += GLYPH[text.charAt(i) & 127] * 8 * k / cell;
		w -= Math.max(1, cell / 8) * 8 * k / cell;
		int x = cx - w / 2;
		RenderSystem.setShaderTexture(0, FONT);
		for (int i = 0; i < text.length(); i++) {
			int c = text.charAt(i) & 127;
			int size = 8 * k;
			DrawableHelper.drawTexture(ctx.getMatrices(), x, y, size, size, (c % 16) * cell, (c / 16) * cell, cell, cell, fontSheet, fontSheet);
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
			for (int y = 0; y < h; y++) {
				for (int x = 0; x < w; x++) {
					int rgb = img.getRGB(x * step, y * step);
					// NativeImage keeps ABGR here
					pixels.setColor(x, y, 0xFF000000 | (rgb & 0xFF) << 16 | (rgb & 0xFF00) | (rgb >> 16) & 0xFF);
				}
			}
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
	 * Vanilla draws its logo in two halves (additively, faded by the shader colour): the first call draws the wallpaper and the
	 * MangoClient icon in the logo's place (centred, as tall as the logo area allows, with the logo's fade), the second draws nothing.
	 */
	@Redirect(method = "render", at = @At(value = "INVOKE", ordinal = 0,
		target = "Lnet/minecraft/client/gui/screen/SplashOverlay;drawTexture(Lnet/minecraft/client/util/math/MatrixStack;IIIIFFIIII)V"))
	private void mangoconfig$icon(MatrixStack matrices, int x, int y, int w, int h, float u, float v, int rw, int rh, int tw, int th) {
		float fade = RenderSystem.getShaderColor()[3];
		int a = Math.round(Math.max(0f, Math.min(1f, fade)) * 255);
		RenderSystem.defaultBlendFunc();
		DrawContext ctx = new DrawContext(matrices);
		int sw = ctx.getScaledWindowWidth(), sh = ctx.getScaledWindowHeight();
		// the wallpaper under everything, with the logo's fade: vanilla clears the screen to the surface colour while it loads and only
		// fills it while fading, so this (drawn every frame) is where the wallpaper goes
		if (wallW > 0 && a > 0) {
			RenderSystem.setShaderColor(1f, 1f, 1f, fade);
			float scale = Math.max(sw / (float) wallW, sh / (float) wallH);
			int cw = Math.max(1, Math.round(sw / scale)), ch = Math.max(1, Math.round(sh / scale));
			ctx.drawTexture(WALL, 0, 0, sw, sh, (wallW - cw) / 2f, (wallH - ch) / 2f, cw, ch, wallW, wallH);
			// the shader colour fades the scrim too
			ctx.fill(0, 0, sw, sh, (Math.round(255 * SCRIM) << 24) | INK);
		}
		if (iconReady) {
			// the MangoClient icon with the wordmark under it in Minecraft's font, the two centred as one between the top and the bar, as
			// much room above them as between them and the bar (vanilla's bar sits at 83.25 % of the height)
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
			matrices.push();
			matrices.translate(0f, bob, 0f);
			RenderSystem.setShaderColor(1f, 1f, 1f, fade);
			ctx.drawTexture(ICON, cx - size / 2, top, 0f, 0f, size, size, size, size);
			RenderSystem.setShaderColor(((MANGO >> 16) & 0xFF) / 255f, ((MANGO >> 8) & 0xFF) / 255f, (MANGO & 0xFF) / 255f, fade);
			RenderSystem.enableBlend();
			mangoconfig$word(ctx, "MangoClient", cx, top + size + gap, k);
			matrices.pop();
		}
		RenderSystem.setShaderColor(1f, 1f, 1f, fade);
		RenderSystem.enableBlend();
	}

	@Redirect(method = "render", at = @At(value = "INVOKE", ordinal = 1,
		target = "Lnet/minecraft/client/gui/screen/SplashOverlay;drawTexture(Lnet/minecraft/client/util/math/MatrixStack;IIIIFFIIII)V"))
	private void mangoconfig$noSecondHalf(MatrixStack matrices, int x, int y, int w, int h, float u, float v, int rw, int rh, int tw, int th) {
	}

	/**
	 * Mojang's bar in the launcher's colours: a 1 px mango outline, inside it, 1 px in, the loaded part in mango; both with the screen's fade.
	 */
	@Inject(method = "renderProgressBar", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$bar(MatrixStack matrices, int minX, int minY, int maxX, int maxY, float opacity, CallbackInfo ci) {
		ci.cancel();
		// vanilla may leave the logo's fade in the shader colour (it would fade the bar twice)
		float[] was = RenderSystem.getShaderColor().clone();
		RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
		int a = Math.round(Math.max(0f, Math.min(1f, opacity)) * 255);
		int line = (a << 24) | MANGO;
		DrawableHelper.fill(matrices, minX, minY, maxX, minY + 1, line);
		DrawableHelper.fill(matrices, minX, maxY - 1, maxX, maxY, line);
		DrawableHelper.fill(matrices, minX, minY + 1, minX + 1, maxY - 1, line);
		DrawableHelper.fill(matrices, maxX - 1, minY + 1, maxX, maxY - 1, line);
		int inL = minX + 2, inR = maxX - 2;
		int fill = inL + Math.round((inR - inL) * Math.max(0f, Math.min(1f, progress)));
		if (fill > inL) DrawableHelper.fill(matrices, inL, minY + 2, fill, maxY - 2, (a << 24) | MANGO);
		RenderSystem.setShaderColor(was[0], was[1], was[2], was[3]);
	}
}
