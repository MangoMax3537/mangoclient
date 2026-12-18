package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.ClientTheme;
import gg.mangoclient.mangoconfig.UiScreen;
import gg.mangoclient.mangoconfig.VanillaSkin;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.ingame.AbstractCommandBlockScreen;
import net.minecraft.client.gui.screen.ingame.AbstractSignEditScreen;
import net.minecraft.client.gui.screen.ingame.BookEditScreen;
import net.minecraft.client.gui.screen.ingame.BookScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.JigsawBlockScreen;
import net.minecraft.client.gui.screen.ingame.StructureBlockScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Marks the frame's screen drawing (see VanillaSkin.inScreen): only menus get the launcher's typeface, never the HUD nor what is part of playing (inventories, chat, signs, books). 1.21.9-1.21.10. */
@Mixin(Screen.class)
public class ScreenScopeMixin {
	/**
	 * A menu, as opposed to the game itself: inventories and containers, the chat, signs, books and command blocks keep
	 * Minecraft's own font (and tooltips drawn over them), like the HUD. Our own screens draw their own text.
	 */
	private static boolean menu(Object o) {
		return !(o instanceof UiScreen || o instanceof HandledScreen<?> || o instanceof ChatScreen || o instanceof AbstractSignEditScreen || o instanceof BookScreen || o instanceof BookEditScreen
			|| o instanceof AbstractCommandBlockScreen || o instanceof JigsawBlockScreen || o instanceof StructureBlockScreen);
	}

	@Inject(method = "renderWithTooltip", at = @At("HEAD"))
	private void mangoconfig$enter(DrawContext ctx, int mouseX, int mouseY, float delta, CallbackInfo ci) {
		// Minecraft's own font in every vanilla screen (decided 2026-12-14): only MangoConfig's own UI uses the launcher's typeface.
		// The flag stays (MenuTextMixin and MenuWidthMixin read it), it is just never on.
		VanillaSkin.inScreen = false && ClientTheme.vanillaSkin.get() && menu(this);
	}

	@Inject(method = "renderWithTooltip", at = @At("RETURN"))
	private void mangoconfig$leave(DrawContext ctx, int mouseX, int mouseY, float delta, CallbackInfo ci) {
		VanillaSkin.inScreen = false;
	}
}
