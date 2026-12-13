package gg.mangoclient.mangoconfig.world;

/**
 * 26.2 rebuilt rendering around submit nodes and dropped the immediate buffer
 * source the hologram and skybox drawers used: the lyrics stay on the HUD and
 * there is no skybox, as before 1.21.11.
 */
public final class WorldSupport {
	private WorldSupport() {
	}

	public static final boolean HOLOGRAMS = false;
	public static final boolean SKYBOX = false;

	/** Never set here; kept so shared code compiles on every version. */
	public static volatile long lastHologram;
}
