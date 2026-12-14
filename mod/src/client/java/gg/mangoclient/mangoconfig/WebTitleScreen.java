package gg.mangoclient.mangoconfig;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gg.mangoclient.mangoconfig.web.WebTexture;
import gg.mangoclient.mangoconfig.web.WebView;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * The title screen as an HTML page (web/title.html) rendered by Ultralight, so it looks exactly like the launcher. Where Ultralight or
 * a texture path is missing it is simply {@link MangoTitleScreen}, drawn in Java.
 *
 * The page is laid out in CSS pixels at the launcher's density (one CSS pixel per real pixel on a 1000 px tall window, scaled with
 * the window), independent of the GUI scale.
 */
public class WebTitleScreen extends MangoTitleScreen {
	// One page and one texture for every title screen the game shows: each visit only reloads the page. Freeing the texture when the
	// screen closed failed, as the frame that switched screens still drew it.
	private static WebView view;
	/** Chromium instead of Ultralight when the game was given -Dmangoconfig.cef (WebGL, variable fonts, backdrop blur). */
	private static gg.mangoclient.mangoconfig.web.ChromiumView chromium;
	private static final WebTexture texture = new WebTexture();
	private static boolean failed;
	/** The CSS zoom the page was loaded with (see {@link #zoom}). */
	private static double pageZoom = 1.0;

	@Override
	protected void init() {
		super.init();
		if (failed || !WebTexture.supported()) return;
		MinecraftClient mc = MinecraftClient.getInstance();
		int w = mc.getWindow().getFramebufferWidth(), h = mc.getWindow().getFramebufferHeight();
		double scale = density(h);
		pageZoom = Math.round(zoom(h) * 1000) / 1000.0;
		if (!System.getProperty("mangoconfig.cef", "").isEmpty()) {
			// Chromium lays the page out in real pixels: the pixel ratio becomes part of the page's CSS zoom
			double z = pageZoom;
			pageZoom = Math.round(z * scale * 1000) / 1000.0;
			String url = pageFile();
			if (chromium == null) chromium = gg.mangoclient.mangoconfig.web.ChromiumView.create(url, w, h);
			else {
				chromium.resize(w, h);
				chromium.load(url);
			}
			if (chromium != null) return;
			pageZoom = z;
		}
		if (view == null) {
			view = WebView.create(w, h, scale);
			if (view == null) {
				failed = true;
				return;
			}
		} else {
			view.resize(w, h, scale);
		}
		view.load(page());
	}

	/**
	 * Real pixels per CSS pixel: 1 on a window up to 1000 px tall, growing with taller ones (at most 3). Never below 1: Ultralight's
	 * CPU renderer then paints only that fraction of the surface (a 0.75 ratio left everything outside the top-left 75 % blank).
	 * Smaller windows get a CSS zoom on the page instead (see {@link #zoom}).
	 */
	private static double density(int framebufferHeight) {
		return Math.max(1.0, Math.min(3.0, framebufferHeight / 900.0));
	}

	/** The page's own CSS zoom for windows under 1000 px tall (0.72 at the least). */
	private static double zoom(int framebufferHeight) {
		return Math.max(0.85, Math.min(1.0, framebufferHeight / 760.0));
	}

	/** The page as a file for Chromium (it loads URLs; a data URL of this size is slow), in the game's cache folder. */
	private String pageFile() {
		try {
			java.nio.file.Path dir = FabricLoader.getInstance().getGameDir().resolve("mangoconfig-cache");
			java.nio.file.Files.createDirectories(dir);
			java.nio.file.Path file = dir.resolve("title.html");
			java.nio.file.Files.writeString(file, page());
			return file.toUri().toString();
		} catch (IOException e) {
			return "about:blank";
		}
	}

	private boolean drawChromium(DrawContext ctx, int mouseX, int mouseY) {
		float s = Ui.px();
		gg.mangoclient.mangoconfig.web.ChromiumView.pump();
		chromium.mouseMove(Math.round(mouseX * s), Math.round(mouseY * s));
		java.util.List<String> keys = new java.util.ArrayList<>();
		chromium.drainActions(keys::add);
		texture.upload(chromium);
		texture.draw(ctx, s);
		for (String key : keys) {
			Runnable run = action(key);
			if (run != null) {
				Ui.click();
				run.run();
				break;
			}
		}
		return true;
	}

	@Override
	protected boolean drawWeb(DrawContext ctx, int mouseX, int mouseY) {
		if (chromium != null) return drawChromium(ctx, mouseX, mouseY);
		if (view == null) return false;
		float s = Ui.px();
		view.mouseMove(Math.round(mouseX * s), Math.round(mouseY * s));
		view.tick();
		// the page's clicks run after this frame is drawn: an action may leave this screen, which frees the view
		java.util.List<String> keys = new java.util.ArrayList<>();
		view.drainActions(keys::add);
		texture.upload(view);
		texture.draw(ctx, s);
		for (String key : keys) {
			Runnable run = action(key);
			if (run != null) {
				Ui.click();
				run.run();
				break;
			}
		}
		return true;
	}

	@Override
	protected boolean webMouseDown(double mx, double my) {
		if (chromium != null) {
			float s = Ui.px();
			int x = (int) Math.round(mx * s), y = (int) Math.round(my * s);
			chromium.mouseDown(x, y, 0);
			chromium.mouseUp(x, y, 0);
			return true;
		}
		if (view == null) return false;
		float s = Ui.px();
		// real pixels; Ultralight maps them through the page's CSS zoom itself
		int x = (int) Math.round(mx * s), y = (int) Math.round(my * s);
		view.mouseDown(x, y, gg.mangoclient.mangoconfig.web.Ultralight.BUTTON_LEFT);
		view.mouseUp(x, y, gg.mangoclient.mangoconfig.web.Ultralight.BUTTON_LEFT);
		return true;
	}

	/** The game is closing: the page, its texture and Ultralight go (see MinecraftClientMixin). */
	public static void shutdown() {
		WebMenuScreen.shutdown();
		if (chromium != null) chromium.close();
		chromium = null;
		gg.mangoclient.mangoconfig.web.ChromiumView.shutdown();
		if (view != null) view.close();
		view = null;
		texture.release();
		WebView.shutdown();
	}

	// --- the page -----------------------------------------------------------------------------------

	private String page() {
		String html = resource("/assets/mangoconfig/web/title.html");
		JsonObject data = new JsonObject();
		MinecraftClient mc = MinecraftClient.getInstance();
		data.addProperty("player", mc.getSession().getUsername());
		data.addProperty("skin", WebMenuScreen.skinDataUrl());
		data.addProperty("mc", FabricLoader.getInstance().getModContainer("minecraft")
			.map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse(""));
		data.addProperty("mod", FabricLoader.getInstance().getModContainer("mangoconfig")
			.map(m -> m.getMetadata().getVersion().getFriendlyString().split("\\+")[0]).orElse(""));
		JsonArray entries = new JsonArray();
		for (Entry e : entries()) entries.add(entry(e.key(), e.icon(), e.label().getString(), e.primary()));
		data.add("entries", entries);
		data.add("options", entry("options", "sliders", Text.translatable("menu.options").getString(), false));
		data.add("quit", entry("quit", "power", WebMenuScreen.tr("Quit"), false));
		data.add("language", entry("language", "language", "", false));
		data.add("access", entry("access", "access", "", false));
		return html
			.replace("%%FONT_UI%%", base64("/assets/mangoconfig/web/inter.woff2"))
			.replace("%%FONT_DISPLAY%%", base64("/assets/mangoconfig/font/bricolage_bold.ttf"))
			.replace("%%LOGO%%", base64("/assets/mangoconfig/textures/icons/mangoclient_logo.png"))
			.replace("%%ICONS%%", icons(entries()))
			.replace("%%DATA%%", data.toString())
			.replace("%%ZOOM%%", String.format(java.util.Locale.ROOT, "%.3f", pageZoom));
	}

	/** CSS size of the page's icons (title.html, .ic). */
	private static final double ICON_CSS = 18;

	/**
	 * The page's icons at exactly the size they are drawn in real pixels (18 CSS px times the page zoom and the pixel ratio), so
	 * Ultralight shows them 1:1 instead of scaling one big image down, as OneConfig rasterises its SVGs at the drawn size.
	 */
	private String icons(java.util.List<Entry> list) {
		MinecraftClient mc = MinecraftClient.getInstance();
		int h = mc.getWindow().getFramebufferHeight();
		int px = (int) Math.max(14, Math.min(54, Math.round(ICON_CSS * pageZoom * density(h))));
		java.util.Set<String> names = new java.util.LinkedHashSet<>();
		for (Entry e : list) names.add(e.icon());
		names.addAll(java.util.List.of("sliders", "power", "language", "access", "web", "discord"));
		JsonObject out = new JsonObject();
		for (String name : names) {
			byte[] png = bytes("/assets/mangoconfig/web/icons/" + name + "/" + px + ".png");
			if (png.length == 0) continue;
			JsonObject o = new JsonObject();
			o.addProperty("png", Base64.getEncoder().encodeToString(png));
			out.add(name, o);
		}
		return out.toString();
	}

	private static JsonObject entry(String key, String icon, String label, boolean primary) {
		JsonObject o = new JsonObject();
		o.addProperty("key", key);
		o.addProperty("icon", icon);
		o.addProperty("label", label);
		o.addProperty("primary", primary);
		return o;
	}

	private static byte[] bytes(String path) {
		try (InputStream in = WebTitleScreen.class.getResourceAsStream(path)) {
			return in == null ? new byte[0] : in.readAllBytes();
		} catch (IOException e) {
			return new byte[0];
		}
	}

	private static String resource(String path) {
		return new String(bytes(path), StandardCharsets.UTF_8);
	}

	private static String base64(String path) {
		return Base64.getEncoder().encodeToString(bytes(path));
	}
}
