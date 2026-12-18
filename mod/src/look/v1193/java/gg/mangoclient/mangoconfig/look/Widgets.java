package gg.mangoclient.mangoconfig.look;

import net.minecraft.client.gui.widget.ClickableWidget;

/** A widget's position: getX/setX from 1.19.3 (public fields before). The rest of the look code goes through here. */
public final class Widgets {
	private Widgets() {
	}

	public static int x(ClickableWidget w) {
		return w.getX();
	}

	public static int y(ClickableWidget w) {
		return w.getY();
	}

	public static void place(ClickableWidget w, int x, int y) {
		w.setX(x);
		w.setY(y);
	}
}
