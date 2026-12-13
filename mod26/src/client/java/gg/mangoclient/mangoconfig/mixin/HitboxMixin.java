package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.Visuals;
import net.minecraft.client.renderer.debug.EntityHitboxDebugRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Hitboxes, 1.21.11+: drawn as gizmos - every box through DrawStyle.stroked
 * and the look vector as an arrow, both with an ARGB colour.
 */
@Mixin(EntityHitboxDebugRenderer.class)
public class HitboxMixin {
	@ModifyArg(method = "showHitboxes", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/gizmos/GizmoStyle;stroke(I)Lnet/minecraft/gizmos/GizmoStyle;"))
	private int mangoconfig$box(int colour) {
		return Visuals.hitbox(colour);
	}

	@ModifyArg(method = "showHitboxes", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/gizmos/Gizmos;arrow(Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;I)Lnet/minecraft/gizmos/GizmoProperties;"),
		index = 2)
	private int mangoconfig$look(int colour) {
		return Visuals.hitbox(colour);
	}
}
