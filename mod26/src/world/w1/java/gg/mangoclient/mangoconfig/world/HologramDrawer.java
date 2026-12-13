package gg.mangoclient.mangoconfig.world;

import gg.mangoclient.mangoconfig.compat.Mc;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import gg.mangoclient.mangoconfig.Theme;
import gg.mangoclient.mangoconfig.compat.Compat;
import gg.mangoclient.mangoconfig.lyrics.LyricFonts;
import gg.mangoclient.mangoconfig.lyrics.LyricFrame;
import gg.mangoclient.mangoconfig.lyrics.LyricPlacement;
import gg.mangoclient.mangoconfig.lyrics.Lyrics;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.phys.Vec3;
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
	private static MultiBufferSource.BufferSource immediate;

	public static void draw() {
		Minecraft mc = Minecraft.getInstance();
		if (!Lyrics.enabled.value || LyricPlacement.screen() || mc.level == null || mc.player == null) return;
		LyricFrame.Frame frame = LyricFrame.build(Mc.screen(mc) != null);
		WorldSupport.lastHologram = System.currentTimeMillis();
		if (frame.rows().isEmpty()) return;

		Camera camera = Mc.camera(mc);
		Vec3 eye = camera.position();
		Vec3 anchor = LyricPlacement.anchor(eye, mc.player.getEyePosition(), camera.yRot(), camera.xRot());
		Vec3 rel = anchor.subtract(eye);
		double real = Math.max(0.01, rel.length());

		// Stay well inside the fog: draw at most 45% of the view distance away.
		double far = Math.max(12.0, mc.options.getEffectiveRenderDistance() * 16 * 0.45);
		double shown = Math.min(real, far);
		double shrink = shown / real;
		Vec3 at = rel.scale(shrink);

		Font font = mc.font;
		double lineBlocks = LyricPlacement.lineHeight(Lyrics.distance.get()) * shrink;
		float s = (float) (lineBlocks / font.lineHeight) * frame.pop();

		if (immediate == null) immediate = MultiBufferSource.immediate(new ByteBufferBuilder(1 << 16));
		PoseStack matrices = new PoseStack();
		matrices.translate(at.x, at.y, at.z);
		if (Lyrics.billboard.value) {
			matrices.mulPose(camera.rotation());
		} else {
			// Facing where you are, not where you look: turning your head leaves it
			// exactly where it is, like a sign. Same rotation the camera would have if
			// it looked straight at the hologram (Camera uses rotationYXZ(pi - yaw, -pitch, 0)).
			double flat = Math.sqrt(at.x * at.x + at.z * at.z);
			float yaw = flat < 0.75 ? camera.yRot() : (float) Math.toDegrees(Math.atan2(-at.x, at.z));
			float pitch = Lyrics.faceMe.value && real > 0.75 ? (float) Math.toDegrees(Math.asin(-at.y / (real * shrink))) : 0f;
			matrices.mulPose(new Quaternionf().rotationYXZ((float) Math.PI - (float) Math.toRadians(yaw),
				-(float) Math.toRadians(pitch), 0f));
		}
		matrices.scale(s, -s, s);

		Style style = style();
		Font.DisplayMode layer = Lyrics.behindBlocks.value
			? Font.DisplayMode.NORMAL : Font.DisplayMode.SEE_THROUGH;
		float lineH = font.lineHeight * frame.lineSpacing();
		int[] colours = LyricFrame.colours();

		for (LyricFrame.Row row : frame.rows()) {
			int a = Math.round(Math.max(0f, Math.min(1f, row.alpha())) * 255);
			if (a < 8) continue;
			matrices.pushPose();
			matrices.translate(row.x() * font.lineHeight, row.y() * lineH, 0);
			matrices.scale(row.scale(), row.scale(), row.scale());
			Matrix4f m = matrices.last().pose();

			Component done = Component.literal(row.done()).setStyle(style);
			Component rest = Component.literal(row.rest()).setStyle(style);
			int wDone = font.width(done);
			int w = wDone + font.width(rest);
			float x = -(row.align() < 0 ? w : row.align() > 0 ? 0 : w / 2f);
			float y = -font.lineHeight / 2f;
			int bg = Lyrics.backplate.value
				? (Math.round(a * Lyrics.backplateOpacity.get() / 100f) << 24) | (Theme.SURFACE_1 & 0xFFFFFF) : 0;
			int cDone = (a << 24) | (row.doneRgb() & 0xFFFFFF);
			int cRest = (a << 24) | (row.restRgb() & 0xFFFFFF);

			// The plate first, under the whole line, with invisible text on it.
			if (bg != 0) font.drawInBatch(Component.literal(row.text()).setStyle(style), x, y, 0, false, m, immediate, layer, bg, FULL_BRIGHT);
			if (Lyrics.outline.value || Lyrics.glow.value) {
				int edge = Lyrics.outline.value ? (a << 24) : ((a / 2) << 24) | (colours[1] & 0xFFFFFF);
				if (wDone > 0) font.drawInBatch8xOutline(done.getVisualOrderText(), x, y, cDone, edge, m, immediate, FULL_BRIGHT);
				font.drawInBatch8xOutline(rest.getVisualOrderText(), x + wDone, y, cRest, edge, m, immediate, FULL_BRIGHT);
			} else {
				Font.DisplayMode front = layer;
				if (Lyrics.shadow.value) {
					// Our own shadow for every font: vanilla's is a full copy one font pixel
					// off, which under thin TrueType strokes (and blown up to hologram size)
					// reads as doubled text. Pixel font: a classic one-pixel drop; TrueType:
					// a soft half-pixel one. The text itself is then pulled towards the
					// camera so the two never z-fight.
					boolean ttf = LyricFonts.isTrueType(Lyrics.font.value());
					float off = ttf ? 0.5f : 1f;
					int sh = (Math.round(a * (ttf ? 0.4f : 0.75f)) << 24);
					if (wDone > 0) font.drawInBatch(done, x + off, y + off, sh, false, m, immediate, layer, 0, FULL_BRIGHT);
					font.drawInBatch(rest, x + wDone + off, y + off, sh, false, m, immediate, layer, 0, FULL_BRIGHT);
					if (layer == Font.DisplayMode.NORMAL) front = Font.DisplayMode.POLYGON_OFFSET;
				}
				if (wDone > 0) font.drawInBatch(done, x, y, cDone, false, m, immediate, front, 0, FULL_BRIGHT);
				font.drawInBatch(rest, x + wDone, y, cRest, false, m, immediate, front, 0, FULL_BRIGHT);
			}
			matrices.popPose();
		}
		immediate.endBatch();
	}

	private static Style style() {
		LyricFonts.Font f = LyricFonts.byName(Lyrics.font.value());
		return f.id() == null ? Style.EMPTY : Compat.withFont(Style.EMPTY, f.id());
	}
}
