package gg.mangoclient.mangoconfig.compat;

import gg.mangoclient.mangoconfig.mixin.GameRendererAccessor;
import net.minecraft.client.gl.ShaderEffect;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.GameRenderer;
import com.mojang.authlib.GameProfile;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.client.font.TextRenderer;
import gg.mangoclient.mangoconfig.gui.DrawContext;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.SimpleOption;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.Window;
import net.minecraft.text.Style;
import net.minecraft.util.Identifier;

import java.util.List;
import java.util.UUID;

/**
 * The 1.19 face: as 1.20-1.20.1, but drawing goes through mangoconfig's DrawContext stand-in: fonts go by Identifier, authlib says getId(), and
 * DrawContext still carries the 3D MatrixStack, so the 2D calls pick up a z.
 */
public final class Compat {
	/** MangoTitleScreen replaces vanilla's title screen here (in place only where the title-screen mixin is built, see v12111). */
	public static final boolean TITLE_IN_PLACE = false;

	private Compat() {
	}

	public static Style withFont(Style style, Identifier font) {
		return style.withFont(font);
	}

	public static UUID profileId(GameProfile profile) {
		return profile.getId();
	}

	public static void push(DrawContext ctx) {
		ctx.getMatrices().push();
	}

	public static void pop(DrawContext ctx) {
		ctx.getMatrices().pop();
	}

	public static void translate(DrawContext ctx, float x, float y) {
		ctx.getMatrices().translate(x, y, 0);
	}

	public static void scale(DrawContext ctx, float sx, float sy) {
		ctx.getMatrices().scale(sx, sy, 1);
	}
	public static SimpleOption<Boolean> vignette(GameOptions options) {
		return null;
	}
	/** Menu blur on a 0-10 scale; 1.20.5/6 keep it as a 0-1 fraction. */
	public static int menuBlur(GameOptions options) {
		return 0; // menu blur arrived in 1.20.5
	}
	public static void setMenuBlur(GameOptions options, int v) {

	}
	public static boolean isKeyPressed(Window window, int key) {
		return InputUtil.isKeyPressed(window.getHandle(), key);
	}
	/** No sprite atlas before 1.20.2: GUI sprites are not drawn. */
	public static void drawGuiTexture(DrawContext ctx, Identifier sprite, int x, int y, int w, int h) {
	}
	public static void drawTexture(DrawContext ctx, Identifier texture, int x, int y, int w, int h) {
		ctx.drawTexture(texture, x, y, 0f, 0f, w, h, w, h);
	}
	/** A whole texture multiplied by {@code argb}: the client UI's white glyphs in any colour. */
	public static void drawTextureTinted(DrawContext ctx, Identifier texture, int x, int y, int w, int h, int argb) {
		com.mojang.blaze3d.systems.RenderSystem.setShaderColor(((argb >> 16) & 0xFF) / 255f, ((argb >> 8) & 0xFF) / 255f, (argb & 0xFF) / 255f, ((argb >>> 24) & 0xFF) / 255f);
		com.mojang.blaze3d.systems.RenderSystem.enableBlend();
		ctx.drawTexture(texture, x, y, 0f, 0f, w, h, w, h);
		com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
	}
	/** A GUI sprite from the atlas (widget/button ...), nine-sliced as its metadata says. */
	public static void drawSprite(DrawContext ctx, Identifier sprite, int x, int y, int w, int h) {
	}

	/** A square texture repeated over the rectangle, starting at (u, v) - menu backgrounds and separators. */
	public static void drawTiled(DrawContext ctx, Identifier texture, int x, int y, int w, int h, int u, int v, int size) {
		ctx.drawTexture(texture, x, y, (float) u, (float) v, w, h, size, size);
	}

	/** Builds a screen without showing it, running every mod's hooks on it (see MangoTitleScreen). */
	public static void initScreen(Screen screen, MinecraftClient client, int width, int height) {
		screen.init(client, width, height);
	}

	/** Presses a button as a click on it would. */
	public static void press(net.minecraft.client.gui.widget.ClickableWidget widget) {
		if (widget instanceof net.minecraft.client.gui.widget.PressableWidget p) {
			p.onPress();
		}
	}

	public static List<ItemStack> mainStacks(PlayerInventory inventory) {
		return inventory.main;
	}
	public static void drawStackOverlay(DrawContext ctx, TextRenderer font, ItemStack stack, int x, int y) {
		ctx.drawItemInSlot(font, stack, x, y);
	}
	public static Identifier vanillaId(String path) {
		return Identifier.of("minecraft", path);
	}

	public static int scaleFactor(Window window) {
		return (int) window.getScaleFactor();
	}

	public static void setScaleFactor(Window window, int scale) {
		window.setScaleFactor(scale);
	}

	public static void resize(Screen screen, MinecraftClient client, int width, int height) {
		screen.resize(client, width, height);
	}

	/** The post chain for a saturation step; loadPostProcessor wants its full path. */
	public static Identifier saturationEffect(int percent) {
		return Identifier.of("mangoconfig", "shaders/post/saturation_" + pad(percent) + ".json");
	}

	public static Identifier postEffect(GameRenderer renderer) {
		ShaderEffect processor = renderer.getShader();
		return processor == null ? null : Identifier.tryParse(processor.getName());
	}

	public static void setPostEffect(GameRenderer renderer, Identifier id) {
		((GameRendererAccessor) renderer).mangoconfig$loadPostProcessor(id);
	}

	public static void clearPostEffect(GameRenderer renderer) {
		renderer.disableShader();
	}

	private static String pad(int percent) {
		return String.format(java.util.Locale.ROOT, "%03d", percent);
	}

	/** The signed-in player's face, hat layer included, for the home screen. */
	public static void drawFace(DrawContext ctx, MinecraftClient client, int x, int y, int size) {
		// No PlayerSkinDrawer in 1.19: the face and hat squares of the skin by hand.
		com.mojang.authlib.GameProfile profile = client.getSession().getProfile();
		var textures = client.getSkinProvider().getTextures(profile);
		var skin = textures.get(com.mojang.authlib.minecraft.MinecraftProfileTexture.Type.SKIN);
		Identifier id = skin != null
			? client.getSkinProvider().loadSkin(skin, com.mojang.authlib.minecraft.MinecraftProfileTexture.Type.SKIN)
			: (profile.getId() != null ? net.minecraft.client.util.DefaultSkinHelper.getTexture(profile.getId()) : net.minecraft.client.util.DefaultSkinHelper.getTexture());
		com.mojang.blaze3d.systems.RenderSystem.setShaderTexture(0, id);
		com.mojang.blaze3d.systems.RenderSystem.enableBlend();
		net.minecraft.client.gui.DrawableHelper.drawTexture(ctx.getMatrices(), x, y, size, size, 8f, 8f, 8, 8, 64, 64);
		net.minecraft.client.gui.DrawableHelper.drawTexture(ctx.getMatrices(), x, y, size, size, 40f, 8f, 8, 8, 64, 64);
	}

	/** The vanilla button click, for screens that draw their own buttons. */
	public static void clickSound(MinecraftClient client) {
		client.getSoundManager().play(net.minecraft.client.sound.PositionedSoundInstance.master(
			net.minecraft.sound.SoundEvents.UI_BUTTON_CLICK, 1.0f));
	}

	// --- cosmetics ----------------------------------------------------------

	/** Moves the stack onto a model part: its pivot and its rotation. */
	public static void transform(net.minecraft.client.model.ModelPart part, net.minecraft.client.util.math.MatrixStack matrices) {
		part.rotate(matrices);
	}

	/** Opaque entity texture, back faces culled. */
	public static net.minecraft.client.render.RenderLayer cutout(Identifier texture) {
		return net.minecraft.client.render.RenderLayer.getEntityCutout(texture);
	}

	/** What a server asks Mojang about when it checks who joined. */
	public static com.mojang.authlib.minecraft.MinecraftSessionService sessionService(net.minecraft.client.MinecraftClient client) {
		return client.getSessionService();
	}

	/** How far an entity moved sideways since the last tick, squared. */
	public static double movedSq(net.minecraft.entity.Entity entity) {
		double dx = entity.getX() - entity.prevX;
		double dz = entity.getZ() - entity.prevZ;
		return dx * dx + dz * dz;
	}

	/**
	 * The first-person item draw, with its full descriptor: renderItem is
	 * overloaded, and a mixin target without one is left unmapped in the jar
	 * (it would only ever match in the development environment).
	 */
	public static final String HELD_RENDER_ITEM = "Lnet/minecraft/client/render/item/HeldItemRenderer;renderItem(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/render/model/json/ModelTransformation$Mode;ZLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V";

	/**
	 * A batch of plain quads (x0, y0, x1, y1, top colour, bottom colour per
	 * quad). Nothing here charges per element, so they are simply drawn.
	 */
	public static void quads(DrawContext ctx, int[] d, int n) {
		for (int i = 0; i < n; i++) {
			int o = i * 6;
			if (d[o + 4] == d[o + 5]) ctx.fill(d[o], d[o + 1], d[o + 2], d[o + 3], d[o + 4]);
			else ctx.fillGradient(d[o], d[o + 1], d[o + 2], d[o + 3], d[o + 4], d[o + 5]);
		}
	}

	/** Whether DrawContext.enableScissor maps its rectangle through the current matrix (it does from 1.21.6). */
	public static boolean scissorFollowsMatrix() {
		return false;
	}

	/** The in-game account switcher is built for 1.21.11 and 26.x only. */
	public static boolean switchSession(String name, java.util.UUID uuid, String token, boolean offline) {
		return false;
	}

	/** The signed-in player's UUID (null when not known). */
	public static java.util.UUID sessionUuid() {
		return net.minecraft.client.MinecraftClient.getInstance().getSession().getProfile().getId();
	}

	/** Whether the server sent a favicon (Discord shows it then). */
	public static boolean hasServerIcon(net.minecraft.client.network.ServerInfo info) {
		return info != null && info.getIcon() != null;
	}

	/** Minecraft's own rotating title panorama, which before 1.20.5 only vanilla's title screen drew: behind MangoClient's title screen. */
	private static net.minecraft.client.gui.RotatingCubeMapRenderer panorama;

	public static void titlePanorama(DrawContext ctx, float delta) {
		if (panorama == null) panorama = new net.minecraft.client.gui.RotatingCubeMapRenderer(net.minecraft.client.gui.screen.TitleScreen.PANORAMA_CUBE_MAP);
		panorama.render(delta, 1f);
	}
}
