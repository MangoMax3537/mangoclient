package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.Visuals;
import net.minecraft.client.gui.hud.DebugHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Custom F3, pre-1.20: the two columns are drawn by renderLeftText and renderRightText. */
@Mixin(DebugHud.class)
public class DebugHudMixin {
	@Inject(method = {"renderLeftText", "renderRightText"}, at = @At("HEAD"))
	private void mangoconfig$enter(CallbackInfo ci) {
		Visuals.scope = Visuals.Scope.F3;
	}

	@Inject(method = {"renderLeftText", "renderRightText"}, at = @At("RETURN"))
	private void mangoconfig$leave(CallbackInfo ci) {
		Visuals.scope = Visuals.Scope.NONE;
	}
}
