package gg.mangoclient.mangoconfig;

import gg.mangoclient.mangoconfig.compat.Compat;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;

/**
 * The assets this jar brings for itself, handed to Minecraft directly.
 *
 * A mod's own assets normally reach the game through Fabric API's resource
 * loader, and this mod runs without Fabric API. So the files are read from
 * the jar on the classpath and offered whenever the game looks for one under
 * the mangoconfig namespace and nothing else has it - which is also what a
 * resource pack overriding one of them still gets to do first.
 */
public final class BundledAssets {
	private BundledAssets() {
	}

	/** Every folder whose files are found by listing rather than by name. */
	private static final String[] LISTED = {"post_effect", "shaders/post", "font"};

	/** The font definitions in the jar; fonts are found by listing assets/<ns>/font. */
	private static final String[] FONTS = {"mango", "client", "client_display", "ui", "ui_semibold", "ui_bold", "ui_bold_xl"};

	private static Map<String, Map<Identifier, Resource>> listed;

	private static boolean exists(String path) {
		return BundledAssets.class.getResource(path) != null;
	}

	private static String file(Identifier id) {
		return "/assets/" + id.getNamespace() + "/" + id.getPath();
	}

	private static Resource resource(Identifier id) {
		String path = file(id);
		return new Resource(Compat.vanillaPack(Minecraft.getInstance()), () -> {
			InputStream in = BundledAssets.class.getResourceAsStream(path);
			if (in == null) throw new java.io.FileNotFoundException(path);
			return in;
		});
	}

	public static Optional<Resource> get(Identifier id) {
		if (!id.getNamespace().equals("mangoconfig")) return Optional.empty();
		// A font or skybox the player dropped into config/mangoconfig/fonts or /skies.
		java.nio.file.Path found = gg.mangoclient.mangoconfig.lyrics.LyricFonts.file(id.getPath());
		final java.nio.file.Path user = found != null ? found : gg.mangoclient.mangoconfig.lyrics.SkyBox.file(id.getPath());
		if (user != null) {
			return Optional.of(new Resource(Compat.vanillaPack(Minecraft.getInstance()),
				() -> java.nio.file.Files.newInputStream(user)));
		}
		if (!exists(file(id))) return Optional.empty();
		return Optional.of(resource(id));
	}

	/** A font definition made up at run time rather than read from the jar. */
	private static Resource generated(byte[] bytes) {
		return new Resource(Compat.vanillaPack(Minecraft.getInstance()),
			() -> new java.io.ByteArrayInputStream(bytes));
	}

	/**
	 * What the jar holds below a listed folder. The saturation chains are the
	 * only listed files, and their names are known, so no jar walking is needed.
	 */
	public static Map<Identifier, Resource> find(String folder, Predicate<Identifier> filter) {
		if (listed == null) {
			Map<String, Map<Identifier, Resource>> all = new LinkedHashMap<>();
			for (String dir : LISTED) {
				Map<Identifier, Resource> found = new LinkedHashMap<>();
				if (dir.equals("font")) {
					for (String name : FONTS) {
						Identifier id = Identifier.fromNamespaceAndPath("mangoconfig", "font/" + name + ".json");
						if (exists(file(id))) found.put(id, resource(id));
					}
					for (int n = 0; n < gg.mangoclient.mangoconfig.lyrics.LyricFonts.userCount(); n++) {
						Identifier id = Identifier.fromNamespaceAndPath("mangoconfig", "font/lyrics_user_" + n + ".json");
						found.put(id, generated(gg.mangoclient.mangoconfig.lyrics.LyricFonts.definition(n)));
					}
					all.put(dir, found);
					continue;
				}
				for (int step = 0; step <= 200; step += 10) {
					Identifier id = Identifier.fromNamespaceAndPath("mangoconfig",
						dir + "/saturation_" + String.format(java.util.Locale.ROOT, "%03d", step) + ".json");
					if (exists(file(id))) found.put(id, resource(id));
				}
				all.put(dir, found);
			}
			listed = all;
		}
		Map<Identifier, Resource> found = listed.get(folder);
		if (found == null || found.isEmpty()) return Map.of();
		Map<Identifier, Resource> out = new LinkedHashMap<>();
		found.forEach((id, res) -> {
			if (filter.test(id)) out.put(id, res);
		});
		return out;
	}

	/** Whether the post chain behind a saturation id is really in the jar. */
	public static boolean hasChain(Identifier id) {
		String path = id.getPath();
		return exists("/assets/" + id.getNamespace() + "/" + (path.endsWith(".json") ? path : "post_effect/" + path + ".json"));
	}
}
