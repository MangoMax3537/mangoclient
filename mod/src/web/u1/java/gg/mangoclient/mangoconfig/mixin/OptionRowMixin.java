package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.web.OptionRows;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.OptionListWidget;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** One option's row: its name on the left, its control on the right (see OptionRows). 1.21.11. */
@Mixin(targets = "net.minecraft.client.gui.widget.OptionListWidget$WidgetEntry")
public abstract class OptionRowMixin implements gg.mangoclient.mangoconfig.web.VanillaOptions.RowView {
	@Shadow
	@Final
	List<OptionListWidget.OptionAssociatedWidget> widgets;

	@Shadow
	@Final
	private Screen screen;

	@Override
	public java.util.List<net.minecraft.client.gui.widget.ClickableWidget> mangoconfig$widgets() {
		return widgets.stream().map(OptionListWidget.OptionAssociatedWidget::widget).toList();
	}

	@Inject(method = "render", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$settingRow(DrawContext ctx, int mouseX, int mouseY, boolean hovered, float delta, CallbackInfo ci) {
		if (widgets.size() != 1 || !OptionRows.active(screen)) return;
		// the row's bounds (the entry is a widget); its content is inset by the list's 2 px padding, as vanilla does it
		net.minecraft.client.gui.widget.Widget b = (net.minecraft.client.gui.widget.Widget) (Object) this;
		OptionRows.render(ctx, b.getX() + 2, b.getY() + 2, b.getWidth() - 4, b.getHeight() - 4, widgets.get(0).widget(), mouseX, mouseY, delta);
		ci.cancel();
	}
}
