package gg.mangoclient.mangoconfig.web;

import gg.mangoclient.mangoconfig.Ui;
import gg.mangoclient.mangoconfig.compat.Compat;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

/** Text in Minecraft's own font, set in the launcher's (bold becomes the semibold cut); other fonts stay. 26.1-26.2. */
public final class MenuFont {
	private MenuFont() {
	}

	public static FormattedCharSequence of(FormattedCharSequence text) {
		return sink -> text.accept((index, style, codepoint) -> sink.accept(index, style(style), codepoint));
	}

	public static Style style(Style s) {
		if (!FontDescription.DEFAULT.equals(s.getFont())) return s;
		return Compat.withFont(s.withBold(false), s.isBold() ? Ui.Weight.SEMIBOLD.font : Ui.Weight.REGULAR.font);
	}
}
