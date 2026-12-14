package org.lwjgl.glfw;

/**
 * Minecraft 26.3 moved from GLFW to SDL3, so LWJGL's GLFW class is gone, but Chromium's native input code (CinemaMod's java-cef,
 * see web/ChromiumView) reads these GLFW constants from it by name. Only the constants it reads, with GLFW 3's values; nothing
 * calls into GLFW. Only in the 26.3+ builds (c2, c3): older ones have the real class.
 */
public final class GLFW {
	private GLFW() {
	}

	public static final int GLFW_RELEASE = 0;
	public static final int GLFW_PRESS = 1;
	public static final int GLFW_REPEAT = 2;

	public static final int GLFW_MOD_SHIFT = 0x1;
	public static final int GLFW_MOD_CONTROL = 0x2;
	public static final int GLFW_MOD_ALT = 0x4;
	public static final int GLFW_MOD_SUPER = 0x8;

	public static final int GLFW_MOUSE_BUTTON_1 = 0;
	public static final int GLFW_MOUSE_BUTTON_2 = 1;
	public static final int GLFW_MOUSE_BUTTON_3 = 2;

	public static final int GLFW_KEY_ESCAPE = 256;
	public static final int GLFW_KEY_ENTER = 257;
	public static final int GLFW_KEY_TAB = 258;
	public static final int GLFW_KEY_BACKSPACE = 259;
	public static final int GLFW_KEY_DELETE = 261;
	public static final int GLFW_KEY_RIGHT = 262;
	public static final int GLFW_KEY_LEFT = 263;
	public static final int GLFW_KEY_DOWN = 264;
	public static final int GLFW_KEY_UP = 265;
}
