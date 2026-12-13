package gg.mangoclient.mangoconfig.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import gg.mangoclient.mangoconfig.world.HologramDrawer;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Sky Lyrics as holograms: drawn in the main world pass, after the solid
 * terrain and entities and before water and glass, so hills hide them and
 * water still draws over them. method_62214 is that pass (a lambda, so it
 * keeps its intermediary name); the "translucent" profiler section marks the
 * spot, the same one Fabric API's BEFORE_TRANSLUCENT event uses.
 *
 * The block outline is drawn in the same pass on every frame, so it is a
 * second way in should the first ever not match; the drawer draws once a frame.
 */
@Mixin(LevelRenderer.class)
public class HologramMixin {
	@Inject(method = "lambda$addMainPass$0", require = 0,
		at = @At(value = "INVOKE_STRING", target = "Lnet/minecraft/util/profiling/ProfilerFiller;push(Ljava/lang/String;)V", args = "ldc=translucent"))
	private void mangoconfig$beforeTranslucent(CallbackInfo ci) {
		mainHook = true;
		HologramDrawer.draw();
	}

	/** Called twice a frame, before and after the translucent layer; the first is ours. */
	@Inject(method = "renderBlockOutline", at = @At("HEAD"), require = 0)
	private void mangoconfig$withOutline(CallbackInfo ci, @Local(argsOnly = true) boolean translucent) {
		if (!mainHook && !translucent) HologramDrawer.draw();
	}

	@org.spongepowered.asm.mixin.Unique
	private static boolean mainHook;
}
