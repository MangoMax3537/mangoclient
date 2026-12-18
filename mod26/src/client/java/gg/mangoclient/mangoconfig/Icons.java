package gg.mangoclient.mangoconfig;

import gg.mangoclient.mangoconfig.compat.Compat;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/**
 * Custom high-resolution Lucide icons.
 *
 * Rendered from 64x64 vector-smooth textures using Compat.drawTexture.
 * Anti-aliased and crisp across all supported Minecraft versions.
 */
public final class Icons {

	public record Icon(Identifier on, Identifier off, Identifier hover) {
		public Icon(String name) {
			this(
				Identifier.fromNamespaceAndPath("mangoconfig", "textures/icons/" + name + "_on.png"),
				Identifier.fromNamespaceAndPath("mangoconfig", "textures/icons/" + name + "_off.png"),
				Identifier.fromNamespaceAndPath("mangoconfig", "textures/icons/" + name + "_hover.png")
			);
		}

		public void extractRenderState(GuiGraphicsExtractor ctx, int x, int y, int w, int h, boolean enabled, boolean hovered) {
			Identifier id = enabled ? on : (hovered ? hover : off);
			int size = 16;
			int ix = x + (w - size) / 2;
			int iy = y + (h - size) / 2;
			Compat.drawTexture(ctx, id, ix, iy, size, size);
		}
	}

	/** MangoClient's own logo, the pixel mango of the launcher (ui/src/assets/brand). */
	public static final Identifier LOGO = Identifier.fromNamespaceAndPath("mangoconfig", "textures/icons/mangoclient_logo.png");

	public static Identifier homeIcon(String name, boolean hot) {
		String key = name.toLowerCase(Locale.ROOT);
		// MangoConfig's buttons wear the client's logo, in colour, hovered or not.
		if (key.equals("mangoconfig")) return LOGO;
		String suffix = hot ? "_hover.png" : (key.equals("mangoconfig") ? "_on.png" : "_off.png");
		return Identifier.fromNamespaceAndPath("mangoconfig", "textures/icons/" + key + suffix);
	}

	private static final Map<String, Icon> ICONS = new HashMap<>();

	static {
		// HUD modules, by id
		put("fps", "fps");
		put("ping", "ping");
		put("memory", "memory");
		put("coords", "coords");
		put("direction", "direction");
		put("biome", "biome");
		put("worldtime", "worldtime");
		put("server", "server");
		put("speed", "speed");
		put("armour", "armour");
		put("stats", "stats");
		put("saturation", "saturation");
		put("potions", "potions");
		put("items", "items");
		put("cps", "cps");
		put("reach", "reach");
		put("combo", "combo");
		put("keystrokes", "keystrokes");
		put("movement", "movement");
		put("sprint", "movement");
		put("session", "session");
		put("clock", "clock");
		put("nowplaying", "now_playing");

		// Standalone mod cards, by name
		put("Zoom", "zoom");
		put("Freelook", "freelook");
		put("Crosshair", "crosshair");
		put("No Hurt Cam", "no_hurt_cam");
		put("Fullbright", "fullbright");
		put("Mango Badge", "mango_badge");

		put("Lower Shield", "lower_shield");
		put("No Explosions", "no_explosions");
		put("No Totem Pop", "no_totem_pop");

		put("Block Overlay", "block_overlay");
		put("Brightness", "brightness");
		put("Colour Saturation", "colour_saturation");
		put("Custom Chat", "custom_chat");
		put("Custom F3", "custom_f3");
		put("Custom Fog", "custom_fog");
		put("Hitboxes", "hitboxes");
		put("Tab & Scoreboard", "tab_scoreboard");
		put("UI Scale", "ui_scale");
		put("Item View", "item_view");
		put("Particles", "particles");
		put("Weather & Time", "weather_time");
		put("Loot Beams", "items");

		put("Sky Lyrics", "sky_lyrics");
		put("Lyric Style", "lyric_style");
		put("Now Playing", "now_playing");
		put("Song & Lyrics", "now_playing");
		put("Music Source", "music_source");
		put("Custom Sky", "custom_sky");

		put("Hide Scoreboard", "hide_scoreboard");
		put("Hide Boss Bar", "hide_boss_bar");
		put("Hide Effects", "hide_effects");
		put("Hide Portal", "hide_portal");
		put("Hide Nausea", "hide_nausea");
		put("Hide Item Name", "hide_item_name");
		put("Low Fire", "low_fire");
		put("Hide Pumpkin", "hide_pumpkin");
		put("Hide Frost", "hide_frost");
		put("Hide Vignette", "hide_vignette");
		put("Hide Underwater", "hide_underwater");
	}

	private Icons() {
	}

	private static void put(String key, String iconName) {
		ICONS.put(key.toLowerCase(Locale.ROOT), new Icon(iconName));
	}

	public static Icon of(String key) {
		return ICONS.get(key.toLowerCase(Locale.ROOT));
	}
}
