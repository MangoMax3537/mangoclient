package gg.mangoclient.mangoconfig.mixin;

import net.minecraft.client.gui.widget.EntryListWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** A list's width (no getter before 1.20), for the option rows' width (OptionListMixin). 1.19-1.19.4. */
@Mixin(EntryListWidget.class)
public interface ListWidthAccessor {
	@Accessor("width")
	int mangoconfig$listWidth();
}
