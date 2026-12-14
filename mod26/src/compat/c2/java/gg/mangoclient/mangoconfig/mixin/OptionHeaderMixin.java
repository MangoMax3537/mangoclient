package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.web.OptionRows;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.FocusableTextWidget;
import net.minecraft.client.gui.components.OptionsList;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A section heading of vanilla's option screens on the left, like the launcher's settings sections. 26.3. */
@Mixin(targets = "net.minecraft.client.gui.components.OptionsList$HeaderEntry")
public abstract class OptionHeaderMixin implements gg.mangoclient.mangoconfig.web.VanillaOptions.HeaderView {
	@Shadow
	@Final
	private Screen screen;

	@Shadow
	@Final
	private FocusableTextWidget widget;

	@Override
	public net.minecraft.network.chat.Component mangoconfig$title() {
		return widget.getMessage();
	}

	@Inject(method = "extractContent", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$sectionHeading(GuiGraphicsExtractor ctx, int mouseX, int mouseY, boolean hovered, float delta, CallbackInfo ci) {
		if (!OptionRows.active(screen)) return;
		// the row's bounds (the entry is a widget); its content is inset by the list's 2 px padding, as vanilla does it
		net.minecraft.client.gui.layouts.LayoutElement b = (net.minecraft.client.gui.layouts.LayoutElement) (Object) this;
		OptionRows.header(ctx, b.getX() + 2, b.getY() + 2, b.getHeight() - 4, widget.getMessage());
		ci.cancel();
	}
}
