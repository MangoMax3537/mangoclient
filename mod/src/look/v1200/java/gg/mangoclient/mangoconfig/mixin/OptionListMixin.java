package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.look.OptionRows;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.widget.ElementListWidget;
import net.minecraft.client.gui.widget.OptionListWidget;
import net.minecraft.client.option.SimpleOption;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Vanilla's option screens: one option per row (not two side by side), in a wider column (see OptionRows). 1.20-1.20.2: options are
 * paired in addOptionEntry (addAll goes through it), and the scrollbar sits at a fixed offset, so it moves out with the wider rows.
 */
@Mixin(OptionListWidget.class)
@SuppressWarnings({"rawtypes", "unchecked"})
public abstract class OptionListMixin extends ElementListWidget {
	private OptionListMixin(MinecraftClient client, int width, int height, int top, int bottom, int itemHeight) {
		super(client, width, height, top, bottom, itemHeight);
	}

	@Shadow
	public abstract int addSingleOptionEntry(SimpleOption<?> option);

	@Inject(method = "addOptionEntry", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$oneOptionPerRow(SimpleOption<?> first, SimpleOption<?> second, CallbackInfo ci) {
		if (second == null || !OptionRows.active()) return;
		addSingleOptionEntry(first);
		addSingleOptionEntry(second);
		ci.cancel();
	}

	@Inject(method = "getRowWidth", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$wideRows(CallbackInfoReturnable<Integer> cir) {
		if (OptionRows.active()) cir.setReturnValue(OptionRows.rowWidth(width));
	}

	@Inject(method = "getScrollbarPositionX", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$scrollbarBesideRows(CallbackInfoReturnable<Integer> cir) {
		if (OptionRows.active()) cir.setReturnValue(width / 2 + OptionRows.rowWidth(width) / 2 + 4);
	}
}
