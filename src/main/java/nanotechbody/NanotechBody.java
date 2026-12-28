package nanotechbody;

import java.util.Objects;
import nanotechbody.base.BaseProtection;
import nanotechbody.beacon.NanoBeacon;
import nanotechbody.block.NanoBlocks;
import nanotechbody.bloom.Bloom;
import nanotechbody.burnt.Burnt;
import nanotechbody.form.NanoAttachments;
import nanotechbody.gadget.Gadgets;
import nanotechbody.gadget.ThrownNaniteFoam;
import nanotechbody.gadget.Trackers;
import nanotechbody.item.NanoItems;
import nanotechbody.lost.Lost;
import nanotechbody.mob.NaniteAbilities;
import nanotechbody.mob.NaniteMobTricks;
import nanotechbody.mob.NaniteMobs;
import nanotechbody.net.NanoPayloads;
import nanotechbody.seed.SeedData;
import nanotechbody.seed.SeedGrowth;
import nanotechbody.seed.SeedMoves;
import nanotechbody.seed.SeedServer;
import nanotechbody.server.Advance;
import nanotechbody.server.BoatRide;
import nanotechbody.server.CocoonServer;
import nanotechbody.server.HomeServer;
import nanotechbody.server.InsideServer;
import nanotechbody.server.LavaShellServer;
import nanotechbody.server.LightningRodServer;
import nanotechbody.server.ListenServer;
import nanotechbody.server.LocateCommands;
import nanotechbody.server.MarkerServer;
import nanotechbody.server.MaxNanites;
import nanotechbody.server.NanoServer;
import nanotechbody.server.PullServer;
import nanotechbody.server.ReachPower;
import nanotechbody.server.ShareServer;
import nanotechbody.server.ThreatServer;
import nanotechbody.server.VeinServer;
import nanotechbody.water.WaterBlocks;
import nanotechbody.world.NanoStructures;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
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
		Burnt.init();
		Lost.init();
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
		nanotechbody.server.ShareServer.init(); // (1.30.0: sharing energy)
		nanotechbody.world.NanoStructures.init();
		// (1.25.0) every kind of data the mod keeps with the world, known before a world loads: one first named later (as
		// these were, the first time they were used) misses what the world had saved, and the game drops it as unknown.
		// Seed Nanites in blocks were forgotten so whenever the game or a server started again.
		java.util.Objects.requireNonNull(nanotechbody.seed.SeedData.SEEDS);
		java.util.Objects.requireNonNull(nanotechbody.seed.SeedMoves.FALLING);
		java.util.Objects.requireNonNull(nanotechbody.mob.NaniteMobs.NANITE);
		java.util.Objects.requireNonNull(nanotechbody.mob.NaniteMobTricks.BURIED);
		java.util.Objects.requireNonNull(nanotechbody.mob.NaniteAbilities.LIVES);
		java.util.Objects.requireNonNull(nanotechbody.gadget.Trackers.TAGS);
		LOG.info("Nanotech Body loaded");
	}
}
