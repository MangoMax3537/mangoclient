package gg.mangoclient.mangoconfig.modules;

import gg.mangoclient.mangoconfig.HudModule;
import gg.mangoclient.mangoconfig.Option;
import gg.mangoclient.mangoconfig.Theme;
import gg.mangoclient.mangoconfig.lyrics.Lyrics;
import gg.mangoclient.mangoconfig.lyrics.Track;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

/**
 * What is playing on Spotify: title, artist and a progress bar with the
 * times, like the little player in the corner of the lyric videos.
 */
public class NowPlayingModule extends HudModule {
	private static final int W = 150;

	private final Option.Colour barColour = new Option.Colour("barColour", "Bar colour", Theme.BRAND);
	private final Option.Bool artist = new Option.Bool("artist", "Artist", true);
	private final Option.Bool times = new Option.Bool("times", "Times", true);

	public NowPlayingModule() {
		super("nowplaying", "Now Playing", "The song on Spotify with a progress bar.", false, 0.01f, 0.01f);
		options.add(barColour);
		options.add(artist);
		options.add(times);
	}

	@Override
	public int width(MinecraftClient mc, TextRenderer font) {
		return W;
	}

	@Override
	public int height(MinecraftClient mc, TextRenderer font) {
		return font.fontHeight * (artist.value ? 2 : 1) + 2 + 3 + (times.value ? font.fontHeight + 1 : 0);
	}

	@Override
	public boolean visible(MinecraftClient mc) {
		return Lyrics.currentTrack() != null;
	}

	@Override
	public void render(DrawContext ctx, MinecraftClient mc, TextRenderer font, boolean preview) {
		Track t = Lyrics.currentTrack();
		String title, by;
		long pos, len;
		if (t == null) {
			if (!preview) return;
			title = "Song title";
			by = "Artist";
			pos = 42_000;
			len = 172_000;
		} else {
			title = t.title();
			by = t.artist();
			pos = t.positionNow();
			len = t.durationMs();
		}
		int y = 0;
		ctx.drawText(font, "♪", 0, y, barColour.value, shadow.value);
		int tx = font.getWidth("♪ ");
		text(ctx, font, trim(font, title, W - tx), tx, y);
		y += font.fontHeight;
		if (artist.value) {
			ctx.drawText(font, trim(font, by, W - tx), tx, y, Theme.withAlpha(colour.value, 170), shadow.value);
			y += font.fontHeight;
		}
		y += 2;
		float f = len > 0 ? Math.max(0f, Math.min(1f, pos / (float) len)) : 0f;
		ctx.fill(0, y, W, y + 3, 0x50FFFFFF);
		ctx.fill(0, y, Math.round(W * f), y + 3, barColour.value | 0xFF000000);
		y += 4;
		if (times.value) {
			String a = clock(pos), b = len > 0 ? clock(len) : "--:--";
			ctx.drawText(font, a, 0, y, Theme.withAlpha(colour.value, 170), shadow.value);
			ctx.drawText(font, b, W - font.getWidth(b), y, Theme.withAlpha(colour.value, 170), shadow.value);
		}
	}

	private static String clock(long ms) {
		long s = Math.max(0, ms / 1000);
		return (s / 60) + ":" + String.format("%02d", s % 60);
	}

	private static String trim(TextRenderer font, String s, int max) {
		if (s == null) return "";
		if (font.getWidth(s) <= max) return s;
		String dots = "...";
		while (!s.isEmpty() && font.getWidth(s + dots) > max) s = s.substring(0, s.length() - 1);
		return s + dots;
	}
}
