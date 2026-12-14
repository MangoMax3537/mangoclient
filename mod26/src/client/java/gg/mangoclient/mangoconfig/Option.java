package gg.mangoclient.mangoconfig;

import gg.mangoclient.mangoconfig.compat.Compat;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * One customisable setting.
 *
 * A setting either owns its value or is *bound* to somewhere else - Minecraft's
 * own options, say. A bound setting reads and writes through its accessors and
 * is never written to MangoConfig's own file, because whoever owns it already
 * persists it.
 *
 * The settings screen walks a list of these and draws a row per kind, so a new
 * setting anywhere needs no screen changes at all.
 */
public abstract class Option {
	public final String key;
	public final String label;
	/** Shown under the label when the name alone does not explain it. */
	public String hint = "";
	/** True when the value lives somewhere else and must not be saved here. */
	protected boolean bound;

	protected Option(String key, String label) {
		this.key = key;
		this.label = label;
	}

	public Option hint(String text) {
		this.hint = text;
		return this;
	}

	public boolean isBound() {
		return bound;
	}

	public abstract void save(JsonObject json);

	public abstract void load(JsonObject json);

	/**
	 * Back to the value it was created with. A bound setting belongs to
	 * someone else (Minecraft's options), who knows its default better.
	 */
	public void reset() {
	}

	/** Whether {@link #reset} would change anything; the screen shows a reset button only then. */
	public boolean changed() {
		return false;
	}

	/** A switch. */
	public static class Bool extends Option {
		public boolean value;
		private BooleanSupplier getter;
		private Consumer<Boolean> setter;

		public final boolean def;

		public Bool(String key, String label, boolean value) {
			super(key, label);
			this.value = value;
			this.def = value;
		}

		@Override
		public void reset() {
			if (!bound) value = def;
		}

		@Override
		public boolean changed() {
			return !bound && value != def;
		}

		public Bool bind(BooleanSupplier getter, Consumer<Boolean> setter) {
			this.getter = getter;
			this.setter = setter;
			this.bound = true;
			return this;
		}

		public boolean get() {
			return getter != null ? getter.getAsBoolean() : value;
		}

		public void set(boolean v) {
			if (setter != null) setter.accept(v);
			else value = v;
		}

		public void toggle() {
			set(!get());
		}

		@Override
		public void save(JsonObject json) {
			if (!bound) json.addProperty(key, value);
		}

		@Override
		public void load(JsonObject json) {
			if (!bound && json.has(key)) value = json.get(key).getAsBoolean();
		}
	}

	/** A slider over whole numbers. */
	public static class Range extends Option {
		public int value;
		public final int min;
		public final int max;
		public final String suffix;
		private IntSupplier getter;
		private IntConsumer setter;

		public final int def;

		public Range(String key, String label, int value, int min, int max, String suffix) {
			super(key, label);
			this.value = value;
			this.def = value;
			this.min = min;
			this.max = max;
			this.suffix = suffix;
		}

		@Override
		public void reset() {
			if (!bound) value = def;
		}

		@Override
		public boolean changed() {
			return !bound && value != def;
		}

		public Range bind(IntSupplier getter, IntConsumer setter) {
			this.getter = getter;
			this.setter = setter;
			this.bound = true;
			return this;
		}

		public int get() {
			int v = getter != null ? getter.getAsInt() : value;
			return Math.max(min, Math.min(max(), v));
		}

		/** The highest value now: fixed, or what the game allows at the moment (the GUI scale depends on the window). */
		public int max() {
			return maxNow != null ? Math.max(min, Math.min(max, maxNow.getAsInt())) : max;
		}

		private IntSupplier maxNow;

		public Range maxBy(IntSupplier now) {
			this.maxNow = now;
			return this;
		}

		/** Snaps the slider to multiples of this, for values that only exist in steps. */
		public Range step(int step) {
			this.step = Math.max(1, step);
			return this;
		}

		private int step = 1;

		public int stepSize() {
			return step;
		}

		public void set(int v) {
			int snapped = step > 1 ? min + Math.round((v - min) / (float) step) * step : v;
			int clamped = Math.max(min, Math.min(max(), snapped));
			if (setter != null) setter.accept(clamped);
			else value = clamped;
		}

		/** Set from a 0..1 slider position. */
		public void setFraction(double f) {
			set(min + (int) Math.round(Math.max(0, Math.min(1, f)) * (max - min)));
		}

		public float fraction() {
			return max == min ? 0f : (get() - min) / (float) (max - min);
		}

		public String display() {
			return get() + suffix;
		}

		@Override
		public void save(JsonObject json) {
			if (!bound) json.addProperty(key, value);
		}

		@Override
		public void load(JsonObject json) {
			if (!bound && json.has(key)) value = Math.max(min, Math.min(max, json.get(key).getAsInt()));
		}
	}

	/** A colour, picked from the palette. Stored as ARGB so alpha survives. */
	public static class Colour extends Option {
		public int value;

		public final int def;
		/** False for colours that are always drawn opaque, so the picker hides its alpha bar. */
		public boolean alpha = true;

		public Colour(String key, String label, int value) {
			super(key, label);
			this.value = value;
			this.def = value;
		}

		public Colour opaque() {
			this.alpha = false;
			return this;
		}

		public int get() {
			return value;
		}

		public void set(int argb) {
			value = alpha ? argb : (argb | 0xFF000000);
		}

		@Override
		public void reset() {
			value = def;
		}

		@Override
		public boolean changed() {
			return value != def;
		}

		@Override
		public void save(JsonObject json) {
			json.addProperty(key, value);
		}

		@Override
		public void load(JsonObject json) {
			if (json.has(key)) value = Theme.repaint(json.get(key).getAsInt());
		}
	}

	/** One of a fixed set, cycled by clicking. */
	public static class Choice extends Option {
		public int index;
		public final String[] values;
		private IntSupplier getter;
		private IntConsumer setter;

		public final int def;

		public Choice(String key, String label, int index, String... values) {
			super(key, label);
			this.values = values;
			this.index = Math.max(0, Math.min(values.length - 1, index));
			this.def = this.index;
		}

		/** Picks a value straight from the dropdown. */
		public void set(int v) {
			v = Math.max(0, Math.min(values.length - 1, v));
			if (setter != null) setter.accept(v);
			else index = v;
		}

		@Override
		public void reset() {
			if (!bound) index = def;
		}

		@Override
		public boolean changed() {
			return !bound && index != def;
		}

		public Choice bind(IntSupplier getter, IntConsumer setter) {
			this.getter = getter;
			this.setter = setter;
			this.bound = true;
			return this;
		}

		public int get() {
			int v = getter != null ? getter.getAsInt() : index;
			return Math.max(0, Math.min(values.length - 1, v));
		}

		public String value() {
			return values[get()];
		}

		public boolean is(String name) {
			return value().equals(name);
		}

		public void next() {
			int v = (get() + 1) % values.length;
			if (setter != null) setter.accept(v);
			else index = v;
		}

		@Override
		public void save(JsonObject json) {
			if (!bound) json.addProperty(key, values[index]);
		}

		@Override
		public void load(JsonObject json) {
			if (bound || !json.has(key)) return;
			String want = json.get(key).getAsString();
			for (int i = 0; i < values.length; i++) {
				if (values[i].equals(want)) {
					index = i;
					return;
				}
			}
		}
	}

	/**
	 * A key to hold or press.
	 *
	 * Clicking the row starts listening and the next key pressed is taken, the
	 * way every game does it - a list of key names to cycle through would be
	 * unusable at this length.
	 */
	public static class Key extends Option {
		public int value;
		/** True while the row is waiting for a key press. */
		public boolean listening;

		public final int def;

		public Key(String key, String label, int value) {
			super(key, label);
			this.value = value;
			this.def = value;
		}

		@Override
		public void reset() {
			value = def;
		}

		@Override
		public boolean changed() {
			return value != def;
		}

		public String display() {
			if (listening) return "Press a key…";
			return Compat.keyName(value);
		}

		@Override
		public void save(JsonObject json) {
			json.addProperty(key, value);
		}

		@Override
		public void load(JsonObject json) {
			if (json.has(key)) value = json.get(key).getAsInt();
		}
	}

	/** A heading between groups of rows; nothing to change, nothing to save. */
	public static class Section extends Option {
		public Section(String label) {
			super("section", label);
			this.bound = true;
		}

		@Override
		public void save(JsonObject json) {
		}

		@Override
		public void load(JsonObject json) {
		}
	}

	/** A row that only reads: something worth showing with nothing to change. */
	public static class Readout extends Option {
		public final Supplier<String> value;

		public Readout(String label, Supplier<String> value) {
			super("readout", label);
			this.value = value;
			this.bound = true;
		}

		@Override
		public void save(JsonObject json) {
		}

		@Override
		public void load(JsonObject json) {
		}
	}
}
