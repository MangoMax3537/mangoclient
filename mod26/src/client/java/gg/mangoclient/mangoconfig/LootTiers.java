package gg.mangoclient.mangoconfig;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;

/**
 * The rarity tier of a stack lying on the ground, for Loot Beams. The rules
 * run top to bottom and the first match wins, so an enchanted netherite sword
 * stays Legendary and an enchanted diamond pick stays Epic; any other enchanted
 * stack is Rare, as is iron gear. Nothing here allocates: the registry hands back the stack's
 * existing id and the checks are plain string tests on its path.
 */
public final class LootTiers {
	public static final int COMMON = 0;
	public static final int UNCOMMON = 1;
	public static final int RARE = 2;
	public static final int EPIC = 3;
	public static final int LEGENDARY = 4;

	/** Beam colours by tier, opaque RGB. */
	private static final int[] COLOURS = {0x8A8F98, 0x55D66B, 0x4AA3FF, 0xB45CFF, 0xFFC83D};

	private LootTiers() {
	}

	public static int colour(int tier) {
		return 0xFF000000 | COLOURS[tier];
	}

	public static int tier(ItemStack stack) {
		String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();

		if (id.equals("enchanted_golden_apple") || id.contains("netherite") || id.equals("mace")
			|| id.equals("dragon_egg") || id.equals("totem_of_undying") || id.equals("nether_star")
			|| id.equals("beacon") || id.equals("elytra") || id.equals("heavy_core") || id.equals("trident")) {
			return LEGENDARY;
		}
		if (id.contains("diamond") || id.equals("golden_apple") || id.endsWith("shulker_box")
			|| id.equals("enchanted_book") || id.equals("emerald") || id.equals("emerald_block")) {
			return EPIC;
		}
		// The stack's own rarity component, not getRarity(): that one already
		// bumps enchanted stacks, which the enchantment rule covers itself.
		Rarity rarity = stack.getOrDefault(DataComponents.RARITY, Rarity.COMMON);
		if (stack.hasFoil() || stack.isEnchanted() || id.equals("experience_bottle") || id.equals("ender_pearl")
			|| rarity == Rarity.RARE || rarity == Rarity.EPIC || (id.startsWith("iron_") && isGear(id))) {
			return RARE;
		}
		// Copper and chainmail gear sit with the iron and gold odds and ends; leather stays Common.
		if (((id.startsWith("copper_") || id.startsWith("chainmail_")) && isGear(id))
			|| id.contains("iron_") || id.contains("golden_") || id.contains("gold_") || id.endsWith("_ore")
			|| id.startsWith("raw_") || rarity == Rarity.UNCOMMON) {
			return UNCOMMON;
		}
		return COMMON;
	}

	/** Weapons, tools and armour, by the id's last word. */
	private static boolean isGear(String id) {
		return id.endsWith("_sword") || id.endsWith("_pickaxe") || id.endsWith("_axe") || id.endsWith("_shovel")
			|| id.endsWith("_hoe") || id.endsWith("_spear") || id.endsWith("_helmet") || id.endsWith("_chestplate")
			|| id.endsWith("_leggings") || id.endsWith("_boots");
	}
}
