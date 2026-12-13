package gg.mangoclient.mangoconfig.lyrics;

import gg.mangoclient.mangoconfig.Option;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * Custom Sky: a skybox. Six textured faces around the camera replace the
 * vanilla sky, with the sun, moon and stars drawn on top if you like.
 *
 * Eight skies come with the client; any PNG in config/mangoconfig/skies is
 * added to the list (3 x 2 faces: down, up, north / south, west, east - the
 * same layout as the built-in ones, see tools/gen-skies.py).
 */
public final class SkyBox {
	private SkyBox() {
	}

	public record Sky(String name, Identifier texture, int horizon, Path file) {
	}

	private static final List<Sky> SKIES = new ArrayList<>();
	private static final List<Path> USER = new ArrayList<>();

	public static Path folder() {
		return FabricLoader.getInstance().getConfigDir().resolve("mangoconfig").resolve("skies");
	}

	static {
		builtIn("Starry night", "starry_night", 0x1F2D52);
		builtIn("Nebula", "nebula", 0x19112A);
		builtIn("Aurora", "aurora", 0x0B2031);
		builtIn("Synthwave", "synthwave", 0xD72E8C);
		builtIn("Sunset", "sunset", 0xFC8265);
		builtIn("Blood moon", "blood_moon", 0x3B0507);
		builtIn("Deep space", "deep_space", 0x07070B);
		builtIn("Pastel dream", "pastel", 0xF3D8ED);
		try {
			Files.createDirectories(folder());
			try (Stream<Path> files = Files.list(folder())) {
				files.filter(p -> Files.isRegularFile(p) && p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png"))
					.sorted().limit(32).forEach(p -> {
						int n = USER.size();
						USER.add(p);
						String name = p.getFileName().toString();
						SKIES.add(new Sky(name.substring(0, name.length() - 4),
							Identifier.fromNamespaceAndPath("mangoconfig", "textures/sky/user_" + n + ".png"), -1, p));
					});
			}
		} catch (Exception ignored) {
		}
	}

	private static void builtIn(String name, String file, int horizon) {
		SKIES.add(new Sky(name, Identifier.fromNamespaceAndPath("mangoconfig", "textures/sky/" + file + ".png"), horizon, null));
	}

	// --- settings -------------------------------------------------------------

	public static final Option.Bool enabled = new Option.Bool("customSky", "Custom sky", false);
	public static final Option.Choice sky = new Option.Choice("customSkyTexture", "Sky", 0,
		SKIES.stream().map(Sky::name).toArray(String[]::new));
	public static final Option.Choice showAt = new Option.Choice("customSkyShowAt", "Show", 0,
		"Always", "At night", "In the day");
	public static final Option.Range opacity = new Option.Range("customSkyOpacity", "Opacity", 100, 0, 100, "%").step(5);
	public static final Option.Bool darkenAtNight = new Option.Bool("customSkyDarken", "Darken at night", false);
	public static final Option.Bool sunMoon = new Option.Bool("customSkySunMoon", "Sun, moon and stars", true);
	public static final Option.Range spin = new Option.Range("customSkySpin", "Spin", 0, 0, 60, "°/min");
	public static final Option.Bool matchFog = new Option.Bool("customSkyFog", "Match horizon fog", true);
	public static final Option.Bool albumTint = new Option.Bool("customSkyAlbumTint", "Tint with album colour", false);
	public static final Option.Bool onlyWithMusic = new Option.Bool("customSkyOnlyMusic", "Only while music plays", false);

	static {
		enabled.hint = "A skybox in place of the vanilla sky (Minecraft 1.21.11).";
		sky.hint = "Add your own: PNGs in config/mangoconfig/skies, then restart.";
		showAt.hint = "At night fades the sky in as the sun sets.";
		darkenAtNight.hint = "For day skies left on all the time.";
		sunMoon.hint = "Vanilla's sun, moon and stars, drawn over the skybox.";
		spin.hint = "Turns the whole sky slowly around you.";
		matchFog.hint = "Blends distant terrain into the sky's own colour.";
		albumTint.hint = "Colours the sky with the album cover of the song.";
		onlyWithMusic.hint = "The vanilla sky comes back when the music stops.";
	}

	public static List<Option> all() {
		return List.of(enabled, sky, showAt, opacity, darkenAtNight, sunMoon, spin, matchFog, albumTint, onlyWithMusic);
	}

	// --- state the sky mixins read and write ----------------------------------

	/** How much of a day it is, 0 night .. 1 day, from vanilla's sky colour this frame. */
	private static volatile float day = 1f;
	private static volatile float shown;

	/** Called with vanilla's top sky colour, just before the skybox is drawn. */
	public static void observeVanillaSky(int rgb) {
		int max = Math.max((rgb >> 16) & 0xFF, Math.max((rgb >> 8) & 0xFF, rgb & 0xFF));
		day = Math.min(1f, max / 200f);
	}

	public static Sky current() {
		if (SKIES.isEmpty()) return null;
		String want = sky.value();
		for (Sky s : SKIES) if (s.name.equals(want)) return s;
		return SKIES.get(0);
	}

	/** How opaque the skybox is right now, 0..1. */
	public static float alpha() {
		if (!enabled.value || (onlyWithMusic.value && !Lyrics.musicPlaying())) {
			shown = 0f;
			return 0f;
		}
		float a = opacity.get() / 100f;
		switch (showAt.value()) {
			case "At night" -> a *= smooth(1f - day);
			case "In the day" -> a *= smooth(day);
			default -> {
			}
		}
		shown = a;
		return a;
	}

	/** RGB to multiply the texture by: darkening at night and the album tint. */
	public static int tint() {
		float f = darkenAtNight.value ? 0.2f + 0.8f * day : 1f;
		int c = 0xFFFFFF;
		if (albumTint.value) c = mix(0xFFFFFF, AlbumColour.get() & 0xFFFFFF, 0.55f);
		return scale(c, f);
	}

	/** Degrees the sky is turned around the vertical axis. */
	public static float yaw() {
		return (System.currentTimeMillis() % 3_600_000L) / 60_000f * spin.get();
	}

	/** Whether vanilla's sun, moon, stars and sunrise glow are skipped this frame. */
	public static boolean hideVanillaBodies() {
		return shown > 0.98f && !sunMoon.value;
	}

	/** Whether the dark half below the horizon is skipped (the skybox has its own). */
	public static boolean hideVanillaVoid() {
		return shown > 0.5f;
	}

	/** The fog at the horizon, blended towards the sky's own horizon. */
	public static int horizon(int vanilla) {
		if (!matchFog.value || shown <= 0.01f) return vanilla;
		Sky s = current();
		if (s == null) return vanilla;
		int h = s.horizon >= 0 ? s.horizon : userHorizon(s);
		h = mult(h, tint());
		return (vanilla & 0xFF000000) | mix(vanilla & 0xFFFFFF, h, shown);
	}

	private static int userHorizon(Sky s) {
		// Players' skies: the average of the band just above the horizon, read once.
		Integer cached = USER_HORIZON.get(s.file);
		if (cached != null) return cached;
		int out = 0x808080;
		try {
			java.awt.image.BufferedImage img = javax.imageio.ImageIO.read(s.file.toFile());
			int face = img.getWidth() / 3;
			long r = 0, g = 0, b = 0, n = 0;
			for (int x = 0; x < img.getWidth(); x += 4) {
				for (int y = face + face / 2 - face / 16; y < face + face / 2; y += 2) {
					int c = img.getRGB(x, y);
					r += (c >> 16) & 0xFF;
					g += (c >> 8) & 0xFF;
					b += c & 0xFF;
					n++;
				}
			}
			if (n > 0) out = (int) (r / n) << 16 | (int) (g / n) << 8 | (int) (b / n);
		} catch (Throwable ignored) {
		}
		USER_HORIZON.put(s.file, out);
		return out;
	}

	private static final java.util.Map<Path, Integer> USER_HORIZON = new java.util.concurrent.ConcurrentHashMap<>();

	/** The file behind "textures/sky/user_n.png", or null. */
	public static Path file(String path) {
		if (!path.startsWith("textures/sky/user_") || !path.endsWith(".png")) return null;
		try {
			int n = Integer.parseInt(path.substring("textures/sky/user_".length(), path.length() - 4));
			return n >= 0 && n < USER.size() ? USER.get(n) : null;
		} catch (NumberFormatException e) {
			return null;
		}
	}

	// --- colour maths ----------------------------------------------------------

	private static float smooth(float t) {
		t = Math.max(0f, Math.min(1f, (t - 0.15f) / 0.7f));
		return t * t * (3 - 2 * t);
	}

	static int mix(int a, int b, float t) {
		t = Math.max(0f, Math.min(1f, t));
		int r = Math.round(((a >> 16) & 0xFF) * (1 - t) + ((b >> 16) & 0xFF) * t);
		int g = Math.round(((a >> 8) & 0xFF) * (1 - t) + ((b >> 8) & 0xFF) * t);
		int bl = Math.round((a & 0xFF) * (1 - t) + (b & 0xFF) * t);
		return (r << 16) | (g << 8) | bl;
	}

	private static int scale(int rgb, float f) {
		return mult(rgb, (Math.round(255 * f) << 16) | (Math.round(255 * f) << 8) | Math.round(255 * f));
	}

	private static int mult(int a, int b) {
		int r = ((a >> 16) & 0xFF) * ((b >> 16) & 0xFF) / 255;
		int g = ((a >> 8) & 0xFF) * ((b >> 8) & 0xFF) / 255;
		int bl = (a & 0xFF) * (b & 0xFF) / 255;
		return (r << 16) | (g << 8) | bl;
	}

	/** HSV to RGB, without touching AWT (which some runtimes leave out). */
	static int hsv(float h, float s, float v) {
		h = (h - (float) Math.floor(h)) * 6f;
		int i = (int) h;
		float f = h - i, p = v * (1 - s), q = v * (1 - s * f), t = v * (1 - s * (1 - f));
		float r, g, b;
		switch (i) {
			case 0 -> { r = v; g = t; b = p; }
			case 1 -> { r = q; g = v; b = p; }
			case 2 -> { r = p; g = v; b = t; }
			case 3 -> { r = p; g = q; b = v; }
			case 4 -> { r = t; g = p; b = v; }
			default -> { r = v; g = p; b = q; }
		}
		return (Math.round(r * 255) << 16) | (Math.round(g * 255) << 8) | Math.round(b * 255);
	}
}
