package gg.mangoclient.mangoconfig.modules;

import gg.mangoclient.mangoconfig.ClickCounter;
import gg.mangoclient.mangoconfig.HudModule;
import gg.mangoclient.mangoconfig.Option;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public class CpsModule extends HudModule {
	private final Option.Bool rightButton = new Option.Bool("right", "Count right button", true);
	private final Option.Bool label = new Option.Bool("label", "Show \"CPS\"", true);

	public CpsModule() {
		super("cps", "Clicks", "Clicks per second.", false, 0.01f, 0.10f);
		options.add(rightButton);
		options.add(label);
	}

	private String line() {
		String s = String.valueOf(ClickCounter.leftCps());
		if (rightButton.value) s += " | " + ClickCounter.rightCps();
		return label.value ? s + " CPS" : s;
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
