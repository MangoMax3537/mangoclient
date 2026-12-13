package gg.mangoclient.mangoconfig.lyrics;

import gg.mangoclient.mangoconfig.compat.Mc;
import gg.mangoclient.mangoconfig.Theme;
import gg.mangoclient.mangoconfig.compat.Compat;
import gg.mangoclient.mangoconfig.world.WorldSupport;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.phys.Vec3;

/**
 * The lyrics on the HUD: the Screen placement everywhere, and the fallback
 * for the holograms on Minecraft versions before 1.21.11 (where the hologram
 * position is projected onto the screen instead of drawn in the world).
 */
public final class SkyLyricsRenderer {
	private SkyLyricsRenderer() {
	}

	/** The world camera's vertical FOV this frame, from the getFov hook (zoom included). */
	public static volatile double fov = 70.0;

	public static void captureFov(double value) {
		if (value > 1 && value < 179) fov = value;
	}

	/** From the HUD hook, after Lyrics.tick(). */
	public static void extractRenderState(GuiGraphicsExtractor ctx) {
		Minecraft mc = Minecraft.getInstance();
		if (!Lyrics.enabled.value || mc.player == null) return;
		boolean screen = LyricPlacement.screen();
		// The world pass drew them as holograms this frame: nothing to do here.
		if (!screen && WorldSupport.HOLOGRAMS && System.currentTimeMillis() - WorldSupport.lastHologram < 300) return;

		LyricFrame.Frame frame = LyricFrame.build(Mc.screen(mc) != null);
		if (frame.rows().isEmpty()) return;
		Font font = mc.font;
		int sw = ctx.guiWidth();
		int sh = ctx.guiHeight();

		float cx, cy, scale;
		if (screen) {
			cx = sw / 2f;
			cy = sh * Lyrics.screenY.get() / 100f;
			scale = Lyrics.size.get() / 100f * 1.6f;
		} else {
			// Project the hologram's position through the camera.
			float camYaw = Mc.camera(mc).yRot();
			float camPitch = Mc.camera(mc).xRot();
			Vec3 eye = mc.player.getEyePosition();
			Vec3 rel = LyricPlacement.anchor(eye, eye, camYaw, camPitch).subtract(eye);
			double d = rel.length();
			if (d < 0.5) return;
			Vec3 dir = rel.scale(1 / d);
			Vec3 f = LyricPlacement.direction(camYaw, camPitch);
			Vec3 r = f.cross(new Vec3(0, 1, 0));
			if (r.lengthSqr() < 1.0e-6) r = new Vec3(-1, 0, 0);
			r = r.normalize();
			Vec3 u = r.cross(f).normalize();
			double z = dir.dot(f);
			if (z < 0.05) return;
			double tanHalf = Math.tan(Math.toRadians(fov) / 2.0);
			double ndcX = dir.dot(r) / (z * tanHalf * (sw / (double) sh));
			double ndcY = dir.dot(u) / (z * tanHalf);
			if (Math.abs(ndcX) > 2.5 || Math.abs(ndcY) > 2.5) return;
			cx = (float) ((ndcX + 1) / 2 * sw);
			cy = (float) ((1 - ndcY) / 2 * sh);
			double lineBlocks = LyricPlacement.lineHeight(Lyrics.distance.get());
			double pxPerBlock = (sh / 2.0) / tanHalf / (d * z);
			scale = (float) (lineBlocks * pxPerBlock / font.lineHeight);
		}

		Style style = style();
		float lineH = font.lineHeight * frame.lineSpacing();
		int[] colours = LyricFrame.colours();
		Compat.push(ctx);
		Compat.translate(ctx, cx, cy);
		Compat.scale(ctx, scale * frame.pop(), scale * frame.pop());
		for (LyricFrame.Row row : frame.rows()) {
			int a = Math.round(Math.max(0f, Math.min(1f, row.alpha())) * 255);
			// Old text renderers treat a nearly transparent colour as opaque; skip instead.
			if (a < 6) continue;
			Compat.push(ctx);
			Compat.translate(ctx, row.x() * font.lineHeight, row.y() * lineH);
			Compat.scale(ctx, row.scale(), row.scale());
			Component done = Component.literal(row.done()).setStyle(style);
			Component rest = Component.literal(row.rest()).setStyle(style);
			int wDone = font.width(done);
			int w = wDone + font.width(rest);
			int left = -(row.align() < 0 ? w : row.align() > 0 ? 0 : w / 2);
			int top = -font.lineHeight / 2;
			if (Lyrics.backplate.value) {
				int pa = Math.round(a * Lyrics.backplateOpacity.get() / 100f);
				ctx.fill(left - 4, top - 3, left + w + 4, top + font.lineHeight + 2, (pa << 24) | (Theme.SURFACE_1 & 0xFFFFFF));
			}
			if (Lyrics.glow.value) {
				int g = (Math.max(6, a / 5) << 24) | (colours[1] & 0xFFFFFF);
				for (int[] o : new int[][]{{-1, 0}, {1, 0}, {0, -1}, {0, 1}, {-1, -1}, {1, 1}, {-1, 1}, {1, -1}}) {
					parts(ctx, font, done, rest, left + o[0], top + o[1], g, g, wDone, false);
				}
			}
			if (Lyrics.outline.value) {
				for (int[] o : new int[][]{{-1, 0}, {1, 0}, {0, -1}, {0, 1}}) {
					parts(ctx, font, done, rest, left + o[0], top + o[1], a << 24, a << 24, wDone, false);
				}
			}
			boolean wantShadow = Lyrics.shadow.value && !Lyrics.outline.value;
			if (wantShadow && LyricFonts.isTrueType(Lyrics.font.value())) {
				// Vanilla's shadow is a whole copy one font pixel off - fine for the pixel
				// font, but under thin TrueType strokes it reads as doubled text. A soft,
				// half-pixel shadow instead.
				int soft = (Math.round(a * 0.4f) << 24);
				Compat.push(ctx);
				Compat.translate(ctx, 0.5f, 0.5f);
				parts(ctx, font, done, rest, left, top, soft, soft, wDone, false);
				Compat.pop(ctx);
				wantShadow = false;
			}
			parts(ctx, font, done, rest, left, top, (a << 24) | row.doneRgb(), (a << 24) | row.restRgb(), wDone,
				wantShadow);
			Compat.pop(ctx);
		}
		Compat.pop(ctx);
	}

	private static void parts(GuiGraphicsExtractor ctx, Font font, Component done, Component rest, int x, int y,
			int cDone, int cRest, int wDone, boolean shadow) {
		if (wDone > 0) ctx.text(font, done, x, y, cDone, shadow);
		ctx.text(font, rest, x + wDone, y, cRest, shadow);
	}

	private static Style style() {
		LyricFonts.Font f = LyricFonts.byName(Lyrics.font.value());
		return f.id() == null ? Style.EMPTY : Compat.withFont(Style.EMPTY, f.id());
	}
}
