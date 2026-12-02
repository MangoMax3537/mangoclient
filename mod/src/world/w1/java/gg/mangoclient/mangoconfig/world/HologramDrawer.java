package gg.mangoclient.mangoconfig.world;

import gg.mangoclient.mangoconfig.Theme;
import gg.mangoclient.mangoconfig.compat.Compat;
import gg.mangoclient.mangoconfig.lyrics.LyricFonts;
import gg.mangoclient.mangoconfig.lyrics.LyricFrame;
import gg.mangoclient.mangoconfig.lyrics.LyricPlacement;
import gg.mangoclient.mangoconfig.lyrics.Lyrics;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/**
 * Sky Lyrics as holograms: real text in the world, drawn with the same text
 * renderer as nametags, so it has perspective and parallax, hides behind
 * terrain (or shows through it, if you like) and always turns to face you.
 *
 * Far-away holograms are drawn nearer and smaller by the same factor - they
 * look identical, but stay inside the fog so the far terrain does not swallow
 * them.
 */
public final class HologramDrawer {
	private HologramDrawer() {
	}

	private static final int FULL_BRIGHT = 0xF000F0;
	private static VertexConsumerProvider.Immediate immediate;

	public static void draw() {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (!Lyrics.enabled.value || LyricPlacement.screen() || mc.world == null || mc.player == null) return;
		LyricFrame.Frame frame = LyricFrame.build(mc.currentScreen != null);
		WorldSupport.lastHologram = System.currentTimeMillis();
		if (frame.rows().isEmpty()) return;

		Camera camera = mc.gameRenderer.getCamera();
		Vec3d eye = camera.getCameraPos();
		Vec3d anchor = LyricPlacement.anchor(eye, mc.player.getEyePos(), camera.getYaw(), camera.getPitch());
		Vec3d rel = anchor.subtract(eye);
		double real = Math.max(0.01, rel.length());

		// Stay well inside the fog: draw at most 45% of the view distance away.
		double far = Math.max(12.0, mc.options.getClampedViewDistance() * 16 * 0.45);
		double shown = Math.min(real, far);
		double shrink = shown / real;
		Vec3d at = rel.multiply(shrink);

		TextRenderer font = mc.textRenderer;
		double lineBlocks = LyricPlacement.lineHeight(Lyrics.distance.get()) * shrink;
		float s = (float) (lineBlocks / font.fontHeight) * frame.pop();

		if (immediate == null) immediate = VertexConsumerProvider.immediate(new BufferAllocator(1 << 16));
		MatrixStack matrices = new MatrixStack();
		matrices.translate(at.x, at.y, at.z);
		if (Lyrics.billboard.value) {
			matrices.multiply(camera.getRotation());
		} else {
			// Facing where you are, not where you look: turning your head leaves it
			// exactly where it is, like a sign. Same rotation the camera would have if
			// it looked straight at the hologram (Camera uses rotationYXZ(pi - yaw, -pitch, 0)).
			double flat = Math.sqrt(at.x * at.x + at.z * at.z);
			float yaw = flat < 0.75 ? camera.getYaw() : (float) Math.toDegrees(Math.atan2(-at.x, at.z));
			float pitch = Lyrics.faceMe.value && real > 0.75 ? (float) Math.toDegrees(Math.asin(-at.y / (real * shrink))) : 0f;
			matrices.multiply(new Quaternionf().rotationYXZ((float) Math.PI - (float) Math.toRadians(yaw),
				-(float) Math.toRadians(pitch), 0f));
		}
		matrices.scale(s, -s, s);

		Style style = style();
		TextRenderer.TextLayerType layer = Lyrics.behindBlocks.value
			? TextRenderer.TextLayerType.NORMAL : TextRenderer.TextLayerType.SEE_THROUGH;
		float lineH = font.fontHeight * frame.lineSpacing();
		int[] colours = LyricFrame.colours();

		for (LyricFrame.Row row : frame.rows()) {
			int a = Math.round(Math.max(0f, Math.min(1f, row.alpha())) * 255);
			if (a < 8) continue;
			matrices.push();
			matrices.translate(row.x() * font.fontHeight, row.y() * lineH, 0);
			matrices.scale(row.scale(), row.scale(), row.scale());
			Matrix4f m = matrices.peek().getPositionMatrix();

			Text done = Text.literal(row.done()).setStyle(style);
			Text rest = Text.literal(row.rest()).setStyle(style);
			int wDone = font.getWidth(done);
			int w = wDone + font.getWidth(rest);
			float x = -(row.align() < 0 ? w : row.align() > 0 ? 0 : w / 2f);
			float y = -font.fontHeight / 2f;
			int bg = Lyrics.backplate.value
				? (Math.round(a * Lyrics.backplateOpacity.get() / 100f) << 24) | (Theme.SURFACE_1 & 0xFFFFFF) : 0;
			int cDone = (a << 24) | (row.doneRgb() & 0xFFFFFF);
			int cRest = (a << 24) | (row.restRgb() & 0xFFFFFF);

			// The plate first, under the whole line, with invisible text on it.
			if (bg != 0) font.draw(Text.literal(row.text()).setStyle(style), x, y, 0, false, m, immediate, layer, bg, FULL_BRIGHT);
			if (Lyrics.outline.value || Lyrics.glow.value) {
				int edge = Lyrics.outline.value ? (a << 24) : ((a / 2) << 24) | (colours[1] & 0xFFFFFF);
				if (wDone > 0) font.drawWithOutline(done.asOrderedText(), x, y, cDone, edge, m, immediate, FULL_BRIGHT);
				font.drawWithOutline(rest.asOrderedText(), x + wDone, y, cRest, edge, m, immediate, FULL_BRIGHT);
			} else {
				TextRenderer.TextLayerType front = layer;
				if (Lyrics.shadow.value) {
					// Our own shadow for every font: vanilla's is a full copy one font pixel
					// off, which under thin TrueType strokes (and blown up to hologram size)
					// reads as doubled text. Pixel font: a classic one-pixel drop; TrueType:
					// a soft half-pixel one. The text itself is then pulled towards the
					// camera so the two never z-fight.
					boolean ttf = LyricFonts.isTrueType(Lyrics.font.value());
					float off = ttf ? 0.5f : 1f;
					int sh = (Math.round(a * (ttf ? 0.4f : 0.75f)) << 24);
					if (wDone > 0) font.draw(done, x + off, y + off, sh, false, m, immediate, layer, 0, FULL_BRIGHT);
					font.draw(rest, x + wDone + off, y + off, sh, false, m, immediate, layer, 0, FULL_BRIGHT);
					if (layer == TextRenderer.TextLayerType.NORMAL) front = TextRenderer.TextLayerType.POLYGON_OFFSET;
				}
				if (wDone > 0) font.draw(done, x, y, cDone, false, m, immediate, front, 0, FULL_BRIGHT);
				font.draw(rest, x + wDone, y, cRest, false, m, immediate, front, 0, FULL_BRIGHT);
			}
			matrices.pop();
		}
		immediate.draw();
	}

	private static Style style() {
		LyricFonts.Font f = LyricFonts.byName(Lyrics.font.value());
		return f.id() == null ? Style.EMPTY : Compat.withFont(Style.EMPTY, f.id());
	}
}
