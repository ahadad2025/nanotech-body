package nanotechbody.base;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

/**
 * Nanite Base Protection (1.10.0): 4 rods around your base, and a dome over it that keeps hostile mobs out and lets
 * only you and the players you let in change anything inside. See Dome (the shape), Rods (putting them down), DomeGuard
 * (what it keeps out), BaseScreenServer (its settings), NaniteBeacons, and the mixins named Dome*.
 */
public final class BaseProtection {
	private BaseProtection() {
	}

	public static void init() {
		BaseItems.init();
		BasePayloads.register();
		DomeGuard.init();
		BaseScreenServer.init();
		NaniteBeacons.init();
		VillageDefence.init();
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> BasePayloads.forget(handler.player.getUUID()));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> BasePayloads.forgetAll());
	}
}
