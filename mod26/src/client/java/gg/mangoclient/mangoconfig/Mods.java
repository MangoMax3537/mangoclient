package gg.mangoclient.mangoconfig;

import com.mojang.blaze3d.platform.InputConstants;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The mods that are not HUD elements: things that change how the game looks or
 * behaves rather than drawing a plate somewhere.
 *
 * They live here as plain settings so the screen can draw them with the same
 * rows it draws everything else, and the mixins only ever read a boolean.
 */
public final class Mods {
	private Mods() {
	}

	/** The key that opens the settings screen; shown on the Client page. */
	public static final Option.Key openKey =
		new Option.Key("openKey", "Open MangoConfig", InputConstants.KEY_RSHIFT);

	// --- zoom ---------------------------------------------------------------

	public static final Option.Bool zoom = new Option.Bool("zoom", "Zoom", true);
	public static final Option.Range zoomLevel = new Option.Range("zoomLevel", "Zoom amount", 4, 2, 10, "x");
	public static final Option.Key zoomKey = new Option.Key("zoomKey", "Zoom key", InputConstants.KEY_C);

	// --- freelook (see Freelook) ------------------------------------------------
	public static final Option.Bool freelook = new Option.Bool("freelook", "Freelook", true);
	public static final Option.Key freelookKey = new Option.Key("freelookKey", "Freelook key", InputConstants.KEY_LALT);
	public static final Option.Bool freelookToggle = new Option.Bool("freelookToggle", "Toggle instead of hold", false);

	/** Set once a frame from the HUD hook; the renderer mixin only reads it. */
	public static volatile boolean zoomActive;
	private static float renderedZoom = 1.0f;
	private static long lastZoomNanos;
	private static boolean lastZoomActive;

	public static float zoomFactor() {
		long now = System.nanoTime();
		boolean active = zoomActive;
		if (lastZoomNanos == 0L || active != lastZoomActive) {
			lastZoomNanos = now;
			lastZoomActive = active;
			return renderedZoom;
		}

		// Exponential easing is frame-rate independent and also smooths wheel
		// changes to zoomLevel. About 95% of the movement finishes in 250 ms.
		float seconds = Math.min(0.1f, (now - lastZoomNanos) / 1_000_000_000.0f);
		lastZoomNanos = now;
		float target = active ? zoomLevel.get() : 1.0f;
		float blend = 1.0f - (float) Math.exp(-12.0f * seconds);
		renderedZoom += (target - renderedZoom) * blend;
		if (Math.abs(target - renderedZoom) < 0.001f) renderedZoom = target;
		return renderedZoom;
	}

	// --- camera and crosshair ------------------------------------------------

	public static final Option.Bool noHurtCam = new Option.Bool("noHurtCam", "No hurt camera", false);

	/** The grey mango next to MangoClient players, in tab and over the head. */
	public static final Option.Bool mangoBadge = new Option.Bool("mangoBadge", "Mango badge", true);

	public static final Option.Bool crosshair = new Option.Bool("crosshair", "Custom crosshair", false);
	public static final Option.Choice crosshairStyle =
		new Option.Choice("crosshairStyle", "Crosshair style", 0, "Cross", "Dot", "Cross + dot");
	public static final Option.Range crosshairWidth =
		new Option.Range("crosshairWidth", "Arm length - across", 4, 0, 16, " px");
	public static final Option.Range crosshairHeight =
		new Option.Range("crosshairHeight", "Arm length - up/down", 4, 0, 16, " px");
	public static final Option.Range crosshairGap = new Option.Range("crosshairGap", "Centre gap", 2, 0, 8, " px");
	public static final Option.Range crosshairThickness =
		new Option.Range("crosshairThickness", "Thickness", 1, 1, 4, " px");
	public static final Option.Colour crosshairColour = new Option.Colour("crosshairColour", "Colour", Theme.TEXT);
	public static final Option.Bool crosshairOutline = new Option.Bool("crosshairOutline", "Outline", true);
	public static final Option.Bool crosshairHideThirdPerson =
		new Option.Bool("crosshairHideThirdPerson", "Hide in third person", true);

	// --- overlays vanilla draws that a player may not want -------------------

	public static final Option.Bool hideScoreboard = new Option.Bool("hideScoreboard", "Hide scoreboard", false);
	public static final Option.Bool hideBossBar = new Option.Bool("hideBossBar", "Hide boss bar", false);
	public static final Option.Bool hideEffectIcons =
		new Option.Bool("hideEffectIcons", "Hide vanilla effect icons", false);
	public static final Option.Bool hidePortalOverlay =
		new Option.Bool("hidePortalOverlay", "Hide portal overlay", false);
	public static final Option.Bool hideNausea = new Option.Bool("hideNausea", "Hide nausea wobble", false);
	public static final Option.Bool hideItemName = new Option.Bool("hideItemName", "Hide item name popup", false);
	public static final Option.Bool hidePumpkin = new Option.Bool("hidePumpkin", "Hide pumpkin view", false);
	public static final Option.Bool hidePowderSnow = new Option.Bool("hidePowderSnow", "Hide powder snow frost", false);
	public static final Option.Bool hideVignette = new Option.Bool("hideVignette", "Hide vignette", false);
	public static final Option.Bool hideUnderwater = new Option.Bool("hideUnderwater", "Hide underwater tint", false);
	public static final Option.Bool lowFire = new Option.Bool("lowFire", "Low fire", false);
	public static final Option.Range fireHeight = new Option.Range("fireHeight", "Lower by", 50, 10, 100, "%").step(5);

	/** How far down to push the burning overlay, in its own units; 0 leaves vanilla's. */
	public static float fireDrop() {
		return lowFire.value ? 0.45f * fireHeight.get() / 100f : 0f;
	}

	static {
		zoom.hint = "Hold the key to zoom in; scroll to change the amount.";
		freelook.hint = "Hold the key to look around your player; you keep walking where you face.";
		freelookToggle.hint = "Press once to look around, again to stop.";
		mangoBadge.hint = "Off hides the mangos for you; others still see yours.";
		noHurtCam.hint = "No camera shake on hits";
		crosshair.hint = "Replaces vanilla's, and its attack indicator with it.";
		crosshairWidth.hint = "The left and right arms; 0 drops them.";
		crosshairHeight.hint = "The top and bottom arms; 0 drops them.";
		crosshairHideThirdPerson.hint = "No crosshair while the camera is behind you (F5).";
		hideEffectIcons.hint = "The Effects module can show them instead.";
		hidePortalOverlay.hint = "The purple haze while standing in a portal.";
		hideItemName.hint = "The name that flashes up when you swap item.";
		hidePumpkin.hint = "See normally with a carved pumpkin on your head.";
		hideVignette.hint = "The dark edges vanilla draws around the screen.";
		hideUnderwater.hint = "The dark blue texture over your view under water.";
		fireHeight.hint = "100% takes the flames off the screen entirely.";
	}

	/** Everything that must be written to the config file. */
	public static List<Option> all() {
		List<Option> list = new ArrayList<>(gameplay());
		list.addAll(overlays());
		list.add(openKey);
		return list;
	}

	public static List<Option> gameplay() {
		List<Option> list = new ArrayList<>();
		list.add(zoom);
		list.add(zoomKey);
		list.add(zoomLevel);
		list.add(freelook);
		list.add(freelookKey);
		list.add(freelookToggle);
		list.add(noHurtCam);
		list.add(mangoBadge);
		list.add(crosshair);
		list.add(crosshairStyle);
		list.add(crosshairWidth);
		list.add(crosshairHeight);
		list.add(crosshairGap);
		list.add(crosshairThickness);
		list.add(crosshairColour);
		list.add(crosshairOutline);
		list.add(crosshairHideThirdPerson);
		return list;
	}

	public static List<Option> overlays() {
		List<Option> list = new ArrayList<>();
		list.add(hideScoreboard);
		list.add(hideBossBar);
		list.add(hideEffectIcons);
		list.add(hidePortalOverlay);
		list.add(hideNausea);
		list.add(hideItemName);
		list.add(hidePumpkin);
		list.add(hidePowderSnow);
		list.add(hideVignette);
		list.add(hideUnderwater);
		list.add(lowFire);
		list.add(fireHeight);
		return list;
	}

	// --- crosshair drawing ---------------------------------------------------

	/**
	 * Drawn in place of vanilla's, dead centre of the screen.
	 *
	 * Everything is whole pixels in GUI space: a crosshair that lands between
	 * two pixels blurs, and a blurred crosshair is worse than vanilla's.
	 */
	public static void renderCrosshair(GuiGraphicsExtractor ctx) {
		int cx = ctx.guiWidth() / 2;
		int cy = ctx.guiHeight() / 2;

		int t = crosshairThickness.value;
		int half = t / 2;
		int w = crosshairWidth.value;
		int h = crosshairHeight.value;
		int gap = crosshairGap.value;
		int colour = crosshairColour.value;
		boolean dot = crosshairStyle.is("Dot") || crosshairStyle.is("Cross + dot");
		boolean arms = !crosshairStyle.is("Dot");

		// The two axes are sized on their own, so a wide, flat crosshair - or
		// a single horizontal line at height 0 - is a slider away.
		if (arms) {
			bar(ctx, cx - gap - w, cy - half, w, t, colour);
			bar(ctx, cx + gap + t - half, cy - half, w, t, colour);
			bar(ctx, cx - half, cy - gap - h, t, h, colour);
			bar(ctx, cx - half, cy + gap + t - half, t, h, colour);
		}
		if (dot) {
			bar(ctx, cx - half, cy - half, t, t, colour);
		}
	}

	private static void bar(GuiGraphicsExtractor ctx, int x, int y, int w, int h, int colour) {
		if (w <= 0 || h <= 0) return;
		if (crosshairOutline.value) {
			ctx.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xC0000000);
		}
		ctx.fill(x, y, x + w, y + h, colour);
	}
}
