package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.Visuals;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.gui.hud.InGameHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Smooth chat: the whole chat box is drawn a little low while a new line
 * arrives and eases back up, which reads as the line sliding in.
 */
@Mixin(InGameHud.class)
public class ChatSlideMixin {
	// Before 1.20.5 the chat has no method of its own on the HUD: it is one
	// call inside render, so the shift goes on either side of that call.
	@Unique private static final String CHAT = gg.mangoclient.mangoconfig.compat.Bridge.CHAT_RENDER;

	@Unique private boolean mangoconfig$chatShifted;

	@Inject(method = "render", at = @At(value = "INVOKE", target = CHAT))
	private void mangoconfig$slideEnter(MatrixStack context, float tickDelta, CallbackInfo ci) {
		float offset = Visuals.chatOffset();
		mangoconfig$chatShifted = offset > 0f;
		if (!mangoconfig$chatShifted) return;
		context.push();
		context.translate(0f, offset, 0f);
	}

	@Inject(method = "render", at = @At(value = "INVOKE", target = CHAT, shift = At.Shift.AFTER))
	private void mangoconfig$slideLeave(MatrixStack context, float tickDelta, CallbackInfo ci) {
		if (!mangoconfig$chatShifted) return;
		mangoconfig$chatShifted = false;
		context.pop();
	}
}
