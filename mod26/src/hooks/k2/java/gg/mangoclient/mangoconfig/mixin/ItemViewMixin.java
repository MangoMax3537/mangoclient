package gg.mangoclient.mangoconfig.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import gg.mangoclient.mangoconfig.Visuals;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Item View for 26.3+, where the first-person hands moved to their own
 * renderer and work from render states; the arm comes from the local player.
 */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public class ItemViewMixin {
	@Unique
	private boolean mangoconfig$pushed;

	@Inject(method = "submitArmWithItem", at = @At("HEAD"))
	private void mangoconfig$offset(CallbackInfo ci, @Local(argsOnly = true) InteractionHand hand,
			@Local(argsOnly = true) PoseStack matrices) {
		mangoconfig$pushed = false;
		if (!Visuals.itemView.value) return;
		int x = Visuals.itemX.get(), y = Visuals.itemY.get(), z = Visuals.itemZ.get();
		if (x == 0 && y == 0 && z == 0) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		HumanoidArm arm = hand == InteractionHand.MAIN_HAND ? mc.player.getMainArm() : mc.player.getMainArm().getOpposite();
		float side = arm == HumanoidArm.RIGHT ? 1f : -1f;
		matrices.pushPose();
		matrices.translate(side * x / 100f, y / 100f, -z / 100f);
		mangoconfig$pushed = true;
	}

	@Inject(method = "submitArmWithItem", at = @At("RETURN"))
	private void mangoconfig$offsetEnd(CallbackInfo ci, @Local(argsOnly = true) PoseStack matrices) {
		if (mangoconfig$pushed) matrices.popPose();
		mangoconfig$pushed = false;
	}

	@Inject(method = "submitArmWithItem",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"))
	private void mangoconfig$size(CallbackInfo ci, @Local(argsOnly = true) PoseStack matrices) {
		float s = Visuals.itemScale();
		if (s != 1f) matrices.scale(s, s, s);
	}

	@ModifyVariable(method = "submitArmWithItem", at = @At("HEAD"), ordinal = 3, argsOnly = true)
	private float mangoconfig$noSwitch(float equipProgress) {
		return Visuals.itemView.value && Visuals.noSwitchAnimation.value ? 0f : equipProgress;
	}
}
