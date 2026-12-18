package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.web.OptionRows;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ClickableWidget;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** One option's row: its name on the left, its control on the right (see OptionRows). 1.21.6-1.21.8. */
@Mixin(targets = "net.minecraft.client.gui.widget.OptionListWidget$WidgetEntry")
public abstract class OptionRowMixin {
	@Shadow
	@Final
	private List<ClickableWidget> widgets;

	@Shadow
	@Final
	private Screen screen;

	@Inject(method = "render", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$settingRow(DrawContext ctx, int index, int y, int x, int entryWidth, int entryHeight, int mouseX, int mouseY, boolean hovered,
		float delta, CallbackInfo ci) {
		if (widgets.size() != 1 || !OptionRows.active(screen)) return;
		// the row as the list hands it over (its left already inset by 2, its height without the 4 px gap); the content kept off the
		// right edge by the same 2 px, as the later versions do it
		OptionRows.render(ctx, x, y, entryWidth - 4, entryHeight, widgets.get(0), mouseX, mouseY, delta);
		ci.cancel();
	}
}
