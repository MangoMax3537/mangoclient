package gg.mangoclient.mangoconfig.web;

import com.sun.jna.Pointer;
import com.sun.jna.ptr.PointerByReference;

import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.Consumer;

/**
 * One HTML page rendered by Ultralight's CPU renderer into a transparent bitmap the size of the game window in real pixels.
 *
 * Every frame the owning screen calls {@link #tick}: Ultralight updates timers and layout, renders, and the part of the bitmap that
 * changed is copied into {@link #pixels} (straight-alpha ARGB, what a Minecraft texture wants; Ultralight's is premultiplied BGRA).
 * The page talks back through {@code console.log("mango:<action>")}; those land in {@link #actions} and are handed to the screen on
 * the render thread. Everything here runs on the render thread only.
 */
public final class WebView extends WebFrame {
	private static Pointer renderer;

	private final Ultralight.Core ul;
	private Pointer view;
	private int width;
	private int height;
	private double scale;
	private final Deque<String> actions = new ArrayDeque<>();
	/** -Dmangoconfig.webDebug=true logs every console message and action of the page. */
	private static final boolean DEBUG = Boolean.getBoolean("mangoconfig.webDebug");
	// held so the JVM never collects the callback Ultralight keeps a pointer to
	private final Ultralight.ConsoleCallback console;

	private WebView(Ultralight.Core ul) {
		this.ul = ul;
		this.console = (user, v, source, level, message, line, column, sourceId) -> {
			String text = Ultralight.read(message);
			if (text.startsWith("mango:")) {
				if (DEBUG) System.out.println("[MangoConfig web] action " + text);
				synchronized (actions) {
					actions.add(text.substring("mango:".length()));
				}
			} else if (level == 2 || DEBUG) {
				System.out.println("[MangoConfig web] (" + level + ") " + text + " (line " + line + ")");
			}
		};
	}

	/** A view, or null when Ultralight is not available. */
	public static WebView create(int width, int height, double deviceScale) {
		Ultralight.Core ul = Ultralight.get();
		if (ul == null) return null;
		try {
			if (renderer == null) {
				Ultralight.AppCore app = Ultralight.appCore();
				app.ulEnablePlatformFontLoader();
				app.ulEnablePlatformFileSystem(Ultralight.str(Ultralight.sdk().toString()));
				Pointer config = ul.ulCreateConfig();
				ul.ulConfigSetResourcePathPrefix(config, Ultralight.str("resources/"));
				renderer = ul.ulCreateRenderer(config);
				ul.ulDestroyConfig(config);
			}
			WebView v = new WebView(ul);
			v.open(width, height, deviceScale);
			return v;
		} catch (Throwable t) {
			System.out.println("[MangoConfig web] Ultralight failed: " + t);
			return null;
		}
	}

	private void open(int w, int h, double deviceScale) {
		Pointer cfg = ul.ulCreateViewConfig();
		ul.ulViewConfigSetIsAccelerated(cfg, 0);
		ul.ulViewConfigSetIsTransparent(cfg, 1);
		ul.ulViewConfigSetInitialDeviceScale(cfg, deviceScale);
		ul.ulViewConfigSetInitialFocus(cfg, 1);
		view = ul.ulCreateView(renderer, w, h, cfg, ul.ulDefaultSession(renderer));
		ul.ulDestroyViewConfig(cfg);
		ul.ulViewSetAddConsoleMessageCallback(view, console, null);
		width = w;
		height = h;
		scale = deviceScale;
		pixels = new int[w * h];
	}

	public void load(String html) {
		ul.ulViewLoadHTML(view, Ultralight.str(html));
	}

	/** Follows the window: new size in real pixels and the CSS pixel ratio. */
	public void resize(int w, int h, double deviceScale) {
		if (w == width && h == height && deviceScale == scale) return;
		if (deviceScale != scale) ul.ulViewSetDeviceScale(view, deviceScale);
		ul.ulViewResize(view, w, h);
		width = w;
		height = h;
		scale = deviceScale;
		pixels = new int[w * h];
	}

	@Override
	public int width() {
		return width;
	}

	@Override
	public int height() {
		return height;
	}

	/** Runs a script in the page (data for it, a state change). */
	public void eval(String js) {
		ul.ulViewEvaluateScript(view, Ultralight.str(js), new PointerByReference());
	}

	/** Update, render and copy what changed. Call once a frame. */
	public void tick() {
		ul.ulUpdate(renderer);
		ul.ulRefreshDisplay(renderer, 0);
		ul.ulRender(renderer);
		Pointer surface = ul.ulViewGetSurface(view);
		if (surface == null) return;
		Ultralight.IntRect.ByValue r = ul.ulSurfaceGetDirtyBounds(surface);
		if (r.empty()) return;
		int sw = ul.ulSurfaceGetWidth(surface);
		int sh = ul.ulSurfaceGetHeight(surface);
		int row = ul.ulSurfaceGetRowBytes(surface);
		int l = Math.max(0, r.left), t = Math.max(0, r.top);
		int rr = Math.min(Math.min(sw, width), r.right), b = Math.min(Math.min(sh, height), r.bottom);
		Pointer base = ul.ulSurfaceLockPixels(surface);
		try {
			IntBuffer src = base.getByteBuffer(0, (long) row * sh).order(ByteOrder.LITTLE_ENDIAN).asIntBuffer();
			int stride = row / 4;
			for (int y = t; y < b; y++) {
				int s = y * stride, d = y * width;
				for (int x = l; x < rr; x++) {
					pixels[d + x] = straight(src.get(s + x)); // BGRA in memory: 0xAARRGGBB as a little-endian int
				}
			}
		} finally {
			ul.ulSurfaceUnlockPixels(surface);
		}
		ul.ulSurfaceClearDirtyBounds(surface);
		markDirty(l, t, rr, b);
	}

	/** Hands every action the page sent since the last call to {@code handler}. */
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

	// --- input, in real pixels ---------------------------------------------------------------

	public void mouseMove(int x, int y) {
		fire(Ultralight.MOUSE_MOVED, x, y, Ultralight.BUTTON_NONE);
	}

	public void mouseDown(int x, int y, int button) {
		fire(Ultralight.MOUSE_DOWN, x, y, button);
	}

	public void mouseUp(int x, int y, int button) {
		fire(Ultralight.MOUSE_UP, x, y, button);
	}

	private void fire(int type, int x, int y, int button) {
		Pointer e = ul.ulCreateMouseEvent(type, x, y, button);
		ul.ulViewFireMouseEvent(view, e);
		ul.ulDestroyMouseEvent(e);
	}

	public void scroll(int dx, int dy) {
		Pointer e = ul.ulCreateScrollEvent(Ultralight.SCROLL_BY_PIXEL, dx, dy);
		ul.ulViewFireScrollEvent(view, e);
		ul.ulDestroyScrollEvent(e);
	}

	public void close() {
		if (view != null) ul.ulDestroyView(view);
		view = null;
	}

	/** Tears Ultralight down when the game closes (its renderer's threads otherwise keep the process from exiting). */
	public static void shutdown() {
		Ultralight.Core ul = Ultralight.get();
		if (ul == null || renderer == null) return;
		ul.ulDestroyRenderer(renderer);
		renderer = null;
	}
}
