package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.WebTitleScreen;
import gg.mangoclient.mangoconfig.Visuals;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 26.2+: screens are opened by Gui, which took them over from the client. */
@Mixin(net.minecraft.client.gui.Gui.class)
public class ScreenHookMixin {
	// MangoClient's own home screen, every time vanilla would show its title
	// screen - including a null screen outside a world, which vanilla turns into
	// a title screen further down this same method. Not where it is drawn on
	// vanilla's own title screen instead (Compat.TITLE_IN_PLACE).
	@ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
	private Screen mangoconfig$homeScreen(Screen screen) {
		if (gg.mangoclient.mangoconfig.compat.Compat.TITLE_IN_PLACE) return screen;
		if (screen instanceof TitleScreen || (screen == null && Minecraft.getInstance().level == null)) return new gg.mangoclient.mangoconfig.MangoTitleScreen(); // the Java one: Minecraft's font (the page could only have ours)
		return screen;
	}

	@Inject(method = "setScreen", at = @At("RETURN"))
	private void mangoconfig$screenScale(Screen screen, CallbackInfo ci) {
		Visuals.applyGuiScale(Minecraft.getInstance());
	}
}
