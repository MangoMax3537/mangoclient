package gg.mangoclient.mangoconfig;

import java.util.List;

/**
 * The few look-and-feel settings the player keeps. Everything else about how MangoClient's screens look is fixed and matches the
 * launcher (colours, square corners with the notch, typefaces), so the game and the launcher are one product.
 *
 * {@link Ui} reads these once a frame, so a change shows on the very next frame of the screen it was made in.
 */
public final class ClientTheme {
	private ClientTheme() {
	}

	/** The launcher's accent, --mango. */
	public static final int DEFAULT_ACCENT = 0xFFFFAD32;

	public static final Option.Range backgroundDim =
		new Option.Range("uiBackgroundDim", "Background dim", 45, 0, 90, "%");
	public static final Option.Bool animations = new Option.Bool("uiAnimations", "Animations", true);
	public static final Option.Range animationSpeed =
		new Option.Range("uiAnimationSpeed", "Animation speed", 100, 50, 200, "%").step(10);
	public static final Option.Bool clickSounds = new Option.Bool("uiClickSounds", "Click sounds", true);
	public static final Option.Bool titleScreen = new Option.Bool("uiTitleScreen", "MangoClient title screen", true);
	/** Vanilla's own screens (pause menu, world creation, options ...) in the launcher's look too (see VanillaSkin). */
	public static final Option.Bool vanillaSkin = new Option.Bool("uiVanillaSkin", "MangoClient look for all menus", true);

	public static List<Option> all() {
		return List.of(backgroundDim, animations, animationSpeed, clickSounds, titleScreen, vanillaSkin);
	}

	/** The accent: always the launcher's mango. */
	public static int accentNow() {
		return DEFAULT_ACCENT;
	}

	/** Multiplier for every animation speed; 0 means "jump straight to the end". */
	public static float speed() {
		if (!animations.get()) return 0f;
		return animationSpeed.get() / 100f;
	}
}
