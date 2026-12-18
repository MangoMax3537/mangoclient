package gg.mangoclient.mangoconfig.web;

import gg.mangoclient.mangoconfig.ClientTheme;
import gg.mangoclient.mangoconfig.Ui;
import gg.mangoclient.mangoconfig.VanillaSkin;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.text.Text;
import net.minecraft.text.TranslatableTextContent;

/**
 * Vanilla's option screens laid out like the launcher's settings (Settings.svelte, SettingRow): one option per row, its name on
 * the left, its control on the right, a hairline between rows, section headings on the left. Only vanilla's own screens: a mod's
 * screen (or one a mod put in vanilla's place, like Sodium's video settings) keeps its own layout. 1.21.9-1.21.10.
 */
public final class OptionRows {
	private OptionRows() {
	}

	/** Width of the control on the right of a row. */
	private static final int CONTROL = 200;

	public static boolean active(Screen screen) {
		return screen != null && ClientTheme.vanillaSkin.get() && screen.getClass().getName().startsWith("net.minecraft.");
	}

	/** The list's row width: wider than vanilla's two columns, like the launcher's settings column. */
	public static int rowWidth(int listWidth) {
		return Math.max(310, Math.min(listWidth - 64, 560));
	}

	public static void render(DrawContext ctx, int x, int y, int w, int h, ClickableWidget widget, int mouseX, int mouseY, float delta) {
		TextRenderer tr = MinecraftClient.getInstance().textRenderer;
		Text message = widget.getMessage();
		Text[] split = split(message);
		int wh = widget.getHeight();
		int wy = y + (h - wh) / 2;
		// one hairline under each row (the launcher's .set-rows > .set-row + .set-row)
		ctx.fill(x, y + h + 1, x + w, y + h + 2, 0x14FFFFFF);
		if (split != null) {
			int cw = Math.min(CONTROL, w / 2);
			ctx.drawText(tr, split[0], x + 2, y + (h - 8) / 2, widget.active ? 0xFFF4F1EA : 0xFF9A978E, false);
			widget.setPosition(x + w - cw, wy);
			widget.setWidth(cw);
			widget.setMessage(split[1]);
			widget.render(ctx, mouseX, mouseY, delta);
			widget.setMessage(message);
		} else {
			// a button that opens a page: the whole row, its name on the left and an arrow on the right
			widget.setPosition(x, wy);
			widget.setWidth(w);
			VanillaSkin.rowButton = true;
			widget.setMessage(Text.empty());
			widget.render(ctx, mouseX, mouseY, delta);
			widget.setMessage(message);
			VanillaSkin.rowButton = false;
			int c = widget.active ? 0xFFF4F1EA : 0xFF9A978E;
			ctx.drawText(tr, message, x + 6, y + (h - 8) / 2, c, false);
			Ui.icon(ctx, "right", x + w - 16, y + (h - 10) / 2f, 10, widget.isHovered() ? 0xFFF4F1EA : 0xFF9A978E);
		}
	}

	/** "Name: value" as vanilla builds it (options.generic_value and its kin): the name, and what is shown on the control. */
	static Text[] split(Text message) {
		if (!(message.getContent() instanceof TranslatableTextContent t) || !t.getKey().startsWith("options.") || t.getArgs().length < 2) return null;
		if (!(t.getArgs()[0] instanceof Text name)) return null;
		String full = message.getString();
		String n = name.getString();
		if (!full.startsWith(n)) return null;
		String value = full.substring(n.length()).replaceFirst("^\\s*:\\s*", "");
		return new Text[] {name, Text.literal(value).setStyle(message.getStyle())};
	}

	/** A section heading on the left, in the launcher's eyebrow colour. */
	public static void header(DrawContext ctx, int x, int y, int h, Text title) {
		TextRenderer tr = MinecraftClient.getInstance().textRenderer;
		ctx.drawText(tr, title, x + 2, y + h - 10, 0xFF9A978E, false);
	}
}
