package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.ClientTheme;
import gg.mangoclient.mangoconfig.Icons;
import gg.mangoclient.mangoconfig.Ui;
import gg.mangoclient.mangoconfig.VanillaSkin;
import gg.mangoclient.mangoconfig.compat.Compat;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The pause menu in MangoClient's look: the floating mango and the title (large, in Minecraft's font) over the buttons, each button with its
 * icon (Phosphor, as in the launcher), "Back to Game" framed in the accent. Vanilla builds and places its buttons as always (other
 * mods add theirs); only the header is ours and the icons are drawn over. The small sprite buttons (feedback, bugs, player
 * reporting, friends) keep vanilla's own icons. 26.1-26.2.
 */
@Mixin(PauseScreen.class)
public abstract class PauseMenuMixin extends Screen {
	protected PauseMenuMixin(Component title) {
		super(title);
	}

	@Shadow
	public abstract boolean showsPauseMenu();

	/** The buttons' icons by their label's translation key (glyphs in textures/ui, mod/tools/generate-icons.js). */
	@Unique
	private static final Map<String, String> ICONS = Map.ofEntries(
		Map.entry("menu.returnToGame", "play"), Map.entry("gui.advancements", "trophy"), Map.entry("gui.stats", "chart"),
		Map.entry("modmenu.title", "modlist"), Map.entry("menu.options", "options"), Map.entry("menu.shareToLan", "lan"),
		Map.entry("menu.returnToMenu", "exit"), Map.entry("menu.disconnect", "exit"), Map.entry("menu.sendFeedback", "feedback"),
		Map.entry("menu.feedback", "feedback"), Map.entry("menu.reportBugs", "bug"), Map.entry("menu.server_links", "link"),
		Map.entry("menu.playerReporting", "report"), Map.entry("menu.custom_options", "sliders"),
		Map.entry("options.worldOptions.button", "options"));

	@Unique
	private static final float LOGO = 34;
	@Unique
	private float headerTop = -1;
	@Unique
	private float logo = LOGO;
	@Unique
	private AbstractWidget back;

	@Inject(method = "init", at = @At("TAIL"))
	private void mangoconfig$layout(CallbackInfo ci) {
		headerTop = -1;
		back = null;
		gg.mangoclient.mangoconfig.LabelIcons.ICONS.clear();
		gg.mangoclient.mangoconfig.LabelIcons.DRAWN.clear();
		if (!ClientTheme.vanillaSkin.get() || !showsPauseMenu()) return;
		List<AbstractWidget> buttons = new ArrayList<>();
		for (GuiEventListener e : children()) {
			if (e instanceof StringWidget t && t.getMessage().getString().equals(getTitle().getString())) t.visible = false;
			else if (e instanceof AbstractWidget w && w.visible) buttons.add(w);
		}
		if (buttons.isEmpty()) return;
		int top = Integer.MAX_VALUE;
		for (AbstractWidget w : buttons) {
			top = Math.min(top, w.getY());
			if (key(w.getMessage()).equals("menu.returnToGame")) back = w;
			// registered now, so the first frame already leaves the icon its room
			String icon = ICONS.get(key(w.getMessage()));
			if (icon != null && w instanceof AbstractButton b) gg.mangoclient.mangoconfig.LabelIcons.ICONS.put(b, icon);
		}
		// the buttons stay where vanilla puts them; the header (mango, gap, title) fills the room above them, the mango smaller when
		// that room is short
		float room = top - 12;
		logo = Math.max(0, Math.min(LOGO, room - 8 - 16 - 6));
		float header = (logo > 0 ? logo + 8 : 0) + 16;
		headerTop = Math.max(4, top - 12 - header);
	}

	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void mangoconfig$header(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta, CallbackInfo ci) {
		if (headerTop < 0) return;
		float cx = width / 2f;
		// the mango floating slowly, moved by the matrix so it glides (as on the title screen)
		float t = (System.currentTimeMillis() % 4000L) / 4000f;
		float bob = ClientTheme.speed() == 0f ? 0f : (float) Math.sin(t * Math.PI * 2) * 2f;
		if (logo > 0) {
			Compat.push(ctx);
			Compat.translate(ctx, 0f, bob);
			Ui.texture(ctx, Icons.LOGO, cx - logo / 2f, headerTop, logo, 0xFFFFFFFF);
			Compat.pop(ctx);
		}
		// the title in Minecraft's own font (vanilla screens keep it), twice as large: whole pixels, so it stays crisp
		Component title = getTitle();
		int ty = Math.round(headerTop + (logo > 0 ? logo + 8 : 0));
		Compat.push(ctx);
		Compat.translate(ctx, cx, ty);
		Compat.scale(ctx, 2f, 2f);
		ctx.centeredText(font, title, 0, 0, 0xFFFFFFFF);
		Compat.pop(ctx);
		// each button's icon before its label, in the label's colour: the label moves right to make room (LabelIconMixin), so icon and
		// label are centred together; a label too long for the rest scrolls there as vanilla's do, the icon at the button's left. Only
		// where LabelIconMixin drew the label this frame: a sprite button keeps vanilla's icon alone.
		for (GuiEventListener e : children()) {
			if (!(e instanceof AbstractButton w) || !w.visible) continue;
			String icon = ICONS.get(key(w.getMessage()));
			if (icon == null) {
				gg.mangoclient.mangoconfig.LabelIcons.ICONS.remove(w);
				continue;
			}
			gg.mangoclient.mangoconfig.LabelIcons.ICONS.put(w, icon);
			if (!gg.mangoclient.mangoconfig.LabelIcons.DRAWN.remove(w)) continue;
			float s = gg.mangoclient.mangoconfig.LabelIcons.ICON;
			int label = font.width(w.getMessage());
			int room = w.getWidth() - 4 - gg.mangoclient.mangoconfig.LabelIcons.ROOM;
			float ix = label <= room ? w.getX() + (w.getWidth() - gg.mangoclient.mangoconfig.LabelIcons.ROOM) / 2f - label / 2f : w.getX() + 4;
			Ui.icon(ctx, icon, ix, w.getY() + (w.getHeight() - s) / 2f, s, w.active ? (w == back ? Ui.ACCENT : 0xE6F4F1EA) : 0x80F4F1EA);
		}
	}

	/** "Back to Game" framed in the accent: its bounds for VanillaSkin while the buttons are drawn. */
	@Inject(method = "extractRenderState", at = @At("HEAD"))
	private void mangoconfig$primary(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta, CallbackInfo ci) {
		gg.mangoclient.mangoconfig.LabelIcons.DRAWN.clear();
		VanillaSkin.primary = back != null && back.visible ? new int[] {back.getX(), back.getY(), back.getWidth(), back.getHeight()} : null;
	}

	@Inject(method = "extractRenderState", at = @At("RETURN"))
	private void mangoconfig$primaryDone(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta, CallbackInfo ci) {
		VanillaSkin.primary = null;
	}

	@Unique
	private static String key(Component text) {
		return text.getContents() instanceof TranslatableContents t ? t.getKey() : "";
	}
}
