package gg.mangoclient.mangoconfig;

import com.google.gson.JsonObject;
import gg.mangoclient.mangoconfig.compat.Compat;
import gg.mangoclient.mangoconfig.modules.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.InputUtil;

import java.util.ArrayList;
import java.util.List;

/**
 * MangoConfig - MangoClient's in-game HUD and settings layer.
 *
 * Everything runs off the one HUD hook in GuiMixin: the modules are drawn, the
 * open key is polled, and the click counter is sampled. No Fabric API, no
 * lifecycle events, nothing else to go wrong on a stranger's instance.
 */
public class MangoConfig implements ClientModInitializer {
	public static final String NAME = "MangoConfig";

	private static final List<HudModule> MODULES = new ArrayList<>();
	private static final List<Category> CATEGORIES = new ArrayList<>();
	private static ConfigFile config;

	/** Rising-edge state for the open key, so holding it does not toggle madly. */
	private static boolean openKeyWasDown;

	@Override
	public void onInitializeClient() {
		// Roughly in the order a player would look for them: performance, then
		// the world, then the fight, then the odds and ends.
		MODULES.add(new FpsModule());
		MODULES.add(new PingModule());
		MODULES.add(new MemoryModule());
		MODULES.add(new CoordinatesModule());
		MODULES.add(new DirectionModule());
		MODULES.add(new BiomeModule());
		MODULES.add(new DayModule());
		MODULES.add(new ServerModule());
		MODULES.add(new SpeedModule());
		MODULES.add(new ArmourModule());
		MODULES.add(new StatsModule());
		MODULES.add(new SaturationModule());
		MODULES.add(new PotionsModule());
		MODULES.add(new ItemsModule());
		MODULES.add(new CpsModule());
		MODULES.add(new ReachModule());
		MODULES.add(new ComboModule());
		MODULES.add(new KeystrokesModule());
		MODULES.add(new SprintModule());
		MODULES.add(new SessionModule());
		MODULES.add(new ClockModule());
		MODULES.add(new NowPlayingModule());

		config = new ConfigFile();
		config.load(MODULES);

		// Wrapped, because the presence rides on a third-party library nested in
		// this jar: if it is ever missing, the HUD still has to come up.
		try {
			RPCManager.start();
		} catch (Throwable ignored) {
		}

		Presence.init();
		gg.mangoclient.mangoconfig.lyrics.Lyrics.init();
	}

	public static List<HudModule> modules() {
		return MODULES;
	}

	/**
	 * Built on first use rather than at start-up: Minecraft's own options do
	 * not exist yet while mods are initialising, and half this screen is bound
	 * straight to them.
	 */
	public static List<Category> categories() {
		if (CATEGORIES.isEmpty()) {
			// Standalone mods and the HUD have a page each; PvP keeps everything
			// a fighter reaches for in one place.
			List<ModEntry> mods = new ArrayList<>();
			mods.add(ModEntry.of("Zoom", "Hold a key to zoom; scroll to change the amount.",
				Mods.zoom, Mods.zoomKey, Mods.zoomLevel));
			mods.add(ModEntry.of("Crosshair", "Replaces vanilla's crosshair with your own.",
				Mods.crosshair, Mods.crosshairStyle, Mods.crosshairWidth, Mods.crosshairHeight,
				Mods.crosshairGap, Mods.crosshairThickness, Mods.crosshairColour, Mods.crosshairOutline,
				Mods.crosshairHideThirdPerson));
			mods.add(ModEntry.of("Fullbright", "150000% light while preserving your normal brightness.",
				GameSettings.fullbright()));
			mods.add(ModEntry.of("Mango Badge", "A mango next to everyone on MangoClient.",
				Mods.mangoBadge));
			CATEGORIES.add(new Category("mods", "Mods", "Everything the client adds, one switch each.")
				.withEntries(mods));
			CATEGORIES.add(new Category("cosmetics", "Cosmetics", "Capes, wings and hats. Everyone on MangoClient sees them.")
				.asWardrobe());
			CATEGORIES.add(new Category("hud", "HUD", "Information on screen. Drag it into place with Edit HUD.")
				.withEntries(MODULES.stream().map(ModEntry::of).toList()));
			CATEGORIES.add(new Category("visuals", "Visuals", "How the world and vanilla's screens look.")
				.withEntries(visuals()));
			CATEGORIES.add(new Category("pvp", "PvP", "Client-side tweaks for the fight.")
				.withEntries(List.of(
					ModEntry.of("Lower Shield", "Blocks with the shield held lower on screen.",
						Pvp.lowerShield, Pvp.lowerShieldAmount),
					ModEntry.of("No Explosions", "Hides crystal, TNT and wind charge explosions.",
						Pvp.noExplosions),
					ModEntry.of("No Totem Pop", "Skips the totem flash across the screen.",
						Pvp.noTotemAnimation),
					ModEntry.of("No Hurt Cam", "Keeps the view still when something hits you.",
						Mods.noHurtCam))));
			CATEGORIES.add(new Category("overlays", "Overlays", "Parts of the vanilla HUD you can drop.")
				.withEntries(List.of(
					ModEntry.of("Hide Scoreboard", "Drops the scoreboard on the right.", Mods.hideScoreboard),
					ModEntry.of("Hide Boss Bar", "Drops the boss bar at the top.", Mods.hideBossBar),
					ModEntry.of("Hide Effects", "Drops vanilla's effect icons.", Mods.hideEffectIcons),
					ModEntry.of("Hide Portal", "Drops the purple haze in a portal.", Mods.hidePortalOverlay),
					ModEntry.of("Hide Nausea", "Drops the nausea wobble.", Mods.hideNausea),
					ModEntry.of("Hide Item Name", "Drops the item name popup.", Mods.hideItemName),
					ModEntry.of("Low Fire", "Keeps the flames out of your view while burning.",
						Mods.lowFire, Mods.fireHeight),
					ModEntry.of("Hide Pumpkin", "Clear view with a pumpkin on your head.", Mods.hidePumpkin),
					ModEntry.of("Hide Frost", "Drops the powder snow frost.", Mods.hidePowderSnow),
					ModEntry.of("Hide Vignette", "Drops the dark screen edges.", Mods.hideVignette),
					ModEntry.of("Hide Underwater", "Drops the blue tint under water.", Mods.hideUnderwater))));
			CATEGORIES.add(new Category("lyrics", "Music", "Spotify lyrics across the sky, and a sky to match.")
				.withEntries(gg.mangoclient.mangoconfig.lyrics.Lyrics.entries()));
			CATEGORIES.add(new Category("video", "Video", "Minecraft's own video settings.")
				.withOptions(GameSettings.video()));
			CATEGORIES.add(new Category("controls", "Controls", "Mouse, keys and chat.")
				.withOptions(GameSettings.controls()));
			CATEGORIES.add(new Category("client", "Settings", "MangoClient itself: keys, look and feel.")
				.withOption(new Option.Section("General"))
				.withOption(new Option.Bool("hudEnabled", "Show HUD", true)
					.bind(() -> config.hudEnabled, v -> { config.hudEnabled = v; save(); }))
				.withOption(Mods.openKey)
				.withOption(ClientTheme.titleScreen)
				.withOption(new Option.Section("Theme"))
				.withOption(ClientTheme.accent)
				.withOption(ClientTheme.chroma)
				.withOption(ClientTheme.chromaSpeed)
				.withOption(ClientTheme.panelOpacity)
				.withOption(ClientTheme.backgroundDim)
				.withOption(ClientTheme.radius)
				.withOption(new Option.Section("Cards"))
				.withOption(ClientTheme.cardSize)
				.withOption(ClientTheme.cardDescriptions)
				.withOption(new Option.Section("Motion and sound"))
				.withOption(ClientTheme.animations)
				.withOption(ClientTheme.animationSpeed)
				.withOption(ClientTheme.clickSounds)
				.withOption(new Option.Section("About"))
				.withOption(new Option.Readout("Active mods",
					() -> MODULES.stream().filter(m -> m.enabled).count() + " of " + MODULES.size() + " HUD modules"))
				.withOption(new Option.Readout("Version", () -> FabricLoader.getInstance().getModContainer("mangoconfig")
					.map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("?"))));
		}
		return CATEGORIES;
	}

	private static List<ModEntry> visuals() {
		var o = MinecraftClient.getInstance().options;
		// The chat card also carries vanilla's own chat look, bound like the
		// Video page's rows, so everything about the chat sits in one place.
		Option chatBackground = new Option.Range("chatBackground", "Chat background", 50, 0, 100, "%")
			.bind(() -> (int) Math.round(o.getTextBackgroundOpacity().getValue() * 100),
				v -> o.getTextBackgroundOpacity().setValue(v / 100.0))
			.hint("Vanilla's text background; the tab list uses it too.");
		Option chatSpacing = new Option.Range("chatSpacing", "Line spacing", 0, 0, 100, "%")
			.bind(() -> (int) Math.round(o.getChatLineSpacing().getValue() * 100),
				v -> o.getChatLineSpacing().setValue(v / 100.0));
		Option chatWidth = new Option.Range("chatWidth", "Chat width", 100, 0, 100, "%")
			.bind(() -> (int) Math.round(o.getChatWidth().getValue() * 100),
				v -> o.getChatWidth().setValue(v / 100.0));

		return List.of(
			ModEntry.of("Block Overlay", "Your own colour on the block outline.",
				Visuals.blockOverlay, Visuals.outlineColour, Visuals.outlineOpacity),
			ModEntry.of("Brightness", "Brighter than vanilla allows, at a level you pick.",
				Visuals.brightness, Visuals.brightnessLevel),
			ModEntry.of("Colour Saturation", "Richer or more washed-out colours.",
				Visuals.saturation, Visuals.saturationLevel),
			ModEntry.of("Custom Chat", "Smooth chat and the look of the chat box.",
				Visuals.smoothChat, Visuals.smoothChatTime, chatBackground, chatSpacing, chatWidth),
			ModEntry.of("Custom F3", "Background, colour and shadow of the debug screen.",
				Visuals.customF3, Visuals.f3Background, Visuals.f3TextColour, Visuals.f3Shadow),
			ModEntry.of("Custom Fog", "Push the fog back or clear it out.",
				Visuals.customFog, Visuals.noWorldFog, Visuals.fogDistance, Visuals.noLiquidFog),
			ModEntry.of("Item View", "Size and position of the item in your hand.",
				Visuals.itemView, Visuals.itemScale, Visuals.itemX, Visuals.itemY, Visuals.itemZ,
				Visuals.noSwitchAnimation),
			ModEntry.of("Particles", "Fewer particles, bigger hit bursts, no clutter.",
				Visuals.particles, Visuals.particleAmount, Visuals.hitParticles, Visuals.hideBlockParticles,
				Visuals.hideRainSplashes, Visuals.hidePotionSwirls),
			ModEntry.of("Weather & Time", "Your own weather and time of day, only for you.",
				Visuals.weatherTime, Visuals.weather, Visuals.fixedTime, Visuals.timeHour),
			ModEntry.of("Hitboxes", "Colour and lines of the F3+B hitboxes.",
				Visuals.hitboxes, Visuals.hitboxColour, Visuals.hitboxEye, Visuals.hitboxLook),
			ModEntry.of("Tab & Scoreboard", "See-through tab list and scoreboard, text shadow on or off.",
				Visuals.tabScoreboard, Visuals.tabBackground, Visuals.tabEntries, Visuals.scoreboardBackground,
				Visuals.tabShadow, Visuals.scoreboardShadow),
			ModEntry.of("UI Scale", "Inventories at a different size from the rest of the GUI.",
				Visuals.uiScale, Visuals.inventoryScale));
	}

	public static ConfigFile config() {
		return config;
	}

	public static void save() {
		if (config != null) config.save(MODULES);
	}

	/** Called from the HUD mixin, after vanilla has drawn its own overlay. */
	public static void onHudRender(DrawContext ctx) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc == null || mc.player == null) return;

		pollOpenKey(mc);
		pollZoomKey(mc);
		ClickCounter.tick();
		gg.mangoclient.mangoconfig.lyrics.Lyrics.tick();

		// The editor draws the modules itself, with handles; drawing them here
		// too would double every element.
		if (mc.currentScreen instanceof HudEditorScreen) return;
		// The lyrics belong to the world more than to the HUD, so "Show HUD"
		// off leaves them up; they have their own switch.
		gg.mangoclient.mangoconfig.lyrics.SkyLyricsRenderer.render(ctx);
		if (config != null && !config.hudEnabled) return;
		renderModules(ctx, mc, false);
	}

	/** Shared by the HUD and the editor so what you drag is what you get. */
	public static void renderModules(DrawContext ctx, MinecraftClient mc, boolean preview) {
		TextRenderer font = mc.textRenderer;
		int screenW = mc.getWindow().getScaledWidth();
		int screenH = mc.getWindow().getScaledHeight();

		for (HudModule module : MODULES) {
			// The editor arranges what is actually switched on; drawing the rest
			// would bury the screen under boxes nobody asked for.
			if (!module.enabled) continue;
			if (!preview && !module.visible(mc)) continue;
			drawModule(ctx, mc, font, module, screenW, screenH, preview);
		}
	}

	/**
	 * True while the HUD editor is open. Modules that would draw nothing use it
	 * to show a sample instead, so there is something to take hold of.
	 */
	public static boolean previewing() {
		MinecraftClient mc = MinecraftClient.getInstance();
		return mc != null && mc.currentScreen instanceof HudEditorScreen;
	}

	public static void drawModule(DrawContext ctx, MinecraftClient mc, TextRenderer font,
			HudModule module, int screenW, int screenH, boolean preview) {
		// Position and clamping come from bounds(), the same rectangle the HUD
		// editor frames - so what is dragged there is exactly what draws here,
		// padding included, instead of two slightly different boxes.
		float s = module.scaleFactor();
		int w = Math.max(1, module.width(mc, font, preview));
		int h = Math.max(1, module.height(mc, font, preview));
		int[] b = bounds(mc, module, preview);
		int inset = Math.round(module.padding() * s);

		Compat.push(ctx);
		Compat.translate(ctx, (float) (b[0] + inset), (float) (b[1] + inset));
		Compat.scale(ctx, s, s);
		module.renderBackground(ctx, w, h);
		module.render(ctx, mc, font, preview);
		Compat.pop(ctx);
	}

	private static boolean audited;

	/**
	 * Development only, behind -Dmangoconfig.audit=true: once loading is done, load
	 * every class this mod hooks so a hook that no longer fits a Minecraft
	 * version fails now, in the log, rather than the first time a player
	 * happens to open F3 or turn on hitboxes.
	 */
	public static void audit(MinecraftClient mc) {
		if (audited || !Boolean.getBoolean("mangoconfig.audit") || mc.getOverlay() != null) return;
		audited = true;
		org.spongepowered.asm.mixin.MixinEnvironment.getCurrentEnvironment().audit();
		org.slf4j.LoggerFactory.getLogger(NAME).info("MangoConfig mixin audit finished");
	}

	private static void pollOpenKey(MinecraftClient mc) {
		if (config == null) return;
		boolean down = Compat.isKeyPressed(mc.getWindow(), Mods.openKey.value);
		if (down && !openKeyWasDown && mc.currentScreen == null) {
			mc.setScreen(new MangoConfigScreen());
		}
		openKeyWasDown = down;
	}

	/**
	 * Zoom is held rather than toggled, and only in the world: holding the key
	 * while a menu is open would zoom the moment the menu closed.
	 */
	private static void pollZoomKey(MinecraftClient mc) {
		Mods.zoomActive = Mods.zoom.value
			&& mc.currentScreen == null
			&& Compat.isKeyPressed(mc.getWindow(), Mods.zoomKey.value);
	}

	/** Bounds of a module on screen, used by the editor for hit testing. */
	public static int[] bounds(MinecraftClient mc, HudModule module) {
		return bounds(mc, module, previewing());
	}

	public static int[] bounds(MinecraftClient mc, HudModule module, boolean preview) {
		TextRenderer font = mc.textRenderer;
		int screenW = mc.getWindow().getScaledWidth();
		int screenH = mc.getWindow().getScaledHeight();
		float s = module.scaleFactor();
		int pad = module.padding();
		int w = Math.round((Math.max(1, module.width(mc, font, preview)) + pad * 2) * s);
		int h = Math.round((Math.max(1, module.height(mc, font, preview)) + pad * 2) * s);
		return new int[]{module.pixelX(screenW, w), module.pixelY(screenH, h), w, h};
	}

	/** Everything a module owns, as JSON, for the config file. */
	public static JsonObject dump(HudModule module) {
		JsonObject json = new JsonObject();
		module.save(json);
		return json;
	}

}
