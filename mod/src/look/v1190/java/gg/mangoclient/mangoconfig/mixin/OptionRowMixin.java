package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.gui.DrawContext;
import gg.mangoclient.mangoconfig.look.OptionRows;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** One option's row: its name on the left, its control on the right (see OptionRows). 1.19-1.19.3. */
@Mixin(targets = "net.minecraft.client.gui.widget.ButtonListWidget$ButtonEntry")
public abstract class OptionRowMixin {
	@Shadow
	@Final
	List<ClickableWidget> buttons;

	@Inject(method = "render", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$settingRow(MatrixStack matrices, int index, int y, int x, int entryWidth, int entryHeight, int mouseX, int mouseY,
		boolean hovered, float delta, CallbackInfo ci) {
		if (buttons.size() != 1 || !OptionRows.active()) return;
		OptionRows.render(new DrawContext(matrices), x, y, entryWidth - 4, entryHeight, buttons.get(0), mouseX, mouseY, delta);
		ci.cancel();
	}
}
