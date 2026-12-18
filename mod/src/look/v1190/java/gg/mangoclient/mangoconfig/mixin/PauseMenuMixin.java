package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.ClientTheme;
import gg.mangoclient.mangoconfig.Icons;
import gg.mangoclient.mangoconfig.LabelIcons;
import gg.mangoclient.mangoconfig.Ui;
import gg.mangoclient.mangoconfig.VanillaSkin;
import gg.mangoclient.mangoconfig.gui.DrawContext;
import gg.mangoclient.mangoconfig.look.Widgets;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;
import net.minecraft.text.TranslatableTextContent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The pause menu in MangoClient's look: the floating mango and the title (large, in Minecraft's font) over the buttons, each button with its
 * icon (Phosphor, as in the launcher), "Back to Game" framed in the accent. Vanilla builds and places its buttons as always (other
 * mods add theirs); only the header is ours and the icons are drawn over. 1.19-1.19.2: the title is drawn by render itself (no
 * TextWidget yet), so that call is skipped while the header shows.
 */
@Mixin(GameMenuScreen.class)
public abstract class PauseMenuMixin extends Screen {
	protected PauseMenuMixin(Text title) {
		super(title);
	}

	@Shadow
	@Final
	private boolean showMenu;

	/** The buttons' icons by their label's translation key (glyphs in textures/ui, mod/tools/generate-icons.js). */
	@Unique
	private static final Map<String, String> ICONS = Map.ofEntries(
		Map.entry("menu.returnToGame", "play"), Map.entry("gui.advancements", "trophy"), Map.entry("gui.stats", "chart"),
		Map.entry("modmenu.title", "modlist"), Map.entry("menu.options", "options"), Map.entry("menu.shareToLan", "lan"),
		Map.entry("menu.returnToMenu", "exit"), Map.entry("menu.disconnect", "exit"), Map.entry("menu.sendFeedback", "feedback"),
		Map.entry("menu.feedback", "feedback"), Map.entry("menu.reportBugs", "bug"), Map.entry("menu.server_links", "link"),
		Map.entry("menu.playerReporting", "report"), Map.entry("menu.custom_options", "sliders"));

	@Unique
	private static final float LOGO = 34;
	@Unique
	private float headerTop = -1;
	@Unique
	private float logo = LOGO;
	@Unique
	private ClickableWidget back;

	@Inject(method = "init", at = @At("TAIL"))
	private void mangoconfig$layout(CallbackInfo ci) {
		headerTop = -1;
		back = null;
		LabelIcons.ICONS.clear();
		if (!ClientTheme.vanillaSkin.get() || !showMenu) return;
		List<ClickableWidget> buttons = new ArrayList<>();
		for (Element e : children()) {
			if (e instanceof ClickableWidget w && w.visible) buttons.add(w);
		}
		if (buttons.isEmpty()) return;
		int top = Integer.MAX_VALUE;
		for (ClickableWidget w : buttons) {
			top = Math.min(top, Widgets.y(w));
			if (key(w.getMessage()).equals("menu.returnToGame")) back = w;
		}
		// the buttons stay where vanilla puts them; the header (mango, gap, title) fills the room above them, the mango smaller when
		// that room is short
		float room = top - 12;
		logo = Math.max(0, Math.min(LOGO, room - 8 - 16 - 6));
		float header = (logo > 0 ? logo + 8 : 0) + 16;
		headerTop = Math.max(4, top - 12 - header);
	}

	/** Vanilla's title over the buttons: ours (in the header) replaces it while the header shows. */
	@Redirect(method = "render", require = 0, at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/screen/GameMenuScreen;drawCenteredText(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/text/Text;III)V"))
	private void mangoconfig$title(MatrixStack matrices, TextRenderer tr, Text text, int x, int y, int colour) {
		if (headerTop < 0) DrawableHelper.drawCenteredText(matrices, tr, text, x, y, colour);
	}

	@Inject(method = "render", at = @At("TAIL"))
	private void mangoconfig$header(MatrixStack matrices, int mouseX, int mouseY, float delta, CallbackInfo ci) {
		if (headerTop < 0) return;
		DrawContext ctx = new DrawContext(matrices);
		float cx = width / 2f;
		// the mango floating slowly, moved by the matrix so it glides (as on the title screen)
		float t = (System.currentTimeMillis() % 4000L) / 4000f;
		float bob = ClientTheme.speed() == 0f ? 0f : (float) Math.sin(t * Math.PI * 2) * 2f;
		if (logo > 0) {
			matrices.push();
			matrices.translate(0f, bob, 0f);
			Ui.texture(ctx, Icons.LOGO, cx - logo / 2f, headerTop, logo, 0xFFFFFFFF);
			matrices.pop();
		}
		// the title in Minecraft's own font (vanilla screens keep it), twice as large: whole pixels, so it stays crisp
		int ty = Math.round(headerTop + (logo > 0 ? logo + 8 : 0));
		matrices.push();
		matrices.translate(cx, ty, 0f);
		matrices.scale(2f, 2f, 1f);
		DrawableHelper.drawCenteredText(matrices, textRenderer, getTitle(), 0, 0, 0xFFFFFF);
		matrices.pop();
		// each button's icon before its label, in the label's colour: the label moves right to make room (LabelIconMixin), so icon and
		// label are centred together; a label too long for the rest starts after the icon at the button's left
		for (Element e : children()) {
			if (!(e instanceof PressableWidget w) || !w.visible) continue;
			String icon = ICONS.get(key(w.getMessage()));
			if (icon == null) {
				LabelIcons.ICONS.remove(w);
				continue;
			}
			LabelIcons.ICONS.put(w, icon);
			float s = LabelIcons.ICON;
			int label = textRenderer.getWidth(w.getMessage());
			int room = w.getWidth() - 4 - LabelIcons.ROOM;
			int x = Widgets.x(w);
			float ix = label <= room ? x + (w.getWidth() - LabelIcons.ROOM) / 2f - label / 2f : x + 4;
			Ui.icon(ctx, icon, ix, Widgets.y(w) + (w.getHeight() - s) / 2f, s, w.active ? (w == back ? Ui.ACCENT : 0xE6F4F1EA) : 0x80F4F1EA);
		}
	}

	/** "Back to Game" framed in the accent: its bounds for VanillaSkin while the buttons are drawn. */
	@Inject(method = "render", at = @At("HEAD"))
	private void mangoconfig$primary(MatrixStack matrices, int mouseX, int mouseY, float delta, CallbackInfo ci) {
		VanillaSkin.primary = back != null && back.visible ? new int[] {Widgets.x(back), Widgets.y(back), back.getWidth(), back.getHeight()} : null;
	}

	@Inject(method = "render", at = @At("RETURN"))
	private void mangoconfig$primaryDone(MatrixStack matrices, int mouseX, int mouseY, float delta, CallbackInfo ci) {
		VanillaSkin.primary = null;
	}

	@Unique
	private static String key(Text text) {
		return text.getContent() instanceof TranslatableTextContent t ? t.getKey() : "";
	}
}
