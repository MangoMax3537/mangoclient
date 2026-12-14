package gg.mangoclient.mangoconfig.lyrics;

import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;

/**
 * What is playing on macOS: the Spotify app (and with "any player" the Music app) asked through {@code osascript}, part of every
 * macOS. macOS asks once whether the game may talk to those apps. An app that is not running is not started.
 */
public final class MacMediaSource extends PollingMediaSource {
	public static boolean supported() {
		return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("mac");
	}

	/** Spotify: duration in milliseconds, position in seconds. */
	private static final String SPOTIFY = String.join("\n",
		"if application id \"com.spotify.client\" is running then",
		"  tell application id \"com.spotify.client\"",
		"    set t to current track",
		"    return (name of t) & linefeed & (artist of t) & linefeed & (album of t) & linefeed & (duration of t) & linefeed & (player position as text) & linefeed & (player state as text)",
		"  end tell",
		"end if",
		"return \"\"");
	/** Music: duration and position in seconds. */
	private static final String MUSIC = String.join("\n",
		"if application id \"com.apple.Music\" is running then",
		"  tell application id \"com.apple.Music\"",
		"    if player state is stopped then return \"\"",
		"    set t to current track",
		"    return (name of t) & linefeed & (artist of t) & linefeed & (album of t) & linefeed & ((duration of t) * 1000 as integer) & linefeed & (player position as text) & linefeed & (player state as text)",
		"  end tell",
		"end if",
		"return \"\"");

	public MacMediaSource(BooleanSupplier anyPlayer) {
		super(anyPlayer);
	}

	@Override
	protected String threadName() {
		return "MangoConfig macOS media";
	}

	@Override
	protected Track poll() {
		Track t = ask(SPOTIFY, "Spotify");
		if (t == null && anyPlayer.getAsBoolean()) t = ask(MUSIC, "Music");
		if (t == null && !status.startsWith("Needs")) {
			status = anyPlayer.getAsBoolean() ? "Connected - nothing playing" : "Connected - open Spotify and play something";
		}
		return t;
	}

	private Track ask(String script, String app) {
		String out = run(List.of("osascript", "-e", script));
		if (out == null) {
			status = "Needs permission to ask " + app + " (System Settings > Privacy > Automation)";
			return null;
		}
		String[] f = out.strip().split("\n", -1);
		if (f.length < 6 || f[0].isBlank()) return null;
		long duration = parse(f[3]);
		long position = Math.round(parseDouble(f[4]) * 1000);
		boolean playing = f[5].strip().equalsIgnoreCase("playing");
		status = "Connected - " + (playing ? "playing" : "paused");
		return new Track("mac:" + Lyric.key(f[1], f[0]), f[0], f[1], f[2], duration, Math.max(0, position),
			System.currentTimeMillis(), playing, null, app);
	}

	private static long parse(String s) {
		try {
			return Math.round(Double.parseDouble(s.strip().replace(',', '.')));
		} catch (NumberFormatException e) {
			return 0L;
		}
	}

	private static double parseDouble(String s) {
		try {
			return Double.parseDouble(s.strip().replace(',', '.'));
		} catch (NumberFormatException e) {
			return 0d;
		}
	}
}
