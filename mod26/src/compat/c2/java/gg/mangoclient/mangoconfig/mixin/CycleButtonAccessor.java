package gg.mangoclient.mangoconfig.mixin;

import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.function.Function;

/** A cycle button's name, its values and their labels, and its change callback (the options page lists and sets them). 26.3. */
@Mixin(CycleButton.class)
public interface CycleButtonAccessor<T> {
	@Accessor("name")
	Component mangoconfig$name();

	@Accessor("values")
	CycleButton.ValueListSupplier<T> mangoconfig$values();

	@Accessor("valueStringifier")
	Function<T, Component> mangoconfig$valueToText();

	@Accessor("onValueChange")
	CycleButton.OnValueChange<T> mangoconfig$callback();
}
