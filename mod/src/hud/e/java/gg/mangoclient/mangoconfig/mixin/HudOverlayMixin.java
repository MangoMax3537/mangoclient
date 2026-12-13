package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.Mods;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.gui.hud.InGameHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The parts of the vanilla HUD a player may want gone, and the crosshair they
 * may want replaced.
 *
 * 1.19 variant: as 1.20-1.20.4, on a MatrixStack instead of a DrawContext.
 *
 * Every hook does the same thing: if the setting is off, vanilla draws as it
 * always has and this class costs one field read.
 */
@Mixin(InGameHud.class)
public class HudOverlayMixin {
	@Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$crosshair(MatrixStack context, CallbackInfo ci) {
		if (!Mods.crosshair.value) return;
		// Vanilla's own first-person check sits inside the method this replaces,
		// so third person is this mod's to decide - and by default it stays
		// vanilla-like: no crosshair while the camera is behind you.
		if (Mods.crosshairHideThirdPerson.value
			&& !MinecraftClient.getInstance().options.getPerspective().isFirstPerson()) {
			ci.cancel();
			return;
		}
		Mods.renderCrosshair(new gg.mangoclient.mangoconfig.gui.DrawContext(context));
		ci.cancel();
	}

	@Inject(method = "renderScoreboardSidebar", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$scoreboard(MatrixStack context, net.minecraft.scoreboard.ScoreboardObjective objective, CallbackInfo ci) {
		if (Mods.hideScoreboard.value) ci.cancel();
	}

	@Inject(method = "renderStatusEffectOverlay", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$effectIcons(MatrixStack context, CallbackInfo ci) {
		if (Mods.hideEffectIcons.value) ci.cancel();
	}

	@Inject(method = "renderPortalOverlay", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$portalOverlay(CallbackInfo ci) {
		if (Mods.hidePortalOverlay.value) ci.cancel();
	}

	@Inject(method = "renderHeldItemTooltip", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$itemName(MatrixStack context, CallbackInfo ci) {
		if (Mods.hideItemName.value) ci.cancel();
	}
}
