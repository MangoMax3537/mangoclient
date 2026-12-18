package gg.mangoclient.mangoconfig.look;

import net.minecraft.client.gui.widget.ClickableWidget;

/** A widget's position: public fields up to 1.19.2 (getX/setX from 1.19.3). The rest of the look code goes through here. */
public final class Widgets {
	private Widgets() {
	}

	public static int x(ClickableWidget w) {
		return w.x;
	}

	public static int y(ClickableWidget w) {
		return w.y;
	}

	public static void place(ClickableWidget w, int x, int y) {
		w.x = x;
		w.y = y;
	}
}
