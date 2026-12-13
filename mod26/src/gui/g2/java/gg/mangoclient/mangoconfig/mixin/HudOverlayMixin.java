package gg.mangoclient.mangoconfig.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import gg.mangoclient.mangoconfig.Mods;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The parts of the vanilla HUD a player may want gone, and the crosshair they
 * may want replaced.
 *
 * Every hook does the same thing: if the setting is off, vanilla draws as it
 * always has and this class costs one field read.
 */
@Mixin(Hud.class)
public class HudOverlayMixin {
	@Inject(method = "extractCrosshair", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$crosshair(CallbackInfo ci, @Local(argsOnly = true) GuiGraphicsExtractor context) {
		if (!Mods.crosshair.value) return;
		// Vanilla's own first-person check sits inside the method this replaces,
		// so third person is this mod's to decide - and by default it stays
		// vanilla-like: no crosshair while the camera is behind you.
		if (Mods.crosshairHideThirdPerson.value
			&& !Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
			ci.cancel();
			return;
		}
		Mods.renderCrosshair(context);
		ci.cancel();
	}

	// Two methods share this name; the one that takes the tick counter is the
	// one the HUD calls.
	@Inject(
		method = {"extractScoreboardSidebar(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V", "extractScoreboardSidebar(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"},
		at = @At("HEAD"), cancellable = true)
	private void mangoconfig$scoreboard(CallbackInfo ci, @Local(argsOnly = true) GuiGraphicsExtractor context) {
		if (Mods.hideScoreboard.value) ci.cancel();
	}

	@Inject(method = "extractEffects", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$effectIcons(CallbackInfo ci, @Local(argsOnly = true) GuiGraphicsExtractor context) {
		if (Mods.hideEffectIcons.value) ci.cancel();
	}

	@Inject(method = "extractPortalOverlay", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$portalOverlay(GuiGraphicsExtractor context, float nauseaStrength, CallbackInfo ci) {
		if (Mods.hidePortalOverlay.value) ci.cancel();
	}

	@Inject(method = "extractConfusionOverlay", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$nausea(GuiGraphicsExtractor context, float strength, CallbackInfo ci) {
		if (Mods.hideNausea.value) ci.cancel();
	}

	@Inject(method = "extractSelectedItemName", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$itemName(GuiGraphicsExtractor context, CallbackInfo ci) {
		if (Mods.hideItemName.value) ci.cancel();
	}
}
