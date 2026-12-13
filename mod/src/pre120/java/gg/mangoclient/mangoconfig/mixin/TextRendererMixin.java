package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.Visuals;
import net.minecraft.client.font.TextRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Pre-1.20 only: text colour and shadow for the restyled vanilla HUD parts.
 * Every draw call ends in one of the two drawInternal methods, whose first
 * int is the colour and whose first boolean is the shadow.
 */
@Mixin(TextRenderer.class)
public class TextRendererMixin {
	@ModifyVariable(method = "drawInternal", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private int mangoconfig$textColour(int colour) {
		return Visuals.scope == Visuals.Scope.NONE ? colour : Visuals.text(colour);
	}

	@ModifyVariable(method = "drawInternal", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private boolean mangoconfig$textShadow(boolean shadow) {
		return Visuals.scope == Visuals.Scope.NONE ? shadow : Visuals.shadow(shadow);
	}
}
