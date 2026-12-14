package gg.mangoclient.mangoconfig;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.PlayerSkinWidget;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.AssetInfo;
import net.minecraft.util.Identifier;

import java.util.function.Supplier;

/**
 * The player in 3D on the Cosmetics page: vanilla's own PlayerSkinWidget (the model the skin options use), wearing the signed-in
 * player's real skin as the game has it, with the picked MangoClient cape on its back. Drag to turn it.
 */
public final class SkinPreview {
	private Model model;
	private int w;
	private int h;

	public static boolean supported() {
		return true;
	}

	public void render(DrawContext ctx, float x, float y, float width, float height, int mx, int my) {
		int W = Math.max(1, Math.round(width));
		int H = Math.max(1, Math.round(height));
		if (model == null || W != w || H != h) {
			model = new Model(W, H);
			w = W;
			h = H;
		}
		model.setX(Math.round(x));
		model.setY(Math.round(y));
		model.render(ctx, mx, my, 0f);
	}

	/** Turns the model by a mouse drag (GUI pixels). */
	public void drag(double dx, double dy) {
		if (model != null) model.spin(dx, dy);
	}

	private static final class Model extends PlayerSkinWidget {
		Model(int width, int height) {
			super(width, height, MinecraftClient.getInstance().getLoadedEntityModels(), SkinPreview::skin);
		}

		void spin(double dx, double dy) {
			// PlayerSkinWidget.onDrag only reads the deltas
			onDrag(null, dx, dy);
		}
	}

	/**
	 * Writes the signed-in player's skin, as the game has it, to {@code file} as a PNG (for the web menu's 3D viewer). Returns
	 * whether it is the slim model, or null when the skin is not there yet.
	 */
	public static Boolean exportSkin(java.nio.file.Path file) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (own == null) own = mc.getSkinProvider().supplySkinTextures(mc.getGameProfile(), false);
		SkinTextures skin = own.get();
		Identifier tex = skin.body().texturePath();
		try {
			// a downloaded skin: the game's own cache file (assets/skins/<2>/<hash>); its image in memory is freed after the upload
			java.nio.file.Path cached = skin.body() instanceof AssetInfo.SkinAssetInfo info ? cachedSkin(info.texturePath().getPath(), info.url()) : null;
			if (cached != null) {
				java.nio.file.Files.copy(cached, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
			} else {
				// one of the game's default skins
				try (java.io.InputStream in = mc.getResourceManager().open(tex)) {
					java.nio.file.Files.copy(in, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
				}
			}
		} catch (Exception e) {
			return null;
		}
		return skin.model() == net.minecraft.entity.player.PlayerSkinType.SLIM;
	}

	/** The game's cached copy of a skin (assets/skins/<2>/<hash>), or null. */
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

	private static Supplier<SkinTextures> own;

	/** Another account is signed in (AccountSwitch): its skin is looked up again. */
	public static void reset() {
		own = null;
	}

	private static SkinTextures skin() {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (own == null) own = mc.getSkinProvider().supplySkinTextures(mc.getGameProfile(), false);
		SkinTextures skin = own.get();
		Cosmetics.Loadout look = Cosmetics.mine();
		if (look == null || look.cape().isEmpty()) return skin;
		Identifier id = Cosmetics.capeTexture(look.cape());
		AssetInfo.TextureAsset cape = new AssetInfo.TextureAssetInfo(id, id);
		return new SkinTextures(skin.body(), cape, cape, skin.model(), skin.secure());
	}
}
