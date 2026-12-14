package gg.mangoclient.mangoconfig;

import gg.mangoclient.mangoconfig.compat.Bridge;

import gg.mangoclient.mangoconfig.compat.Compat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;

import java.util.ArrayList;
import java.util.List;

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

	private static GameOptions opts() {
		return MinecraftClient.getInstance().options;
	}

	/** Percentages are friendlier than 0.0-1.0 on a slider. */
	private static int percent(double value) {
		return (int) Math.round(value * 100);
	}

	public static List<Option> video() {
		GameOptions o = opts();
		List<Option> rows = new ArrayList<>();

		rows.add(new Option.Section("Display"));
		rows.add(new Option.Range("fov", "Field of view", 70, 30, 110, "")
			.bind(() -> o.getFov().getValue(), v -> o.getFov().setValue(v)));

		rows.add(new Option.Range("renderDistance", "Render distance", 12, 2, 32, " chunks")
			.bind(() -> o.getViewDistance().getValue(), v -> o.getViewDistance().setValue(v)));

		rows.add(new Option.Range("simDistance", "Simulation distance", 12, 5, 32, " chunks")
			.bind(() -> o.getSimulationDistance().getValue(), v -> o.getSimulationDistance().setValue(v)));

		// in tens, like vanilla's slider (260 is "unlimited")
		rows.add(new Option.Range("maxFps", "Max framerate", 120, 10, 260, " fps").step(10)
			.bind(() -> o.getMaxFps().getValue(), v -> o.getMaxFps().setValue(v)));

		rows.add(new Option.Range("gamma", "Brightness", 50, 0, 100, "%")
			.bind(() -> percent(o.getGamma().getValue()), v -> o.getGamma().setValue(v / 100.0)));

		rows.add(new Option.Range("guiScale", "GUI scale", 0, 0, 4, "")
			.bind(() -> o.getGuiScale().getValue(), v -> o.getGuiScale().setValue(v))
			// the largest scale the window allows now (vanilla refuses more, the slider jumped back)
			.maxBy(() -> net.minecraft.client.MinecraftClient.getInstance().getWindow().calculateScaleFactor(0, net.minecraft.client.MinecraftClient.getInstance().forcesUnicodeFont()))
			.hint("0 means automatic."));

		rows.add(new Option.Bool("vsync", "VSync", true)
			.bind(() -> o.getEnableVsync().getValue(), v -> o.getEnableVsync().setValue(v)));

		// Fullscreen is deliberately absent. Setting the option alone does not do
		// what vanilla's own screen does - vanilla toggles the window there and
		// then - so it only takes hold on the next launch, and a borderless
		// fullscreen mod that hooks the window's monitor lookup can find itself
		// running before its own config is ready. That crashed a real instance.
		// Vanilla's video settings still have the toggle; this is not the place.

		rows.add(new Option.Section("World"));
		rows.add(new Option.Range("entityDistance", "Entity distance", 100, 50, 500, "%").step(25)
			.bind(() -> percent(o.getEntityDistanceScaling().getValue()),
				v -> o.getEntityDistanceScaling().setValue(v / 100.0)));
		rows.add(new Option.Range("biomeBlend", "Biome blend", 2, 0, 7, "")
			.bind(() -> o.getBiomeBlendRadius().getValue(), v -> o.getBiomeBlendRadius().setValue(v))
			.hint("Lower is faster; 0 shows hard edges between biomes."));
		rows.add(new Option.Range("menuBlur", "Menu blur", 5, 0, 10, "")
			.bind(() -> Compat.menuBlur(o), v -> Compat.setMenuBlur(o, v)));

		rows.add(new Option.Section("Effects"));
		rows.add(new Option.Bool("bobView", "View bobbing", true)
			.bind(() -> o.getBobView().getValue(), v -> o.getBobView().setValue(v)));

		rows.add(new Option.Bool("entityShadows", "Entity shadows", true)
			.bind(() -> o.getEntityShadows().getValue(), v -> o.getEntityShadows().setValue(v)));

		// The vignette toggle only exists from 1.21.11 on; older versions skip the row.
		var vignette = Compat.vignette(o);
		if (vignette != null) {
			rows.add(new Option.Bool("vignette", "Vignette", true)
				.bind(() -> vignette.getValue(), v -> vignette.setValue(v)));
		}

		rows.add(new Option.Range("distortion", "Distortion effects", 100, 0, 100, "%")
			.bind(() -> percent(o.getDistortionEffectScale().getValue()),
				v -> o.getDistortionEffectScale().setValue(v / 100.0))
			.hint("0% takes the wobble out of a nether portal."));

		rows.add(new Option.Range("fovEffects", "Field of view effects", 100, 0, 100, "%")
			.bind(() -> percent(o.getFovEffectScale().getValue()),
				v -> o.getFovEffectScale().setValue(v / 100.0))
			.hint("0% keeps the view steady while sprinting."));

		// Damage tilt and the glint sliders arrived in 1.19.4.
		net.minecraft.client.option.SimpleOption<Double> tilt = Bridge.damageTilt(o);
		if (tilt != null) rows.add(new Option.Range("damageTilt", "Damage tilt", 100, 0, 100, "%")
			.bind(() -> percent(tilt.getValue()),
				v -> tilt.setValue(v / 100.0))
			.hint("How far the camera shakes when you are hit."));
		rows.add(new Option.Range("darknessPulse", "Darkness pulsing", 100, 0, 100, "%")
			.bind(() -> percent(o.getDarknessEffectScale().getValue()),
				v -> o.getDarknessEffectScale().setValue(v / 100.0)));
		net.minecraft.client.option.SimpleOption<Double> glintSpeed = Bridge.glintSpeed(o);
		if (glintSpeed != null) rows.add(new Option.Range("glintSpeed", "Enchant glint speed", 50, 0, 100, "%")
			.bind(() -> percent(glintSpeed.getValue()), v -> glintSpeed.setValue(v / 100.0)));
		net.minecraft.client.option.SimpleOption<Double> glintStrength = Bridge.glintStrength(o);
		if (glintStrength != null) rows.add(new Option.Range("glintStrength", "Enchant glint strength", 75, 0, 100, "%")
			.bind(() -> percent(glintStrength.getValue()), v -> glintStrength.setValue(v / 100.0)));

		return rows;
	}

	public static List<Option> controls() {
		GameOptions o = opts();
		List<Option> rows = new ArrayList<>();

		rows.add(new Option.Range("sensitivity", "Mouse sensitivity", 50, 0, 200, "%")
			.bind(() -> percent(o.getMouseSensitivity().getValue() * 2),
				v -> o.getMouseSensitivity().setValue(v / 200.0)));

		rows.add(new Option.Bool("sprintToggle", "Toggle sprint", false)
			.bind(() -> o.getSprintToggled().getValue(), v -> o.getSprintToggled().setValue(v)));

		rows.add(new Option.Bool("sneakToggle", "Toggle sneak", false)
			.bind(() -> o.getSneakToggled().getValue(), v -> o.getSneakToggled().setValue(v)));

		rows.add(new Option.Bool("autoJump", "Auto jump", false)
			.bind(() -> o.getAutoJump().getValue(), v -> o.getAutoJump().setValue(v)));

		rows.add(new Option.Bool("subtitles", "Subtitles", false)
			.bind(() -> o.getShowSubtitles().getValue(), v -> o.getShowSubtitles().setValue(v)));

		rows.add(new Option.Range("chatOpacity", "Chat opacity", 100, 0, 100, "%")
			.bind(() -> percent(Bridge.chatOpacity(o).getValue()), v -> Bridge.chatOpacity(o).setValue(v / 100.0)));

		rows.add(new Option.Range("chatScale", "Chat scale", 100, 0, 100, "%")
			.bind(() -> percent(o.getChatScale().getValue()), v -> o.getChatScale().setValue(v / 100.0)));

		return rows;
	}

	/** Write Minecraft's options back to disk; call when the screen closes. */
	public static void persist() {
		try {
			opts().write();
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
