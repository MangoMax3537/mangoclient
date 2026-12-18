package gg.mangoclient.mangoconfig.mixin;

import com.mojang.renderpearl.api.commands.RenderPass;
import gg.mangoclient.mangoconfig.world.LootBeamGeometry;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Loot Beams (26.4): the beams are submitted once per frame for the whole
 * level, and on frames that have any, the classic-transparency pass runs its
 * "after terrain" feature phase (translucent particles and the beams) at its
 * very end, behind clouds, weather and the world border instead of before
 * them, so those no longer paint over the beams. Frames without beams keep
 * vanilla's order. Improved transparency (OIT) needs nothing here.
 */
@Mixin(LevelRenderer.class)
public abstract class LootBeamLevelMixin {
	@Inject(method = "submitFeatures(Lnet/minecraft/client/renderer/state/level/LevelRenderState;Lnet/minecraft/client/renderer/SubmitNodeCollector;Z)V",
		at = @At("TAIL"))
	private void mangoconfig$lootBeams(LevelRenderState state, SubmitNodeCollector collector, boolean outlines, CallbackInfo ci) {
		LootBeamGeometry.onSubmitFeatures(collector, state.cameraRenderState);
	}

	@Redirect(method = "executeClassicTransparency(Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender;Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender$ImprovedFogTextures;Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher$PreparedFrame;Lcom/mojang/renderpearl/api/commands/RenderPass;Z)V",
		at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher$PreparedFrame;executeTranslucentAfterTerrain(Lcom/mojang/renderpearl/api/commands/RenderPass;)V"))
	private void mangoconfig$deferAfterTerrain(FeatureRenderDispatcher.PreparedFrame frame, RenderPass pass) {
		if (!LootBeamGeometry.deferAfterTerrain()) frame.executeTranslucentAfterTerrain(pass);
	}

	@Inject(method = "executeClassicTransparency(Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender;Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender$ImprovedFogTextures;Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher$PreparedFrame;Lcom/mojang/renderpearl/api/commands/RenderPass;Z)V",
		at = @At("RETURN"))
	private void mangoconfig$afterTerrainLast(ChunkSectionsToRender sections, ChunkSectionsToRender.ImprovedFogTextures fog,
			FeatureRenderDispatcher.PreparedFrame frame,
			RenderPass pass, boolean flag, CallbackInfo ci) {
		if (LootBeamGeometry.takeDeferred()) frame.executeTranslucentAfterTerrain(pass);
	}
}
