package gg.mangoclient.mangoconfig.mixin;

import net.minecraft.client.gui.screen.option.GameOptionsScreen;
import net.minecraft.client.gui.widget.OptionListWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The option list of a vanilla options screen. 1.21.11. */
@Mixin(GameOptionsScreen.class)
public interface GameOptionsScreenAccessor {
	@Accessor("body")
	OptionListWidget mangoconfig$body();
}
