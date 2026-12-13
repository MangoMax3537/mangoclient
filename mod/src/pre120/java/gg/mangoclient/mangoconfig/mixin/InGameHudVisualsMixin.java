package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.Visuals;
import net.minecraft.client.gui.hud.InGameHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The scoreboard restyle's scope, pre-1.20: one renderScoreboardSidebar, on a MatrixStack. */
@Mixin(InGameHud.class)
public class InGameHudVisualsMixin {
	@Inject(method = "renderScoreboardSidebar", at = @At("HEAD"))
	private void mangoconfig$scoreboardEnter(CallbackInfo ci) {
		Visuals.scope = Visuals.Scope.SCOREBOARD;
	}

	@Inject(method = "renderScoreboardSidebar", at = @At("RETURN"))
	private void mangoconfig$scoreboardLeave(CallbackInfo ci) {
		Visuals.scope = Visuals.Scope.NONE;
	}
}
