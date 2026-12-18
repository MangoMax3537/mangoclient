package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.web.OptionRows;
import net.minecraft.client.gui.screen.option.GameOptionsScreen;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.OptionListWidget;
import net.minecraft.client.option.SimpleOption;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Vanilla's option screens: one option per row (not two side by side), in a wider column (see OptionRows). No addWidgetEntry with an option here (1.21.11 added it). 1.21.9-1.21.10. */
@Mixin(OptionListWidget.class)
public abstract class OptionListMixin {
	@Shadow
	@Final
	private GameOptionsScreen optionsScreen;

	@Shadow
	public abstract void addSingleOptionEntry(SimpleOption<?> option);

	@Shadow
	public abstract void addWidgetEntry(ClickableWidget first, ClickableWidget second);

	@Inject(method = "addAll([Lnet/minecraft/client/option/SimpleOption;)V", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$oneOptionPerRow(SimpleOption<?>[] options, CallbackInfo ci) {
		if (!OptionRows.active(optionsScreen)) return;
		for (SimpleOption<?> o : options) addSingleOptionEntry(o);
		ci.cancel();
	}

	@Inject(method = "addWidgetEntry(Lnet/minecraft/client/gui/widget/ClickableWidget;Lnet/minecraft/client/gui/widget/ClickableWidget;)V", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$oneWidgetPerRow(ClickableWidget first, ClickableWidget second, CallbackInfo ci) {
		// vanilla makes a one-widget row when the second is null: two calls of that instead of one with both
		if (second == null || !OptionRows.active(optionsScreen)) return;
		addWidgetEntry(first, null);
		addWidgetEntry(second, null);
		ci.cancel();
	}

	@Inject(method = "getRowWidth", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$wideRows(CallbackInfoReturnable<Integer> cir) {
		if (OptionRows.active(optionsScreen)) cir.setReturnValue(OptionRows.rowWidth(((OptionListWidget) (Object) this).getWidth()));
	}
}
