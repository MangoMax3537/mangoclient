package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.Visuals;
import net.minecraft.client.gui.DrawableHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Pre-1.20 side of the tab/scoreboard/F3 restyle: vanilla's rectangles are
 * DrawableHelper.fill (the public MatrixStack form every version has). The text
 * half lives in TextRendererMixin.
 */
@Mixin(DrawableHelper.class)
public class DrawContextMixin {
	@ModifyVariable(method = "fill(Lnet/minecraft/client/util/math/MatrixStack;IIIII)V", at = @At("HEAD"), argsOnly = true, ordinal = 4)
	private static int mangoconfig$fillColour(int colour) {
		return Visuals.scope == Visuals.Scope.NONE ? colour : Visuals.fill(colour);
	}
}
