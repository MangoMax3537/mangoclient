package gg.mangoclient.mangoconfig;

import gg.mangoclient.mangoconfig.compat.Compat;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;

/**
 * Minecraft's own settings, brought into MangoConfig.
 *
 * Nothing here keeps a value of its own: every row reads and writes the game's
 * option directly, so what is changed here is the same thing the vanilla
 * options screen changes, and it persists the way it always did. That is why
 * the rows are bound rather than saved into mangoconfig.json.
 */
public final class GameSettings {
	private GameSettings() {
	}

	private static Options opts() {
		return Minecraft.getInstance().options;
	}

	/** Percentages are friendlier than 0.0-1.0 on a slider. */
	private static int percent(double value) {
		return (int) Math.round(value * 100);
	}

	public static List<Option> video() {
		Options o = opts();
		List<Option> rows = new ArrayList<>();

		rows.add(new Option.Section("Display"));
		rows.add(new Option.Range("fov", "Field of view", 70, 30, 110, "")
			.bind(() -> o.fov().get(), v -> o.fov().set(v)));

		rows.add(new Option.Range("renderDistance", "Render distance", 12, 2, 32, " chunks")
			.bind(() -> o.renderDistance().get(), v -> o.renderDistance().set(v)));

		rows.add(new Option.Range("simDistance", "Simulation distance", 12, 5, 32, " chunks")
			.bind(() -> o.simulationDistance().get(), v -> o.simulationDistance().set(v)));

		// in tens, like vanilla's slider (260 is "unlimited")
		rows.add(new Option.Range("maxFps", "Max framerate", 120, 10, 260, " fps").step(10)
			.bind(() -> o.framerateLimit().get(), v -> o.framerateLimit().set(v)));

		rows.add(new Option.Range("gamma", "Brightness", 50, 0, 100, "%")
			.bind(() -> percent(o.gamma().get()), v -> o.gamma().set(v / 100.0)));

		rows.add(new Option.Range("guiScale", "GUI scale", 0, 0, 4, "")
			.bind(() -> o.guiScale().get(), v -> o.guiScale().set(v))
			// the largest scale the window allows now (vanilla refuses more, the slider jumped back)
			.maxBy(() -> net.minecraft.client.Minecraft.getInstance().getWindow().calculateScale(0, o.forceUnicodeFont().get()))
			.hint("0 means automatic."));

		rows.add(new Option.Bool("vsync", "VSync", true)
			.bind(() -> o.enableVsync().get(), v -> o.enableVsync().set(v)));

		// Fullscreen is deliberately absent. Setting the option alone does not do
		// what vanilla's own screen does - vanilla toggles the window there and
		// then - so it only takes hold on the next launch, and a borderless
		// fullscreen mod that hooks the window's monitor lookup can find itself
		// running before its own config is ready. That crashed a real instance.
		// Vanilla's video settings still have the toggle; this is not the place.

		rows.add(new Option.Section("World"));
		rows.add(new Option.Range("entityDistance", "Entity distance", 100, 50, 500, "%").step(25)
			.bind(() -> percent(o.entityDistanceScaling().get()),
				v -> o.entityDistanceScaling().set(v / 100.0)));
		rows.add(new Option.Range("biomeBlend", "Biome blend", 2, 0, 7, "")
			.bind(() -> o.biomeBlendRadius().get(), v -> o.biomeBlendRadius().set(v))
			.hint("Lower is faster; 0 shows hard edges between biomes."));
		rows.add(new Option.Range("menuBlur", "Menu blur", 5, 0, 10, "")
			.bind(() -> Compat.menuBlur(o), v -> Compat.setMenuBlur(o, v)));

		rows.add(new Option.Section("Effects"));
		rows.add(new Option.Bool("bobView", "View bobbing", true)
			.bind(() -> o.bobView().get(), v -> o.bobView().set(v)));

		rows.add(new Option.Bool("entityShadows", "Entity shadows", true)
			.bind(() -> o.entityShadows().get(), v -> o.entityShadows().set(v)));

		// The vignette toggle only exists from 1.21.11 on; older versions skip the row.
		var vignette = Compat.vignette(o);
		if (vignette != null) {
			rows.add(new Option.Bool("vignette", "Vignette", true)
				.bind(() -> vignette.get(), v -> vignette.set(v)));
		}

		rows.add(new Option.Range("distortion", "Distortion effects", 100, 0, 100, "%")
			.bind(() -> percent(o.screenEffectScale().get()),
				v -> o.screenEffectScale().set(v / 100.0))
			.hint("0% takes the wobble out of a nether portal."));

		rows.add(new Option.Range("fovEffects", "Field of view effects", 100, 0, 100, "%")
			.bind(() -> percent(o.fovEffectScale().get()),
				v -> o.fovEffectScale().set(v / 100.0))
			.hint("0% keeps the view steady while sprinting."));

		rows.add(new Option.Range("damageTilt", "Damage tilt", 100, 0, 100, "%")
			.bind(() -> percent(o.damageTiltStrength().get()),
				v -> o.damageTiltStrength().set(v / 100.0))
			.hint("How far the camera shakes when you are hit."));
		rows.add(new Option.Range("darknessPulse", "Darkness pulsing", 100, 0, 100, "%")
			.bind(() -> percent(o.darknessEffectScale().get()),
				v -> o.darknessEffectScale().set(v / 100.0)));
		rows.add(new Option.Range("glintSpeed", "Enchant glint speed", 50, 0, 100, "%")
			.bind(() -> percent(o.glintSpeed().get()), v -> o.glintSpeed().set(v / 100.0)));
		rows.add(new Option.Range("glintStrength", "Enchant glint strength", 75, 0, 100, "%")
			.bind(() -> percent(o.glintStrength().get()), v -> o.glintStrength().set(v / 100.0)));

		return rows;
	}

	public static List<Option> controls() {
		Options o = opts();
		List<Option> rows = new ArrayList<>();

		rows.add(new Option.Range("sensitivity", "Mouse sensitivity", 50, 0, 200, "%")
			.bind(() -> percent(o.sensitivity().get() * 2),
				v -> o.sensitivity().set(v / 200.0)));

		rows.add(new Option.Bool("sprintToggle", "Toggle sprint", false)
			.bind(() -> o.toggleSprint().get(), v -> o.toggleSprint().set(v)));

		rows.add(new Option.Bool("sneakToggle", "Toggle sneak", false)
			.bind(() -> o.toggleCrouch().get(), v -> o.toggleCrouch().set(v)));

		rows.add(new Option.Bool("autoJump", "Auto jump", false)
			.bind(() -> o.autoJump().get(), v -> o.autoJump().set(v)));

		rows.add(new Option.Bool("subtitles", "Subtitles", false)
			.bind(() -> o.showSubtitles().get(), v -> o.showSubtitles().set(v)));

		rows.add(new Option.Range("chatOpacity", "Chat opacity", 100, 0, 100, "%")
			.bind(() -> percent(o.chatOpacity().get()), v -> o.chatOpacity().set(v / 100.0)));

		rows.add(new Option.Range("chatScale", "Chat scale", 100, 0, 100, "%")
			.bind(() -> percent(o.chatScale().get()), v -> o.chatScale().set(v / 100.0)));

		return rows;
	}

	/** Write Minecraft's options back to disk; call when the screen closes. */
	public static void persist() {
		try {
			opts().save();
		} catch (Exception e) {
			// Not worth interrupting a session over.
		}
	}

	public static Option.Bool fullbright() {
		return (Option.Bool) new Option.Bool("fullbright", "Full brightness", false)
			.bind(GameSettings::fullbrightEnabled, v -> {
				MangoConfig.config().fullbright = v;
				MangoConfig.save();
			})
			.hint("Renders at 150000% without changing Minecraft's brightness setting.");
	}

	public static boolean fullbrightEnabled() {
		return MangoConfig.config() != null && MangoConfig.config().fullbright;
	}
}
