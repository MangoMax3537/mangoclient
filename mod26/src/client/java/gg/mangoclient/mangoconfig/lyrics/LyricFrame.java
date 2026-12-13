package gg.mangoclient.mangoconfig.lyrics;

import gg.mangoclient.mangoconfig.compat.Compat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * What the lyrics look like this frame, independent of where they are drawn:
 * which lines, split into sung and unsung parts, with their colours, size,
 * opacity and offset. The 3D hologram and the HUD fallback both draw from
 * this, so they always agree.
 */
public final class LyricFrame {
	private LyricFrame() {
	}

	/**
	 * One line to draw.
	 *
	 * @param x     sideways offset, in line heights (Left and right layout)
	 * @param align -1 the line ends at x, 0 it is centred on x, 1 it starts at x
	 * @param y     offset from the sung line, in line heights (negative is above)
	 * @param scale relative to the sung line
	 * @param alpha 0..1, presence and animation included
	 */
	public record Row(String done, String rest, float x, int align, float y, float scale, int doneRgb, int restRgb,
			float alpha, boolean title) {
		public String text() {
			return done + rest;
		}
	}

	public record Frame(List<Row> rows, float lineSpacing, float pop, float presence, Track track) {
	}

	private static long lastFrame;
	private static int lastIndex = Integer.MIN_VALUE;
	private static long lineChangedAt;
	private static float presence;
	private static long builtAt = -1;
	private static Frame cached;

	static void onNewSong() {
		lastIndex = Integer.MIN_VALUE;
	}

	/** The frame for now; computed once per millisecond however many paths ask. */
	public static Frame build(boolean inMenu) {
		long now = System.currentTimeMillis();
		if (now == builtAt && cached != null) return cached;
		builtAt = now;
		cached = compute(now, inMenu);
		return cached;
	}

	private static Frame compute(long now, boolean inMenu) {
		float dt = lastFrame == 0 ? 0f : Math.min(0.1f, (now - lastFrame) / 1000f);
		lastFrame = now;

		Track track = Lyrics.track;
		Lyric lyric = Lyrics.lyric;
		boolean show = Lyrics.enabled.value && track != null
			&& !(Lyrics.hideWithChat.value && inMenu)
			&& !(Lyrics.hideWhenPaused.value && !track.playing())
			&& (!lyric.isEmpty() || Lyrics.songTitle.value);
		presence += ((show ? 1f : 0f) - presence) * Math.min(1f, dt * 6f);
		if (presence < 0.01f || track == null) {
			if (!show) presence = 0f;
			return new Frame(List.of(), 0, 1, 0, track);
		}

		long pos = track.positionNow() + Lyrics.offset.get();
		int index = lyric.indexAt(pos);
		if (index != lastIndex) {
			lastIndex = index;
			lineChangedAt = now;
			LyricPlacement.onNewLine();
		}

		int[] col = colours();
		float spacing = 1f + Lyrics.lineSpacing.get() / 100f;
		float anim = Math.min(1f, (now - lineChangedAt) / 280f);
		float eased = 1f - (float) Math.pow(1f - anim, 3);
		String animation = Lyrics.animation.value();
		float pop = Lyrics.bounce.value && anim < 1f ? 1f + 0.08f * (float) Math.sin(anim * Math.PI) : 1f;
		float slide = animation.equals("Slide up") ? (1f - eased) : 0f;
		float alpha = presence;

		List<Row> rows = new ArrayList<>();
		if (lyric.isEmpty()) {
			if (Lyrics.songTitle.value) {
				rows.add(new Row("", up("♪ " + track.display()), 0, 0, slide, 1f, col[0], col[0], alpha * 0.9f, true));
			}
			return new Frame(rows, spacing, pop, presence, track);
		}

		if (Lyrics.layout.is("Scattered words")) {
			scattered(rows, lyric, index, pos, now, track.durationMs(), col, alpha);
			return new Frame(rows, spacing, pop, presence, track);
		}

		boolean sides = Lyrics.layout.is("Left & right");
		if (Lyrics.songTitle.value) {
			rows.add(new Row("", up(track.display()), 0, 0, -(Lyrics.linesBefore.get() + 1.4f) + slide, 0.6f,
				col[0], col[0], alpha * 0.55f, true));
		}
		for (int k = -Lyrics.linesBefore.get(); k <= Lyrics.linesAfter.get(); k++) {
			int i = index + k;
			if (i < 0 || i >= lyric.lines.size()) continue;
			String text = lyric.lines.get(i).text();
			if (text.isEmpty()) {
				if (!Lyrics.breakNotes.value) continue;
				text = "♪ ♪ ♪";
			}
			text = up(text);
			// Left & right: lines take turns on either side of a gap (around you in F5,
			// or around a friend), each hugging the gap.
			float x = 0;
			int align = 0;
			if (sides) {
				int side = (i & 1) == 0 ? -1 : 1;
				x = side * Lyrics.sideGap.get() / 20f;
				align = side;
			}
			if (k == 0) {
				float a = alpha;
				float s = 1f;
				String shown = text;
				switch (animation) {
					case "Fade" -> a *= 0.25f + 0.75f * eased;
					case "Pop" -> s = 0.75f + 0.25f * backOut(anim);
					case "Typewriter" -> shown = text.substring(0,
						Math.max(1, Math.round(text.length() * Math.min(1f, (now - lineChangedAt) / 600f))));
					default -> {
					}
				}
				float p = karaokeProgress(lyric, i, pos, track.durationMs(), shown);
				int split = Math.max(0, Math.min(shown.length(), Math.round(shown.length() * p)));
				rows.add(new Row(shown.substring(0, split), shown.substring(split), x, align, slide, s, col[1], col[0], a, false));
			} else {
				int c = k < 0 && Lyrics.karaoke.value ? col[1] : col[0];
				rows.add(new Row("", text, x, align, k + slide, Lyrics.otherScale.get() / 100f, c, c,
					alpha * Lyrics.otherOpacity.get() / 100f, false));
			}
		}
		return new Frame(rows, spacing, pop, presence, track);
	}

	/**
	 * Scattered words: the sung line word by word, each popping in where it is
	 * sung, at its own slightly-off height - the look of the lyric videos. The
	 * line before fades away in place as the next one starts.
	 */
	private static void scattered(List<Row> rows, Lyric lyric, int index, long pos, long now, long duration,
			int[] col, float alpha) {
		float fadeOld = 1f - Math.min(1f, (now - lineChangedAt) / 450f);
		if (fadeOld > 0f && index > 0) words(rows, lyric, index - 1, Long.MAX_VALUE, duration, col, alpha * fadeOld, 0.35f);
		if (index >= 0) words(rows, lyric, index, pos, duration, col, alpha, 0f);
	}

	private static void words(List<Row> rows, Lyric lyric, int i, long pos, long duration, int[] col, float alpha,
			float rise) {
		String text = up(lyric.lines.get(i).text());
		if (text.isEmpty()) {
			if (Lyrics.breakNotes.value) rows.add(new Row("", "\u266a", 0, 0, -rise, 1f, col[1], col[1], alpha, false));
			return;
		}
		net.minecraft.client.gui.Font font = net.minecraft.client.Minecraft.getInstance().font;
		net.minecraft.network.chat.Style style = style();
		String[] w = text.split(" ");
		int[] width = new int[w.length];
		int space = font.width(net.minecraft.network.chat.Component.literal(" ").setStyle(style));
		for (int k = 0; k < w.length; k++) width[k] = font.width(net.minecraft.network.chat.Component.literal(w[k]).setStyle(style));

		// Flow into rows of at most ~22 characters' width, then centre each row.
		int maxRow = font.width("MMMMMMMMMMMMMMMMMMMMMM") * 2 / 3;
		List<int[]> lines = new ArrayList<>(); // {from, to, width}
		int from = 0, cur = 0;
		for (int k = 0; k < w.length; k++) {
			int add = (k > from ? space : 0) + width[k];
			if (k > from && cur + add > maxRow) {
				lines.add(new int[]{from, k, cur});
				from = k;
				cur = width[k];
			} else {
				cur += add;
			}
		}
		lines.add(new int[]{from, w.length, cur});

		long start = lyric.lines.get(i).startMs();
		long end = lyric.endOf(i, duration > 0 ? duration : start + 5000);
		long span = Math.max(300, Math.min(end - start, Math.max(1200, text.length() * 85L)));
		float h = font.lineHeight;
		float rowsTop = -(lines.size() - 1) / 2f;
		for (int r = 0; r < lines.size(); r++) {
			int[] l = lines.get(r);
			float x = -l[2] / 2f;
			for (int k = l[0]; k < l[1]; k++) {
				long at = start + span * k / w.length;
				long age = pos - at;
				if (age >= 0) {
					// A stable wobble per word, so nothing jumps around frame to frame.
					int hash = (i * 31 + k) * 0x9E3779B1;
					float jy = (((hash >>> 8) & 0xFF) / 255f - 0.5f) * 0.55f;
					float t = Math.min(1f, age / 220f);
					float s = 0.6f + 0.4f * backOut(t);
					float a = alpha * Math.min(1f, age / 120f);
					rows.add(new Row(w[k], "", (x + width[k] / 2f) / h, 0, rowsTop + r + jy - rise, s, col[1], col[1], a, false));
				}
				x += width[k] + space;
			}
		}
	}

	private static net.minecraft.network.chat.Style style() {
		LyricFonts.Font f = LyricFonts.byName(Lyrics.font.value());
		return f.id() == null ? net.minecraft.network.chat.Style.EMPTY
			: gg.mangoclient.mangoconfig.compat.Compat.withFont(net.minecraft.network.chat.Style.EMPTY, f.id());
	}

	private static String up(String s) {
		return Lyrics.uppercase.value ? s.toUpperCase(Locale.ROOT) : s;
	}

	/** How much of the line has been sung, 0..1, by the chosen highlight. */
	private static float karaokeProgress(Lyric lyric, int i, long pos, long duration, String text) {
		if (!Lyrics.karaoke.value) return 0f;
		long start = lyric.lines.get(i).startMs();
		long end = lyric.endOf(i, duration > 0 ? duration : start + 5000);
		// Singers rarely stretch a line over the whole gap before the next:
		// sweep at about speaking pace, but never slower than the gap allows.
		long span = Math.max(300, Math.min(end - start, Math.max(1200, text.length() * 85L)));
		float p = Math.max(0f, Math.min(1f, (pos - start) / (float) span));
		return switch (Lyrics.karaokeMode.value()) {
			case "Whole line" -> 1f;
			case "Word by word" -> {
				String[] words = text.split(" ");
				int done = Math.min(words.length, (int) Math.ceil(p * words.length));
				int chars = 0;
				for (int w = 0; w < done; w++) chars += words[w].length() + (w + 1 < words.length ? 1 : 0);
				yield text.isEmpty() ? 1f : chars / (float) text.length();
			}
			default -> p;
		};
	}

	/** Text and highlight colour, RGB. */
	public static int[] colours() {
		return switch (Lyrics.theme.value()) {
			case "Album art" -> new int[]{0xFFFFFF, AlbumColour.get() & 0xFFFFFF};
			case "Spotify" -> new int[]{0xFFFFFF, 0x1ED760};
			case "Sunset" -> new int[]{0xFFE3C2, 0xFF6A3D};
			case "Ocean" -> new int[]{0xD6F4FF, 0x2FB8FF};
			case "Neon" -> new int[]{0xF0D8FF, 0xFF2BD6};
			case "Candy" -> new int[]{0xFFE0F0, 0x7DF9FF};
			case "Mono" -> new int[]{0x8A8A8A, 0xFFFFFF};
			case "Pink" -> new int[]{0xFFD6F0, 0xFF8AD8};
			case "Rainbow" -> new int[]{0xFFFFFF, SkyBox.hsv((System.currentTimeMillis() % 8000L) / 8000f, 0.7f, 1f)};
			default -> new int[]{Lyrics.textColour.value & 0xFFFFFF, Lyrics.highlightColour.value & 0xFFFFFF};
		};
	}

	private static float backOut(float t) {
		float c1 = 1.70158f, c3 = c1 + 1f;
		return 1f + c3 * (float) Math.pow(t - 1, 3) + c1 * (float) Math.pow(t - 1, 2);
	}
}
