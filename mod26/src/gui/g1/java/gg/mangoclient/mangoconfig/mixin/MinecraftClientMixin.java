package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.MangoConfig;
import gg.mangoclient.mangoconfig.Ping;
import gg.mangoclient.mangoconfig.RPCManager;
import gg.mangoclient.mangoconfig.Visuals;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The one client tick the mod needs, the GUI scale an inventory gets, and
 * the home screen that replaces vanilla's title screen.
 *
 * The HUD hook cannot carry the tick: it only fires with a world on screen,
 * and sitting in the main menu is a state Discord should show as much as any
 * other. The client tick runs either way, and all this does with it is hand
 * over the client - the work of deciding and sending is not done here.
 */
@Mixin(Minecraft.class)
public class MinecraftClientMixin {
	@Shadow public Screen screen;

	@Inject(method = "tick", at = @At("HEAD"))
	private void mangoconfig$clientTick(CallbackInfo ci) {
		Minecraft mc = (Minecraft) (Object) this;
		RPCManager.onClientTick(mc);
		Ping.onClientTick(mc);
		MangoConfig.audit(mc);
		gg.mangoclient.mangoconfig.WebMenuScreen.onClientTick(mc);
		gg.mangoclient.mangoconfig.Freelook.tick(mc);
	}

	// A window resize recomputes the scale from the setting; an open
	// inventory asks for its own instead.
	@ModifyArg(method = "resizeGui",
		at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/Window;calculateScale(IZ)I"),
		index = 0)
	private int mangoconfig$inventoryScale(int guiScale) {
		return Visuals.guiScaleFor(screen, guiScale);
	}
}
