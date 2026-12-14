package gg.mangoclient.mangoconfig.compat;

import gg.mangoclient.mangoconfig.KeyTable;

/**
 * Up to 26.2 key options hold GLFW key codes. A config written by a 26.3+
 * build (marked "sdl") holds SDL scancodes and is converted back.
 */
public final class KeyCodes {
	private KeyCodes() {
	}

	/** The marker this build writes next to its key options. */
	public static final String MARKER = "glfw";

	/** Whether a config written with the given marker (null: none) needs converting. */
	public static boolean needsMigration(String marker) {
		return "sdl".equals(marker);
	}

	/** One stored key, converted to this build's codes; unknown keys fall back. */
	public static int migrate(int stored, int fallback) {
		return KeyTable.toGlfw(stored, fallback);
	}

	/** A key event's code as a GLFW key code (what Chromium's input expects, see ChromiumView). */
	public static int toGlfw(int key) {
		return key;
	}
}
