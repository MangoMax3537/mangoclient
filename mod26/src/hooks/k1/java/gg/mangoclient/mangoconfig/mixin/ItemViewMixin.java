package gg.mangoclient.mangoconfig.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import gg.mangoclient.mangoconfig.Visuals;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Item View: where the first-person item sits, how big it is, and whether it
 * rises into view on a switch.
 *
 * The arguments are picked by type rather than listed, because the last few
 * changed type twice (VertexConsumerProvider, then a render command queue in
 * 1.21.9); the ones used here have kept their place since 1.20.5.
 *
 * The offset is a translation around everything vanilla does, so the swing
 * and bob stay vanilla's. The size cannot go there: scaling everything about
 * the eye draws the exact same picture, so it is applied right before the
 * item model, about the item itself, and vanilla's own pop takes it back off.
 */
@Mixin(ItemInHandRenderer.class)
public class ItemViewMixin {
	@Unique
	private boolean mangoconfig$pushed;

	@Inject(method = {"renderArmWithItem", "submitArmWithItem"}, at = @At("HEAD"))
	private void mangoconfig$offset(CallbackInfo ci, @Local(argsOnly = true) AbstractClientPlayer player,
			@Local(argsOnly = true) InteractionHand hand, @Local(argsOnly = true) PoseStack matrices) {
		mangoconfig$pushed = false;
		if (!Visuals.itemView.value) return;
		int x = Visuals.itemX.get(), y = Visuals.itemY.get(), z = Visuals.itemZ.get();
		if (x == 0 && y == 0 && z == 0) return;
		HumanoidArm arm = hand == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
		float side = arm == HumanoidArm.RIGHT ? 1f : -1f;
		matrices.pushPose();
		matrices.translate(side * x / 100f, y / 100f, -z / 100f);
		mangoconfig$pushed = true;
	}

	@Inject(method = {"renderArmWithItem", "submitArmWithItem"}, at = @At("RETURN"))
	private void mangoconfig$offsetEnd(CallbackInfo ci, @Local(argsOnly = true) PoseStack matrices) {
		if (mangoconfig$pushed) matrices.popPose();
		mangoconfig$pushed = false;
	}

	@Inject(method = {"renderArmWithItem", "submitArmWithItem"},
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderItem"))
	private void mangoconfig$size(CallbackInfo ci, @Local(argsOnly = true) PoseStack matrices) {
		float s = Visuals.itemScale();
		if (s != 1f) matrices.scale(s, s, s);
	}

	// The fourth float argument is the equip progress: 0 is fully raised.
	@ModifyVariable(method = {"renderArmWithItem", "submitArmWithItem"}, at = @At("HEAD"), ordinal = 3, argsOnly = true)
	private float mangoconfig$noSwitch(float equipProgress) {
		return Visuals.itemView.value && Visuals.noSwitchAnimation.value ? 0f : equipProgress;
	}
}
