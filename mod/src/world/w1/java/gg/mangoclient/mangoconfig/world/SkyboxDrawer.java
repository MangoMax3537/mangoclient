package gg.mangoclient.mangoconfig.world;

import gg.mangoclient.mangoconfig.lyrics.SkyBox;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;

/**
 * Draws the skybox: six faces of a small cube around the camera, textured
 * from one 3 x 2 sheet. It is drawn while the sky pass runs, with no depth
 * test or depth write, so everything the world draws afterwards covers it -
 * which is exactly how vanilla's own sky works.
 *
 * Vanilla's see-through text layer does the drawing: textured, coloured,
 * blended, and fully lit at the light level passed - no shader of our own.
 */
public final class SkyboxDrawer {
	private SkyboxDrawer() {
	}

	/** Half the cube's edge, in blocks: small, so the fog never reaches it. */
	private static final float R = 4f;
	private static final int FULL_BRIGHT = 0xF000F0;

	/**
	 * Per face: centre, right and up (as seen from inside), then the face's
	 * column and row in the sheet. Matches tools/gen-skies.py.
	 */
	private static final float[][] FACES = {
		{0, -1, 0, 1, 0, 0, 0, 0, -1, 0, 0},  // down
		{0, 1, 0, 1, 0, 0, 0, 0, -1, 1, 0},   // up
		{0, 0, -1, 1, 0, 0, 0, 1, 0, 2, 0},   // north
		{0, 0, 1, -1, 0, 0, 0, 1, 0, 0, 1},   // south
		{-1, 0, 0, 0, 0, -1, 0, 1, 0, 1, 1},  // west
		{1, 0, 0, 0, 0, 1, 0, 1, 0, 2, 1},    // east
	};

	private static VertexConsumerProvider.Immediate immediate;

	/** From the sky pass, right after vanilla's sky dome, with that dome's colour. */
	public static void draw(int vanillaSky) {
		SkyBox.observeVanillaSky(vanillaSky);
		float alpha = SkyBox.alpha();
		if (alpha < 0.11f) return; // the text shader drops anything fainter
		SkyBox.Sky sky = SkyBox.current();
		if (sky == null) return;
		if (immediate == null) immediate = VertexConsumerProvider.immediate(new BufferAllocator(4096));

		RenderLayer layer = RenderLayers.textSeeThrough(sky.texture());
		VertexConsumer vc = immediate.getBuffer(layer);
		MatrixStack matrices = new MatrixStack();
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(SkyBox.yaw()));
		Matrix4f m = matrices.peek().getPositionMatrix();
		int colour = (Math.round(alpha * 255) << 24) | SkyBox.tint();

		// Half a texel in from each face's edge, so neighbouring faces never bleed in.
		float inU = 0.5f / 1152f, inV = 0.5f / 768f;
		for (float[] f : FACES) {
			float u0 = f[9] / 3f + inU, u1 = (f[9] + 1) / 3f - inU;
			float v0 = f[10] / 2f + inV, v1 = (f[10] + 1) / 2f - inV;
			// Corners: top-left, bottom-left, bottom-right, top-right - counter-
			// clockwise as seen from the camera in the middle.
			corner(vc, m, f, -1, 1, u0, v0, colour);
			corner(vc, m, f, -1, -1, u0, v1, colour);
			corner(vc, m, f, 1, -1, u1, v1, colour);
			corner(vc, m, f, 1, 1, u1, v0, colour);
		}
		immediate.draw();
	}

	private static void corner(VertexConsumer vc, Matrix4f m, float[] f, int sr, int su, float u, float v, int colour) {
		float x = (f[0] + sr * f[3] + su * f[6]) * R;
		float y = (f[1] + sr * f[4] + su * f[7]) * R;
		float z = (f[2] + sr * f[5] + su * f[8]) * R;
		vc.vertex(m, x, y, z).color(colour).texture(u, v).light(FULL_BRIGHT);
	}
}
