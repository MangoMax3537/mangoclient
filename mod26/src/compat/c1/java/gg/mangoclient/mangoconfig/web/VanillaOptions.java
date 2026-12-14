package gg.mangoclient.mangoconfig.web;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/** No launcher-style options page on this Minecraft version (see the u1 one): vanilla's options stay as they are. */
public final class VanillaOptions {
	private VanillaOptions() {
	}

	public static boolean available() {
		return false;
	}

	public static void read(Object back) {
	}

	public static boolean stale() {
		return false;
	}

	public static JsonObject refreshed() {
		return new JsonObject();
	}

	public static void set(String id, JsonElement value) {
	}

	public static void open(String id) {
	}

	public static void finish() {
	}

	public static boolean listening() {
		return false;
	}

	public static void listen(String id) {
	}

	public static void stopListening() {
	}

	public static void bindKey(int key) {
	}

	public static void bindMouse(int button) {
	}

	public static void resetKey(String id) {
	}

	public static void resetAllKeys() {
	}

	public static void language(String code) {
	}
}
