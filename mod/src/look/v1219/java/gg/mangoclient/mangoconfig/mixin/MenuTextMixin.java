package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.VanillaSkin;
import gg.mangoclient.mangoconfig.web.MenuFont;
import net.minecraft.client.gui.render.state.TextGuiElementRenderState;
import net.minecraft.text.OrderedText;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Every piece of text a menu draws (labels, titles, body text, buttons) ends in one of these: inside a menu it is set in the
 * launcher's typeface and drawn without a shadow, like the launcher's own text. 1.21.9-1.21.10.
 */
@Mixin(TextGuiElementRenderState.class)
public class MenuTextMixin {
	@Shadow
	@Final
	@Mutable
	public OrderedText orderedText;

	@Shadow
	@Final
	@Mutable
	public boolean shadow;

	@Inject(method = "<init>", at = @At("RETURN"))
	private void mangoconfig$launcherText(CallbackInfo ci) {
		if (!VanillaSkin.inScreen) return;
		this.orderedText = MenuFont.of(this.orderedText);
		this.shadow = false;
	}
}
