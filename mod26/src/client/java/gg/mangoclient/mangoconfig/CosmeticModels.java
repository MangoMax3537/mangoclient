package gg.mangoclient.mangoconfig;

import gg.mangoclient.mangoconfig.compat.Compat;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.Identifier;

/**
 * The shapes of the wings and hats, and where on the player they go.
 *
 * Every part is built with no rotation of its own: the queue that 1.21.9
 * draws entities through keeps the part and draws it later, so an angle set on
 * the part for one player would end up on everyone. All the movement goes
 * into the matrix stack instead, which is copied when the part is queued.
 *
 * The version-specific feature renderers only move the stack onto the body or
 * the head and hand each part to the game; see {@link Sink}.
 */
public final class CosmeticModels {
	private CosmeticModels() {
	}

	/** Draws one part with one texture; {@code light} is already decided. */
	public interface Sink {
		void draw(ModelPart part, Identifier texture, int light);
	}

	private static final int FULL_BRIGHT = 0xF000F0;

	/**
	 * Each wing is two hinged 8x16 planes, an inner one at the back and an outer
	 * one from the joint, so the wing can fold. Texture: 64x32, the inner panel
	 * at uv(0,0), the outer at uv(16,0). The right wing is the left mirrored, the
	 * way vanilla pairs limbs.
	 */
	private static ModelPart leftInner;
	private static ModelPart leftOuter;
	private static ModelPart rightInner;
	private static ModelPart rightOuter;

	private static ModelPart plane(int u, boolean right) {
		MeshDefinition data = new MeshDefinition();
		CubeListBuilder builder = CubeListBuilder.create().texOffs(u, 0);
		if (right) builder = builder.mirror();
		data.getRoot().addOrReplaceChild("w", builder.addBox(right ? -8 : 0, -2, 0, 8, 16, 0), PartPose.ZERO);
		return LayerDefinition.create(data, 64, 32).bakeRoot();
	}

	private static void buildWings() {
		leftInner = plane(0, false);
		leftOuter = plane(16, false);
		rightInner = plane(0, true);
		rightOuter = plane(16, true);
	}

	/** Wings that light themselves. */
	private static final java.util.Set<String> GLOWING_WINGS = java.util.Set.of("phoenix", "crystal");

	/** A hat built from its JSON: the part, its texture, and whether it glows and floats. */
	private record Hat(ModelPart part, Identifier texture, boolean glow, boolean bob) {
	}

	private static final Hat NO_HAT = new Hat(null, null, false, false);
	private static final Map<String, Hat> hatModels = new HashMap<>();

	private static Hat hat(String id) {
		return hatModels.computeIfAbsent(id, CosmeticModels::loadHat);
	}

	/**
	 * Hats are data: assets/mangoconfig/cosmetics/hats/&lt;id&gt;.json lists boxes in
	 * head space (the head is the 8x8x8 box from (-4, -8, -4), y down, -z the
	 * face), each with its box-UV corner, and optionally a pivot, a rotation in
	 * degrees (pitch, yaw, roll), an inflate and a mirror flag. The texture is
	 * textures/cosmetics/hats/&lt;id&gt;.png; tools/generate-cosmetics.js builds both.
	 * The angles live on the parts, never changed after loading, so the 1.21.9
	 * queue cannot mix them up between players.
	 */
	private static Hat loadHat(String id) {
		String file = "/assets/mangoconfig/cosmetics/hats/" + id + ".json";
		try (InputStream in = CosmeticModels.class.getResourceAsStream(file)) {
			if (in == null) return NO_HAT;
			JsonObject json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
			JsonArray size = json.getAsJsonArray("textureSize");
			MeshDefinition data = new MeshDefinition();
			PartDefinition root = data.getRoot();
			int n = 0;
			for (JsonElement element : json.getAsJsonArray("parts")) {
				JsonObject part = element.getAsJsonObject();
				float[] uv = floats(part, "uv", 2, 0);
				float[] from = floats(part, "from", 3, 0);
				float[] box = floats(part, "size", 3, 0);
				float[] pivot = floats(part, "pivot", 3, 0);
				float[] angles = floats(part, "rotation", 3, 0);
				float inflate = part.has("inflate") ? part.get("inflate").getAsFloat() : 0f;
				CubeListBuilder builder = CubeListBuilder.create().texOffs((int) uv[0], (int) uv[1]);
				if (part.has("mirror") && part.get("mirror").getAsBoolean()) builder = builder.mirror();
				builder = builder.addBox(from[0], from[1], from[2], box[0], box[1], box[2], new CubeDeformation(inflate));
				float r = (float) (Math.PI / 180.0);
				root.addOrReplaceChild("p" + n++, builder, PartPose.offsetAndRotation(pivot[0], pivot[1], pivot[2], angles[0] * r, angles[1] * r, angles[2] * r));
			}
			ModelPart model = LayerDefinition.create(data, size.get(0).getAsInt(), size.get(1).getAsInt()).bakeRoot();
			boolean glow = json.has("glow") && json.get("glow").getAsBoolean();
			boolean bob = json.has("bob") && json.get("bob").getAsBoolean();
			return new Hat(model, Identifier.fromNamespaceAndPath("mangoconfig", "textures/cosmetics/hats/" + id + ".png"), glow, bob);
		} catch (Exception e) {
			System.err.println("[MangoConfig] Bad hat model " + file + ": " + e);
			return NO_HAT;
		}
	}

	private static float[] floats(JsonObject json, String key, int count, float fallback) {
		float[] out = new float[count];
		java.util.Arrays.fill(out, fallback);
		JsonArray array = json.has(key) ? json.getAsJsonArray(key) : null;
		for (int i = 0; array != null && i < Math.min(count, array.size()); i++) out[i] = array.get(i).getAsFloat();
		return out;
	}

	/** How the wings are moving: at rest, walking, sprinting, in the air or tucked in. */
	public enum Pose {
		STILL, WALK, SPRINT, AIR, SNEAK
	}

	/**
	 * Wings, with the stack on the body (its top, at the neck). They sit in a V
	 * behind the shoulder blades; the inner panel beats and the outer one
	 * follows a little later, so each beat runs through the wing like a wave.
	 * In the air they beat hard, sprinting quicker, sneaking folds them in.
	 */
	public static void wings(PoseStack matrices, String id, int seed, Pose pose, int light, Sink sink) {
		if (id.isEmpty()) return;
		if (leftInner == null) buildWings();
		Identifier texture = Cosmetics.wingTexture(id);
		if (GLOWING_WINGS.contains(id)) light = FULL_BRIGHT;

		float speed = switch (pose) {
			case AIR -> 6.5f;
			case SPRINT -> 4.2f;
			case WALK -> 3.0f;
			default -> 2.0f;
		};
		float amp = switch (pose) {
			case AIR -> 0.6f;
			case SPRINT -> 0.3f;
			case WALK -> 0.18f;
			case SNEAK -> 0.04f;
			default -> 0.12f;
		};
		if (!Cosmetics.flap.value) amp = 0f;
		double t = System.currentTimeMillis() / 1000.0 + (seed & 0xFF) * 0.37;
		float beat = (float) Math.sin(t * speed);
		float lag = (float) Math.sin(t * speed - 1.1);
		boolean tucked = pose == Pose.SNEAK;

		// Model space is y down: a positive roll on the left wing lowers its tip.
		float sweep = (tucked ? 0.95f : 0.32f) + amp * 0.35f * beat;
		float raise = (tucked ? 0.15f : pose == Pose.AIR ? -0.2f : -0.38f) + amp * beat;
		// The outer panel only ever turns about the joint line itself (its local
		// y axis), so the two panels keep sharing that edge: any other turn
		// there would open a wedge between them. The wave comes from the lag.
		float fold = (tucked ? 1.0f : 0.22f) + amp * 0.8f * (1 + lag);

		for (int side = -1; side <= 1; side += 2) {
			matrices.pushPose();
			matrices.translate(side * 1.5f / 16f, 1.5f / 16f, (tucked ? 3.4f : 2.4f) / 16f);
			Compat.rotate(matrices, Axis.YP.rotation(-side * sweep));
			Compat.rotate(matrices, Axis.ZP.rotation(side * raise));
			matrices.scale(1.65f, 1.65f, 1.65f);
			sink.draw(side < 0 ? rightInner : leftInner, texture, light);
			// The joint, then the outer panel trailing a little behind the beat.
			matrices.translate(side * 8f / 16f, 0, 0);
			Compat.rotate(matrices, Axis.YP.rotation(-side * fold));
			sink.draw(side < 0 ? rightOuter : leftOuter, texture, light);
			matrices.popPose();
		}
	}

	/** The pose for a player right now. */
	public static Pose pose(net.minecraft.world.entity.player.Player player) {
		if (player.isCrouching()) return Pose.SNEAK;
		if (!player.onGround() && !player.isInWater()) return Pose.AIR;
		if (player.isSprinting()) return Pose.SPRINT;
		return gg.mangoclient.mangoconfig.compat.Compat.movedSq(player) > 0.0004 ? Pose.WALK : Pose.STILL;
	}

	/** A hat, with the stack on the head. Some glow, some float. */
	public static void hat(PoseStack matrices, String id, int seed, int light, Sink sink) {
		if (id.isEmpty()) return;
		Hat hat = hat(id);
		if (hat.part() == null) return;
		matrices.pushPose();
		if (hat.bob()) {
			double t = System.currentTimeMillis() / 1000.0 + (seed & 0xFF) * 0.37;
			matrices.translate(0, (float) Math.sin(t * 1.8) * 0.4f / 16f, 0);
		}
		sink.draw(hat.part(), hat.texture(), hat.glow() ? FULL_BRIGHT : light);
		matrices.popPose();
	}
}
