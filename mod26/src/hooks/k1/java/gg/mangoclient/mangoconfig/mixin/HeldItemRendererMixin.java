package gg.mangoclient.mangoconfig.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import gg.mangoclient.mangoconfig.Pvp;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Lower Shield: the first-person shield sits further down while blocking.
 *
 * Vanilla already lowers a hand by its "equip progress" while items swap;
 * adding to that number for a blocking shield reuses the exact translation
 * vanilla applies, so nothing new is pushed onto any matrix and the animation
 * in and out of blocking stays vanilla's own.
 */
@Mixin(ItemInHandRenderer.class)
public class HeldItemRendererMixin {
	@ModifyVariable(method = {"renderArmWithItem", "submitArmWithItem"}, at = @At("HEAD"), ordinal = 3, argsOnly = true)
	private float mangoconfig$lowerShield(float equipProgress, AbstractClientPlayer player, float tickDelta,
			float pitch, InteractionHand hand, float swingProgress, ItemStack item, float equipProgressArg,
			PoseStack matrices, SubmitNodeCollector queue, int light) {
		if (item.is(Items.SHIELD) && player.isUsingItem() && player.getUsedItemHand() == hand) {
			return equipProgress + Pvp.shieldOffset();
		}
		return equipProgress;
	}
}
