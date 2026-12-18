package gg.mangoclient.mangoconfig;

import java.util.List;
import net.minecraft.world.entity.item.ItemEntity;

/**
 * Loot Beams: a thin glowing shaft and a ground glow over every dropped item, coloured by
 * its {@link LootTiers tier}. The settings live here for every 26.x build;
 * the renderer (and with it the card, see {@code Compat.LOOT_BEAMS}) only
 * exists from 26.3 on (src/compat/c2 and c3, LootBeamLevelMixin and
 * world/LootBeamGeometry).
 */
public final class LootBeams {
	private LootBeams() {
	}

	public static final Option.Bool enabled = new Option.Bool("lootBeams", "Loot Beams", false);
	public static final Option.Choice minTier = new Option.Choice("lootBeamsMinTier", "Minimum tier", 0,
		"Common", "Uncommon", "Rare", "Epic", "Legendary");
	public static final Option.Range height = new Option.Range("lootBeamsHeight", "Beam height", 5, 1, 8, " blocks");
	public static final Option.Range distance =
		new Option.Range("lootBeamsDistance", "Max distance", 32, 8, 64, " blocks");

	/** Beam colour for a dropped item (opaque ARGB), or 0 when it gets none. */
	public static int colourFor(ItemEntity entity) {
		if (!enabled.value) return 0;
		var stack = entity.getItem();
		if (stack.isEmpty()) return 0;
		int tier = LootTiers.tier(stack);
		return tier < minTier.index ? 0 : LootTiers.colour(tier);
	}

	public static boolean inRange(double distanceSq) {
		double max = distance.get();
		return distanceSq <= max * max;
	}

	/** Everything that must be written to the config file. */
	public static List<Option> all() {
		return List.of(enabled, minTier, height, distance);
	}
}
