package gg.mangoclient.mangoconfig.modules;

import gg.mangoclient.mangoconfig.HudModule;
import gg.mangoclient.mangoconfig.Option;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public class FpsModule extends HudModule {
	private final Option.Bool label = new Option.Bool("label", "Show \"FPS\"", true);

	public FpsModule() {
		super("fps", "FPS", "Frames per second.", true, 0.01f, 0.02f);
		options.add(label);
	}

	private String line(Minecraft mc) {
		int fps = mc.getFps();
		return label.value ? fps + " FPS" : String.valueOf(fps);
	}

	@Override
	public int width(Minecraft mc, Font font) {
		return font.width(line(mc));
	}

	@Override
	public int height(Minecraft mc, Font font) {
		return font.lineHeight;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor ctx, Minecraft mc, Font font, boolean preview) {
		text(ctx, font, line(mc), 0, 0);
	}
}
