package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.Visuals;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.scores.Objective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Marks the scoreboard while it draws, so DrawContextMixin can make its
 * background see-through. Vanilla fills it from inside a lambda in some
 * versions; a scope around the whole method catches those too.
 */
@Mixin(Hud.class)
public class InGameHudVisualsMixin {
	@Inject(method = "displayScoreboardSidebar(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/world/scores/Objective;)V", at = @At("HEAD"))
	private void mangoconfig$scoreboardEnter(GuiGraphicsExtractor context, Objective objective, CallbackInfo ci) {
		Visuals.scope = Visuals.Scope.SCOREBOARD;
	}

	@Inject(method = "displayScoreboardSidebar(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/world/scores/Objective;)V", at = @At("RETURN"))
	private void mangoconfig$scoreboardLeave(GuiGraphicsExtractor context, Objective objective, CallbackInfo ci) {
		Visuals.scope = Visuals.Scope.NONE;
	}
}
