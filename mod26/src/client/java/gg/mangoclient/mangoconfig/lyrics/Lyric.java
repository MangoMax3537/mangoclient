package gg.mangoclient.mangoconfig.lyrics;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The lyrics of one song: lines with the time they start at, in order.
 *
 * Kept free of anything Minecraft so it can be reasoned about (and tested) on
 * its own; the renderer only asks it which line is current.
 */
public final class Lyric {
	/** One line. An empty {@link #text} is an instrumental break. */
	public record Line(long startMs, String text) {
	}

	/** Nothing to show: no lyrics found, still loading, or an instrumental. */
	public static final Lyric NONE = new Lyric(List.of(), false, false);

	public final List<Line> lines;
	/** True when the times come from the source; false when spread out by us. */
	public final boolean synced;
	/** The source says the track has no vocals at all. */
	public final boolean instrumental;

	public Lyric(List<Line> lines, boolean synced, boolean instrumental) {
		this.lines = Collections.unmodifiableList(lines);
		this.synced = synced;
		this.instrumental = instrumental;
	}

	public boolean isEmpty() {
		return lines.isEmpty();
	}

	/** The line playing at this point of the song; -1 before the first one starts. */
	public int indexAt(long positionMs) {
		int lo = 0;
		int hi = lines.size() - 1;
		int found = -1;
		while (lo <= hi) {
			int mid = (lo + hi) >>> 1;
			if (lines.get(mid).startMs <= positionMs) {
				found = mid;
				lo = mid + 1;
			} else {
				hi = mid - 1;
			}
		}
		return found;
	}

	/** When the line after {@code index} starts, or {@code fallback} for the last one. */
	public long endOf(int index, long fallback) {
		if (index + 1 < lines.size()) return lines.get(index + 1).startMs;
		return fallback;
	}

	// --- LRC -----------------------------------------------------------------

	private static final Pattern TIME = Pattern.compile("\\[(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,3}))?]");
	private static final Pattern OFFSET = Pattern.compile("^\\[offset:\\s*([+-]?\\d+)\\s*]", Pattern.CASE_INSENSITIVE);
	/** Word timings of "enhanced" LRC, which we do not use per word. */
	private static final Pattern WORD_TIME = Pattern.compile("<\\d{1,3}:\\d{1,2}(?:[.:]\\d{1,3})?>");

	/**
	 * Reads LRC: one or more [mm:ss.xx] stamps followed by the line. Metadata
	 * tags ([ar:], [ti:], ...) are skipped, [offset:] is honoured, and lines
	 * that share stamps (a repeated chorus written once) are expanded.
	 */
	public static Lyric parseLrc(String lrc) {
		if (lrc == null || lrc.isBlank()) return NONE;
		long offset = 0;
		List<Line> out = new ArrayList<>();
		for (String raw : lrc.split("\\r?\\n")) {
			String line = raw.strip();
			if (line.isEmpty()) continue;
			Matcher off = OFFSET.matcher(line);
			if (off.find()) {
				try {
					offset = Long.parseLong(off.group(1));
				} catch (NumberFormatException ignored) {
				}
				continue;
			}
			Matcher m = TIME.matcher(line);
			List<Long> stamps = new ArrayList<>();
			int end = 0;
			while (m.find() && m.start() == end) {
				long min = Long.parseLong(m.group(1));
				long sec = Long.parseLong(m.group(2));
				long frac = 0;
				String f = m.group(3);
				if (f != null) {
					// ".5" is half a second, ".05" five hundredths, ".005" a millisecond.
					frac = Long.parseLong(f);
					if (f.length() == 1) frac *= 100;
					else if (f.length() == 2) frac *= 10;
				}
				stamps.add(min * 60_000 + sec * 1000 + frac);
				end = m.end();
			}
			if (stamps.isEmpty()) continue;
			String text = WORD_TIME.matcher(line.substring(end)).replaceAll("").strip();
			for (long t : stamps) out.add(new Line(t, text));
		}
		if (out.isEmpty()) return NONE;
		// A positive LRC offset means the lyrics come earlier.
		final long shift = -offset;
		List<Line> shifted = new ArrayList<>(out.size());
		for (Line l : out) shifted.add(new Line(Math.max(0, l.startMs + shift), l.text));
		shifted.sort((a, b) -> Long.compare(a.startMs, b.startMs));
		return new Lyric(shifted, true, false);
	}

	/**
	 * Plain lyrics spread evenly over the song, for when no synced version
	 * exists. Wrong on every line, but better than nothing for a sing-along.
	 */
	public static Lyric spread(String plain, long durationMs) {
		if (plain == null || plain.isBlank() || durationMs <= 0) return NONE;
		List<String> texts = new ArrayList<>();
		for (String raw : plain.split("\\r?\\n")) {
			String t = raw.strip();
			if (!t.isEmpty()) texts.add(t);
		}
		if (texts.isEmpty()) return NONE;
		long start = Math.round(durationMs * 0.06);
		long span = Math.round(durationMs * 0.90) - start;
		List<Line> out = new ArrayList<>(texts.size());
		for (int i = 0; i < texts.size(); i++) {
			out.add(new Line(start + span * i / texts.size(), texts.get(i)));
		}
		return new Lyric(out, false, false);
	}

	/** A key that ignores case and spacing, for caching per song. */
	public static String key(String artist, String title) {
		return (artist + "\u0000" + title).toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").strip();
	}
}
