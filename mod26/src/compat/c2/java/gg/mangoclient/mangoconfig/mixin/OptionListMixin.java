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

import java.util.List;

/** Vanilla's option screens: one option per row (big entries, not two small ones), in a wider column (see OptionRows). 26.3. */
@Mixin(OptionsList.class)
public abstract class OptionListMixin {
	@Shadow
	@Final
	private OptionsSubScreen screen;

	@Shadow
	public abstract void addBig(OptionInstance<?> option);

	@Shadow
	public abstract void addBig(AbstractWidget widget);

	@Inject(method = "addSmall([Lnet/minecraft/client/OptionInstance;)V", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$oneOptionPerRow(OptionInstance<?>[] options, CallbackInfo ci) {
		if (!OptionRows.active(screen)) return;
		for (OptionInstance<?> o : options) addBig(o);
		ci.cancel();
	}

	@Inject(method = "addSmall(Ljava/util/List;)V", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$oneWidgetPerRowList(List<AbstractWidget> widgets, CallbackInfo ci) {
		if (!OptionRows.active(screen)) return;
		for (AbstractWidget w : widgets) addBig(w);
		ci.cancel();
	}

	@Inject(method = "addSmall(Lnet/minecraft/client/gui/components/AbstractWidget;Lnet/minecraft/client/gui/components/AbstractWidget;)V", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$oneWidgetPerRow(AbstractWidget first, AbstractWidget second, CallbackInfo ci) {
		if (!OptionRows.active(screen)) return;
		addBig(first);
		if (second != null) addBig(second);
		ci.cancel();
	}

	@Inject(method = "addSmall(Lnet/minecraft/client/gui/components/AbstractWidget;Lnet/minecraft/client/OptionInstance;Lnet/minecraft/client/gui/components/AbstractWidget;)V", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$oneWidgetPerRowOption(AbstractWidget first, OptionInstance<?> option, AbstractWidget second, CallbackInfo ci) {
		if (!OptionRows.active(screen)) return;
		addBig(first);
		if (second != null) addBig(second);
		ci.cancel();
	}

	@Inject(method = "getRowWidth", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$wideRows(CallbackInfoReturnable<Integer> cir) {
		if (OptionRows.active(screen)) cir.setReturnValue(OptionRows.rowWidth(((OptionsList) (Object) this).getWidth()));
	}
}
