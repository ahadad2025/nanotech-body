package nanotechbody.client.beacon;

import nanotechbody.NanotechBody;
import nanotechbody.base.NaniteBeacons;
import nanotechbody.beacon.NanoBeacon;
import nanotechbody.beacon.NaniteBeaconBlockEntity;
import nanotechbody.beacon.NaniteBeaconMenu;
import nanotechbody.client.base.NaniteBeaconScreen;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

/** The Nanite Beacon on the game (1.19.5): its screen, how it's drawn, and the little signal icon by the energy bar. */
public final class BeaconClient {
	private BeaconClient() {
	}

	public static void init() {
		Registry.register(BuiltInClientRegistries.MENU_SCREEN, BuiltInRegistries.MENU.getKey(NanoBeacon.MENU),
			(MenuScreens.ScreenConstructor<NaniteBeaconMenu, NaniteBeaconScreen>) NaniteBeaconScreen::new);
		Registry.register(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(NanoBeacon.ENTITY),
			(BlockEntityRendererProvider<NaniteBeaconBlockEntity, NaniteBeaconRenderer.State>) context -> new NaniteBeaconRenderer());
		ClientPlayNetworking.registerGlobalReceiver(NaniteBeacons.Signal.TYPE, (payload, context) -> SignalHud.received(payload.beacons()));
	}

	/** The signal's HUD icon, next to the energy bar (so after it's registered). */
	public static void hud() {
		HudElementRegistry.attachElementAfter(Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "energy_bar"),
			Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "beacon_signal"), SignalHud::draw);
	}
}
