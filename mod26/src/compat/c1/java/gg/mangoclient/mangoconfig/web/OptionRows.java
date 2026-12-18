package gg.mangoclient.mangoconfig.web;

import gg.mangoclient.mangoconfig.ClientTheme;
import gg.mangoclient.mangoconfig.Ui;
import gg.mangoclient.mangoconfig.VanillaSkin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

/**
 * Vanilla's option screens laid out like the launcher's settings: one option per row, its name on the left, its control on the
 * right, a hairline between rows, section headings on the left. Only vanilla's own screens. 26.1-26.2.
 */
public final class OptionRows {
	private OptionRows() {
	}

	private static final int CONTROL = 200;

	public static boolean active(Screen screen) {
		return screen != null && ClientTheme.vanillaSkin.get() && screen.getClass().getName().startsWith("net.minecraft.");
	}

	public static int rowWidth(int listWidth) {
		return Math.max(310, Math.min(listWidth - 64, 560));
	}

	public static void render(GuiGraphicsExtractor ctx, int x, int y, int w, int h, AbstractWidget widget, int mouseX, int mouseY, float delta) {
		Font font = Minecraft.getInstance().font;
		Component message = widget.getMessage();
		Component[] split = split(message);
		int wh = widget.getHeight();
		int wy = y + (h - wh) / 2;
		ctx.fill(x, y + h + 1, x + w, y + h + 2, 0x14FFFFFF);
		if (split != null) {
			int cw = Math.min(CONTROL, w / 2);
			ctx.text(font, split[0], x + 2, y + (h - 8) / 2, widget.active ? 0xFFF4F1EA : 0xFF9A978E, false);
			widget.setX(x + w - cw);
			widget.setY(wy);
			widget.setWidth(cw);
			widget.setMessage(split[1]);
			widget.extractRenderState(ctx, mouseX, mouseY, delta);
			widget.setMessage(message);
		} else {
			widget.setX(x);
			widget.setY(wy);
			widget.setWidth(w);
			VanillaSkin.rowButton = true;
			widget.setMessage(Component.empty());
			widget.extractRenderState(ctx, mouseX, mouseY, delta);
			widget.setMessage(message);
			VanillaSkin.rowButton = false;
			ctx.text(font, message, x + 6, y + (h - 8) / 2, widget.active ? 0xFFF4F1EA : 0xFF9A978E, false);
			Ui.icon(ctx, "right", x + w - 16, y + (h - 10) / 2f, 10, widget.isHovered() ? 0xFFF4F1EA : 0xFF9A978E);
		}
	}

	static Component[] split(Component message) {
		if (!(message.getContents() instanceof TranslatableContents t) || !t.getKey().startsWith("options.") || t.getArgs().length < 2) return null;
		if (!(t.getArgs()[0] instanceof Component name)) return null;
		String full = message.getString();
		String n = name.getString();
		if (!full.startsWith(n)) return null;
		String value = full.substring(n.length()).replaceFirst("^\\s*:\\s*", "");
		return new Component[] {name, Component.literal(value).setStyle(message.getStyle())};
	}

	public static void header(GuiGraphicsExtractor ctx, int x, int y, int h, Component title) {
		ctx.text(Minecraft.getInstance().font, title, x + 2, y + h - 10, 0xFF9A978E, false);
	}
}
