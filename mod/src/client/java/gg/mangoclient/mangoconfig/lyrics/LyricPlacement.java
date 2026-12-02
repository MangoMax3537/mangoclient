package gg.mangoclient.mangoconfig.lyrics;

import net.minecraft.util.math.Vec3d;

/**
 * Where in the world the hologram hangs.
 *
 * - Sky hologram: a fixed direction from you, high up and far away, like the
 *   moon - it never gets left behind, and you can turn away from it.
 * - World hologram: placed at a spot in the world when the song starts; walk
 *   around it, under it, past it. Re-placed if you wander far away.
 * - Around me: right where you stand, best with Left &amp; right in F5.
 * - Follow me: drifts after your view so it is always in front of you.
 */
public final class LyricPlacement {
	private LyricPlacement() {
	}

	private static float anchorYaw = Float.NaN;
	private static float anchorPitch = Float.NaN;
	private static Vec3d worldAnchor;
	private static float followYaw = Float.NaN;
	private static long last;

	static void onNewSong() {
		anchorYaw = Float.NaN;
		worldAnchor = null;
	}

	/** A new line started: with "every line", it goes wherever you look now. */
	static void onNewLine() {
		if (Lyrics.skyDirection.is("Where I look, every line")) {
			anchorYaw = Float.NaN;
			worldAnchor = null;
		}
	}

	public static boolean screen() {
		return Lyrics.placement.is("Screen");
	}

	/**
	 * The point the hologram is centred on, in world coordinates.
	 *
	 * @param eye     the camera position
	 * @param player  the player's eyes (differs from the camera in F5)
	 * @param camYaw  where the camera looks
	 */
	public static Vec3d anchor(Vec3d eye, Vec3d player, float camYaw) {
		return anchor(eye, player, camYaw, Float.NaN);
	}

	/** As above, with the camera's pitch so a line can go up into the sky where you look. */
	public static Vec3d anchor(Vec3d eye, Vec3d player, float camYaw, float camPitch) {
		long now = System.currentTimeMillis();
		float dt = last == 0 ? 0f : Math.min(0.1f, (now - last) / 1000f);
		last = now;
		double d = Lyrics.distance.get();
		float pitch = -Lyrics.height.get();

		switch (Lyrics.placement.value()) {
			case "Around me" -> {
				followYaw = Float.NaN;
				// Just above the head, so Left & right frames you in F5.
				return player.add(0, 0.35, 0);
			}
			case "Follow me" -> {
				if (Float.isNaN(followYaw)) followYaw = camYaw;
				float smooth = Lyrics.followSmoothing.get() / 100f;
				float rate = smooth <= 0f ? 1f : Math.min(1f, dt * (1f - smooth) * 12f);
				followYaw += wrap(camYaw - followYaw) * rate;
				return eye.add(direction(followYaw, pitch).multiply(d));
			}
			case "World hologram" -> {
				followYaw = Float.NaN;
				// Placed once per song where you are looking; re-placed only if you go far.
				if (worldAnchor == null || worldAnchor.distanceTo(eye) > d * 2.5 + 64) {
					worldAnchor = eye.add(direction(startYaw(camYaw, camPitch), startPitch(pitch)).multiply(d));
				}
				return worldAnchor;
			}
			default -> {
				followYaw = Float.NaN;
				return eye.add(direction(startYaw(camYaw, camPitch), startPitch(pitch)).multiply(d));
			}
		}
	}

	private static float startYaw(float camYaw, float camPitch) {
		if (Lyrics.skyDirection.is("Fixed compass")) {
			// Compass degrees to Minecraft yaw: north is 180, east is -90.
			return 180f + Lyrics.direction.get();
		}
		if (Float.isNaN(anchorYaw)) {
			anchorYaw = camYaw;
			anchorPitch = camPitch;
		}
		return anchorYaw;
	}

	/**
	 * The height a line is placed at: the Height setting, or higher if you
	 * were looking higher when it was placed (Minecraft pitch is negative up).
	 */
	private static float startPitch(float settingPitch) {
		if (Lyrics.skyDirection.is("Fixed compass") || Float.isNaN(anchorPitch)) return settingPitch;
		return Math.max(-85f, Math.min(settingPitch, anchorPitch));
	}

	/**
	 * Height of one line in blocks at distance {@code d}: about 3.5 degrees at
	 * 100%, a little smaller when far and bigger when close.
	 */
	public static double lineHeight(double d) {
		// Around you, the lines are a real size: about half a block at 100%.
		if (Lyrics.placement.is("Around me")) return 0.5 * Lyrics.size.get() / 100.0;
		double angular = Math.toRadians(3.5) * Lyrics.size.get() / 100.0 * Math.sqrt(128.0 / Math.max(8.0, Lyrics.distance.get()));
		return 2 * d * Math.tan(angular / 2);
	}

	/** The unit vector a Minecraft yaw and pitch look along. */
	public static Vec3d direction(float yaw, float pitch) {
		double y = Math.toRadians(yaw);
		double p = Math.toRadians(pitch);
		return new Vec3d(-Math.sin(y) * Math.cos(p), -Math.sin(p), Math.cos(y) * Math.cos(p));
	}

	public static float wrap(float degrees) {
		float d = degrees % 360f;
		if (d >= 180f) d -= 360f;
		if (d < -180f) d += 360f;
		return d;
	}
}
