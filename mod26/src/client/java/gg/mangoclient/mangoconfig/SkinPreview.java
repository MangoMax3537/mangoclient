package gg.mangoclient.mangoconfig;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerSkinWidget;
import net.minecraft.world.entity.player.PlayerSkin;

import java.util.function.Supplier;

/**
 * The player in 3D on the Cosmetics page: vanilla's own PlayerSkinWidget (the model the skin options use), wearing the signed-in
 * player's real skin as the game has it. Drag to turn it. (Vanilla's widget draws the skin only, no cape.)
 */
public final class SkinPreview {
	private Model model;
	private int w;
	private int h;

	public static boolean supported() {
		return true;
	}

	public void render(GuiGraphicsExtractor ctx, float x, float y, float width, float height, int mx, int my) {
		int W = Math.max(1, Math.round(width));
		int H = Math.max(1, Math.round(height));
		if (model == null || W != w || H != h) {
			model = new Model(W, H);
			w = W;
			h = H;
		}
		model.setX(Math.round(x));
		model.setY(Math.round(y));
		gg.mangoclient.mangoconfig.compat.Compat.extractWidget(model, ctx, mx, my, 0f);
	}

	/** Turns the model by a mouse drag (GUI pixels). */
	public void drag(double dx, double dy) {
		if (model != null) model.spin(dx, dy);
	}

	private static final class Model extends PlayerSkinWidget {
		Model(int width, int height) {
			super(width, height, Minecraft.getInstance().getEntityModels(), SkinPreview::skin);
		}

		void spin(double dx, double dy) {
			// PlayerSkinWidget.onDrag only reads the deltas
			onDrag(null, dx, dy);
		}
	}

	private static Supplier<PlayerSkin> own;

	/** Another account is signed in (AccountSwitch): its skin is looked up again. */
	public static void reset() {
		own = null;
	}

	private static PlayerSkin skin() {
		Minecraft mc = Minecraft.getInstance();
		if (own == null) own = mc.getSkinManager().createLookup(mc.getGameProfile(), false);
		return own.get();
	}

	/**
	 * Writes the signed-in player's skin to {@code file} as a PNG (for the web menu's 3D viewer): a downloaded skin from the game's
	 * own cache (assets/skins/<2>/<hash>; its image in memory is freed after the upload), a default one from the resources. Returns
	 * whether it is the slim model, or null when there is none yet.
	 */
	public static Boolean exportSkin(java.nio.file.Path file) {
		Minecraft mc = Minecraft.getInstance();
		if (own == null) own = mc.getSkinManager().createLookup(mc.getGameProfile(), false);
		PlayerSkin skin = own.get();
		try {
			java.nio.file.Path cached = skin.body() instanceof net.minecraft.core.ClientAsset.DownloadedTexture d ? cachedSkin(d.texturePath().getPath(), d.url()) : null;
			if (cached != null) {
				java.nio.file.Files.copy(cached, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
			} else {
				try (java.io.InputStream in = mc.getResourceManager().open(skin.body().texturePath())) {
					java.nio.file.Files.copy(in, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
				}
			}
		} catch (Exception e) {
			if (Boolean.getBoolean("mangoconfig.webDebug")) System.out.println("[MangoConfig] skin export failed (" + skin.body() + "): " + e);
			return null;
		}
		return skin.model() == net.minecraft.world.entity.player.PlayerModelType.SLIM;
	}

	private static java.nio.file.Path cachedSkin(String texturePath, String url) {
		// the cache is named like the texture (skins/<hash>); older versions named it after the URL's last segment
		java.nio.file.Path p = cachedSkin(texturePath.substring(texturePath.lastIndexOf('/') + 1));
		return p != null || url == null ? p : cachedSkin(url.substring(url.lastIndexOf('/') + 1));
	}

	private static java.nio.file.Path cachedSkin(String hash) {
		if (!hash.matches("[0-9a-f]{8,}")) return null;
		String[] args = net.fabricmc.loader.api.FabricLoader.getInstance().getLaunchArguments(false);
		for (int i = 0; i + 1 < args.length; i++) {
			if (!args[i].equals("--assetsDir")) continue;
			java.nio.file.Path p = java.nio.file.Path.of(args[i + 1], "skins", hash.substring(0, 2), hash);
			return java.nio.file.Files.isRegularFile(p) ? p : null;
		}
		return null;
	}
}
