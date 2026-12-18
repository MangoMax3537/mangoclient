package gg.mangoclient.mangoconfig.world;

/** Before 1.21.11 the lyrics stay on the HUD and there is no skybox. */
public final class WorldSupport {
	private WorldSupport() {
	}

	public static final boolean HOLOGRAMS = false;
	public static final boolean SKYBOX = false;
	/** Light beams over dropped items (LootBeams, ItemEntityRenderer's render state). */
	public static final boolean LOOT_BEAMS = false;

	/** Never set here; kept so shared code compiles on every version. */
	public static volatile long lastHologram;
}
