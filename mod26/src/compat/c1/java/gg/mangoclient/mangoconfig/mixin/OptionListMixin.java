package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.web.OptionRows;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.OptionsList;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Vanilla's option screens: one option per row (big entries, not two small ones), in a wider column (see OptionRows). 26.1-26.2:
 * 26.1.x has no addBig(AbstractWidget), so a lone widget becomes a row of its own the way vanilla makes one (addSmall with no second
 * widget: an entry with that one widget), which every c1 version has. addSmall(List) pairs its widgets through addSmall(first, second)
 * and so is covered by that.
 */
@Mixin(OptionsList.class)
public abstract class OptionListMixin {
	@Shadow
	@Final
	private OptionsSubScreen screen;

	@Shadow
	public abstract void addBig(OptionInstance<?> option);

	@Shadow
	public abstract void addSmall(AbstractWidget first, AbstractWidget second);

	@Inject(method = "addSmall([Lnet/minecraft/client/OptionInstance;)V", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$oneOptionPerRow(OptionInstance<?>[] options, CallbackInfo ci) {
		if (!OptionRows.active(screen)) return;
		for (OptionInstance<?> o : options) addBig(o);
		ci.cancel();
	}

	@Inject(method = "addSmall(Lnet/minecraft/client/gui/components/AbstractWidget;Lnet/minecraft/client/gui/components/AbstractWidget;)V", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$oneWidgetPerRow(AbstractWidget first, AbstractWidget second, CallbackInfo ci) {
		// without a second widget vanilla already makes a row of one (and that is how the split rows below are added)
		if (second == null || !OptionRows.active(screen)) return;
		addSmall(first, null);
		addSmall(second, null);
		ci.cancel();
	}

	@Inject(method = "addSmall(Lnet/minecraft/client/gui/components/AbstractWidget;Lnet/minecraft/client/OptionInstance;Lnet/minecraft/client/gui/components/AbstractWidget;)V", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$oneWidgetPerRowOption(AbstractWidget first, OptionInstance<?> option, AbstractWidget second, CallbackInfo ci) {
		if (!OptionRows.active(screen)) return;
		addSmall(first, null);
		if (second != null) addSmall(second, null);
		ci.cancel();
	}

	@Inject(method = "getRowWidth", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$wideRows(CallbackInfoReturnable<Integer> cir) {
		if (OptionRows.active(screen)) cir.setReturnValue(OptionRows.rowWidth(((OptionsList) (Object) this).getWidth()));
	}
}
