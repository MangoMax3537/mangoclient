package gg.mangoclient.mangoconfig.lyrics;

/**
 * What is playing, as last reported by a {@link MusicSource}.
 *
 * The position is a sample: {@link #positionMs} was true at
 * {@link #sampledAtMs} (our own clock), and moves on by itself while
 * {@link #playing}. Asking for {@link #positionNow()} every frame is what
 * keeps the lyrics smooth between two reports a second apart.
 *
 * @param id        stable per song where the source has one, otherwise artist and title
 * @param artUrl    album cover, or null when the source does not give one
 */
public record Track(String id, String title, String artist, String album, long durationMs,
		long positionMs, long sampledAtMs, boolean playing, String artUrl, String app) {

	public long positionNow() {
		if (!playing) return positionMs;
		long p = positionMs + (System.currentTimeMillis() - sampledAtMs);
		return durationMs > 0 ? Math.min(p, durationMs) : p;
	}

	/** Same song, whatever the position: what decides whether to look up lyrics again. */
	public boolean sameSong(Track other) {
		return other != null && id.equals(other.id);
	}

	public String display() {
		if (artist == null || artist.isBlank()) return title;
		return title + " - " + artist;
	}

	/** The first of several credited artists, which is what lyrics sites index by. */
	public String mainArtist() {
		if (artist == null) return "";
		String a = artist;
		for (String sep : new String[]{", ", " & ", " feat. ", " ft. ", " x ", "; "}) {
			int i = a.indexOf(sep);
			if (i > 0) a = a.substring(0, i);
		}
		return a.strip();
	}
}
