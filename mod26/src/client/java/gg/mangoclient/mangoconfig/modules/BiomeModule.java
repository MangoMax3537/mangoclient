package gg.mangoclient.mangoconfig.modules;

import gg.mangoclient.mangoconfig.Option;
import gg.mangoclient.mangoconfig.TextModule;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;

/** Where in the world the player is standing. */
public class BiomeModule extends TextModule {
	private final Option.Bool dimension = new Option.Bool("dimension", "Show the dimension", false);

	public BiomeModule() {
		super("biome", "Biome", "The biome you are standing in.", false, 0.86f, 0.10f);
		options.add(dimension);
	}

	/** "snowy_taiga" reads as an identifier; "Snowy Taiga" reads as a place. */
	private static String pretty(String id) {
		String[] words = id.replace('_', ' ').split(" ");
		StringBuilder out = new StringBuilder();
		for (String word : words) {
			if (word.isEmpty()) continue;
			if (out.length() > 0) out.append(' ');
			out.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
		}
		return out.toString();
	}

	private String biome(Minecraft mc) {
		if (mc.level == null || mc.player == null) return "";
		Holder<Biome> entry = mc.level.getBiome(mc.player.blockPosition());
		return entry.unwrapKey().map(key -> pretty(key.identifier().getPath())).orElse("Unknown");
	}

	private String dimensionName(Minecraft mc) {
		if (mc.level == null) return "";
		return pretty(mc.level.dimension().identifier().getPath());
	}

	@Override
	protected List<String> lines(Minecraft mc, boolean preview) {
		List<String> out = new ArrayList<>();
		String name = biome(mc);
		out.add(name.isEmpty() ? (preview ? "Plains" : "") : name);
		if (dimension.value) {
			String dim = dimensionName(mc);
			out.add(dim.isEmpty() ? (preview ? "Overworld" : "") : dim);
		}
		return out;
	}
}
