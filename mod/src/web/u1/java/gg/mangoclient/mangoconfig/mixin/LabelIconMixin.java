package gg.mangoclient.mangoconfig.mixin;

import net.minecraft.client.font.DrawnTextConsumer;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.PressableWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;


/**
 * A button that shows an icon before its label (the pause menu's, see PauseMenuMixin): its label is drawn in the button's room
 * right of the icon, so icon and label sit centred together and a long label does not run under the icon (it scrolls there, as
 * vanilla's do). Vanilla centres the label in the whole button. 1.21.11.
 */
@Mixin(PressableWidget.class)
public abstract class LabelIconMixin {

	@Inject(method = "drawLabel", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$roomForIcon(DrawnTextConsumer text, CallbackInfo ci) {
		if (!gg.mangoclient.mangoconfig.LabelIcons.ICONS.containsKey((PressableWidget) (Object) this)) return;
		ClickableWidget w = (ClickableWidget) (Object) this;
		// vanilla's margin of 2 on both sides, the icon's room on the left
		text.text(w.getMessage(), w.getX() + 2 + gg.mangoclient.mangoconfig.LabelIcons.ROOM, w.getX() + w.getWidth() - 2, w.getY(), w.getY() + w.getHeight());
		ci.cancel();
	}
}
