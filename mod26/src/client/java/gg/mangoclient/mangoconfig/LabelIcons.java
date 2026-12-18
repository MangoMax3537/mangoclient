package gg.mangoclient.mangoconfig;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * The buttons that show an icon before their label (the pause menu's): PauseMenuMixin picks them, LabelIconMixin draws their label to
 * the icon's right. Here and not in a mixin, which may not hold public static fields (Mixin refuses the class). Weak: a closed
 * screen's buttons go.
 */
public final class LabelIcons {
	private LabelIcons() {
	}

	/** A button's icon (glyph name in textures/ui). */
	public static final Map<Object, String> ICONS = new WeakHashMap<>();
	/** The buttons whose label was drawn moved this frame (a button with its own sprite icon is not, and gets no second icon). */
	public static final Set<Object> DRAWN = Collections.newSetFromMap(new WeakHashMap<>());
	/** The icon's size and the room it takes before the label (icon and gap), in GUI pixels. */
	public static final int ICON = 10, ROOM = 14;
}
