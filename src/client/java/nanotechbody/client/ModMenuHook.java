package nanotechbody.client;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/**
 * With Mod Menu installed, Nanotech Body's "Configure" button opens the powers screen (switches, gestures and look).
 * Mod Menu is optional: without it, this class is never loaded.
 */
public final class ModMenuHook implements ModMenuApi {
	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		return NanoScreen::new;
	}
}
