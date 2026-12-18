package gg.mangoclient.mangoconfig.world;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import gg.mangoclient.mangoconfig.LootBeams;
import gg.mangoclient.mangoconfig.LootTiers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.feature.CustomFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Loot Beams, drawn once per frame for the whole level (LootBeamLevelMixin)
 * rather than inside each item's own render, so a beam stays when only its
 * item is off screen and sits in a late slot of the frame.
 *
 * Where: the "after terrain" feature phase (order 0 for the see-through part,
 * order 1 for the additive pass, so it always comes last). With classic
 * transparency that phase runs after translucent terrain, and the mixin moves
 * it behind clouds, weather and the world border on frames that have beams,
 * so ice, clouds and rain no longer paint over them. With improved
 * transparency (OIT) that phase is the order-independent one and both render
 * types have OIT variants, so they blend with ice, clouds and rain anyway.
 * 26.2+ has no immediate buffer sources: the submit system is the only way in.
 *
 * Look, after the classic Loot Beams mod: a tapered spike, widest at the item
 * and running to a point at the top, turned towards the camera around the
 * vertical axis so it looks the same from every side. Each slice is soft
 * sideways (edges at alpha 0, full in the middle). Two layers of it: a light
 * see-through core and a wider additive glow. On the ground a small soft disc
 * and a few sparkles drifting up.
 * - see-through: debug_quads (position_color shader, TRANSLUCENT blend, no
 *   culling, depth test on, no depth write).
 * - additive: lightning (position_color, SRC_ALPHA/ONE, back faces culled, so
 *   every quad goes in both windings; it writes depth, which is why it is
 *   drawn after the see-through part).
 */
public final class LootBeamGeometry {
	private LootBeamGeometry() {
	}

	/** Slices up the spike. */
	private static final int SEGMENTS = 10;
	/** The lowest part fades in from 60% so the base does not glare at the item. */
	private static final float FADE_IN = 0.15f;
	private static final double FADE_POWER = 1.4;

	private static final float CORE_BASE = 0.06f;
	private static final float CORE_TOP = 0f;
	private static final int CORE_ALPHA = 242; // 0.95
	private static final float GLOW_BASE = 0.16f;
	private static final float GLOW_TOP = 0.01f;
	private static final int GLOW_ALPHA = 115; // 0.45

	/** Lifted off the ground so it never z-fights with snow layers, carpets or ice (the types have no depth bias). */
	private static final float DISC_Y = 0.05f;
	private static final float DISC_RADIUS = 0.3f;
	private static final float DISC_ALPHA = 0.5f;
	private static final int RINGS = 3;
	private static final int SLICES = 20;
	private static final float[] COS = new float[SLICES + 1];
	private static final float[] SIN = new float[SLICES + 1];

	private static final int SPARKLES = 5;
	private static final float SPARKLE_HALF = 0.0175f;
	private static final float SPARKLE_RISE = 0.6f;
	private static final float SPARKLE_SPREAD = 0.14f;
	private static final int SPARKLE_ALPHA = 220;

	/** Whether this frame submitted any beam: only then is the after-terrain phase moved (see LootBeamLevelMixin). */
	private static boolean frameHasBeams;
	/** Set when the mixin skipped vanilla's after-terrain call and owes it at the end of the transparency pass. */
	private static boolean deferred;

	/** Reused every frame; each submit copies the pose it needs. */
	private static final PoseStack POSE = new PoseStack();

	static {
		for (int i = 0; i <= SLICES; i++) {
			double a = Math.PI * 2 * i / SLICES;
			COS[i] = (float) Math.cos(a);
			SIN[i] = (float) Math.sin(a);
		}
	}

	/** Called at the end of LevelRenderer.submitFeatures. */
	public static void onSubmitFeatures(SubmitNodeCollector collector, CameraRenderState camera) {
		frameHasBeams = submitAll(collector, camera);
	}

	/** Classic transparency: whether vanilla's after-terrain call is to be skipped now and run at the end instead. */
	public static boolean deferAfterTerrain() {
		deferred = frameHasBeams;
		return deferred;
	}

	/** Classic transparency, at its end: whether the after-terrain phase is still owed. Clears the debt. */
	public static boolean takeDeferred() {
		boolean owed = deferred;
		deferred = false;
		return owed;
	}

	/** Submits the beams of every dropped item in range; true when at least one was submitted. */
	private static boolean submitAll(SubmitNodeCollector collector, CameraRenderState camera) {
		if (!LootBeams.enabled.value) return false;
		Minecraft mc = Minecraft.getInstance();
		ClientLevel level = mc.level;
		if (level == null || camera == null || camera.pos == null) return false;
		Vec3 cam = camera.pos;
		Frustum frustum = camera.cullFrustum;
		float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
		// a 2 s clock (40 ticks) for the ground glow's pulse and the sparkles
		float time = Math.floorMod(level.getGameTime(), 40) + partial;
		double max = LootBeams.distance.get();
		double maxSq = max * max;
		int height = LootBeams.height.get();
		int common = LootTiers.colour(LootTiers.COMMON);
		SubmitNodeCollection translucent = null;
		SubmitNodeCollection additive = null;
		for (Entity entity : level.entitiesForRendering()) {
			if (!(entity instanceof ItemEntity item) || item.isRemoved()) continue;
			double x = Mth.lerp(partial, item.xOld, item.getX());
			double y = Mth.lerp(partial, item.yOld, item.getY());
			double z = Mth.lerp(partial, item.zOld, item.getZ());
			double dx = x - cam.x, dy = y - cam.y, dz = z - cam.z;
			if (dx * dx + dy * dy + dz * dz > maxSq) continue;
			int colour = LootBeams.colourFor(item);
			if (colour == 0) continue;
			// the beam's own box: the widest part (glow or disc), from the item up to the top of the beam
			if (frustum != null && !frustum.isVisible(new AABB(x - DISC_RADIUS, y, z - DISC_RADIUS,
				x + DISC_RADIUS, y + height, z + DISC_RADIUS))) {
				continue;
			}
			if (translucent == null) {
				translucent = (SubmitNodeCollection) collector.order(0);
				additive = (SubmitNodeCollection) collector.order(1);
			}
			// billboard around the vertical axis: right = up x (item - camera), in XZ
			float rx = (float) dz, rz = (float) -dx;
			float len = Mth.sqrt(rx * rx + rz * rz);
			if (len < 1.0e-4f) {
				rx = 1f;
				rz = 0f;
			} else {
				rx /= len;
				rz /= len;
			}
			POSE.pushPose();
			POSE.translate((float) dx, (float) dy, (float) dz);
			submit(translucent, additive, POSE.last(), colour, colour == common, height, time, item.getId(), rx, rz);
			POSE.popPose();
		}
		return translucent != null;
	}

	private static void submit(SubmitNodeCollection translucent, SubmitNodeCollection additive, PoseStack.Pose pose,
			int rgb, boolean common, int height, float time, int id, float rx, float rz) {
		int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
		// core: 40% toward white (Common only 10%, so it stays grey)
		int w = common ? 10 : 40;
		int cr = r + (255 - r) * w / 100, cg = g + (255 - g) * w / 100, cb = b + (255 - b) * w / 100;
		float pulse = 1f + 0.2f * (float) Math.sin(time / 40f * Math.PI * 2);
		float disc = Math.min(1f, DISC_ALPHA * pulse);
		float h = height;
		translucent.afterTerrain.submit(new CustomFeatureRenderer.Submit(pose.copy(), RenderTypes.debugQuads(), (p, vc) -> {
			disc(p, vc, r, g, b, disc);
			spike(p, vc, h, CORE_BASE, CORE_TOP, rx, rz, cr, cg, cb, CORE_ALPHA, false);
		}));
		additive.afterTerrain.submit(new CustomFeatureRenderer.Submit(pose.copy(), RenderTypes.lightning(), (p, vc) -> {
			spike(p, vc, h, GLOW_BASE, GLOW_TOP, rx, rz, r, g, b, GLOW_ALPHA, true);
			sparkles(p, vc, time, id, rx, rz, r, g, b);
		}));
	}

	/** Centre alpha at height {@code y}: (1 - t)^1.4 over the beam, times the fade-in near the base. */
	private static int alpha(int bottom, float y, float h) {
		float t = Math.min(1f, y / h);
		float a = bottom * (float) Math.pow(1f - t, FADE_POWER);
		if (y < FADE_IN) a *= 0.6f + 0.4f * (y / FADE_IN);
		return Math.round(a);
	}

	/**
	 * The spike: a camera-facing strip, half-width {@code base} at the item
	 * narrowing linearly to {@code top}, each slice soft sideways (edge, centre,
	 * edge = 0, full, 0): two quads per segment.
	 */
	private static void spike(PoseStack.Pose pose, VertexConsumer vc, float h, float base, float top, float rx, float rz,
			int r, int g, int b, int bottom, boolean bothWays) {
		float y0 = 0f;
		for (int k = 1; k <= SEGMENTS; k++) {
			float y1 = h * k / SEGMENTS;
			if (y0 < FADE_IN && y1 > FADE_IN) {
				slice(pose, vc, h, y0, FADE_IN, base, top, rx, rz, r, g, b, bottom, bothWays);
				y0 = FADE_IN;
			}
			slice(pose, vc, h, y0, y1, base, top, rx, rz, r, g, b, bottom, bothWays);
			y0 = y1;
		}
	}

	private static void slice(PoseStack.Pose pose, VertexConsumer vc, float h, float y0, float y1, float base, float top,
			float rx, float rz, int r, int g, int b, int bottom, boolean bothWays) {
		float w0 = Mth.lerp(y0 / h, base, top), w1 = Mth.lerp(y1 / h, base, top);
		int a0 = alpha(bottom, y0, h), a1 = alpha(bottom, y1, h);
		// left half: edge (0) to centre (full)
		quad(pose, vc, -rx * w0, y0, -rz * w0, 0, 0f, y0, 0f, a0, 0f, y1, 0f, a1, -rx * w1, y1, -rz * w1, 0, r, g, b, bothWays);
		// right half: centre (full) to edge (0)
		quad(pose, vc, 0f, y0, 0f, a0, rx * w0, y0, rz * w0, 0, rx * w1, y1, rz * w1, 0, 0f, y1, 0f, a1, r, g, b, bothWays);
	}

	private static void quad(PoseStack.Pose pose, VertexConsumer vc,
			float x0, float y0, float z0, int a0, float x1, float y1, float z1, int a1,
			float x2, float y2, float z2, int a2, float x3, float y3, float z3, int a3,
			int r, int g, int b, boolean bothWays) {
		vc.addVertex(pose, x0, y0, z0).setColor(r, g, b, a0);
		vc.addVertex(pose, x1, y1, z1).setColor(r, g, b, a1);
		vc.addVertex(pose, x2, y2, z2).setColor(r, g, b, a2);
		vc.addVertex(pose, x3, y3, z3).setColor(r, g, b, a3);
		if (!bothWays) return;
		vc.addVertex(pose, x3, y3, z3).setColor(r, g, b, a3);
		vc.addVertex(pose, x2, y2, z2).setColor(r, g, b, a2);
		vc.addVertex(pose, x1, y1, z1).setColor(r, g, b, a1);
		vc.addVertex(pose, x0, y0, z0).setColor(r, g, b, a0);
	}

	/**
	 * A few tiny additive squares drifting up from the base and fading out.
	 * Everything comes from the entity id and the 2 s clock: no randomness,
	 * no allocation.
	 */
	private static void sparkles(PoseStack.Pose pose, VertexConsumer vc, float time, int id, float rx, float rz,
			int r, int g, int b) {
		int seed = id * 0x9E3779B9;
		for (int i = 0; i < SPARKLES; i++) {
			int hash = mix(seed + i * 0x85EBCA6B);
			float offset = (hash & 0xFFFF) / 65536f;
			float angle = ((hash >>> 16) & 0xFF) / 256f * Mth.TWO_PI;
			float spread = SPARKLE_SPREAD * (0.3f + 0.7f * ((hash >>> 24) & 0xFF) / 256f);
			float phase = time / 40f + offset;
			phase -= (float) Math.floor(phase);
			float cy = 0.08f + phase * SPARKLE_RISE;
			float cx = Mth.cos(angle) * spread, cz = Mth.sin(angle) * spread;
			// quick fade-in, then out as it rises
			float fade = Math.min(1f, phase * 6f) * (1f - phase);
			int a = Math.round(SPARKLE_ALPHA * fade);
			if (a <= 0) continue;
			float sx = rx * SPARKLE_HALF, sz = rz * SPARKLE_HALF;
			quad(pose, vc, cx - sx, cy - SPARKLE_HALF, cz - sz, a, cx + sx, cy - SPARKLE_HALF, cz + sz, a,
				cx + sx, cy + SPARKLE_HALF, cz + sz, a, cx - sx, cy + SPARKLE_HALF, cz - sz, a, r, g, b, true);
		}
	}

	private static int mix(int h) {
		h ^= h >>> 16;
		h *= 0x7FEB352D;
		h ^= h >>> 15;
		h *= 0x846CA68B;
		h ^= h >>> 16;
		return h;
	}

	/**
	 * The ground glow: {@link #RINGS} rings of {@link #SLICES} quads, alpha
	 * falling as 1 - (r/R)^2 from the centre to 0 at the rim. The innermost
	 * ring's quads have their centre vertex doubled.
	 */
	private static void disc(PoseStack.Pose pose, VertexConsumer vc, int r, int g, int b, float centre) {
		for (int ring = 0; ring < RINGS; ring++) {
			float f0 = (float) ring / RINGS, f1 = (float) (ring + 1) / RINGS;
			float r0 = DISC_RADIUS * f0, r1 = DISC_RADIUS * f1;
			int a0 = Math.round(255 * centre * (1f - f0 * f0));
			int a1 = Math.round(255 * centre * (1f - f1 * f1));
			for (int i = 0; i < SLICES; i++) {
				vc.addVertex(pose, COS[i] * r0, DISC_Y, SIN[i] * r0).setColor(r, g, b, a0);
				vc.addVertex(pose, COS[i + 1] * r0, DISC_Y, SIN[i + 1] * r0).setColor(r, g, b, a0);
				vc.addVertex(pose, COS[i + 1] * r1, DISC_Y, SIN[i + 1] * r1).setColor(r, g, b, a1);
				vc.addVertex(pose, COS[i] * r1, DISC_Y, SIN[i] * r1).setColor(r, g, b, a1);
			}
		}
	}
}
