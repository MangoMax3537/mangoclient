package gg.mangoclient.mangoconfig;

import gg.mangoclient.mangoconfig.compat.CompatScreen;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.network.chat.Component;

/**
 * What every MangoClient screen shares: a frame clock and eased animation
 * values keyed by whatever is being animated.
 *
 * Each key eases toward 1 while its condition holds and back to 0 when it
 * stops. A key seen for the first time starts at its target, so a freshly
 * opened page does not animate every switch from off.
 */
public abstract class UiScreen extends CompatScreen {
	private final Map<Object, Float> anims = new HashMap<>();
	protected final long openedAt = System.currentTimeMillis();
	private long lastFrame;
	/** Seconds since the last frame, capped so a hitch cannot teleport things. */
	protected float dt;

	protected UiScreen(Component title) {
		super(title);
	}

	/** Call first thing in render. */
	protected void tickFrame() {
		long now = System.currentTimeMillis();
		dt = lastFrame == 0 ? 0f : Math.min(0.1f, (now - lastFrame) / 1000f);
		lastFrame = now;
		Ui.refresh();
	}

	/** Linear approach at {@code speed} per second, eased by the caller. */
	protected float anim(Object key, boolean active, float speed) {
		float target = active ? 1f : 0f;
		Float held = anims.get(key);
		float v = held == null ? target : held;
		float k = ClientTheme.speed();
		if (k <= 0f) v = target;
		else if (v != target) v = Math.max(0f, Math.min(1f, v + (active ? 1f : -1f) * dt * speed * k));
		anims.put(key, v);
		return v;
	}

	/** Exponential approach of {@code current} to {@code target}, frame-rate independent. */
	protected float approach(float current, float target, float rate) {
		float k = ClientTheme.speed();
		if (k <= 0f) return target;
		float next = current + (target - current) * Math.min(1f, dt * rate * k);
		return Math.abs(target - next) < 0.01f ? target : next;
	}

	/** 0..1 over {@code ms} since {@code since}, eased; 1 straight away with animations off. */
	protected float since(long since, float ms) {
		float k = ClientTheme.speed();
		if (k <= 0f) return 1f;
		return Ui.ease((System.currentTimeMillis() - since) / (ms / k));
	}

	protected static boolean inside(double mx, double my, float x, float y, float w, float h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	protected static boolean inside(double mx, double my, float[] r) {
		return inside(mx, my, r[0], r[1], r[2], r[3]);
	}
}
