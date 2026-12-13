package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.BundledAssets;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.Resource;

/**
 * Lets the game find this jar's own assets without Fabric API (see
 * BundledAssets). Only ever adds what is missing: anything a pack provides
 * under the same name still wins.
 */
@Mixin(MultiPackResourceManager.class)
public class ResourceManagerMixin {
	@Inject(method = "getResource", at = @At("RETURN"), cancellable = true)
	private void mangoconfig$bundled(Identifier id, CallbackInfoReturnable<Optional<Resource>> cir) {
		if (cir.getReturnValue().isEmpty()) {
			Optional<Resource> bundled = BundledAssets.get(id);
			if (bundled.isPresent()) cir.setReturnValue(bundled);
		}
	}

	@Inject(method = "listResources", at = @At("RETURN"), cancellable = true)
	private void mangoconfig$bundledListing(String startingPath, ResourceManager.Selector allowedPathPredicate,
			CallbackInfoReturnable<Map<Identifier, Resource>> cir) {
		Map<Identifier, Resource> bundled = BundledAssets.find(startingPath, allowedPathPredicate::isIncluded);
		if (bundled.isEmpty()) return;
		Map<Identifier, Resource> merged = new HashMap<>(bundled);
		merged.putAll(cir.getReturnValue());
		cir.setReturnValue(merged);
	}

	/** Fonts are loaded through this listing, every stack of a name at once. */
	@Inject(method = "listResourceStacks", at = @At("RETURN"), cancellable = true)
	private void mangoconfig$bundledStacks(String startingPath, ResourceManager.Selector allowedPathPredicate,
			CallbackInfoReturnable<Map<Identifier, List<Resource>>> cir) {
		Map<Identifier, Resource> bundled = BundledAssets.find(startingPath, allowedPathPredicate::isIncluded);
		if (bundled.isEmpty()) return;
		Map<Identifier, List<Resource>> merged = new HashMap<>(cir.getReturnValue());
		bundled.forEach((id, res) -> merged.putIfAbsent(id, List.of(res)));
		cir.setReturnValue(merged);
	}
}
