package gg.mangoclient.mangoconfig.web;

import org.cef.CefApp;
import org.cef.CefClient;
import org.cef.CefSettings;
import org.cef.browser.CefBrowser;
import org.cef.browser.CefBrowserOsr;
import org.cef.event.CefKeyEvent;
import org.cef.event.CefMouseEvent;
import org.cef.event.CefMouseWheelEvent;
import org.cef.handler.CefDisplayHandlerAdapter;

import java.awt.Rectangle;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.Consumer;

/**
 * A page rendered off screen by Chromium (CEF, through CinemaMod's java-cef, the engine behind MCEF), with everything Chromium has:
 * WebGL, variable fonts, backdrop blur. Chromium paints into a buffer ({@link #onPaint}); the changed part is copied into
 * {@link WebFrame#pixels} and goes to the screen through {@link WebTexture}, like the Ultralight frames.
 *
 * Chromium's files (libcef, the helper process, its resources) are not in the jar: the launcher downloads them once and the game is
 * told where with {@code -Dmangoconfig.cef=<dir>}. Without it {@link #create} returns null and the screen falls back.
 *
 * Chromium runs on the render thread: {@link #pump} once a frame does its message loop work, and the paint callbacks arrive during
 * it, on that thread.
 */
public final class ChromiumView extends WebFrame {
	private static CefApp app;
	private static CefClient client;
	private static boolean tried;
	private static boolean everStarted;
	private static final Deque<String> actions = new ArrayDeque<>();
	private static final boolean DEBUG = Boolean.getBoolean("mangoconfig.webDebug");

	private final Browser browser;
	private int width;
	private int height;

	private ChromiumView(String url, int w, int h) {
		width = w;
		height = h;
		pixels = new int[w * h];
		browser = new Browser(url);
		browser.setCloseAllowed();
		browser.createImmediately();
		browser.resize(w, h);
	}

	/** Starts Chromium on first use; false when it is not there or does not start. */
	private static synchronized boolean start() {
		if (tried) return app != null;
		tried = true;
		String dir = System.getProperty("mangoconfig.cef", "");
		if (dir.isEmpty()) return false;
		try {
			Path root = Path.of(dir).toAbsolutePath().normalize();
			if (!Files.isDirectory(root)) return false;
			System.setProperty("jcef.path", root.toString());
			Path helper = root.resolve("jcef_helper");
			if (Files.exists(helper)) helper.toFile().setExecutable(true, true);
			// no setuid sandbox in a game folder; the page is ours and local
			String[] args = {"--no-sandbox", "--autoplay-policy=no-user-gesture-required", "--enable-webgl", "--ignore-gpu-blocklist",
				// the menu is a local bundle (ES modules, images in WebGL): its files may load each other
				"--allow-file-access-from-files"};
			if (!CefApp.startup(args)) return false;
			CefSettings settings = new CefSettings();
			settings.windowless_rendering_enabled = true;
			settings.background_color = settings.new ColorType(0, 0, 0, 0);
			settings.cache_path = root.resolve("cache").toString();
			settings.log_severity = CefSettings.LogSeverity.LOGSEVERITY_WARNING;
			app = CefApp.getInstance(args, settings);
			everStarted = true;
			client = app.createClient();
			client.addDisplayHandler(new CefDisplayHandlerAdapter() {
				@Override
				public boolean onConsoleMessage(CefBrowser b, CefSettings.LogSeverity level, String message, String source, int line) {
					if (message.startsWith("mango:")) {
						synchronized (actions) {
							actions.add(message.substring("mango:".length()));
						}
					} else if (DEBUG || level == CefSettings.LogSeverity.LOGSEVERITY_ERROR) {
						System.out.println("[MangoConfig chromium] " + message + " (" + source + ":" + line + ")");
					}
					return true;
				}
			});
			return true;
		} catch (Throwable t) {
			System.out.println("[MangoConfig chromium] did not start: " + t);
			app = null;
			return false;
		}
	}

	/** A page at {@code url}, {@code w} x {@code h} real pixels; null when Chromium is not available. */
	public static ChromiumView create(String url, int w, int h) {
		if (!start()) return null;
		try {
			return new ChromiumView(url, w, h);
		} catch (Throwable t) {
			System.out.println("[MangoConfig chromium] browser failed: " + t);
			return null;
		}
	}

	/** Chromium's message loop work, once a frame on the render thread (paints arrive during it). */
	/** Whether Chromium was started in this game (its libraries stay loaded until the process ends). */
	public static boolean started() {
		return app != null || everStarted;
	}

	public static void pump() {
		if (app != null) app.N_DoMessageLoopWork();
	}

	public static void shutdown() {
		if (app == null) return;
		try {
			client.dispose();
			app.dispose();
		} catch (Throwable ignored) {
			// going down anyway
		}
		app = null;
	}

	@Override
	public int width() {
		return width;
	}

	@Override
	public int height() {
		return height;
	}

	public void load(String url) {
		browser.loadURL(url);
	}

	public void resize(int w, int h) {
		if (w == width && h == height) return;
		width = w;
		height = h;
		pixels = new int[w * h];
		browser.resize(w, h);
	}

	public void drainActions(Consumer<String> handler) {
		while (true) {
			String a;
			synchronized (actions) {
				a = actions.poll();
			}
			if (a == null) return;
			handler.accept(a);
		}
	}

	/** Runs {@code js} in the page (state pushes from the game). */
	public void eval(String js) {
		browser.executeJavaScript(js, "mango://game", 0);
	}

	public void focus(boolean on) {
		browser.setFocus(on);
	}

	/** A key with GLFW's key code and modifiers (CinemaMod's java-cef takes GLFW codes, like MCEF). */
	public void keyDown(int key, int scancode, int modifiers) {
		key(CefKeyEvent.KEY_PRESS, key, (char) key, scancode, modifiers);
	}

	public void keyUp(int key, int scancode, int modifiers) {
		key(CefKeyEvent.KEY_RELEASE, key, (char) key, scancode, modifiers);
	}

	public void typed(char c, int modifiers) {
		key(CefKeyEvent.KEY_TYPE, c, c, 0, modifiers);
	}

	private void key(int id, int code, char ch, long scancode, int modifiers) {
		CefKeyEvent e = new CefKeyEvent(id, code, ch, modifiers);
		e.scancode = scancode;
		browser.keyInput(e);
	}

	public void mouseMove(int x, int y) {
		browser.input(new CefMouseEvent(CefMouseEvent.MOUSE_MOVED, x, y, 0, 0, browser.buttons));
	}

	/** {@code button} 0 left, 1 right, 2 middle (GLFW's order). */
	public void mouseDown(int x, int y, int button) {
		browser.buttons |= mask(button);
		browser.input(new CefMouseEvent(1 /* GLFW_PRESS */, x, y, 1, cefButton(button), browser.buttons));
	}

	public void mouseUp(int x, int y, int button) {
		browser.buttons &= ~mask(button);
		browser.input(new CefMouseEvent(0 /* GLFW_RELEASE */, x, y, 1, cefButton(button), browser.buttons));
	}

	public void scroll(int x, int y, double amount) {
		browser.wheel(new CefMouseWheelEvent(0, x, y, amount, 0));
	}

	// MCEF's mapping: Minecraft's right (1) and middle (2) are swapped for CEF
	private static int cefButton(int glfw) {
		return glfw == 1 ? 2 : glfw == 2 ? 1 : glfw;
	}

	private static int mask(int glfw) {
		return glfw == 0 ? CefMouseEvent.BUTTON1_MASK : glfw == 1 ? CefMouseEvent.BUTTON3_MASK : CefMouseEvent.BUTTON2_MASK;
	}

	public void close() {
		browser.close(true);
	}

	/** The off-screen browser: its paints land in the frame's pixels. */
	private final class Browser extends CefBrowserOsr {
		int buttons;

		Browser(String url) {
			super(client, url, true, null);
		}

		void resize(int w, int h) {
			browser_rect_.setBounds(0, 0, w, h);
			wasResized(w, h);
		}

		void input(CefMouseEvent e) {
			sendMouseEvent(e);
		}

		void keyInput(CefKeyEvent e) {
			sendKeyEvent(e);
		}

		void wheel(CefMouseWheelEvent e) {
			sendMouseWheelEvent(e);
		}

		@Override
		public void onPaint(CefBrowser b, boolean popup, Rectangle[] dirtyRects, ByteBuffer buffer, int w, int h) {
			if (popup || dirtyRects.length == 0 || w != width || h != height) return;
			IntBuffer src = buffer.order(ByteOrder.LITTLE_ENDIAN).asIntBuffer(); // BGRA: 0xAARRGGBB as little-endian ints
			for (Rectangle r : dirtyRects) {
				int l = Math.max(0, r.x), t = Math.max(0, r.y);
				int rr = Math.min(w, r.x + r.width), bb = Math.min(h, r.y + r.height);
				for (int y = t; y < bb; y++) {
					int row = y * w;
					for (int x = l; x < rr; x++) pixels[row + x] = straight(src.get(row + x));
				}
				markDirty(l, t, rr, bb);
			}
		}
	}
}
