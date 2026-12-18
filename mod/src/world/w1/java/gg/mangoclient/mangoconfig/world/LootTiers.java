package gg.mangoclient.mangoconfig.world;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Rarity;

/**
 * How valuable a stack looks on the ground: five tiers, each with its colour.
 *
 * The rules run top to bottom and the first match wins, so the id rules decide
 * before enchantments do: enchanted netherite stays Legendary, enchanted
 * diamond stays Epic, and anything else enchanted is Rare.
 */
public final class LootTiers {
	private LootTiers() {
	}

	public enum Tier {
		COMMON(0x8A8F98), UNCOMMON(0x55D66B), RARE(0x4AA3FF), EPIC(0xB45CFF), LEGENDARY(0xFFC83D);

		/** RGB, no alpha. */
		public final int rgb;

		Tier(int rgb) {
			this.rgb = rgb;
		}
	}

	public static Tier of(ItemStack stack) {
		String id = Registries.ITEM.getId(stack.getItem()).getPath();

		if (id.contains("netherite") || id.equals("enchanted_golden_apple") || id.equals("mace")
				|| id.equals("dragon_egg") || id.equals("totem_of_undying") || id.equals("nether_star")
				|| id.equals("beacon") || id.equals("elytra") || id.equals("heavy_core") || id.equals("trident")) {
			return Tier.LEGENDARY;
		}
		if (id.contains("diamond") || id.equals("golden_apple") || id.endsWith("shulker_box")
				|| id.equals("enchanted_book") || id.equals("emerald") || id.equals("emerald_block")) {
			return Tier.EPIC;
		}
		// The stack's own rarity component, not getRarity(): that one is raised
		// by enchantments, which are judged here on their own.
		Rarity rarity = stack.getOrDefault(DataComponentTypes.RARITY, Rarity.COMMON);
		if (stack.hasGlint() || stack.hasEnchantments() || id.equals("experience_bottle") || id.equals("ender_pearl")
				|| rarity == Rarity.RARE || rarity == Rarity.EPIC) {
			return Tier.RARE;
		}
		// Gear by material, before the generic iron_/gold_ rule: iron gear is Rare, copper and chainmail
		// gear Uncommon; iron ingots, nuggets, blocks and ores stay Uncommon, leather stays Common.
		if (isGear(id)) {
			if (id.startsWith("iron_")) return Tier.RARE;
			if (id.startsWith("copper_") || id.startsWith("chainmail_")) return Tier.UNCOMMON;
		}
		if (id.contains("iron_") || id.contains("golden_") || id.contains("gold_") || id.endsWith("_ore")
				|| id.startsWith("raw_") || rarity == Rarity.UNCOMMON) {
			return Tier.UNCOMMON;
		}
		return Tier.COMMON;
	}

	private static final String[] GEAR = {
		"_sword", "_pickaxe", "_axe", "_shovel", "_hoe", "_spear", "_helmet", "_chestplate", "_leggings", "_boots"
	};

	private static boolean isGear(String id) {
		for (String suffix : GEAR) {
			if (id.endsWith(suffix)) return true;
		}
		return false;
	}
}
