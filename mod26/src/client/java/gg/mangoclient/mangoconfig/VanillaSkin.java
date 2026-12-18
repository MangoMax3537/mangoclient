package gg.mangoclient.mangoconfig;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Vanilla's screens (pause menu, world creation, options and every other screen built from vanilla widgets, other mods' included)
 * in the launcher's look: the sprites vanilla draws its widgets with are swapped for the launcher's shapes as they are drawn (see
 * the u1 mixins), and their labels are set in the launcher's typeface. Off with the title-screen switch's sibling
 * {@link ClientTheme#vanillaSkin}.
 */
public final class VanillaSkin {
	private VanillaSkin() {
	}

	/**
	 * True while a vanilla (or other mod's) screen draws: its text is set in the launcher's typeface without shadows then. The HUD,
	 * chat, toasts and our own screens are drawn outside it and stay as they are.
	 */
	public static boolean inScreen;

	/** True while a whole options row is drawn as a button (a page link): only its hover shows, no box (see OptionRows). */
	public static boolean rowButton;

	/** The bounds (x, y, w, h) of the screen's main button, framed in the accent (the pause menu's Back to Game); null: none. */
	public static int[] primary;

	private static final java.util.Set<String> TOASTS = java.util.Set.of(
		"toast/advancement", "toast/recipe", "toast/system", "toast/tutorial", "toast/now_playing");

	/** Draws {@code sprite} (a GUI sprite path such as widget/button) the launcher's way; false leaves it to vanilla. */
	public static boolean sprite(GuiGraphicsExtractor ctx, String sprite, int x, int y, int w, int h, float alpha) {
		if (!ClientTheme.vanillaSkin.get()) return false;
		int a = Math.round(Math.max(0f, Math.min(1f, alpha)) * 255f);
		// toasts (advancements, recipes, tutorial hints, system messages): the launcher's toast surface
		// (only the backgrounds: the other toast/ sprites are the icons drawn on them)
		if (false && TOASTS.contains(sprite)) {
			Ui.round(ctx, x, y, w, h, Ui.N, fade(0xF216181C, a));
			Ui.roundBorder(ctx, x, y, w, h, Ui.N, 0.5f, fade(Ui.BORDER, a));
			return true;
		}
		// 26.3's friends overlay and other popups: the launcher's window surface, its buttons as .btn
		switch (sprite) {
			case "friends/background", "friends/background_dark", "popup/background", "social_interactions/background" -> {
				Ui.round(ctx, x, y, w, h, Ui.N, fade(0xF50B0C0E, a));
				Ui.roundBorder(ctx, x, y, w, h, Ui.N, 0.5f, fade(Ui.BORDER, a));
				return true;
			}
			case "friends/button" -> {
				box(ctx, x, y, w, h, 0x8C16181C, 0x1AFFFFFF, a);
				return true;
			}
			case "friends/button_highlighted" -> {
				box(ctx, x, y, w, h, 0xB8262A31, 0x33FFFFFF, a);
				return true;
			}
			case "friends/button_disabled" -> {
				box(ctx, x, y, w, h, 0x80111316, 0x0FFFFFFF, a);
				return true;
			}
			case "friends/toast_background" -> {
				Ui.round(ctx, x, y, w, h, Ui.N, fade(0xF216181C, a));
				Ui.roundBorder(ctx, x, y, w, h, Ui.N, 0.5f, fade(Ui.BORDER, a));
				return true;
			}
			case "friends/list_separator_top" -> {
				Ui.round(ctx, x, y + h / 2f - 0.5f, w, 1, 0f, fade(Ui.BORDER, a));
				return true;
			}
			default -> {
			}
		}
		if (!sprite.startsWith("widget/")) return false;
		if (rowButton && sprite.startsWith("widget/button")) {
			if (sprite.equals("widget/button_highlighted")) Ui.round(ctx, x, y, w, h, 0f, fade(0x14FFFFFF, a));
			return true;
		}
		switch (sprite) {
			// the title screen's buttons (MangoTitleScreen.glass, title.html .btn): translucent over the blurred background
			case "widget/button" -> box(ctx, x, y, w, h, 0x8C16181C, isPrimary(x, y, w, h) ? 0xB3FFAD32 : 0x1AFFFFFF, a);
			case "widget/button_highlighted" -> box(ctx, x, y, w, h, 0xB8262A31, isPrimary(x, y, w, h) ? 0xFFFFAD32 : 0x33FFFFFF, a);
			case "widget/button_disabled" -> box(ctx, x, y, w, h, 0x5016181C, 0x0FFFFFFF, a);
			case "widget/text_field" -> box(ctx, x, y, w, h, 0xB3111316, 0x1AFFFFFF, a);
			case "widget/text_field_highlighted" -> box(ctx, x, y, w, h, 0xCC111316, Ui.ACCENT, a);
			case "widget/slider" -> box(ctx, x, y, w, h, 0x8C16181C, 0x1AFFFFFF, a);
			case "widget/slider_highlighted" -> box(ctx, x, y, w, h, 0xB8262A31, 0x33FFFFFF, a);
			// the launcher's range thumb: a narrow accent bar
			case "widget/slider_handle" -> Ui.round(ctx, x + w / 2f - 1.5f, y + 2, 3, h - 4, 0f, fade(Ui.ACCENT, a));
			case "widget/slider_handle_highlighted" -> Ui.round(ctx, x + w / 2f - 1.5f, y + 2, 3, h - 4, 0f, fade(Ui.ACCENT_HOVER, a));
			// tabs (statistics, world creation, ...): just their label; vanilla draws its own line under the selected one, so no box
			// and no second line here (that was two lines and a frame); a faint wash under the cursor
			case "widget/tab", "widget/tab_selected" -> { }
			case "widget/tab_highlighted", "widget/tab_selected_highlighted" -> Ui.round(ctx, x, y, w, h, 0f, fade(0x33262A31, a));
			case "widget/checkbox" -> box(ctx, x, y, w, h, 0x8C16181C, 0x1AFFFFFF, a);
			case "widget/checkbox_highlighted" -> box(ctx, x, y, w, h, 0xB8262A31, 0x33FFFFFF, a);
			case "widget/checkbox_selected", "widget/checkbox_selected_highlighted" -> {
				Ui.round(ctx, x, y, w, h, Ui.NS, fade(sprite.endsWith("highlighted") ? Ui.ACCENT_HOVER : Ui.ACCENT, a));
				Ui.icon(ctx, "check", x + w * 0.2f, y + h * 0.2f, w * 0.6f, fade(Ui.ON_ACCENT, a));
			}
			case "widget/scroller" -> Ui.round(ctx, x + 1, y, Math.max(2, w - 2), h, 0f, fade(0xFF3A3F48, a));
			case "widget/scroller_background" -> Ui.round(ctx, x, y, w, h, 0f, fade(0x40000000, a));
			default -> {
				return false;
			}
		}
		return true;
	}

	private static boolean isPrimary(int x, int y, int w, int h) {
		int[] p = primary;
		return p != null && p[0] == x && p[1] == y && p[2] == w && p[3] == h;
	}

	/** The launcher's .btn / .field: a square box with a hairline border (notched when it is the accent). */
	private static void box(GuiGraphicsExtractor ctx, int x, int y, int w, int h, int fill, int border, int a) {
		Ui.round(ctx, x, y, w, h, 0f, fade(fill, a));
		Ui.roundBorder(ctx, x, y, w, h, 0f, 0.5f, fade(border, a));
	}

	private static int fade(int argb, int a) {
		int alpha = (argb >>> 24) * a / 255;
		return (alpha << 24) | (argb & 0xFFFFFF);
	}

	/** Vanilla's menu backgrounds (the dirt-like menu texture and the list panels), the launcher's full-window scrim instead. */
	public static boolean background(GuiGraphicsExtractor ctx, String texture, int x, int y, int w, int h) {
		if (!ClientTheme.vanillaSkin.get()) return false;
		switch (texture) {
			case "textures/gui/menu_background.png", "textures/gui/inworld_menu_background.png" ->
				Ui.round(ctx, x, y, w, h, 0f, 0x8C0B0C0E);
			case "textures/gui/menu_list_background.png", "textures/gui/inworld_menu_list_background.png" ->
				Ui.round(ctx, x, y, w, h, 0f, 0x660B0C0E);
			case "textures/gui/header_separator.png", "textures/gui/inworld_header_separator.png",
				"textures/gui/footer_separator.png", "textures/gui/inworld_footer_separator.png" ->
				Ui.round(ctx, x, y + h / 2f - 0.5f, w, 1, 0f, 0xFF2F333B);
			case "textures/gui/tab_header_background.png" -> Ui.round(ctx, x, y, w, h, 0f, 0xB30B0C0E);
			default -> {
				return false;
			}
		}
		return true;
	}
}
