package gg.mangoclient.mangoconfig.compat;

import gg.mangoclient.mangoconfig.mixin.GameRendererAccessor;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.GameRenderer;
import com.mojang.authlib.GameProfile;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.SimpleOption;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.Window;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.util.Identifier;

import java.util.List;
import java.util.UUID;

/**
 * The 1.21.9+ face of the small set of APIs that drift between Minecraft
 * versions. The build picks one of the src/compat trees; everything else
 * compiles against whichever face is chosen.
 */
public final class Compat {
	/**
	 * Vanilla's title screen stays the screen and MangoTitleScreen is drawn on it (TitleScreenHostMixin in src/look/v12111), so
	 * other mods' title-screen UI keeps working; false: MangoTitleScreen replaces it.
	 */
	public static final boolean TITLE_IN_PLACE = true;

	private Compat() {
	}

	public static Style withFont(Style style, Identifier font) {
		return style.withFont(new StyleSpriteSource.Font(font));
	}

	public static UUID profileId(GameProfile profile) {
		return profile.id();
	}

	public static void push(DrawContext ctx) {
		ctx.getMatrices().pushMatrix();
	}

	public static void pop(DrawContext ctx) {
		ctx.getMatrices().popMatrix();
	}

	public static void translate(DrawContext ctx, float x, float y) {
		ctx.getMatrices().translate(x, y);
	}

	public static void scale(DrawContext ctx, float sx, float sy) {
		ctx.getMatrices().scale(sx, sy);
	}
	public static SimpleOption<Boolean> vignette(GameOptions options) {
		return options.getVignette();
	}
	/** Menu blur on a 0-10 scale. */
	public static int menuBlur(GameOptions options) {
		return options.getMenuBackgroundBlurriness().getValue();
	}
	public static void setMenuBlur(GameOptions options, int v) {
		options.getMenuBackgroundBlurriness().setValue(v);
	}
	public static boolean isKeyPressed(Window window, int key) {
		return InputUtil.isKeyPressed(window, key);
	}
	public static void drawGuiTexture(DrawContext ctx, Identifier sprite, int x, int y, int w, int h) {
		ctx.drawGuiTexture(RenderPipelines.GUI_TEXTURED, sprite, x, y, w, h);
	}
	public static void drawTexture(DrawContext ctx, Identifier texture, int x, int y, int w, int h) {
		ctx.drawTexture(RenderPipelines.GUI_TEXTURED, texture, x, y, 0f, 0f, w, h, w, h);
	}
	/** A whole texture multiplied by {@code argb}: the client UI's white glyphs in any colour. */
	public static void drawTextureTinted(DrawContext ctx, Identifier texture, int x, int y, int w, int h, int argb) {
		ctx.drawTexture(RenderPipelines.GUI_TEXTURED, texture, x, y, 0f, 0f, w, h, w, h, argb);
	}
	/** A GUI sprite from the atlas (widget/button ...), nine-sliced as its metadata says. */
	public static void drawSprite(DrawContext ctx, Identifier sprite, int x, int y, int w, int h) {
		ctx.drawGuiTexture(RenderPipelines.GUI_TEXTURED, sprite, x, y, w, h);
	}

	/** A square texture repeated over the rectangle, starting at (u, v) - menu backgrounds and separators. */
	public static void drawTiled(DrawContext ctx, Identifier texture, int x, int y, int w, int h, int u, int v, int size) {
		ctx.drawTexture(RenderPipelines.GUI_TEXTURED, texture, x, y, (float) u, (float) v, w, h, size, size);
	}

	/** Builds a screen without showing it, running every mod's hooks on it (see MangoTitleScreen). */
	public static void initScreen(Screen screen, MinecraftClient client, int width, int height) {
		screen.init(width, height);
	}

	/** Presses a button as a click on it would. */
	public static void press(net.minecraft.client.gui.widget.ClickableWidget widget) {
		if (widget instanceof net.minecraft.client.gui.widget.PressableWidget p) {
			p.onPress(new net.minecraft.client.input.KeyInput(org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER, 0, 0));
		}
	}

	public static List<ItemStack> mainStacks(PlayerInventory inventory) {
		return inventory.getMainStacks();
	}
	public static void drawStackOverlay(DrawContext ctx, TextRenderer font, ItemStack stack, int x, int y) {
		ctx.drawStackOverlay(font, stack, x, y);
	}
	public static Identifier vanillaId(String path) {
		return Identifier.ofVanilla(path);
	}

	public static int scaleFactor(Window window) {
		return window.getScaleFactor();
	}

	public static void setScaleFactor(Window window, int scale) {
		window.setScaleFactor(scale);
	}

	public static void resize(Screen screen, MinecraftClient client, int width, int height) {
		screen.resize(width, height);
	}

	/** The post chain for a saturation step, by its post_effect id. */
	public static Identifier saturationEffect(int percent) {
		return Identifier.of("mangoconfig", "saturation_" + pad(percent));
	}

	public static Identifier postEffect(GameRenderer renderer) {
		return renderer.getPostProcessorId();
	}

	public static void setPostEffect(GameRenderer renderer, Identifier id) {
		((GameRendererAccessor) renderer).mangoconfig$setPostProcessor(id);
	}

	public static void clearPostEffect(GameRenderer renderer) {
		renderer.clearPostProcessor();
	}

	private static String pad(int percent) {
		return String.format(java.util.Locale.ROOT, "%03d", percent);
	}

	/** The signed-in player's face, hat layer included, for the home screen. */
	public static void drawFace(DrawContext ctx, MinecraftClient client, int x, int y, int size) {
		net.minecraft.client.gui.PlayerSkinDrawer.draw(ctx, client.getSkinProvider().supplySkinTextures(client.getGameProfile(), false).get(), x, y, size);
	}

	/** The vanilla button click, for screens that draw their own buttons. */
	public static void clickSound(MinecraftClient client) {
		client.getSoundManager().play(net.minecraft.client.sound.PositionedSoundInstance.ui(
			net.minecraft.sound.SoundEvents.UI_BUTTON_CLICK, 1.0f));
	}

	// --- cosmetics ----------------------------------------------------------

	/** Moves the stack onto a model part: its pivot and its rotation. */
	public static void transform(net.minecraft.client.model.ModelPart part, net.minecraft.client.util.math.MatrixStack matrices) {
		part.applyTransform(matrices);
	}

	/** Opaque entity texture, back faces culled. */
	public static net.minecraft.client.render.RenderLayer cutout(Identifier texture) {
		return net.minecraft.client.render.RenderLayers.entityCutout(texture);
	}

	/** What a server asks Mojang about when it checks who joined. */
	public static com.mojang.authlib.minecraft.MinecraftSessionService sessionService(net.minecraft.client.MinecraftClient client) {
		return client.getApiServices().sessionService();
	}

	/** How far an entity moved sideways since the last tick, squared. */
	public static double movedSq(net.minecraft.entity.Entity entity) {
		double dx = entity.getX() - entity.lastX;
		double dz = entity.getZ() - entity.lastZ;
		return dx * dx + dz * dz;
	}

	/**
	 * The first-person item draw, with its full descriptor: renderItem is
	 * overloaded, and a mixin target without one is left unmapped in the jar
	 * (it would only ever match in the development environment).
	 */
	public static final String HELD_RENDER_ITEM = "Lnet/minecraft/client/render/item/HeldItemRenderer;renderItem(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ItemDisplayContext;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;I)V";

	/**
	 * A batch of plain quads (x0, y0, x1, y1, top colour, bottom colour per
	 * quad) as ONE GUI element. Since 1.21.6 every fill is an element the GUI
	 * state sorts against the others, so a rounded box drawn as hundreds of
	 * anti-aliased pixel fills made menus crawl; as one element it costs what
	 * a single fill does.
	 */
	public static void quads(DrawContext ctx, int[] d, int n) {
		if (n <= 0) return;
		org.joml.Matrix3x2fc pose = new org.joml.Matrix3x2f(ctx.getMatrices());
		int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE;
		for (int i = 0; i < n; i++) {
			int o = i * 6;
			minX = Math.min(minX, d[o]);
			minY = Math.min(minY, d[o + 1]);
			maxX = Math.max(maxX, d[o + 2]);
			maxY = Math.max(maxY, d[o + 3]);
		}
		if (maxX <= minX || maxY <= minY) return;
		net.minecraft.client.gui.ScreenRect scissor = GuiAccess.scissor(ctx);
		net.minecraft.client.gui.ScreenRect bounds = new net.minecraft.client.gui.ScreenRect(minX, minY, maxX - minX, maxY - minY).transformEachVertex(pose);
		if (scissor != null) bounds = scissor.intersection(bounds);
		if (bounds == null) return;
		GuiAccess.state(ctx).addSimpleElement(new QuadBatch(pose, java.util.Arrays.copyOf(d, n * 6), n, scissor, bounds));
	}

	private record QuadBatch(org.joml.Matrix3x2fc pose, int[] d, int n, net.minecraft.client.gui.ScreenRect scissorArea,
			net.minecraft.client.gui.ScreenRect bounds) implements net.minecraft.client.gui.render.state.SimpleGuiElementRenderState {
		@Override
		public void setupVertices(net.minecraft.client.render.VertexConsumer vc) {
			for (int i = 0; i < n; i++) {
				int o = i * 6;
				float x0 = d[o], y0 = d[o + 1], x1 = d[o + 2], y1 = d[o + 3];
				int top = d[o + 4], bottom = d[o + 5];
				vc.vertex(pose, x0, y0).color(top);
				vc.vertex(pose, x0, y1).color(bottom);
				vc.vertex(pose, x1, y1).color(bottom);
				vc.vertex(pose, x1, y0).color(top);
			}
		}

		@Override
		public com.mojang.blaze3d.pipeline.RenderPipeline pipeline() {
			return RenderPipelines.GUI;
		}

		@Override
		public net.minecraft.client.texture.TextureSetup textureSetup() {
			return net.minecraft.client.texture.TextureSetup.empty();
		}
	}

	/** DrawContext keeps its render state and scissor stack to itself; found once by type. */
	private static final class GuiAccess {
		private static java.lang.reflect.Field stateField;
		private static java.lang.reflect.Field scissorField;
		private static java.lang.reflect.Method peekLast;

		static {
			try {
				for (java.lang.reflect.Field f : DrawContext.class.getDeclaredFields()) {
					if (f.getType() == net.minecraft.client.gui.render.state.GuiRenderState.class) stateField = f;
					else if (f.getType().getEnclosingClass() == DrawContext.class) {
						// two methods look alike (no argument, a ScreenRect back): peekLast and pop, in an order Java does not promise.
						// Taking pop by mistake popped the stack on every drawn shape ("Scissor stack underflow", seen with Exordium):
						// they are told apart on an empty stack, where pop throws and peekLast answers null.
						java.lang.reflect.Constructor<?> make = null;
						for (java.lang.reflect.Constructor<?> c : f.getType().getDeclaredConstructors()) if (c.getParameterCount() == 0) make = c;
						for (java.lang.reflect.Method m : f.getType().getDeclaredMethods()) {
							if (m.getParameterCount() != 0 || m.getReturnType() != net.minecraft.client.gui.ScreenRect.class) continue;
							if (make != null && !peeks(make, m)) continue;
							scissorField = f;
							peekLast = m;
						}
					}
				}
				stateField.setAccessible(true);
				scissorField.setAccessible(true);
				peekLast.setAccessible(true);
			} catch (RuntimeException e) {
				throw new IllegalStateException("MangoConfig: DrawContext internals not found", e);
			}
		}

		/** Whether {@code m}, called on a new empty stack, answers (peekLast) rather than throwing (pop). */
		private static boolean peeks(java.lang.reflect.Constructor<?> make, java.lang.reflect.Method m) {
			try {
				make.setAccessible(true);
				m.setAccessible(true);
				return m.invoke(make.newInstance()) == null;
			} catch (ReflectiveOperationException | RuntimeException e) {
				return false;
			}
		}

		static net.minecraft.client.gui.render.state.GuiRenderState state(DrawContext ctx) {
			try {
				return (net.minecraft.client.gui.render.state.GuiRenderState) stateField.get(ctx);
			} catch (IllegalAccessException e) {
				throw new IllegalStateException(e);
			}
		}

		static net.minecraft.client.gui.ScreenRect scissor(DrawContext ctx) {
			try {
				return (net.minecraft.client.gui.ScreenRect) peekLast.invoke(scissorField.get(ctx));
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		}
	}

	/** Whether DrawContext.enableScissor maps its rectangle through the current matrix (it does from 1.21.6). */
	public static boolean scissorFollowsMatrix() {
		return true;
	}

	/**
	 * Signs the game in as another account (MangoConfig's account switcher; the launcher hands over its short-lived session, see
	 * AccountSwitch): the session, its API service, chat signing keys, social manager and profile, as the game sets them at start.
	 * Only outside a world.
	 */
	public static boolean switchSession(String name, java.util.UUID uuid, String token, boolean offline) {
		net.minecraft.client.MinecraftClient mc = net.minecraft.client.MinecraftClient.getInstance();
		if (mc.world != null) return false;
		gg.mangoclient.mangoconfig.mixin.MinecraftClientAccessor a = (gg.mangoclient.mangoconfig.mixin.MinecraftClientAccessor) mc;
		net.minecraft.client.session.Session session = new net.minecraft.client.session.Session(name, uuid, token, java.util.Optional.empty(), java.util.Optional.empty());
		com.mojang.authlib.minecraft.UserApiService api = offline ? com.mojang.authlib.minecraft.UserApiService.OFFLINE
			: new com.mojang.authlib.yggdrasil.YggdrasilAuthenticationService(mc.getNetworkProxy()).createUserApiService(token);
		a.mangoconfig$setSession(session);
		a.mangoconfig$setUserApiService(api);
		a.mangoconfig$setUserPropertiesFuture(java.util.concurrent.CompletableFuture.supplyAsync(() -> {
			try {
				return api.fetchProperties();
			} catch (Exception e) {
				return com.mojang.authlib.minecraft.UserApiService.OFFLINE_PROPERTIES;
			}
		}, net.minecraft.util.Util.getDownloadWorkerExecutor()));
		a.mangoconfig$setGameProfileFuture(java.util.concurrent.CompletableFuture.supplyAsync(
			() -> a.mangoconfig$apiServices().sessionService().fetchProfile(uuid, true), net.minecraft.util.Util.getDownloadWorkerExecutor()));
		a.mangoconfig$setSocialInteractionsManager(new net.minecraft.client.network.SocialInteractionsManager(mc, api));
		a.mangoconfig$setProfileKeys(net.minecraft.client.session.ProfileKeys.create(api, session, mc.runDirectory.toPath()));
		return true;
	}

	/** The signed-in player's UUID (null when not known). */
	public static java.util.UUID sessionUuid() {
		return net.minecraft.client.MinecraftClient.getInstance().getSession().getUuidOrNull();
	}

	/** Whether the server sent a favicon (Discord shows it then). */
	public static boolean hasServerIcon(net.minecraft.client.network.ServerInfo info) {
		return info != null && info.getFavicon() != null;
	}

	/** From 1.20.5 a menu without a world draws Minecraft's panorama itself (Screen.renderBackground): nothing to add. */
	public static void titlePanorama(DrawContext ctx, float delta) {
	}
}
