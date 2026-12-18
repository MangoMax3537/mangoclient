package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.web.OptionRows;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.OptionsList;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** One option's row: its name on the left, its control on the right (see OptionRows). 26.4 (rows draw without mouse args). */
@Mixin(targets = "net.minecraft.client.gui.components.OptionsList$Entry")
public abstract class OptionRowMixin {
	@Shadow
	@Final
	private List<OptionsList.OptionInstanceWidget> children;

	@Shadow
	@Final
	private Screen screen;

	@Inject(method = "extractContent", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$settingRow(GuiGraphicsExtractor ctx, boolean hovered, CallbackInfo ci) {
		if (children.size() != 1 || !OptionRows.active(screen)) return;
		// the row's bounds (the entry is a widget); its content is inset by the list's 2 px padding, as vanilla does it
		net.minecraft.client.gui.layouts.LayoutElement b = (net.minecraft.client.gui.layouts.LayoutElement) (Object) this;
		OptionRows.render(ctx, b.getX() + 2, b.getY() + 2, b.getWidth() - 4, b.getHeight() - 4, children.get(0).widget());
		ci.cancel();
	}
}
