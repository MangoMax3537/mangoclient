package gg.mangoclient.mangoconfig.mixin;

import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** addFeature is protected; the cosmetics layer is added from outside. */
@Mixin(LivingEntityRenderer.class)
public interface LivingRendererInvoker {
	@SuppressWarnings("rawtypes")
	@Invoker("addFeature")
	boolean mangoconfig$addFeature(FeatureRenderer feature);
}
