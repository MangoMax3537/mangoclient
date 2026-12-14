package gg.mangoclient.mangoconfig.lyrics;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What is playing on Linux: MPRIS, the D-Bus interface every desktop player offers (Spotify, browsers, VLC, ...), read with
 * {@code gdbus} (GLib, on every desktop). Spotify first; with "any player" the first other one when Spotify is not there.
 */
public final class LinuxMediaSource extends PollingMediaSource {
	public static boolean supported() {
		return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("linux");
	}

	private static final Pattern PLAYER = Pattern.compile("'(org\\.mpris\\.MediaPlayer2\\.[^']+)'");
	/** A GVariant string as gdbus prints it: in single quotes, or double quotes when it holds a single one. */
	private static final String STR = "(?:'((?:\\\\.|[^'\\\\])*)'|\"((?:\\\\.|[^\"\\\\])*)\")";

	public LinuxMediaSource(BooleanSupplier anyPlayer) {
		super(anyPlayer);
	}

	@Override
	protected String threadName() {
		return "MangoConfig MPRIS";
	}

	@Override
	protected Track poll() {
		String names = run(List.of("gdbus", "call", "--session", "--dest", "org.freedesktop.DBus", "--object-path", "/org/freedesktop/DBus",
			"--method", "org.freedesktop.DBus.ListNames"));
		if (names == null) {
			status = "Needs gdbus (GLib) and a desktop session";
			return null;
		}
		List<String> players = new ArrayList<>();
		Matcher m = PLAYER.matcher(names);
		while (m.find()) players.add(m.group(1));
		// Spotify first; with "any player" the one that is playing (else one that has a song loaded)
		players.sort((x, y) -> Boolean.compare(!x.toLowerCase(Locale.ROOT).contains("spotify"), !y.toLowerCase(Locale.ROOT).contains("spotify")));
		String player = null, props = null;
		for (String candidate : players) {
			boolean spotify = candidate.toLowerCase(Locale.ROOT).contains("spotify");
			if (!spotify && !anyPlayer.getAsBoolean()) continue;
			String p = run(List.of("gdbus", "call", "--session", "--dest", candidate, "--object-path", "/org/mpris/MediaPlayer2",
				"--method", "org.freedesktop.DBus.Properties.GetAll", "org.mpris.MediaPlayer2.Player"));
			if (p == null || string(p, "xesam:title").isEmpty()) continue;
			if (player == null) {
				player = candidate;
				props = p;
			}
			if (spotify || "Playing".equals(string(p, "PlaybackStatus"))) {
				player = candidate;
				props = p;
				break;
			}
		}
		if (player == null) {
			status = anyPlayer.getAsBoolean() ? "Connected - nothing playing" : "Connected - open Spotify and play something";
			return null;
		}
		String title = string(props, "xesam:title");
		if (title.isEmpty()) {
			status = "Connected - nothing playing";
			return null;
		}
		String artist = firstOfList(props, "xesam:artist");
		String album = string(props, "xesam:album");
		long length = number(props, "mpris:length") / 1000;
		long position = number(props, "Position") / 1000;
		boolean playing = "Playing".equals(string(props, "PlaybackStatus"));
		status = "Connected - " + (playing ? "playing" : "paused");
		String app = player.substring("org.mpris.MediaPlayer2.".length());
		return new Track("mpris:" + Lyric.key(artist, title), title, artist, album, length, Math.max(0, Math.min(position, length > 0 ? length : position)),
			System.currentTimeMillis(), playing, null, app.toLowerCase(Locale.ROOT).contains("spotify") ? "Spotify" : app);
	}

	private static String string(String props, String key) {
		Matcher m = Pattern.compile("'" + Pattern.quote(key) + "': <" + STR + ">").matcher(props);
		return m.find() ? unescape(m.group(1) != null ? m.group(1) : m.group(2)) : "";
	}

	private static String firstOfList(String props, String key) {
		Matcher m = Pattern.compile("'" + Pattern.quote(key) + "': <\\[" + STR).matcher(props);
		return m.find() ? unescape(m.group(1) != null ? m.group(1) : m.group(2)) : "";
	}

	private static long number(String props, String key) {
		Matcher m = Pattern.compile("'" + Pattern.quote(key) + "': <(?:u?int64 |uint32 |int32 )?(-?\\d+)>").matcher(props);
		try {
			return m.find() ? Long.parseLong(m.group(1)) : 0L;
		} catch (NumberFormatException e) {
			return 0L;
		}
	}

	private static String unescape(String s) {
		return s.replace("\\'", "'").replace("\\\"", "\"").replace("\\\\", "\\");
	}
}
