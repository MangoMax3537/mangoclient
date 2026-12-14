package gg.mangoclient.mangoconfig.lyrics;

import gg.mangoclient.mangoconfig.compat.Compat;
import gg.mangoclient.mangoconfig.MangoConfig;
import gg.mangoclient.mangoconfig.ModEntry;
import gg.mangoclient.mangoconfig.Option;
import gg.mangoclient.mangoconfig.Theme;
import net.minecraft.util.Util;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

/**
 * Sky Lyrics: the song playing on Spotify, line by line, written across the
 * sky (or floating in front of you, or on the HUD), with the sky itself
 * recoloured to match if you like.
 *
 * Same shape as Mods and Visuals: plain settings for the screen, and the logic
 * the HUD hook and the sky mixin call into. Everything network-shaped happens
 * on background threads; the render thread only reads finished snapshots.
 */
public final class Lyrics {
	private Lyrics() {
	}

	// --- sky lyrics: where ---------------------------------------------------

	public static final Option.Bool enabled = new Option.Bool("lyrics", "Sky lyrics", false);
	public static final Option.Choice placement = new Option.Choice("lyricsPlacement", "Placement", 0,
		"Sky hologram", "World hologram", "Around me", "Follow me", "Screen");
	public static final Option.Choice layout = new Option.Choice("lyricsLayout", "Layout", 0,
		"Stacked", "Left & right", "Scattered words");
	public static final Option.Range sideGap = new Option.Range("lyricsSideGap", "Gap between sides", 60, 0, 400, "%").step(10);
	public static final Option.Choice skyDirection = new Option.Choice("lyricsPlaced", "Placed", 0,
		"Where I look, every line", "Where I look, every song", "Fixed compass");
	public static final Option.Bool faceMe = new Option.Bool("lyricsTilt", "Tilt towards me", true);
	public static final Option.Bool billboard = new Option.Bool("lyricsBillboard", "Turn with camera", false);
	public static final Option.Range distance =
		new Option.Range("lyricsDistance", "Distance", 192, 8, 512, " blocks").step(8);
	public static final Option.Range direction =
		new Option.Range("lyricsDirection", "Compass direction", 0, 0, 355, "°").step(5);
	public static final Option.Range height =
		new Option.Range("lyricsHeight", "Height in the sky", 28, -10, 80, "°");
	public static final Option.Range followSmoothing =
		new Option.Range("lyricsFollowSmoothing", "Follow smoothness", 60, 0, 95, "%").step(5);
	public static final Option.Bool behindBlocks = new Option.Bool("lyricsBehindBlocks", "Hide behind blocks", true);
	public static final Option.Range screenY =
		new Option.Range("lyricsScreenY", "Screen height", 22, 0, 100, "%");
	public static final Option.Range size = new Option.Range("lyricsSize", "Size", 100, 20, 600, "%").step(5);
	public static final Option.Range linesBefore = new Option.Range("lyricsLinesBefore", "Lines before", 1, 0, 4, "");
	public static final Option.Range linesAfter = new Option.Range("lyricsLinesAfter", "Lines after", 1, 0, 4, "");
	public static final Option.Range lineSpacing =
		new Option.Range("lyricsLineSpacing", "Line spacing", 30, 0, 150, "%").step(5);
	public static final Option.Range otherOpacity =
		new Option.Range("lyricsOtherOpacity", "Other lines opacity", 45, 0, 100, "%").step(5);
	public static final Option.Range otherScale =
		new Option.Range("lyricsOtherScale", "Other lines size", 75, 30, 100, "%").step(5);
	public static final Option.Bool hideWhenPaused = new Option.Bool("lyricsHideWhenPaused", "Hide when paused", true);
	public static final Option.Bool breakNotes = new Option.Bool("lyricsBreakNotes", "♪ in instrumental parts", true);
	public static final Option.Bool hideWithChat = new Option.Bool("lyricsHideInMenus", "Hide while a menu is open", false);

	// --- karaoke style -------------------------------------------------------

	public static final Option.Bool karaoke = new Option.Bool("lyricsKaraoke", "Karaoke highlight", true);
	public static final Option.Choice karaokeMode = new Option.Choice("lyricsKaraokeMode", "Highlight", 0,
		"Smooth sweep", "Word by word", "Whole line");
	public static final Option.Choice font = new Option.Choice("lyricsFont", "Font", 1, LyricFonts.names());
	public static final Option.Choice theme = new Option.Choice("lyricsTheme", "Colour theme", 0,
		"Custom", "Album art", "Spotify", "Pink", "Sunset", "Ocean", "Neon", "Candy", "Mono", "Rainbow");
	public static final Option.Colour textColour = new Option.Colour("lyricsTextColour", "Text colour", Theme.TEXT);
	public static final Option.Colour highlightColour =
		new Option.Colour("lyricsHighlightColour", "Highlight colour", Theme.BRAND);
	public static final Option.Bool shadow = new Option.Bool("lyricsShadow", "Shadow", true);
	public static final Option.Bool outline = new Option.Bool("lyricsOutline", "Outline", false);
	public static final Option.Bool glow = new Option.Bool("lyricsGlow", "Glow", false);
	public static final Option.Bool backplate = new Option.Bool("lyricsBackplate", "Background plate", false);
	public static final Option.Range backplateOpacity =
		new Option.Range("lyricsBackplateOpacity", "Plate opacity", 45, 5, 100, "%").step(5);
	public static final Option.Choice animation = new Option.Choice("lyricsAnimation", "Animation", 1,
		"None", "Fade", "Slide up", "Pop", "Typewriter");
	public static final Option.Bool uppercase = new Option.Bool("lyricsUppercase", "UPPERCASE", false);
	public static final Option.Bool bounce = new Option.Bool("lyricsBounce", "Bounce on new line", false);

	// --- now playing ---------------------------------------------------------

	public static final Option.Bool songTitle = new Option.Bool("lyricsSongTitle", "Show song title", true);
	public static final Option.Range offset =
		new Option.Range("lyricsOffset", "Timing offset", 0, -5000, 5000, " ms").step(50);
	public static final Option.Bool spreadPlain =
		new Option.Bool("lyricsSpreadPlain", "Use unsynced lyrics", false);

	// --- music source --------------------------------------------------------

	/** The system's own "what is playing" (Windows media, MPRIS on Linux, the Spotify and Music apps on macOS), named for the system. */
	static final String SYSTEM = WindowsMediaSource.supported() ? "Windows media" : MacMediaSource.supported() ? "macOS media" : "Linux media (MPRIS)";

	public static final Option.Choice source = new Option.Choice("lyricsSource", "Source", 0,
		"Auto", SYSTEM, "Spotify account");
	public static final Option.Bool anyPlayer = new Option.Bool("lyricsAnyPlayer", "Any player, not just Spotify", false);

	static {
		enabled.hint = "Lyrics of what you play on Spotify, written across the sky.";
		placement.hint = "Sky: hangs in the sky like the moon. World: a spot to walk around. Around me: next to you (F5).";
		layout.hint = "Left & right: lines take turns on either side. Scattered: words pop in one by one.";
		sideGap.hint = "Width of the gap in Left & right: room for a player to stand in.";
		billboard.hint = "On: the text spins to face your camera. Off: it stays put like a sign.";
		skyDirection.hint = "Every line: each new line appears where you are looking, so it is always in view.";
		faceMe.hint = "Off keeps the holograms upright.";
		distance.hint = "Far: up in the sky and behind hills. Close: big and right in front of you.";
		direction.hint = "For Fixed compass: 0 north, 90 east, 180 south, 270 west.";
		height.hint = "How far above the horizon the lyrics hang at least; look higher and they follow.";
		followSmoothing.hint = "How lazily the lyrics catch up when you turn (Follow me).";
		behindBlocks.hint = "Off: the lyrics glow through mountains and walls.";
		screenY.hint = "Only for Screen placement: 0 top, 100 bottom.";
		otherScale.hint = "The lines before and after, relative to the one being sung.";
		hideWithChat.hint = "Off keeps them over chat, inventories and the pause menu.";
		karaoke.hint = "Colours the line in as it is sung.";
		font.hint = "Drop .ttf or .otf files into config/mangoconfig/fonts and restart.";
		theme.hint = "Custom uses the two colours below; Album art follows the cover.";
		glow.hint = "A soft halo in the highlight colour.";
		uppercase.hint = "Every line in capitals.";
		offset.hint = "Lyrics early? Go negative. Late? Positive.";
		spreadPlain.hint = "When a song has no timed lyrics, spread the plain text over it.";
		source.hint = "Auto: your Spotify account if signed in, otherwise what the system says is playing.";
		anyPlayer.hint = WindowsMediaSource.supported() ? "Windows media: also YouTube in the browser, Apple Music, ..."
			: MacMediaSource.supported() ? "macOS media: also the Music app." : "Linux media: also browsers, VLC and any other MPRIS player.";
	}

	/** Everything written to the config file. */
	public static List<Option> all() {
		List<Option> list = new ArrayList<>(List.of(enabled, placement, layout, sideGap, skyDirection, faceMe, billboard, distance, direction, height, followSmoothing,
			behindBlocks, screenY, size, linesBefore, linesAfter, lineSpacing, otherOpacity, otherScale,
			hideWhenPaused, breakNotes, hideWithChat,
			karaoke, karaokeMode, font, theme, textColour, highlightColour, shadow, outline, glow, backplate,
			backplateOpacity, animation, uppercase, bounce,
			songTitle, offset, spreadPlain,
			source, anyPlayer));
		list.addAll(SkyBox.all());
		return list;
	}

	// --- settings cards ------------------------------------------------------

	private static final Option.Bool spotifyAccount = new Option.Bool("readout", "Spotify account", false)
		.bind(() -> spotify().signedIn() || spotify().signingIn(), v -> {
			if (v) {
				spotify().beginSignIn(Lyrics::openBrowser);
				if (source.is(SYSTEM)) source.next();
			} else {
				spotify().signOut();
			}
		});

	/** The cards of the Lyrics page. */
	public static List<ModEntry> entries() {
		spotifyAccount.hint = "Sign in once in your browser; works on any OS.";
		List<ModEntry> list = new ArrayList<>(List.of(
			ModEntry.of("Sky Lyrics", "Song lyrics in the sky",
				enabled, placement, layout, sideGap, skyDirection, faceMe, billboard, distance, direction, height, followSmoothing, behindBlocks, screenY,
				size, linesBefore, linesAfter, lineSpacing, otherOpacity, otherScale, hideWhenPaused, breakNotes,
				hideWithChat),
			ModEntry.of("Lyric Style", "Look of the lyrics",
				karaoke, karaokeMode, font, theme, textColour, highlightColour, shadow, outline, glow,
				backplate, backplateOpacity, animation, uppercase, bounce),
			ModEntry.of("Song & Lyrics", "Song, lyrics and timing",
				songTitle,
				new Option.Readout("Song", () -> {
					Track t = track;
					return t == null ? "Nothing playing" : t.display();
				}),
				new Option.Readout("Lyrics", () -> lyricStatus),
				offset, spreadPlain),
			ModEntry.of("Music Source", "Where the song comes from",
				spotifyAccount, source, anyPlayer,
				new Option.Readout("Status", () -> activeSource() == null ? "Off" : activeSource().status())),
			ModEntry.of("Custom Sky", "Custom skyboxes",
				SkyBox.enabled, SkyBox.sky, SkyBox.showAt, SkyBox.opacity, SkyBox.darkenAtNight, SkyBox.sunMoon,
				SkyBox.spin, SkyBox.matchFog, SkyBox.albumTint, SkyBox.onlyWithMusic)));
		// The little player in the corner lives on the Mods page too; it is shown here as well.
		MangoConfig.modules().stream().filter(m -> m.id.equals("nowplaying")).findFirst()
			.ifPresent(m -> list.add(2, ModEntry.of(m)));
		return list;
	}

	private static void openBrowser(String url) {
		try {
			Compat.openUri(URI.create(url));
		} catch (Throwable ignored) {
		}
	}

	// --- state ---------------------------------------------------------------

	private static MusicSource windows;
	private static SpotifySource spotify;
	private static final LyricsProvider provider = new LyricsProvider();

	/** Read by the renderer every frame; replaced whole, never changed in place. */
	static volatile Track track;
	static volatile Lyric lyric = Lyric.NONE;
	static volatile String lyricStatus = "-";
	private static volatile String lyricFor = "";
	private static boolean lastAnyPlayer;

	static SpotifySource spotify() {
		if (spotify == null) spotify = new SpotifySource();
		return spotify;
	}

	/** The system's media source (named windows from when there was only Windows'). */
	private static MusicSource windows() {
		if (windows == null) {
			if (WindowsMediaSource.supported()) windows = new WindowsMediaSource(() -> anyPlayer.value);
			else if (MacMediaSource.supported()) windows = new MacMediaSource(() -> anyPlayer.value);
			else windows = new LinuxMediaSource(() -> anyPlayer.value);
			lastAnyPlayer = anyPlayer.value;
		}
		return windows;
	}

	/** Which source the settings point at right now. */
	static MusicSource activeSource() {
		if (!wanted()) return null;
		boolean spotifyFirst = source.is("Spotify account")
			|| (source.is("Auto") && spotify().signedIn());
		return spotifyFirst ? spotify() : windows();
	}

	/** Music is only watched while something needs it. */
	private static boolean wanted() {
		boolean widget = MangoConfig.modules().stream().anyMatch(m -> m.enabled && m.id.equals("nowplaying"));
		return enabled.value || widget || (SkyBox.enabled.value && (SkyBox.onlyWithMusic.value || SkyBox.albumTint.value));
	}

	public static void init() {
		Runtime.getRuntime().addShutdownHook(new Thread(() -> {
			if (windows != null) windows.stop();
		}, "MangoConfig lyrics shutdown"));
	}

	/** Once a frame from the HUD hook: keep the right source running and follow the song. */
	public static void tick() {
		MusicSource want = activeSource();
		if (windows != null && want != windows && windows.running()) windows.stop();
		if (spotify != null && want != spotify && spotify.running()) spotify.stop();
		if (want == null) {
			track = null;
			return;
		}
		if (want == windows) {
			if (lastAnyPlayer != anyPlayer.value) {
				lastAnyPlayer = anyPlayer.value;
				windows.restart();
			}
			if (!windows.running()) windows.start();
			windows.keepAlive();
		} else if (!want.running()) {
			want.start();
		}

		Track now = want.current();
		track = now;
		if (now == null) {
			lyricStatus = "-";
			return;
		}
		if (now.artUrl() != null) AlbumColour.update(now.artUrl());
		if (!now.id().equals(lyricFor)) {
			lyricFor = now.id();
			lyric = Lyric.NONE;
			lyricStatus = "Looking up...";
			LyricFrame.onNewSong();
			LyricPlacement.onNewSong();
			final String id = now.id();
			provider.find(now).thenAccept(r -> {
				if (!id.equals(lyricFor)) return;
				if (r.error() != null) {
					lyricStatus = "Lookup failed: " + r.error();
					lyricFor = "";
					return;
				}
				if (r.instrumental()) {
					lyric = Lyric.NONE;
					lyricStatus = "Instrumental";
				} else if (r.synced() != null && !r.synced().isBlank()) {
					lyric = Lyric.parseLrc(r.synced());
					lyricStatus = "Synced lyrics (" + lyric.lines.size() + " lines, LRCLIB)";
				} else if (r.plain() != null && !r.plain().isBlank()) {
					if (spreadPlain.value) {
						lyric = Lyric.spread(r.plain(), now.durationMs());
						lyricStatus = "Unsynced lyrics, spread over the song";
					} else {
						lyric = Lyric.NONE;
						lyricStatus = "Only unsynced lyrics (turn on Use unsynced lyrics)";
					}
				} else {
					lyric = Lyric.NONE;
					lyricStatus = "No lyrics found";
				}
			});
		}
	}

	/** What is playing, for the Now Playing HUD module; null when nothing is. */
	public static Track currentTrack() {
		return track;
	}

	/** True while a song is playing: for the sky's "only with music". */
	public static boolean musicPlaying() {
		Track t = track;
		return t != null && t.playing();
	}

	public static void save() {
		MangoConfig.save();
	}
}
