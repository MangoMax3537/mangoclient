package gg.mangoclient.mangoconfig.web;

import com.sun.jna.Callback;
import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.Structure;
import com.sun.jna.ptr.PointerByReference;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/**
 * The part of Ultralight's C API (1.4, CAPI.h) the in-game web UI needs, bound through JNA (which Minecraft ships).
 *
 * Ultralight is not in the jar: its libraries live in the SDK folder the launcher downloads, and the game is told where through
 * {@code -Dmangoconfig.ultralight=<sdk>} (bin/ with the libraries, resources/ with ICU data and certificates). Without it, or if a
 * library fails to load, {@link #get} returns null and the screens fall back to the Java-drawn UI.
 *
 * Types: unsigned int is int, size_t is long, C bool arguments are passed as int, and no function whose C return type is bool is
 * bound (JNA would read garbage above the low byte).
 */
public final class Ultralight {
	private Ultralight() {
	}

	/** Mouse event types, buttons and scroll types, as in CAPI_Defines.h. */
	public static final int MOUSE_MOVED = 0, MOUSE_DOWN = 1, MOUSE_UP = 2;
	public static final int BUTTON_NONE = 0, BUTTON_LEFT = 1, BUTTON_MIDDLE = 2, BUTTON_RIGHT = 3;
	public static final int SCROLL_BY_PIXEL = 0;

	public interface Core extends Library {
		Pointer ulCreateConfig();
		void ulDestroyConfig(Pointer config);
		void ulConfigSetResourcePathPrefix(Pointer config, Pointer prefix);
		void ulConfigSetCachePath(Pointer config, Pointer path);

		Pointer ulCreateRenderer(Pointer config);
		void ulDestroyRenderer(Pointer renderer);
		void ulUpdate(Pointer renderer);
		void ulRefreshDisplay(Pointer renderer, int displayId);
		void ulRender(Pointer renderer);
		Pointer ulDefaultSession(Pointer renderer);

		Pointer ulCreateViewConfig();
		void ulDestroyViewConfig(Pointer config);
		void ulViewConfigSetIsAccelerated(Pointer config, int accelerated);
		void ulViewConfigSetIsTransparent(Pointer config, int transparent);
		void ulViewConfigSetInitialDeviceScale(Pointer config, double scale);
		void ulViewConfigSetInitialFocus(Pointer config, int focused);

		Pointer ulCreateView(Pointer renderer, int width, int height, Pointer config, Pointer session);
		void ulDestroyView(Pointer view);
		void ulViewLoadHTML(Pointer view, Pointer html);
		void ulViewResize(Pointer view, int width, int height);
		void ulViewSetDeviceScale(Pointer view, double scale);
		Pointer ulViewGetSurface(Pointer view);
		Pointer ulViewEvaluateScript(Pointer view, Pointer js, PointerByReference exception);
		void ulViewFocus(Pointer view);
		void ulViewFireMouseEvent(Pointer view, Pointer event);
		void ulViewFireScrollEvent(Pointer view, Pointer event);
		void ulViewSetAddConsoleMessageCallback(Pointer view, ConsoleCallback callback, Pointer userData);

		Pointer ulCreateMouseEvent(int type, int x, int y, int button);
		void ulDestroyMouseEvent(Pointer event);
		Pointer ulCreateScrollEvent(int type, int dx, int dy);
		void ulDestroyScrollEvent(Pointer event);

		Pointer ulCreateString(String utf8);
		void ulDestroyString(Pointer string);
		Pointer ulStringGetData(Pointer string);

		int ulSurfaceGetWidth(Pointer surface);
		int ulSurfaceGetHeight(Pointer surface);
		int ulSurfaceGetRowBytes(Pointer surface);
		Pointer ulSurfaceLockPixels(Pointer surface);
		void ulSurfaceUnlockPixels(Pointer surface);
		IntRect.ByValue ulSurfaceGetDirtyBounds(Pointer surface);
		void ulSurfaceClearDirtyBounds(Pointer surface);
	}

	public interface AppCore extends Library {
		void ulEnablePlatformFontLoader();
		void ulEnablePlatformFileSystem(Pointer baseDir);
		void ulEnableDefaultLogger(Pointer logPath);
	}

	/** ULAddConsoleMessageCallback: the page's way of talking to the game (console.log("mango:...")). */
	public interface ConsoleCallback extends Callback {
		void invoke(Pointer userData, Pointer view, int source, int level, Pointer message, int line, int column, Pointer sourceId);
	}

	@Structure.FieldOrder({"left", "top", "right", "bottom"})
	public static class IntRect extends Structure {
		public int left;
		public int top;
		public int right;
		public int bottom;

		public static class ByValue extends IntRect implements Structure.ByValue {
		}

		public boolean empty() {
			return right <= left || bottom <= top;
		}
	}

	private static boolean tried;
	private static Core core;
	private static AppCore appCore;
	private static Path sdk;
	private static String failure = "";

	/** The bound library, loaded on first use; null when Ultralight is not available (see {@link #failure}). */
	public static synchronized Core get() {
		if (tried) return core;
		tried = true;
		String dir = System.getProperty("mangoconfig.ultralight", "");
		if (dir.isEmpty()) {
			failure = "no -Dmangoconfig.ultralight";
			return null;
		}
		try {
			Path root = Path.of(dir).toAbsolutePath().normalize();
			Path bin = root.resolve("bin");
			String os = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT);
			String core1 = os.contains("win") ? "Ultralight.dll" : os.contains("mac") ? "libUltralight.dylib" : "libUltralight.so";
			String app1 = os.contains("win") ? "AppCore.dll" : os.contains("mac") ? "libAppCore.dylib" : "libAppCore.so";
			if (!Files.isRegularFile(bin.resolve(core1)) || !Files.isDirectory(root.resolve("resources"))) {
				failure = "no Ultralight SDK at " + root;
				return null;
			}
			// RTLD_LAZY without RTLD_GLOBAL: Ultralight pulls in the system's fontconfig, FreeType and HarfBuzz; made global, they
			// interpose on Minecraft's own (LWJGL) FreeType, whose HarfBuzz calls then land in the system copy and crash on exit.
			Map<String, Object> options = Map.of(Library.OPTION_STRING_ENCODING, "UTF-8", Library.OPTION_OPEN_FLAGS, 1);
			Core c = Native.load(bin.resolve(core1).toString(), Core.class, options);
			AppCore a = Native.load(bin.resolve(app1).toString(), AppCore.class, options);
			sdk = root;
			core = c;
			appCore = a;
			return core;
		} catch (Throwable t) {
			failure = t.toString();
			core = null;
			return null;
		}
	}

	public static AppCore appCore() {
		return appCore;
	}

	/** The SDK root (bin/, resources/), once {@link #get} succeeded. */
	public static Path sdk() {
		return sdk;
	}

	public static String failure() {
		return failure;
	}

	/** A ULString for one call; the caller destroys it. */
	public static Pointer str(String s) {
		return core.ulCreateString(s);
	}

	public static String read(Pointer ulString) {
		if (ulString == null) return "";
		Pointer data = core.ulStringGetData(ulString);
		return data == null ? "" : data.getString(0, "UTF-8");
	}
}
