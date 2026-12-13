package gg.mangoclient.mangoconfig.modules;

import gg.mangoclient.mangoconfig.HudModule;
import gg.mangoclient.mangoconfig.Option;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public class ClockModule extends HudModule {
	private static final DateTimeFormatter WITH_SECONDS = DateTimeFormatter.ofPattern("HH:mm:ss");
	private static final DateTimeFormatter WITHOUT = DateTimeFormatter.ofPattern("HH:mm");

	private final Option.Bool seconds = new Option.Bool("seconds", "Show seconds", false);

	public ClockModule() {
		super("clock", "Clock", "The real-world time.", false, 0.90f, 0.02f);
		options.add(seconds);
	}

	private String line() {
		return LocalTime.now().format(seconds.value ? WITH_SECONDS : WITHOUT);
	}

	@Override
	public int width(Minecraft mc, Font font) {
		return font.width(line());
	}

	@Override
	public int height(Minecraft mc, Font font) {
		return font.lineHeight;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor ctx, Minecraft mc, Font font, boolean preview) {
		text(ctx, font, line(), 0, 0);
	}
}
