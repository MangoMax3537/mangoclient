package gg.mangoclient.mangoconfig.mixin;

import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.components.AbstractButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;


/**
 * A button that shows an icon before its label (the pause menu's, see PauseMenuMixin): its label is drawn in the button's room
 * right of the icon, so icon and label sit centred together and a long label does not run under the icon (it scrolls there, as
 * vanilla's do). Vanilla centres the label in the whole button. 26.1-26.2.
 */
@Mixin(AbstractButton.class)
public abstract class LabelIconMixin {

	@Inject(method = "extractDefaultLabel", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$roomForIcon(ActiveTextCollector text, CallbackInfo ci) {
		AbstractButton w = (AbstractButton) (Object) this;
		if (!gg.mangoclient.mangoconfig.LabelIcons.ICONS.containsKey(w)) return;
		// vanilla's margin of 2 on both sides (extractScrollingStringOverContents), the icon's room on the left
		text.acceptScrollingWithDefaultCenter(w.getMessage(), w.getX() + 2 + gg.mangoclient.mangoconfig.LabelIcons.ROOM, w.getX() + w.getWidth() - 2, w.getY(), w.getY() + w.getHeight());
		gg.mangoclient.mangoconfig.LabelIcons.DRAWN.add(w);
		ci.cancel();
	}
}
