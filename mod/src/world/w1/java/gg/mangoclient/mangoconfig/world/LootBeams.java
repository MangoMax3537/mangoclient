package gg.mangoclient.mangoconfig.world;

import gg.mangoclient.mangoconfig.Visuals;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.Arrays;

/**
 * Loot Beams: a thin light beam over every item on the ground, coloured by
 * its tier (LootTiers): a soft, camera-facing spike, widest at the item and
 * coming to a point, drawn translucent and then again wider and additive so
 * it glows (strongly at night, faintly by day), over a small glow on the
 * ground with a few sparkles rising from it.
 *
 * The beams are collected while the world renderer extracts its entities
 * (same frame, same frustum) and drawn in its late pass, after translucent
 * terrain, clouds and weather have been composited: depth-tested against the
 * finished scene, so ice, water and clouds never paint over them.
 */
public final class LootBeams {
	private LootBeams() {
	}

	// The spike: a camera-facing triangle, widest at the item and coming to a point at the top,
	// soft at both edges. Half-widths at the base and the top, in blocks; alphas (0-255) at the base.
	private static final float CORE_BASE = 0.06f;
	private static final float CORE_TOP = 0f;
	private static final int CORE_ALPHA = 242;
	private static final float GLOW_BASE = 0.16f;
	private static final float GLOW_TOP = 0.01f;
	private static final int GLOW_ALPHA = 115;
	/** How fast the spike fades: alpha * (1 - t)^FADE, t from 0 at the feet to 1 at the top. */
	private static final double FADE = 1.4;
	/** Pieces up the height, so the fade is a curve. */
	private static final int PIECES = 10;
	/** The lowest part fades in from 60 % so the base does not glare at the item. */
	private static final float BASE = 0.15f;
	/** The ground glow: lifted clear of snow layers, carpets and ice so it never z-fights. */
	private static final float DISC_Y = 0.05f;
	private static final float DISC_RADIUS = 0.3f;
	private static final int DISC_ALPHA = 128;
	private static final int RINGS = 3;
	private static final int SEGMENTS = 20;
	/** Sparkles: tiny additive squares rising from the base and fading out. */
	private static final int SPARKLES = 5;
	private static final float SPARKLE_SIZE = 0.035f;
	private static final float SPARKLE_RISE = 0.6f;
	private static final float SPARKLE_SPREAD = 0.14f;
	private static final float SPARKLE_TICKS = 36f;
	private static final int SPARKLE_ALPHA = 220;
	private static final float[] COS = new float[SEGMENTS + 1];
	private static final float[] SIN = new float[SEGMENTS + 1];

	static {
		for (int i = 0; i <= SEGMENTS; i++) {
			double a = Math.PI * 2 * i / SEGMENTS;
			COS[i] = (float) Math.cos(a);
			SIN[i] = (float) Math.sin(a);
		}
	}

	// This frame's beams, camera-relative; reused from frame to frame.
	private static int count;
	private static float[] xs = new float[64];
	private static float[] ys = new float[64];
	private static float[] zs = new float[64];
	private static int[] colours = new int[64];
	private static int[] ids = new int[64];
	/** The ground glow's pulse: world ticks mod 40 plus the partial tick. */
	private static float clock;
	/** The sparkles' clock: world ticks (wrapped, so a float stays precise) plus the partial tick. */
	private static float ticks;

	/** WorldRenderer.fillEntityRenderStates, before vanilla: gathers the beams to draw this frame. */
	public static void collect(Camera camera, Frustum frustum, RenderTickCounter counter) {
		count = 0;
		MinecraftClient mc = MinecraftClient.getInstance();
		if (!Visuals.lootBeams.value || mc.world == null) return;
		float delta = counter.getTickProgress(false);
		clock = Math.floorMod(mc.world.getTime(), 40) + delta;
		ticks = Math.floorMod(mc.world.getTime(), 36000) + delta;
		Vec3d cam = camera.getCameraPos();
		double max = Visuals.lootMaxDistance.get();
		double maxSq = max * max;
		int minTier = Visuals.lootMinTier.get();
		double height = Visuals.lootBeamHeight.get();
		for (Entity entity : mc.world.getEntities()) {
			if (!(entity instanceof ItemEntity item)) continue;
			double x = entity.lastX + (entity.getX() - entity.lastX) * delta;
			double y = entity.lastY + (entity.getY() - entity.lastY) * delta;
			double z = entity.lastZ + (entity.getZ() - entity.lastZ) * delta;
			double dx = x - cam.x, dy = y - cam.y, dz = z - cam.z;
			if (dx * dx + dy * dy + dz * dz > maxSq) continue;
			ItemStack stack = item.getStack();
			if (stack.isEmpty()) continue;
			LootTiers.Tier tier = LootTiers.of(stack);
			if (tier.ordinal() < minTier) continue;
			// the beam's own box, ground halo included, so it stays when only the item is off screen
			if (frustum != null && !frustum.isVisible(new Box(x - DISC_RADIUS, y, z - DISC_RADIUS,
					x + DISC_RADIUS, y + height, z + DISC_RADIUS))) continue;
			if (count == xs.length) {
				int n = count * 2;
				xs = Arrays.copyOf(xs, n);
				ys = Arrays.copyOf(ys, n);
				zs = Arrays.copyOf(zs, n);
				colours = Arrays.copyOf(colours, n);
				ids = Arrays.copyOf(ids, n);
			}
			xs[count] = (float) dx;
			ys[count] = (float) dy;
			zs[count] = (float) dz;
			colours[count] = tier.rgb;
			ids[count] = entity.getId();
			count++;
		}
	}

	/** The late pass of the world render: the scene is finished, its depth buffer bound. */
	public static void draw() {
		if (count == 0 || !Visuals.lootBeams.value) return;
		MinecraftClient mc = MinecraftClient.getInstance();
		VertexConsumerProvider.Immediate immediate = mc.getBufferBuilders().getEntityVertexConsumers();
		// The view rotation sits on RenderSystem's model-view stack for this pass; positions are camera-relative.
		MatrixStack matrices = new MatrixStack();
		MatrixStack.Entry entry = matrices.peek();
		float height = Visuals.lootBeamHeight.get();
		float pulse = 1f + 0.2f * (float) Math.sin(clock * (Math.PI * 2 / 40));
		int discAlpha = Math.min(255, Math.round(DISC_ALPHA * pulse));

		// 1. debugQuads: normal alpha blending, no culling, no depth write.
		RenderLayer translucent = RenderLayers.debugQuads();
		VertexConsumer vc = immediate.getBuffer(translucent);
		for (int i = 0; i < count; i++) {
			int c = colours[i];
			int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
			float x = xs[i], y = ys[i], z = zs[i];
			disc(entry, vc, x, y, z, r, g, b, discAlpha);
			// the core is lighter towards white; grey Common only a little, or it reads as white
			int white = c == LootTiers.Tier.COMMON.rgb ? 10 : 40;
			spike(entry, vc, x, y, z, CORE_BASE, CORE_TOP, height, mix(r, white), mix(g, white), mix(b, white),
				CORE_ALPHA, false);
		}
		immediate.draw(translucent);

		// 2. lightning: a wider glow over the same spike, and the sparkles; additive, so it shines
		// at night and stays faint by day. It culls back faces (both windings) and writes depth,
		// which no longer matters: everything it could hide is already drawn.
		RenderLayer additive = RenderLayers.lightning();
		vc = immediate.getBuffer(additive);
		for (int i = 0; i < count; i++) {
			int c = colours[i];
			int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
			float x = xs[i], y = ys[i], z = zs[i];
			spike(entry, vc, x, y, z, GLOW_BASE, GLOW_TOP, height, r, g, b, GLOW_ALPHA, true);
			sparkles(entry, vc, x, y, z, ids[i], r, g, b);
		}
		immediate.draw(additive);
	}

	private static int mix(int channel, int percentWhite) {
		return channel + (255 - channel) * percentWhite / 100;
	}

	/** The billboard's sideways unit vector for a point at (x, z) from the camera: cross(up, toPoint), flattened. */
	private static float rightX(float x, float z) {
		float len = (float) Math.sqrt(x * x + z * z);
		return len < 1e-4f ? 1f : z / len;
	}

	private static float rightZ(float x, float z) {
		float len = (float) Math.sqrt(x * x + z * z);
		return len < 1e-4f ? 0f : -x / len;
	}

	/**
	 * A camera-facing spike, turning about the vertical only: half-width w0 at the feet narrowing to w1 at
	 * the top, each slice transparent at both edges and full in the middle, fading out on its way up.
	 */
	private static void spike(MatrixStack.Entry e, VertexConsumer vc, float x, float y, float z, float w0, float w1,
			float h, int r, int g, int b, int a, boolean both) {
		float rx = rightX(x, z), rz = rightZ(x, z);
		float yA = 0f;
		float wA = w0;
		int aA = alpha(a, 0f, h);
		// piece 0 is the fade-in at the base, pieces 1..PIECES split the rest evenly
		for (int k = 0; k <= PIECES; k++) {
			float yB = k == 0 ? Math.min(BASE, h) : BASE + (h - BASE) * k / PIECES;
			if (yB <= yA) continue;
			float wB = w0 + (w1 - w0) * (yB / h);
			int aB = alpha(a, yB, h);
			float y0 = y + yA, y1 = y + yB;
			// left half: edge (clear) to centre (full)
			quad(e, vc, x - rx * wA, y0, z - rz * wA, 0, x, y0, z, aA, x, y1, z, aB, x - rx * wB, y1, z - rz * wB, 0,
				r, g, b, both);
			// right half: centre to edge
			quad(e, vc, x, y0, z, aA, x + rx * wA, y0, z + rz * wA, 0, x + rx * wB, y1, z + rz * wB, 0, x, y1, z, aB,
				r, g, b, both);
			yA = yB;
			wA = wB;
			aA = aB;
		}
	}

	/** Tiny squares rising from the base and fading out; where and when comes from the entity id, never a random. */
	private static void sparkles(MatrixStack.Entry e, VertexConsumer vc, float x, float y, float z, int id,
			int r, int g, int b) {
		float rx = rightX(x, z), rz = rightZ(x, z);
		float s = SPARKLE_SIZE / 2;
		for (int k = 0; k < SPARKLES; k++) {
			int seed = id * 31 + k * 7919;
			float t = ticks / SPARKLE_TICKS + (hash(seed) & 0xFFFF) / 65536f;
			int cycle = (int) Math.floor(t);
			float phase = t - cycle;
			// a new spot on every rise
			int h = hash(seed ^ cycle * 0x9E3779B1);
			float angle = (h & 0xFFFF) / 65536f * (float) (Math.PI * 2);
			float dist = ((h >>> 16) & 0xFFFF) / 65536f * SPARKLE_SPREAD;
			float px = x + (float) Math.cos(angle) * dist;
			float pz = z + (float) Math.sin(angle) * dist;
			float py = y + DISC_Y + phase * SPARKLE_RISE;
			int a = Math.round(SPARKLE_ALPHA * Math.min(1f, phase * 6f) * (1f - phase));
			if (a <= 0) continue;
			quad(e, vc, px - rx * s, py - s, pz - rz * s, a, px + rx * s, py - s, pz + rz * s, a,
				px + rx * s, py + s, pz + rz * s, a, px - rx * s, py + s, pz - rz * s, a, r, g, b, true);
		}
	}

	private static int hash(int v) {
		v ^= v >>> 16;
		v *= 0x7FEB352D;
		v ^= v >>> 15;
		v *= 0x846CA68B;
		v ^= v >>> 16;
		return v;
	}

	/** The ground glow: alpha a * (1 - (d/R)^2), in rings so the falloff is smooth. */
	private static void disc(MatrixStack.Entry entry, VertexConsumer vc, float x, float y, float z,
			int r, int g, int b, int a) {
		float dy = y + DISC_Y;
		for (int ring = 0; ring < RINGS; ring++) {
			float f0 = ring / (float) RINGS, f1 = (ring + 1) / (float) RINGS;
			float r0 = f0 * DISC_RADIUS, r1 = f1 * DISC_RADIUS;
			int a0 = Math.round(a * (1 - f0 * f0)), a1 = Math.round(a * (1 - f1 * f1));
			for (int i = 0; i < SEGMENTS; i++) {
				quad(entry, vc, x + COS[i] * r0, dy, z + SIN[i] * r0, a0, x + COS[i] * r1, dy, z + SIN[i] * r1, a1,
					x + COS[i + 1] * r1, dy, z + SIN[i + 1] * r1, a1, x + COS[i + 1] * r0, dy, z + SIN[i + 1] * r0, a0,
					r, g, b, false);
			}
		}
	}

	private static int alpha(int bottom, float y, float h) {
		double fall = Math.pow(1 - Math.min(1f, y / h), FADE);
		double base = 0.6 + 0.4 * Math.min(1f, y / BASE);
		return (int) Math.round(bottom * fall * base);
	}

	/** One quad; with {@code both} also its back, for a layer that culls back faces. */
	private static void quad(MatrixStack.Entry e, VertexConsumer vc,
			float x0, float y0, float z0, int a0, float x1, float y1, float z1, int a1,
			float x2, float y2, float z2, int a2, float x3, float y3, float z3, int a3,
			int r, int g, int b, boolean both) {
		vc.vertex(e, x0, y0, z0).color(r, g, b, a0);
		vc.vertex(e, x1, y1, z1).color(r, g, b, a1);
		vc.vertex(e, x2, y2, z2).color(r, g, b, a2);
		vc.vertex(e, x3, y3, z3).color(r, g, b, a3);
		if (!both) return;
		vc.vertex(e, x3, y3, z3).color(r, g, b, a3);
		vc.vertex(e, x2, y2, z2).color(r, g, b, a2);
		vc.vertex(e, x1, y1, z1).color(r, g, b, a1);
		vc.vertex(e, x0, y0, z0).color(r, g, b, a0);
	}
}
