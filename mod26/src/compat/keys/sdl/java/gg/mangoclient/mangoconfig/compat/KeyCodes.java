package gg.mangoclient.mangoconfig.compat;

import gg.mangoclient.mangoconfig.KeyTable;

/**
 * From 26.3 key options hold SDL scancodes. A config without the "sdl"
 * marker comes from an older build (any mod/ build, or 26.1-26.2) and holds
 * GLFW key codes, which are converted once and saved with the marker.
 */
public final class KeyCodes {
	private KeyCodes() {
	}

	/** The marker this build writes next to its key options. */
	public static final String MARKER = "sdl";

	/** Whether a config written with the given marker (null: none) needs converting. */
	public static boolean needsMigration(String marker) {
		return !"sdl".equals(marker);
	}

	/** One stored key, converted to this build's codes; unknown keys fall back. */
	public static int migrate(int stored, int fallback) {
		return KeyTable.toSdl(stored, fallback);
	}

	/** A key event's code as a GLFW key code (what Chromium's input expects, see ChromiumView). */
	public static int toGlfw(int key) {
		return KeyTable.toGlfw(key, key);
	}
}
