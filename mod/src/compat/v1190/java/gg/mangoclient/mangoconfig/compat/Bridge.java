package gg.mangoclient.mangoconfig.compat;

import com.mojang.authlib.GameProfile;
import gg.mangoclient.mangoconfig.gui.DrawContext;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.item.ItemStack;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ServerInfo;
import java.util.UUID;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.text.Text;

/** The 1.19 side of Bridge: as 1.19.1-1.19.2, plus scissors and the session uuid by hand. */
public final class Bridge {
	private Bridge() {
	}

	/** A new chat line: the private addMessage every public one ends in. */
	/** The chat's draw call inside InGameHud.render (pre-1.20 builds' ChatSlideMixin). */
	public static final String CHAT_RENDER = "Lnet/minecraft/client/gui/hud/ChatHud;render(Lnet/minecraft/client/util/math/MatrixStack;I)V";

	public static final String CHAT_LINE = "addMessage(Lnet/minecraft/text/Text;IIZ)V";

	public static Text effectName(StatusEffectInstance effect) {
		return effect.getEffectType().getName();
	}

	public static void joinServer(MinecraftClient mc, UUID uuid, String token, String serverId) throws Exception {
		Compat.sessionService(mc).joinServer(new GameProfile(uuid, mc.getSession().getUsername()), token, serverId);
	}

	public static ServerInfo serverInfo(String name, String address) {
		return new ServerInfo(name, address, false);
	}

	/** Play has no ping packet before 1.20.2: the ping module stays empty. */
	public static boolean sendPing(ClientPlayNetworkHandler handler, long now) {
		return false;
	}

	/** No height setter yet; mod icon buttons are square already. */
	public static void setSize(ClickableWidget widget, int w, int h) {
		widget.setWidth(w);
	}

	/** Draws another mod's widget where the title screen put it. */
	public static void renderWidget(ClickableWidget widget, DrawContext ctx, int mouseX, int mouseY) {
		widget.render(ctx.getMatrices(), mouseX, mouseY, 0f);
	}

	/** Items here draw on RenderSystem's model-view stack, so the GUI matrix is applied to that. */
	public static void drawItem(DrawContext ctx, ItemStack stack, int x, int y) {
		enter(ctx);
		MinecraftClient.getInstance().getItemRenderer().renderInGuiWithOverrides(stack, x, y);
		leave();
	}

	public static void drawItemOverlay(DrawContext ctx, TextRenderer font, ItemStack stack, int x, int y) {
		enter(ctx);
		MinecraftClient.getInstance().getItemRenderer().renderGuiItemOverlay(font, stack, x, y);
		leave();
	}

	private static void enter(DrawContext ctx) {
		net.minecraft.client.util.math.MatrixStack view = com.mojang.blaze3d.systems.RenderSystem.getModelViewStack();
		view.push();
		view.multiplyPositionMatrix(ctx.getMatrices().peek().getPositionMatrix());
		com.mojang.blaze3d.systems.RenderSystem.applyModelViewMatrix();
	}

	private static void leave() {
		com.mojang.blaze3d.systems.RenderSystem.getModelViewStack().pop();
		com.mojang.blaze3d.systems.RenderSystem.applyModelViewMatrix();
	}

	/** Damage tilt and the glint sliders arrived in 1.19.4. */
	public static net.minecraft.client.option.SimpleOption<Double> damageTilt(net.minecraft.client.option.GameOptions o) {
		return null;
	}

	public static net.minecraft.client.option.SimpleOption<Double> glintSpeed(net.minecraft.client.option.GameOptions o) {
		return null;
	}

	public static net.minecraft.client.option.SimpleOption<Double> glintStrength(net.minecraft.client.option.GameOptions o) {
		return null;
	}

	/** A resource served from the mod's own jar (or a player's file), as if the vanilla pack held it. */
	public static net.minecraft.resource.Resource resource(java.util.concurrent.Callable<java.io.InputStream> opener) {
		return new net.minecraft.resource.Resource("vanilla", () -> open(opener));
	}

	private static java.io.InputStream open(java.util.concurrent.Callable<java.io.InputStream> opener) throws java.io.IOException {
		try {
			return opener.call();
		} catch (java.io.IOException | RuntimeException e) {
			throw e;
		} catch (Exception e) {
			throw new java.io.IOException(e);
		}
	}

	public static void rotateY(net.minecraft.client.util.math.MatrixStack matrices, float radians) {
		matrices.multiply(net.minecraft.util.math.Vec3f.POSITIVE_Y.getRadialQuaternion(radians));
	}

	public static void rotateZ(net.minecraft.client.util.math.MatrixStack matrices, float radians) {
		matrices.multiply(net.minecraft.util.math.Vec3f.POSITIVE_Z.getRadialQuaternion(radians));
	}

	public static void setPos(ClickableWidget widget, int x, int y) {
		widget.x = x;
		widget.y = y;
	}

	/** Where a widget is: x, y, width, height. */
	public static int[] bounds(ClickableWidget widget) {
		return new int[] {widget.x, widget.y, widget.getWidth(), widget.getHeight()};
	}

	public static net.minecraft.util.Identifier particleId(net.minecraft.particle.ParticleType<?> type) {
		return net.minecraft.util.registry.Registry.PARTICLE_TYPE.getId(type);
	}

	/** The FPS counter is private before 1.19.3; F3's string starts with it. */
	public static int fps(MinecraftClient mc) {
		String s = mc.fpsDebugString;
		int end = s == null ? -1 : s.indexOf(' ');
		try {
			return end > 0 ? Integer.parseInt(s.substring(0, end)) : 0;
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	/** 1.19 keeps the uuid as an undashed string. */
	public static UUID sessionUuid(MinecraftClient mc) {
		try {
			return com.mojang.util.UUIDTypeAdapter.fromString(mc.getSession().getUuid());
		} catch (IllegalArgumentException e) {
			return null;
		}
	}

	public static net.minecraft.client.option.SimpleOption<Double> chatOpacity(net.minecraft.client.option.GameOptions o) {
		return o.getChtOpacity();
	}

	/** No scissor helper in DrawableHelper yet: GUI coordinates to framebuffer pixels by hand (no nesting). */
	public static void enableScissor(int x1, int y1, int x2, int y2) {
		net.minecraft.client.util.Window w = MinecraftClient.getInstance().getWindow();
		double s = w.getScaleFactor();
		com.mojang.blaze3d.systems.RenderSystem.enableScissor((int) (x1 * s), (int) (w.getFramebufferHeight() - y2 * s),
			Math.max(0, (int) ((x2 - x1) * s)), Math.max(0, (int) ((y2 - y1) * s)));
	}

	public static void disableScissor() {
		com.mojang.blaze3d.systems.RenderSystem.disableScissor();
	}

	/** GameRenderer's hurt tilt; Yarn renamed it in 1.19.4. */
	public static final String HURT_TILT = "bobViewWhenHurt";
}
