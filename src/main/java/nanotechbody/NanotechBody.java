package nanotechbody;

import nanotechbody.form.NanoAttachments;
import nanotechbody.item.NanoItems;
import nanotechbody.net.NanoPayloads;
import nanotechbody.server.NanoServer;
import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Shared (both sides) entry point: the synced form state, messages, and the world-side rules. */
public class NanotechBody implements ModInitializer {
	public static final String MOD_ID = "nanotechbody";
	public static final Logger LOG = LoggerFactory.getLogger(MOD_ID);
	/** Developing and testing (or -Dnanotech.debug=true): gameplay events go in the log plainly. */
	private static final boolean LOUD = net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment()
		|| Boolean.getBoolean("nanotech.debug");

	/**
	 * A gameplay event (someone changed size, ran out of energy, sent out a decoy): in the log while developing and
	 * testing, and only at debug level in normal play, so a busy server's log isn't filled with them.
	 */
	public static void event(final String message, final Object... args) {
		if (LOUD) {
			LOG.info(message, args);
		} else {
			LOG.debug(message, args);
		}
	}

	@Override
	public void onInitialize() {
		NanoAttachments.init();
		NanoItems.init();
		nanotechbody.block.NanoBlocks.init();
		nanotechbody.beacon.NanoBeacon.init();
		nanotechbody.bloom.Bloom.init();
		nanotechbody.water.WaterBlocks.init();
		nanotechbody.gadget.ThrownNaniteFoam.init();
		nanotechbody.gadget.Gadgets.init();
		NanoSounds.init();
		NanoPayloads.register();
		NanoServer.init();
		nanotechbody.seed.SeedServer.init();
		nanotechbody.seed.SeedGrowth.init();
		nanotechbody.server.BoatRide.init();
		nanotechbody.mob.NaniteMobs.init();
		nanotechbody.server.InsideServer.register();
		nanotechbody.base.BaseProtection.init();
		nanotechbody.server.Advance.register();
		nanotechbody.server.PullServer.init();
		nanotechbody.server.ReachPower.init();
		nanotechbody.server.LocateCommands.init();
		nanotechbody.server.MaxNanites.init();
		nanotechbody.server.VeinServer.init();
		nanotechbody.server.HomeServer.init();
		nanotechbody.server.ListenServer.init();
		nanotechbody.server.ThreatServer.init();
		nanotechbody.server.MarkerServer.init();
		nanotechbody.server.CocoonServer.init();
		nanotechbody.server.LavaShellServer.init();
		nanotechbody.server.LightningRodServer.init();
		nanotechbody.world.NanoStructures.init();
		LOG.info("Nanotech Body loaded");
	}
}
