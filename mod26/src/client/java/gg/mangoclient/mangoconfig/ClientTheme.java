package gg.mangoclient.mangoconfig;

import java.util.List;

/**
 * How MangoClient's own screens look, as settings the player can change: the
 * accent colour (or a slow rainbow), how solid the panels are, how round the
 * corners, and whether things animate and click.
 *
 * {@link Ui} reads these once a frame, so a change shows on the very next
 * frame of the screen it was made in.
 */
public final class ClientTheme {
	private ClientTheme() {
	}

	/** Mango orange: the logo's own colour, brightened to sit on near-black. */
	public static final int DEFAULT_ACCENT = 0xFFFFA62B;

	public static final Option.Colour accent =
		new Option.Colour("uiAccent", "Accent colour", DEFAULT_ACCENT).opaque();
	public static final Option.Bool chroma = new Option.Bool("uiChroma", "Chroma accent", false);
	public static final Option.Range chromaSpeed =
		new Option.Range("uiChromaSpeed", "Chroma speed", 30, 5, 100, "%");
	public static final Option.Range panelOpacity =
		new Option.Range("uiPanelOpacity", "Panel opacity", 94, 60, 100, "%");
	public static final Option.Range backgroundDim =
		new Option.Range("uiBackgroundDim", "Background dim", 45, 0, 90, "%");
	public static final Option.Range radius =
		new Option.Range("uiRadius", "Corner radius", 7, 0, 12, "px");
	public static final Option.Choice cardSize =
		new Option.Choice("uiCardSize", "Card size", 1, "Compact", "Normal", "Large");
	public static final Option.Bool cardDescriptions =
		new Option.Bool("uiCardDescriptions", "Descriptions on cards", true);
	public static final Option.Bool animations = new Option.Bool("uiAnimations", "Animations", true);
	public static final Option.Range animationSpeed =
		new Option.Range("uiAnimationSpeed", "Animation speed", 100, 50, 200, "%").step(10);
	public static final Option.Bool clickSounds = new Option.Bool("uiClickSounds", "Click sounds", true);
	public static final Option.Bool titleScreen = new Option.Bool("uiTitleScreen", "MangoClient title screen", true);

	static {
		chroma.hint("Cycles the accent through the rainbow.");
		panelOpacity.hint("How much of the world shows through the menus.");
		backgroundDim.hint("How dark the world gets behind a menu.");
		titleScreen.hint("Off brings back vanilla's title screen.");
		cardDescriptions.hint("A line of text under each mod's name.");
	}

	public static List<Option> all() {
		return List.of(accent, chroma, chromaSpeed, panelOpacity, backgroundDim, radius, cardSize,
			cardDescriptions, animations, animationSpeed, clickSounds, titleScreen);
	}

	/** The accent right now: the picked colour, or the rainbow's current hue. */
	public static int accentNow() {
		if (!chroma.get()) return accent.get() | 0xFF000000;
		// 100% runs the full circle in 2 s, 5% in 40 s.
		long cycle = (long) (200_000f / Math.max(5, chromaSpeed.get()));
		float hue = (System.currentTimeMillis() % cycle) / (float) cycle;
		return Ui.hsv(hue, 0.62f, 1f);
	}

	/** Multiplier for every animation speed; 0 means "jump straight to the end". */
	public static float speed() {
		if (!animations.get()) return 0f;
		return animationSpeed.get() / 100f;
	}
}
