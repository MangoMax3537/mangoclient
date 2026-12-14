package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.web.OptionRows;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.OptionListWidget;
import net.minecraft.client.gui.widget.TextWidget;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A section heading of vanilla's option screens on the left, like the launcher's settings sections. 1.21.11. */
@Mixin(targets = "net.minecraft.client.gui.widget.OptionListWidget$Header")
public abstract class OptionHeaderMixin implements gg.mangoclient.mangoconfig.web.VanillaOptions.HeaderView {
	@Shadow
	@Final
	private Screen parent;

	@Shadow
	@Final
	private TextWidget title;

	@Override
	public net.minecraft.text.Text mangoconfig$title() {
		return title.getMessage();
	}

	@Inject(method = "render", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$sectionHeading(DrawContext ctx, int mouseX, int mouseY, boolean hovered, float delta, CallbackInfo ci) {
		if (!OptionRows.active(parent)) return;
		// the row's bounds (the entry is a widget); its content is inset by the list's 2 px padding, as vanilla does it
		net.minecraft.client.gui.widget.Widget b = (net.minecraft.client.gui.widget.Widget) (Object) this;
		OptionRows.header(ctx, b.getX() + 2, b.getY() + 2, b.getHeight() - 4, title.getMessage());
		ci.cancel();
	}
}
