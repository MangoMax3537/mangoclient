package gg.mangoclient.mangoconfig.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import gg.mangoclient.mangoconfig.Visuals;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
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
@Mixin(HeldItemRenderer.class)
public class ItemViewMixin {
	@Unique
	private boolean mangoconfig$pushed;

	@Inject(method = "renderFirstPersonItem", at = @At("HEAD"))
	private void mangoconfig$offset(CallbackInfo ci, @Local(argsOnly = true) AbstractClientPlayerEntity player,
			@Local(argsOnly = true) Hand hand, @Local(argsOnly = true) MatrixStack matrices) {
		mangoconfig$pushed = false;
		if (!Visuals.itemView.value) return;
		int x = Visuals.itemX.get(), y = Visuals.itemY.get(), z = Visuals.itemZ.get();
		if (x == 0 && y == 0 && z == 0) return;
		Arm arm = hand == Hand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
		float side = arm == Arm.RIGHT ? 1f : -1f;
		matrices.push();
		matrices.translate(side * x / 100f, y / 100f, -z / 100f);
		mangoconfig$pushed = true;
	}

	@Inject(method = "renderFirstPersonItem", at = @At("RETURN"))
	private void mangoconfig$offsetEnd(CallbackInfo ci, @Local(argsOnly = true) MatrixStack matrices) {
		if (mangoconfig$pushed) matrices.pop();
		mangoconfig$pushed = false;
	}

	@Inject(method = "renderFirstPersonItem",
		at = @At(value = "INVOKE", target = gg.mangoclient.mangoconfig.compat.Compat.HELD_RENDER_ITEM))
	private void mangoconfig$size(CallbackInfo ci, @Local(argsOnly = true) MatrixStack matrices) {
		float s = Visuals.itemScale();
		if (s != 1f) matrices.scale(s, s, s);
	}

	// The fourth float argument is the equip progress: 0 is fully raised.
	@ModifyVariable(method = "renderFirstPersonItem", at = @At("HEAD"), ordinal = 3, argsOnly = true)
	private float mangoconfig$noSwitch(float equipProgress) {
		return Visuals.itemView.value && Visuals.noSwitchAnimation.value ? 0f : equipProgress;
	}
}
