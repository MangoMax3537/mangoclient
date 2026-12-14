package gg.mangoclient.mangoconfig.mixin;

import net.minecraft.client.gui.widget.CyclingButtonWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.function.Function;

/** A cycling button's name, its values and their labels, and its change callback (the settings page lists and sets them). 1.21.11. */
@Mixin(CyclingButtonWidget.class)
public interface CyclingButtonAccessor<T> {
	@Accessor("optionText")
	Text mangoconfig$name();

	@Accessor("values")
	CyclingButtonWidget.Values<T> mangoconfig$values();

	@Accessor("valueToText")
	Function<T, Text> mangoconfig$valueToText();

	@Accessor("callback")
	CyclingButtonWidget.UpdateCallback<T> mangoconfig$callback();
}
