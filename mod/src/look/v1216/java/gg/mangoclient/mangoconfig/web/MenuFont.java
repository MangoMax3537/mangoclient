package gg.mangoclient.mangoconfig.web;

import gg.mangoclient.mangoconfig.Ui;
import gg.mangoclient.mangoconfig.compat.Compat;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Style;

/** Text in Minecraft's own font, set in the launcher's (bold becomes the semibold cut); other fonts stay. 1.21.6-1.21.8 (fonts by Identifier). */
public final class MenuFont {
	private MenuFont() {
	}

	public static OrderedText of(OrderedText text) {
		return visitor -> text.accept((index, style, codepoint) -> visitor.accept(index, style(style), codepoint));
	}

	public static Style style(Style s) {
		if (!Style.DEFAULT_FONT_ID.equals(s.getFont())) return s;
		return Compat.withFont(s.withBold(false), s.isBold() ? Ui.Weight.SEMIBOLD.font : Ui.Weight.REGULAR.font);
	}
}
