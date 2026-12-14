package gg.mangoclient.mangoconfig;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gg.mangoclient.mangoconfig.web.ChromiumView;
import gg.mangoclient.mangoconfig.web.WebTexture;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The title screen as the launcher's page (web/title.html, shared with mod/) rendered by Chromium, when the game was given it
 * ({@code -Dmangoconfig.cef}, the launcher passes it when Chromium is in its data folder). Otherwise it is simply
 * {@link MangoTitleScreen}, drawn in Java.
 *
 * The page is laid out in real pixels at the launcher's density: its CSS zoom carries the window's size.
 */
public class WebTitleScreen extends MangoTitleScreen {
	// One page and one texture for every title screen the game shows: each visit only reloads the page.
	private static ChromiumView chromium;
	private static final WebTexture texture = new WebTexture();
	private static double pageZoom = 1.0;

	@Override
	protected void init() {
		super.init();
		if (System.getProperty("mangoconfig.cef", "").isEmpty()) return;
		Minecraft mc = Minecraft.getInstance();
		int w = mc.getWindow().getWidth(), h = mc.getWindow().getHeight();
		pageZoom = Math.round(zoom(h) * density(h) * 1000) / 1000.0;
		String url = pageFile();
		if (url == null) return;
		if (chromium == null) chromium = ChromiumView.create(url, w, h);
		else {
			chromium.resize(w, h);
			chromium.load(url);
		}
	}

	/** Real pixels per CSS pixel: 1 up to a 900 px tall window, growing with taller ones (at most 3). */
	private static double density(int framebufferHeight) {
		return Math.max(1.0, Math.min(3.0, framebufferHeight / 900.0));
	}

	/** The page's own CSS zoom for small windows (0.85 at the least). */
	private static double zoom(int framebufferHeight) {
		return Math.max(0.85, Math.min(1.0, framebufferHeight / 760.0));
	}

	/** The page as a file for Chromium, in the game's cache folder. */
	private String pageFile() {
		try {
			Path dir = FabricLoader.getInstance().getGameDir().resolve("mangoconfig-cache");
			Files.createDirectories(dir);
			Path file = dir.resolve("title.html");
			String html = page();
			if (html == null) return null;
			Files.writeString(file, html);
			return file.toUri().toString();
		} catch (IOException e) {
			return null;
		}
	}

	@Override
	protected boolean drawWeb(GuiGraphicsExtractor ctx, int mouseX, int mouseY) {
		if (chromium == null) return false;
		float s = Ui.px();
		ChromiumView.pump();
		chromium.mouseMove(Math.round(mouseX * s), Math.round(mouseY * s));
		List<String> keys = new ArrayList<>();
		chromium.drainActions(keys::add);
		texture.upload(chromium);
		texture.draw(ctx, s);
		// after the frame: an action may leave this screen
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
		if (chromium == null) return false;
		float s = Ui.px();
		int x = (int) Math.round(mx * s), y = (int) Math.round(my * s);
		chromium.mouseDown(x, y, 0);
		chromium.mouseUp(x, y, 0);
		return true;
	}

	/** The game is closing (see MinecraftCloseMixin): this page, then the menu's and Chromium itself. */
	public static void shutdown() {
		if (chromium != null) chromium.close();
		chromium = null;
		texture.release();
		WebMenuScreen.shutdown();
	}

	// --- the page -----------------------------------------------------------------------------------

	private String page() {
		String html = resource("/assets/mangoconfig/web/title.html");
		if (html.isEmpty()) return null;
		JsonObject data = new JsonObject();
		Minecraft mc = Minecraft.getInstance();
		data.addProperty("player", mc.getUser().getName());
		data.addProperty("skin", WebMenuScreen.skinDataUrl());
		data.addProperty("mc", FabricLoader.getInstance().getModContainer("minecraft")
			.map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse(""));
		data.addProperty("mod", FabricLoader.getInstance().getModContainer("mangoconfig")
			.map(m -> m.getMetadata().getVersion().getFriendlyString().split("\\+")[0]).orElse(""));
		JsonArray entries = new JsonArray();
		for (Entry e : entries()) entries.add(entry(e.key(), e.icon(), e.label().getString(), e.primary()));
		data.add("entries", entries);
		data.add("options", entry("options", "sliders", Component.translatable("menu.options").getString(), false));
		data.add("quit", entry("quit", "power", WebMenuScreen.tr("Quit"), false));
		data.add("language", entry("language", "language", "", false));
		data.add("access", entry("access", "access", "", false));
		if (friendsButton != null) {
			JsonObject friends = new JsonObject();
			friends.addProperty("count", gg.mangoclient.mangoconfig.compat.Compat.friendRequests(friendsButton));
			data.add("friends", friends);
		}
		return html
			.replace("%%FONT_UI%%", base64("/assets/mangoconfig/web/inter.woff2"))
			.replace("%%FONT_DISPLAY%%", base64("/assets/mangoconfig/font/bricolage_bold.ttf"))
			.replace("%%LOGO%%", base64("/assets/mangoconfig/textures/icons/mangoclient_logo.png"))
			.replace("%%ICONS%%", icons(entries()))
			.replace("%%DATA%%", data.toString())
			.replace("%%ZOOM%%", String.format(Locale.ROOT, "%.3f", pageZoom));
	}

	/** CSS size of the page's icons (title.html, .ic). */
	private static final double ICON_CSS = 18;

	/** The page's icons rasterised at exactly the size they are drawn in real pixels (web/icons/<name>/<px>.png). */
	private String icons(List<Entry> list) {
		int px = (int) Math.max(14, Math.min(54, Math.round(ICON_CSS * pageZoom)));
		Set<String> names = new LinkedHashSet<>();
		for (Entry e : list) names.add(e.icon());
		names.addAll(List.of("sliders", "power", "language", "access", "web", "discord", "multi"));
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
