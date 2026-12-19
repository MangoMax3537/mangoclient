package gg.mangoclient.mangoconfig.compat;

import gg.mangoclient.mangoconfig.mixin.GameRendererAccessor;
import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * The 1.21.9+ face of the small set of APIs that drift between Minecraft
 * versions. The build picks one of the src/compat trees; everything else
 * compiles against whichever face is chosen.
 */
public final class Compat {
	/** MangoTitleScreen replaces vanilla's title screen here (in place from 26.3, see compat c2/c3 TitleScreenHostMixin). */
	public static final boolean TITLE_IN_PLACE = false;

	private Compat() {
	}

	/** No Loot Beams before 26.3: its renderer is written against 26.3's level renderer and feature phases (src/compat/c2, c3). */
	public static final boolean LOOT_BEAMS = false;

	public static Style withFont(Style style, Identifier font) {
		return style.withFont(new FontDescription.Resource(font));
	}

	public static UUID profileId(GameProfile profile) {
		return profile.id();
	}

	public static void push(GuiGraphicsExtractor ctx) {
		ctx.pose().pushMatrix();
	}

	public static void pop(GuiGraphicsExtractor ctx) {
		ctx.pose().popMatrix();
	}

	public static void translate(GuiGraphicsExtractor ctx, float x, float y) {
		ctx.pose().translate(x, y);
	}

	public static void scale(GuiGraphicsExtractor ctx, float sx, float sy) {
		ctx.pose().scale(sx, sy);
	}
	public static OptionInstance<Boolean> vignette(Options options) {
		return options.vignette();
	}
	/** Menu blur on a 0-10 scale. */
	public static int menuBlur(Options options) {
		return options.menuBackgroundBlurriness().get();
	}
	public static void setMenuBlur(Options options, int v) {
		options.menuBackgroundBlurriness().set(v);
	}
	public static boolean isKeyPressed(Window window, int key) {
		return InputConstants.isKeyDown(window, key);
	}
	public static void drawGuiTexture(GuiGraphicsExtractor ctx, Identifier sprite, int x, int y, int w, int h) {
		ctx.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x, y, w, h);
	}
	public static void drawTexture(GuiGraphicsExtractor ctx, Identifier texture, int x, int y, int w, int h) {
		ctx.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0f, 0f, w, h, w, h);
	}
	/** A whole texture multiplied by {@code argb}: the client UI's white glyphs in any colour. */
	public static void drawTextureTinted(GuiGraphicsExtractor ctx, Identifier texture, int x, int y, int w, int h, int argb) {
		ctx.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0f, 0f, w, h, w, h, argb);
	}
	/** A GUI sprite from the atlas (widget/button ...), nine-sliced as its metadata says. */
	public static void drawSprite(GuiGraphicsExtractor ctx, Identifier sprite, int x, int y, int w, int h) {
		ctx.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x, y, w, h);
	}

	/** A square texture repeated over the rectangle, starting at (u, v) - menu backgrounds and separators. */
	public static void drawTiled(GuiGraphicsExtractor ctx, Identifier texture, int x, int y, int w, int h, int u, int v, int size) {
		ctx.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, (float) u, (float) v, w, h, size, size);
	}

	/** Builds a screen without showing it, running every mod's hooks on it (see MangoTitleScreen). */
	public static void initScreen(Screen screen, Minecraft client, int width, int height) {
		screen.init(width, height);
	}

	/** Presses a button as a click on it would. */
	public static void press(net.minecraft.client.gui.components.AbstractWidget widget) {
		if (widget instanceof net.minecraft.client.gui.components.AbstractButton p) {
			p.onPress(new net.minecraft.client.input.KeyEvent(InputConstants.KEY_RETURN, 0, 0));
		}
	}

	public static List<ItemStack> mainStacks(Inventory inventory) {
		return inventory.getNonEquipmentItems();
	}
	public static void drawStackOverlay(GuiGraphicsExtractor ctx, Font font, ItemStack stack, int x, int y) {
		ctx.itemDecorations(font, stack, x, y);
	}
	public static Identifier vanillaId(String path) {
		return Identifier.withDefaultNamespace(path);
	}

	public static int scaleFactor(Window window) {
		return window.getGuiScale();
	}

	public static void setScaleFactor(Window window, int scale) {
		window.setGuiScale(scale);
	}

	public static void resize(Screen screen, Minecraft client, int width, int height) {
		screen.resize(width, height);
	}

	/** The post chain for a saturation step, by its post_effect id. */
	public static Identifier saturationEffect(int percent) {
		return Identifier.fromNamespaceAndPath("mangoconfig", "saturation_" + pad(percent));
	}

	public static Identifier postEffect(GameRenderer renderer) {
		return renderer.currentPostEffect();
	}

	public static void setPostEffect(GameRenderer renderer, Identifier id) {
		((GameRendererAccessor) renderer).mangoconfig$setPostProcessor(id);
	}

	public static void clearPostEffect(GameRenderer renderer) {
		renderer.clearPostEffect();
	}

	private static String pad(int percent) {
		return String.format(java.util.Locale.ROOT, "%03d", percent);
	}

	/** The signed-in player's face, hat layer included, for the home screen. */
	public static void drawFace(GuiGraphicsExtractor ctx, Minecraft client, int x, int y, int size) {
		net.minecraft.client.gui.components.PlayerFaceExtractor.extractRenderState(ctx, client.getSkinManager().createLookup(client.getGameProfile(), false).get(), x, y, size);
	}

	/** The vanilla button click, for screens that draw their own buttons. */
	public static void clickSound(Minecraft client) {
		client.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
			net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.0f));
	}

	// --- cosmetics ----------------------------------------------------------

	/** Moves the stack onto a model part: its pivot and its rotation. */
	public static void transform(net.minecraft.client.model.geom.ModelPart part, com.mojang.blaze3d.vertex.PoseStack matrices) {
		part.translateAndRotate(matrices);
	}

	/** Opaque entity texture, back faces culled. */
	public static net.minecraft.client.renderer.rendertype.RenderType cutout(Identifier texture) {
		return net.minecraft.client.renderer.rendertype.RenderTypes.entityCutout(texture);
	}

	/** What a server asks Mojang about when it checks who joined. */
	public static com.mojang.authlib.minecraft.MinecraftSessionService sessionService(net.minecraft.client.Minecraft client) {
		return client.services().sessionService();
	}

	/** How far an entity moved sideways since the last tick, squared. */
	public static double movedSq(net.minecraft.world.entity.Entity entity) {
		double dx = entity.getX() - entity.xo;
		double dz = entity.getZ() - entity.zo;
		return dx * dx + dz * dz;
	}

	// --- input and platform (GLFW up to 26.2, SDL from 26.3) -----------------

	/** A key's name as the controls screen shows it. */
	public static String keyName(int key) {
		return InputConstants.Type.KEYSYM.getOrCreate(key).getDisplayName().getString();
	}

	public static boolean mouseLeft(Minecraft mc) {
		return org.lwjgl.glfw.GLFW.glfwGetMouseButton(mc.getWindow().handle(), org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT) == org.lwjgl.glfw.GLFW.GLFW_PRESS;
	}

	public static boolean mouseRight(Minecraft mc) {
		return org.lwjgl.glfw.GLFW.glfwGetMouseButton(mc.getWindow().handle(), org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_RIGHT) == org.lwjgl.glfw.GLFW.GLFW_PRESS;
	}

	public static void openUri(java.net.URI uri) {
		net.minecraft.util.Util.getPlatform().openUri(uri);
	}

	public static void openUri(String uri) {
		openUri(java.net.URI.create(uri));
	}

	public static Screen optionsScreen(Screen parent, Minecraft mc) {
		return new net.minecraft.client.gui.screens.options.OptionsScreen(parent, mc.options, false);
	}

	public static void rotate(com.mojang.blaze3d.vertex.PoseStack matrices, org.joml.Quaternionf rotation) {
		matrices.mulPose(rotation);
	}

	/** The pack bundled resources claim to come from. */
	public static net.minecraft.server.packs.PackResources vanillaPack(Minecraft mc) {
		return mc.getVanillaPackResources();
	}

	/** Draws a vanilla widget somewhere a screen chose itself. */
	public static void extractWidget(net.minecraft.client.gui.components.AbstractWidget widget, GuiGraphicsExtractor ctx, int mouseX, int mouseY) {
		widget.extractRenderState(ctx, mouseX, mouseY, 0f);
	}

	public static boolean visible(net.minecraft.client.gui.components.AbstractWidget widget) {
		return widget.visible;
	}

	public static void setVisible(net.minecraft.client.gui.components.AbstractWidget widget, boolean visible) {
		widget.visible = visible;
	}

	/** What the camera is submerged in, by FogType name ("NONE" when nothing). */
	public static String submersion(net.minecraft.client.Camera camera) {
		return camera.getFluidInCamera().name();
	}

	/**
	 * A batch of plain quads (x0, y0, x1, y1, top colour, bottom colour per
	 * quad) as ONE GUI element. Every fill is an element the GUI state sorts
	 * against the others, so a rounded box drawn as hundreds of anti-aliased
	 * pixel fills made menus crawl; as one element it costs what a fill does.
	 */
	public static void quads(GuiGraphicsExtractor ctx, int[] d, int n) {
		if (n <= 0) return;
		org.joml.Matrix3x2f pose = new org.joml.Matrix3x2f(ctx.pose());
		int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE;
		for (int i = 0; i < n; i++) {
			int o = i * 6;
			minX = Math.min(minX, d[o]);
			minY = Math.min(minY, d[o + 1]);
			maxX = Math.max(maxX, d[o + 2]);
			maxY = Math.max(maxY, d[o + 3]);
		}
		if (maxX <= minX || maxY <= minY) return;
		net.minecraft.client.gui.navigation.ScreenRectangle scissor = GuiAccess.scissor(ctx);
		net.minecraft.client.gui.navigation.ScreenRectangle bounds = new net.minecraft.client.gui.navigation.ScreenRectangle(minX, minY, maxX - minX, maxY - minY).transformMaxBounds(pose);
		if (scissor != null) bounds = scissor.intersection(bounds);
		if (bounds == null) return;
		GuiAccess.state(ctx).addGuiElement(new QuadBatch(pose, java.util.Arrays.copyOf(d, n * 6), n, scissor, bounds));
	}

	private record QuadBatch(org.joml.Matrix3x2f pose, int[] d, int n, net.minecraft.client.gui.navigation.ScreenRectangle scissorArea,
			net.minecraft.client.gui.navigation.ScreenRectangle bounds) implements net.minecraft.client.renderer.state.gui.GuiElementRenderState {
		@Override
		public void buildVertices(com.mojang.blaze3d.vertex.VertexConsumer vc) {
			for (int i = 0; i < n; i++) {
				int o = i * 6;
				float x0 = d[o], y0 = d[o + 1], x1 = d[o + 2], y1 = d[o + 3];
				int top = d[o + 4], bottom = d[o + 5];
				vc.addVertexWith2DPose(pose, x0, y0).setColor(top);
				vc.addVertexWith2DPose(pose, x0, y1).setColor(bottom);
				vc.addVertexWith2DPose(pose, x1, y1).setColor(bottom);
				vc.addVertexWith2DPose(pose, x1, y0).setColor(top);
			}
		}

		@Override
		public com.mojang.blaze3d.pipeline.RenderPipeline pipeline() {
			return RenderPipelines.GUI;
		}

		@Override
		public net.minecraft.client.gui.render.TextureSetup textureSetup() {
			return net.minecraft.client.gui.render.TextureSetup.noTexture();
		}
	}

	/** GuiGraphicsExtractor keeps its render state and scissor stack to itself. */
	private static final class GuiAccess {
		private static final java.lang.reflect.Field STATE;
		private static final java.lang.reflect.Field SCISSOR;
		private static final java.lang.reflect.Method PEEK;

		static {
			try {
				STATE = GuiGraphicsExtractor.class.getDeclaredField("guiRenderState");
				SCISSOR = GuiGraphicsExtractor.class.getDeclaredField("scissorStack");
				PEEK = SCISSOR.getType().getDeclaredMethod("peek");
				STATE.setAccessible(true);
				SCISSOR.setAccessible(true);
				PEEK.setAccessible(true);
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException("MangoConfig: GuiGraphicsExtractor internals not found", e);
			}
		}

		static net.minecraft.client.renderer.state.gui.GuiRenderState state(GuiGraphicsExtractor ctx) {
			try {
				return (net.minecraft.client.renderer.state.gui.GuiRenderState) STATE.get(ctx);
			} catch (IllegalAccessException e) {
				throw new IllegalStateException(e);
			}
		}

		static net.minecraft.client.gui.navigation.ScreenRectangle scissor(GuiGraphicsExtractor ctx) {
			try {
				return (net.minecraft.client.gui.navigation.ScreenRectangle) PEEK.invoke(SCISSOR.get(ctx));
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		}
	}

	/** Typed characters for a screen of our own that takes text (the web menu): from 26.3 SDL only sends them while asked to. */
	public static void textInput(Object owner, boolean on) {
		// up to 26.2 (GLFW) typed characters always arrive
	}

	/** Minecraft's own friends button on the title screen (26.3+); none before. */
	public static boolean isFriends(Object widget) {
		return false;
	}

	public static int friendRequests(Object widget) {
		return 0;
	}

	/** No friends overlay before 26.3. */
	public static void openFriends(net.minecraft.client.gui.screens.Screen parent) {
	}

	/** The in-game account switcher is built and tested for 26.3 only. */
	public static boolean switchSession(String name, java.util.UUID uuid, String token, boolean offline) {
		return false;
	}


	/** Draws a widget (26.4 dropped the mouse arguments). */
	public static void extractWidget(net.minecraft.client.gui.components.AbstractWidget w, net.minecraft.client.gui.GuiGraphicsExtractor ctx, int mx, int my, float delta) {
		w.extractRenderState(ctx, mx, my, delta);
	}
}
