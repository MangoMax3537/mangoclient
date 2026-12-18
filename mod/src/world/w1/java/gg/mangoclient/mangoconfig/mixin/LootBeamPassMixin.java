package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.world.LootBeams;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.state.WorldRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Loot Beams: gathered with the entities (same frame and frustum), drawn in
 * the late_debug pass. That pass runs after translucent terrain, clouds,
 * weather and (on Fabulous) the transparency composite, and points the
 * output at the main framebuffer's colour and depth; method_75413 is its
 * renderer (a lambda, so it keeps its intermediary name). The beams go in
 * right after the colour and depth targets are set, at the first look at
 * vanilla's always-on-top gizmos (which may clear the depth buffer after).
 */
@Mixin(WorldRenderer.class)
public class LootBeamPassMixin {
	@Inject(method = "fillEntityRenderStates", at = @At("HEAD"), require = 0)
	private void mangoconfig$collectLootBeams(Camera camera, Frustum frustum, RenderTickCounter counter,
			WorldRenderState state, CallbackInfo ci) {
		LootBeams.collect(camera, frustum, counter);
	}

	@Inject(method = "method_75413", require = 0, at = @At(value = "INVOKE", ordinal = 0,
		target = "Lnet/minecraft/client/render/WorldRenderer$Gizmos;alwaysOnTopPrimitives()Lnet/minecraft/client/render/gizmo/GizmoDrawerImpl;"))
	private void mangoconfig$drawLootBeams(CallbackInfo ci) {
		LootBeams.draw();
	}
}
