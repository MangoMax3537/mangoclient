package gg.mangoclient.mangoconfig.web;

import java.util.function.Consumer;

/** No Chromium on this Minecraft version yet (see the u1 one): {@link #create} returns null and the screens fall back. */
public final class ChromiumView extends WebFrame {
	public static ChromiumView create(String url, int w, int h) {
		return null;
	}

	/** Whether Chromium was started in this game (its libraries stay loaded until the process ends). */
	public static boolean started() {
		return false;
	}

	public static void pump() {
	}

	public static void shutdown() {
	}

	@Override
	public int width() {
		return 0;
	}

	@Override
	public int height() {
		return 0;
	}

	public void load(String url) {
	}

	public void resize(int w, int h) {
	}

	public void drainActions(Consumer<String> handler) {
	}

	public void eval(String js) {
	}

	public void focus(boolean on) {
	}

	public void keyDown(int key, int scancode, int modifiers) {
	}

	public void keyUp(int key, int scancode, int modifiers) {
	}

	public void typed(char c, int modifiers) {
	}

	public void mouseMove(int x, int y) {
	}

	public void mouseDown(int x, int y, int button) {
	}

	public void mouseUp(int x, int y, int button) {
	}

	public void scroll(int x, int y, double amount) {
	}

	public void close() {
	}
}
