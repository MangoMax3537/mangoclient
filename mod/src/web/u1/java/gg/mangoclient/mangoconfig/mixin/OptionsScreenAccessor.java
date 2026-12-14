package gg.mangoclient.mangoconfig.mixin;

import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Where vanilla's options screen goes back to. 1.21.11. */
@Mixin(OptionsScreen.class)
public interface OptionsScreenAccessor {
	@Accessor("parent")
	Screen mangoconfig$parent();
}
