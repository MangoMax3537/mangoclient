package gg.mangoclient.mangoconfig.lyrics;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * The fonts the lyrics can be set in: Minecraft's own, the client's two, and
 * any .ttf or .otf the player drops into config/mangoconfig/fonts.
 *
 * A player's font becomes a Minecraft font the same way the client's do:
 * BundledAssets hands the game a small font definition that points at the
 * file, so no resource pack is needed. Fonts are found at start-up; a new one
 * shows up in the list after a restart.
 */
public final class LyricFonts {
	private LyricFonts() {
	}

	/** Most a player is likely to keep around; more would make the choice row a chore. */
	private static final int MAX_USER = 16;

	public record Font(String name, Identifier id) {
	}

	private static final List<Font> FONTS = new ArrayList<>();
	private static final List<Path> USER_FILES = new ArrayList<>();

	public static Path folder() {
		return FabricLoader.getInstance().getConfigDir().resolve("mangoconfig").resolve("fonts");
	}

	static {
		FONTS.add(new Font("Minecraft", null));
		FONTS.add(new Font("Poppins", Identifier.fromNamespaceAndPath("mangoconfig", "ui_semibold")));
		FONTS.add(new Font("Inter", Identifier.fromNamespaceAndPath("mangoconfig", "client")));
		FONTS.add(new Font("Bricolage", Identifier.fromNamespaceAndPath("mangoconfig", "client_display")));
		FONTS.add(new Font("Uniform", Identifier.fromNamespaceAndPath("minecraft", "uniform")));
		FONTS.add(new Font("Enchanting", Identifier.fromNamespaceAndPath("minecraft", "alt")));
		try {
			Files.createDirectories(folder());
			try (Stream<Path> files = Files.list(folder())) {
				files.filter(p -> {
						String n = p.getFileName().toString().toLowerCase(Locale.ROOT);
						return Files.isRegularFile(p) && (n.endsWith(".ttf") || n.endsWith(".otf"));
					})
					.sorted()
					.limit(MAX_USER)
					.forEach(p -> {
						int n = USER_FILES.size();
						USER_FILES.add(p);
						String name = p.getFileName().toString();
						name = name.substring(0, name.lastIndexOf('.'));
						FONTS.add(new Font(name, Identifier.fromNamespaceAndPath("mangoconfig", "lyrics_user_" + n)));
					});
			}
		} catch (Exception ignored) {
		}
	}

	public static String[] names() {
		return FONTS.stream().map(Font::name).toArray(String[]::new);
	}

	public static Font byName(String name) {
		for (Font f : FONTS) if (f.name.equals(name)) return f;
		return FONTS.get(0);
	}

	/** Everything but Minecraft's own pixel fonts is drawn from a TrueType file. */
	public static boolean isTrueType(String name) {
		Font f = byName(name);
		return f.id() != null && !f.id().getNamespace().equals("minecraft");
	}

	public static int userCount() {
		return USER_FILES.size();
	}

	/** The definition of player font n, in the format of assets/<ns>/font/<name>.json. */
	public static byte[] definition(int n) {
		String json = "{\"providers\":[{\"type\":\"ttf\",\"file\":\"mangoconfig:lyrics_user_" + n + ".ttf\","
			+ "\"size\":11,\"oversample\":8,\"shift\":[0,0],\"skip\":[]},"
			+ "{\"type\":\"reference\",\"id\":\"minecraft:default\"}]}";
		return json.getBytes(StandardCharsets.UTF_8);
	}

	/** The file behind "font/lyrics_user_n.ttf", or null. */
	public static Path file(String path) {
		if (!path.startsWith("font/lyrics_user_") || !path.endsWith(".ttf")) return null;
		try {
			int n = Integer.parseInt(path.substring("font/lyrics_user_".length(), path.length() - 4));
			return n >= 0 && n < USER_FILES.size() ? USER_FILES.get(n) : null;
		} catch (NumberFormatException e) {
			return null;
		}
	}
}
