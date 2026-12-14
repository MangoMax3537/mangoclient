package gg.mangoclient.mangoconfig.mixin;

import net.minecraft.client.gui.components.AbstractSliderButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** A slider's position (0 to 1) and the setter vanilla's own drag uses (it snaps and applies the value). 26.3. */
@Mixin(AbstractSliderButton.class)
public interface SliderAccessor {
	@Accessor("value")
	double mangoconfig$value();

	@Invoker("setValue")
	void mangoconfig$setValue(double value);
}
