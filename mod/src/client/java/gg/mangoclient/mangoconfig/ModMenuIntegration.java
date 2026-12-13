package gg.mangoclient.mangoconfig;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/**
 * Mod Menu's "Configure" button on MangoConfig's entry opens the client's own
 * settings, and Mod Menu's screen is where Done goes back to.
 *
 * Fabric only loads this class when Mod Menu is installed, so nothing else
 * may refer to it.
 */
public class ModMenuIntegration implements ModMenuApi {
	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		return MangoConfigScreen::new;
	}
}
