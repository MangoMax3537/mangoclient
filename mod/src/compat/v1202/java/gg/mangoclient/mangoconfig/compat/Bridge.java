package gg.mangoclient.mangoconfig.compat;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.network.packet.c2s.query.QueryPingC2SPacket;
import java.util.UUID;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.network.packet.s2c.query.PingResultS2CPacket;
import net.minecraft.text.Text;

/** The pre-1.20.5 side of Bridge: registry entries are bare objects, packets have getters. */
public final class Bridge {
	private Bridge() {
	}

	/** A new chat line: the private addMessage every public one ends in. */
	public static final String CHAT_LINE = "addMessage(Lnet/minecraft/text/Text;Lnet/minecraft/network/message/MessageSignatureData;ILnet/minecraft/client/gui/hud/MessageIndicator;Z)V";

	public static Text effectName(StatusEffectInstance effect) {
		return effect.getEffectType().getName();
	}

	public static long pingStart(PingResultS2CPacket packet) {
		return packet.getStartTime();
	}

	/** Proves to Mojang that this session is ours, for the cosmetics server. */
	public static void joinServer(MinecraftClient mc, UUID uuid, String token, String serverId) throws Exception {
		Compat.sessionService(mc).joinServer(uuid, token, serverId);
	}

	public static ServerInfo serverInfo(String name, String address) {
		return new ServerInfo(name, address, ServerInfo.ServerType.OTHER);
	}

	/** Asks the server for an echo; false when this version cannot ask in play. */
	public static boolean sendPing(ClientPlayNetworkHandler handler, long now) {
		handler.sendPacket(new QueryPingC2SPacket(now));
		return true;
	}

	public static void setSize(ClickableWidget widget, int w, int h) {
		widget.setWidth(w);
		widget.setHeight(h);
	}

	/** Draws another mod's widget where the title screen put it. */
	public static void renderWidget(ClickableWidget widget, net.minecraft.client.gui.DrawContext ctx, int mouseX, int mouseY) {
		widget.render(ctx, mouseX, mouseY, 0f);
	}

	public static net.minecraft.client.option.SimpleOption<Double> damageTilt(net.minecraft.client.option.GameOptions o) {
		return o.getDamageTiltStrength();
	}

	public static net.minecraft.client.option.SimpleOption<Double> glintSpeed(net.minecraft.client.option.GameOptions o) {
		return o.getGlintSpeed();
	}

	public static net.minecraft.client.option.SimpleOption<Double> glintStrength(net.minecraft.client.option.GameOptions o) {
		return o.getGlintStrength();
	}

	/** A resource served from the mod's own jar (or a player's file), as if the vanilla pack held it. */
	public static net.minecraft.resource.Resource resource(java.util.concurrent.Callable<java.io.InputStream> opener) {
		return new net.minecraft.resource.Resource(MinecraftClient.getInstance().getDefaultResourcePack(), () -> open(opener));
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
		matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Y.rotation(radians));
	}

	public static void rotateZ(net.minecraft.client.util.math.MatrixStack matrices, float radians) {
		matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Z.rotation(radians));
	}

	public static void setPos(ClickableWidget widget, int x, int y) {
		widget.setX(x);
		widget.setY(y);
	}

	/** Where a widget is: x, y, width, height. */
	public static int[] bounds(ClickableWidget widget) {
		return new int[] {widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight()};
	}

	public static net.minecraft.util.Identifier particleId(net.minecraft.particle.ParticleType<?> type) {
		return net.minecraft.registry.Registries.PARTICLE_TYPE.getId(type);
	}

	public static int fps(MinecraftClient mc) {
		return mc.getCurrentFps();
	}

	public static UUID sessionUuid(MinecraftClient mc) {
		return mc.getSession().getUuidOrNull();
	}

	public static net.minecraft.client.option.SimpleOption<Double> chatOpacity(net.minecraft.client.option.GameOptions o) {
		return o.getChatOpacity();
	}
}
