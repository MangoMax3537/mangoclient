package gg.mangoclient.mangoconfig.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import gg.mangoclient.mangoconfig.Pvp;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Lower shield for 26.3+: the first-person hands work from render states, so the player is the local one. */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public class HeldItemRendererMixin {
	@ModifyVariable(method = "submitArmWithItem", at = @At("HEAD"), ordinal = 3, argsOnly = true)
	private float mangoconfig$lowerShield(float equipProgress, PlayerRenderState playerState,
			FirstPersonHandsAndItemsRenderState handsState, float tickDelta, float pitch, InteractionHand hand,
			float swingProgress, ItemStack item, float equipProgressArg, PoseStack matrices,
			SubmitNodeCollector queue, int light) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player != null && item.is(Items.SHIELD) && player.isUsingItem() && player.getUsedItemHand() == hand) {
			return equipProgress + Pvp.shieldOffset();
		}
		return equipProgress;
	}
}
