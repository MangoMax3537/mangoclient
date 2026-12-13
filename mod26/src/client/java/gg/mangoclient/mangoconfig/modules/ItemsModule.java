package gg.mangoclient.mangoconfig.modules;

import gg.mangoclient.mangoconfig.Option;
import gg.mangoclient.mangoconfig.TextModule;
import gg.mangoclient.mangoconfig.compat.Compat;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.ItemStack;

/**
 * How much of what the player is carrying.
 *
 * Counting arrows across the whole inventory is the point: vanilla only shows
 * the stack in a slot, and running dry mid-fight is how bow fights are lost.
 */
public class ItemsModule extends TextModule {
	private final Option.Bool arrows = new Option.Bool("arrows", "Arrows", true);
	private final Option.Bool held = new Option.Bool("held", "Held stack", false);
	private final Option.Bool offhand = new Option.Bool("offhand", "Off-hand", false);

	public ItemsModule() {
		super("items", "Items", "What you are carrying, counted.", false, 0.86f, 0.14f);
		options.add(arrows);
		options.add(held);
		options.add(offhand);
	}

	private int arrowCount(LocalPlayer player) {
		int total = 0;
		for (ItemStack stack : Compat.mainStacks(player.getInventory())) {
			if (stack.getItem() instanceof ArrowItem) total += stack.getCount();
		}
		ItemStack off = player.getOffhandItem();
		if (off.getItem() instanceof ArrowItem) total += off.getCount();
		return total;
	}

	private static String describe(ItemStack stack) {
		if (stack.isEmpty()) return "empty";
		String name = stack.getHoverName().getString();
		return stack.getCount() > 1 ? stack.getCount() + "x " + name : name;
	}

	@Override
	protected List<String> lines(Minecraft mc, boolean preview) {
		List<String> out = new ArrayList<>();
		LocalPlayer player = mc.player;
		if (player == null) {
			if (preview) out.add("64 arrows");
			return out;
		}

		if (arrows.value) {
			int count = arrowCount(player);
			out.add(count + (count == 1 ? " arrow" : " arrows"));
		}
		if (held.value) out.add(describe(player.getMainHandItem()));
		if (offhand.value) out.add(describe(player.getOffhandItem()));
		if (out.isEmpty() && preview) out.add("64 arrows");
		return out;
	}
}
