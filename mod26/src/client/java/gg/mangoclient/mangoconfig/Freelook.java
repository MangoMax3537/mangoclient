package gg.mangoclient.mangoconfig;

import gg.mangoclient.mangoconfig.compat.Compat;
import gg.mangoclient.mangoconfig.compat.Mc;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;

/**
 * Freelook: while its key is held (or toggled on), the mouse turns the camera around the player instead of the player, and the
 * camera goes behind the player; the player keeps walking and facing where it did. Letting go puts the view back as it was.
 * The camera's turn is used by FreelookCameraMixin, the mouse is taken by FreelookTurnMixin.
 */
public final class Freelook {
	private Freelook() {
	}

	private static volatile boolean active;
	private static float yaw;
	private static float pitch;
	private static CameraType before;
	private static boolean toggled;
	private static boolean keyWasDown;

	public static boolean active() {
		return active;
	}

	public static float yaw() {
		return yaw;
	}

	public static float pitch() {
		return pitch;
	}

	/** Each client tick: the key's state starts or ends it. A screen, a world change or the module off ends it. */
	public static void tick(Minecraft mc) {
		boolean usable = Mods.freelook.value && mc.player != null && Mc.screen(mc) == null;
		boolean down = usable && Compat.isKeyPressed(mc.getWindow(), Mods.freelookKey.value);
		if (Mods.freelookToggle.value) {
			if (down && !keyWasDown) toggled = !toggled;
			if (mc.player == null || !Mods.freelook.value) toggled = false;
		} else toggled = false;
		keyWasDown = down;
		boolean want = Mods.freelookToggle.value ? toggled && mc.player != null && Mods.freelook.value : down;
		if (want && !active) start(mc);
		else if (!want && active) stop(mc);
	}

	private static void start(Minecraft mc) {
		yaw = mc.player.getYRot();
		pitch = mc.player.getXRot();
		before = mc.options.getCameraType();
		if (before != CameraType.THIRD_PERSON_BACK) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		active = true;
	}

	private static void stop(Minecraft mc) {
		active = false;
		// the view the player had, unless they changed it themselves meanwhile (F5)
		if (before != null && mc.options.getCameraType() == CameraType.THIRD_PERSON_BACK) mc.options.setCameraType(before);
		before = null;
	}

	/** The mouse's turn while freelook is on: it turns the camera (as vanilla turns the player), true when it was taken. */
	public static boolean look(double dx, double dy) {
		if (!active) return false;
		yaw += (float) dx * 0.15f;
		pitch = Math.max(-90f, Math.min(90f, pitch + (float) dy * 0.15f));
		return true;
	}
}
