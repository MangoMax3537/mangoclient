package gg.mangoclient.mangoconfig.mixin;

import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** addFeature is protected; the cosmetics layer is added from outside. */
@Mixin(LivingEntityRenderer.class)
public interface LivingRendererInvoker {
	@SuppressWarnings("rawtypes")
	@Invoker("addLayer")
	boolean mangoconfig$addFeature(RenderLayer feature);
}
