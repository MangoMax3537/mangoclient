package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.Visuals;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Smooth chat: notes when a line arrives, so the HUD can slide it in. */
@Mixin(ChatComponent.class)
public class ChatHudMixin {
	@Inject(method = "addMessageToDisplayQueue", at = @At("HEAD"))
	private void mangoconfig$newLine(GuiMessage message, CallbackInfo ci) {
		Visuals.onChatLine();
	}
}
