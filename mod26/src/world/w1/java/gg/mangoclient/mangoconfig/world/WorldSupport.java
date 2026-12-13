package gg.mangoclient.mangoconfig.world;

/** 1.21.11: lyrics are drawn as holograms in the world, and the skybox replaces the sky. */
public final class WorldSupport {
	private WorldSupport() {
	}

	public static final boolean HOLOGRAMS = true;
	public static final boolean SKYBOX = true;

	/** When the world pass last drew the lyrics; the HUD stays out of it while this is fresh. */
	public static volatile long lastHologram;
}
