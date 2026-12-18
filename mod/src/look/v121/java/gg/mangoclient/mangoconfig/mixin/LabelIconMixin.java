package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.LabelIcons;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A button that shows an icon before its label (the pause menu's, see PauseMenuMixin): its label is drawn in the button's room
 * right of the icon, so icon and label sit centred together and a long label does not run under the icon (it scrolls there, as
 * vanilla's do). Vanilla centres the label in the whole button. 1.21-1.21.5: the label goes through PressableWidget.drawMessage and
 * ClickableWidget.drawScrollableText (the mixin extends ClickableWidget only to reach that protected helper).
 */
@Mixin(PressableWidget.class)
public abstract class LabelIconMixin extends ClickableWidget {
	protected LabelIconMixin(int x, int y, int width, int height, Text message) {
		super(x, y, width, height, message);
	}

	@Inject(method = "drawMessage", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$roomForIcon(DrawContext ctx, TextRenderer textRenderer, int color, CallbackInfo ci) {
		if (!LabelIcons.ICONS.containsKey(this)) return;
		// vanilla's margin of 2 on both sides, the icon's room on the left
		drawScrollableText(ctx, textRenderer, getMessage(), getX() + 2 + LabelIcons.ROOM, getY(), getX() + getWidth() - 2, getY() + getHeight(), color);
		ci.cancel();
	}
}
