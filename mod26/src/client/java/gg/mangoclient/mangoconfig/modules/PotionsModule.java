package gg.mangoclient.mangoconfig.modules;

import gg.mangoclient.mangoconfig.HudModule;
import gg.mangoclient.mangoconfig.Option;
import gg.mangoclient.mangoconfig.Theme;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.effect.MobEffectInstance;

public class PotionsModule extends HudModule {
	private static final String[] ROMAN = {"", " II", " III", " IV", " V", " VI", " VII", " VIII"};

	private final Option.Bool showDuration = new Option.Bool("duration", "Show remaining time", true);
	private final Option.Range warnAt = new Option.Range("warn", "Warn below", 10, 0, 60, " s");

	public PotionsModule() {
		super("potions", "Effects", "Active effects in the HUD", false, 0.86f, 0.18f);
		options.add(showDuration);
		options.add(warnAt);
	}

	private List<MobEffectInstance> effects(Minecraft mc, boolean preview) {
		if (mc.player == null) return new ArrayList<>();
		return new ArrayList<>(mc.player.getActiveEffects());
	}

	private String label(MobEffectInstance effect) {
		String name = effect.getEffect().value().getDisplayName().getString();
		int amp = Math.max(0, Math.min(ROMAN.length - 1, effect.getAmplifier()));
		String text = name + ROMAN[amp];
		if (!showDuration.value) return text;
		return text + "  " + time(effect.getDuration());
	}

	private static String time(int ticks) {
		int seconds = ticks / 20;
		return String.format("%d:%02d", seconds / 60, seconds % 60);
	}

	private int colourFor(MobEffectInstance effect) {
		if (effect.getDuration() / 20 <= warnAt.value) return Theme.WARN;
		return colour.value;
	}

	@Override
	public int width(Minecraft mc, Font font) {
		int w = 0;
		for (MobEffectInstance effect : effects(mc, false)) {
			w = Math.max(w, font.width(label(effect)));
		}
		return Math.max(w, 1);
	}

	@Override
	public int height(Minecraft mc, Font font) {
		return Math.max(1, effects(mc, false).size()) * (font.lineHeight + 1);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor ctx, Minecraft mc, Font font, boolean preview) {
		List<MobEffectInstance> list = effects(mc, preview);
		if (list.isEmpty()) {
			if (preview) text(ctx, font, "No effects", 0, 0);
			return;
		}
		for (int i = 0; i < list.size(); i++) {
			MobEffectInstance effect = list.get(i);
			ctx.text(font, label(effect), 0, i * (font.lineHeight + 1), colourFor(effect), shadow.value);
		}
	}
}
