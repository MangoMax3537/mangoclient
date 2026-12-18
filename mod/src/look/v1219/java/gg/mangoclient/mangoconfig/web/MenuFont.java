package gg.mangoclient.mangoconfig.web;

import gg.mangoclient.mangoconfig.Ui;
import gg.mangoclient.mangoconfig.compat.Compat;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;

/** Text in Minecraft's own font, set in the launcher's (bold becomes the semibold cut); other fonts stay. 1.21.9-1.21.10. */
public final class MenuFont {
	private MenuFont() {
	}

	public static OrderedText of(OrderedText text) {
		return visitor -> text.accept((index, style, codepoint) -> visitor.accept(index, style(style), codepoint));
	}

	public static Style style(Style s) {
		if (!StyleSpriteSource.DEFAULT.equals(s.getFont())) return s;
		return Compat.withFont(s.withBold(false), s.isBold() ? Ui.Weight.SEMIBOLD.font : Ui.Weight.REGULAR.font);
	}
}
