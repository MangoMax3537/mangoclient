package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.look.OptionRows;
import net.minecraft.client.gui.widget.ButtonListWidget;
import net.minecraft.client.gui.widget.EntryListWidget;
import net.minecraft.client.option.SimpleOption;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Vanilla's option screens: one option per row (not two side by side), in a wider column (see OptionRows). 1.19-1.19.3. */
@Mixin(ButtonListWidget.class)
public abstract class OptionListMixin {
	@Shadow
	public abstract int addSingleOptionEntry(SimpleOption<?> option);

	@Inject(method = "addAll", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$oneOptionPerRow(SimpleOption<?>[] options, CallbackInfo ci) {
		if (!OptionRows.active()) return;
		for (SimpleOption<?> o : options) addSingleOptionEntry(o);
		ci.cancel();
	}

	@Inject(method = "addOptionEntry", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$oneOptionPerRowPair(SimpleOption<?> first, SimpleOption<?> second, CallbackInfo ci) {
		if (second == null || !OptionRows.active()) return;
		addSingleOptionEntry(first);
		addSingleOptionEntry(second);
		ci.cancel();
	}

	@Inject(method = "getRowWidth", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$wideRows(CallbackInfoReturnable<Integer> cir) {
		if (OptionRows.active()) cir.setReturnValue(OptionRows.rowWidth(((ListWidthAccessor) this).mangoconfig$listWidth()));
	}

	/** The scrollbar right of the wider rows (vanilla's sits at a fixed offset from the middle, inside them). */
	@Inject(method = "getScrollbarPositionX", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$scrollbar(CallbackInfoReturnable<Integer> cir) {
		if (OptionRows.active()) cir.setReturnValue(((EntryListWidget<?>) (Object) this).getRowRight() + 4);
	}
}
