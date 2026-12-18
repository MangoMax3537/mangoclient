package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.VanillaSkin;
import gg.mangoclient.mangoconfig.web.MenuFont;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Every piece of text a menu draws ends in one of these: inside a menu, the launcher's typeface and no shadow. 26.1-26.2 (26.1.x has these fields public, 26.2 private; the private shadows match both). */
@Mixin(GuiTextRenderState.class)
public class MenuTextMixin {
	@Shadow
	@Final
	@Mutable
	private FormattedCharSequence text;

	@Shadow
	@Final
	@Mutable
	private boolean dropShadow;

	@Inject(method = "<init>", at = @At("RETURN"))
	private void mangoconfig$launcherText(CallbackInfo ci) {
		if (!VanillaSkin.inScreen) return;
		this.text = MenuFont.of(this.text);
		this.dropShadow = false;
	}
}
