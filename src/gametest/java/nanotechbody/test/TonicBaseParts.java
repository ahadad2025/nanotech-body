package nanotechbody.test;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import nanotechbody.base.BaseItems;
import nanotechbody.base.Bases;
import nanotechbody.base.Dome;
import nanotechbody.base.Rods;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.gadget.Gadgets;
import nanotechbody.server.HomeServer;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelData;

/**
 * 1.19.0: a Recall Tonic with no bed takes you to your base. With no bed and no base: the world's spawn, as before. With
 * a bed: the bed. A bed that's gone: the base. From the Nether too. The scan points at the base as home.
 */
final class TonicBaseParts {
	private TonicBaseParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -56000;
	private static final int Z = 0;
	private static final int HALF = 7;

	private static void log(final String text) {
		System.out.println("[nanotech-test] tonicbase: " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static String where(final TestServerContext server) {
		final String[] out = {""};
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			out[0] = String.format(Locale.ROOT, "%s at %.1f %.1f %.1f (from the base's middle)", p.level().dimension().identifier().getPath(),
				p.getX() - (X + 0.5), p.getY() - GROUND, p.getZ() - (Z + 0.5));
		});
		return out[0];
	}

	/** Drink a Recall Tonic standing still, wherever the player is. */
	private static void drink(final ClientGameTestContext context, final TestServerContext server) {
		server.runCommand("item replace entity @p weapon.mainhand with nanotechbody:recall_tonic 1");
		context.waitTicks(12);
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(75);
		context.getInput().releaseKey(options -> options.keyUse);
		context.waitTicks(10);
	}

	/** Is the player inside their base now, and how far from its middle (across)? */
	private static String atBase(final TestServerContext server) {
		final String[] out = {""};
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final List<Dome> domes = Bases.get(s.overworld()).domes();
			final boolean inside = p.level() == s.overworld() && !domes.isEmpty() && domes.getFirst().contains(p.position());
			out[0] = String.format(Locale.ROOT, "inside it %s, %.1f across from its middle, %.1f up from the ground, stuck in a block %s", inside,
				Math.hypot(p.getX() - (X + 0.5), p.getZ() - (Z + 0.5)), p.getY() - GROUND, p.isInWall());
		});
		return out[0];
	}

	private static void noBed(final TestServerContext server) {
		server.runOnServer(s -> player(s).setRespawnPosition(null, false));
	}

	static void tonicBase(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 0", X + 0.5, GROUND, Z + 30.5));
		context.waitTicks(40);
		server.runCommand("fill " + (X - 40) + " " + GROUND + " " + (Z - 40) + " " + (X + 40) + " " + (GROUND + 20) + " " + (Z + 70) + " minecraft:air");
		server.runCommand("fill " + (X - 40) + " " + (GROUND - 3) + " " + (Z - 40) + " " + (X + 40) + " " + (GROUND - 1) + " " + (Z + 70) + " minecraft:grass_block");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("clear @a");
		server.runCommand("gamemode survival @a");
		server.runCommand("time set noon");
		server.runCommand("weather clear");
		server.runCommand("effect give @a minecraft:saturation 900 1 true");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			if (!NanoAttachments.get(p).absorbed()) {
				NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven());
			}
			// a clean slate: the bases earlier parts left (all this player's) come down, in every world
			int gone = 0;
			for (ServerLevel level : s.getAllLevels()) {
				final Bases bases = Bases.get(level);
				for (nanotechbody.base.BaseData.RodSet earlier : List.copyOf(bases.sets())) {
					bases.put(earlier.withRods(List.of()));
					gone++;
				}
			}
			log("earlier bases taken down: " + gone);
		});
		context.runOnClient(client -> {
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			ActionScreenshots.setHud(client, true);
		});
		noBed(server);
		context.waitTicks(5);

		// 1. no bed, no base: the world's spawn, as before
		drink(context, server);
		final String[] spawn = {""};
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final BlockPos at = s.getRespawnData().pos();
			spawn[0] = String.format(Locale.ROOT, "%.0f blocks from the world's spawn", Math.hypot(p.getX() - at.getX() - 0.5, p.getZ() - at.getZ() - 0.5));
		});
		log("no bed, no base: " + spawn[0] + " (expect under 12); message \"" + ActionScreenshots.overlayNow(context) + "\"");

		// 2. a base: 4 rods, 14 blocks across, with a pillar of stone right in its middle
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 0", X + 0.5, GROUND, Z + 30.5));
		context.waitTicks(30);
		server.runCommand("fill " + (X - 1) + " " + GROUND + " " + (Z - 1) + " " + (X + 1) + " " + (GROUND + 3) + " " + (Z + 1) + " minecraft:stone");
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final ServerPlayer p = player(s);
			final BlockPos[] spots = {new BlockPos(X - HALF, GROUND, Z - HALF), new BlockPos(X + HALF, GROUND, Z - HALF), new BlockPos(X + HALF, GROUND, Z + HALF),
				new BlockPos(X - HALF, GROUND, Z + HALF)};
			ItemStack next = new ItemStack(BaseItems.ITEM);
			for (BlockPos spot : spots) {
				final net.minecraft.network.chat.Component why = Rods.whyNot(level, p, next, spot);
				if (why != null) {
					log("  a rod at " + spot.toShortString() + " refused: " + why.getString());
					return;
				}
				level.setBlock(spot, BaseItems.ITEM instanceof net.minecraft.world.item.BlockItem block ? block.getBlock().defaultBlockState()
					: net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
				final UUID id = Rods.placed(level, p, spot, next);
				next = next.copy();
				next.set(BaseItems.ROD_SET, id);
			}
			log("the base: " + Bases.get(level).domes().size() + " dome(s) (expect 1)");
		});
		context.waitTicks(5);

		// 3. no bed, a base: the tonic takes you there, as near its middle as there's room (the pillar's taken)
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 0", X + 0.5, GROUND, Z + 60.5));
		context.waitTicks(10);
		drink(context, server);
		log("no bed, a base, from 60 blocks off: " + where(server) + "; " + atBase(server) + " (expect true, about 2 across, 0 up); message \""
			+ ActionScreenshots.overlayNow(context) + "\"");
		context.waitTicks(10);
		ActionScreenshots.snap(context, "tonicbase-at-the-base");

		// 4. the scan's home is the base too
		server.runOnServer(s -> {
			final nanotechbody.net.NanoPayloads.Home home = HomeServer.home(player(s));
			log("the scan's home: " + (home == null ? "none" : (home.kind() == HomeServer.BASE ? "your base" : "kind " + home.kind()) + " at "
				+ (home.pos().getX() - X) + " " + (home.pos().getY() - GROUND) + " " + (home.pos().getZ() - Z)) + " (expect your base at 0 0 0)");
		});

		// 5. a bed: the bed, not the base
		server.runCommand("setblock " + X + " " + GROUND + " " + (Z + 40) + " minecraft:red_bed[facing=south,part=head]");
		server.runCommand("setblock " + X + " " + GROUND + " " + (Z + 39) + " minecraft:red_bed[facing=south,part=foot]");
		server.runOnServer(s -> player(s).setRespawnPosition(new ServerPlayer.RespawnConfig(
			LevelData.RespawnData.of(Level.OVERWORLD, new BlockPos(X, GROUND, Z + 40), 0.0F, 0.0F), false), false));
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 0", X + 20.5, GROUND, Z + 60.5));
		context.waitTicks(10);
		drink(context, server);
		log("a bed: " + where(server) + " (expect by the bed, about 0 0 40); message \"" + ActionScreenshots.overlayNow(context) + "\"");

		// 6. the bed's gone: the base
		server.runCommand("setblock " + X + " " + GROUND + " " + (Z + 40) + " minecraft:air");
		server.runCommand("setblock " + X + " " + GROUND + " " + (Z + 39) + " minecraft:air");
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 0", X + 20.5, GROUND, Z + 60.5));
		context.waitTicks(10);
		drink(context, server);
		log("the bed broken: " + where(server) + "; " + atBase(server) + " (expect true)");

		// 7. from the Nether, no bed: back to the base in the Overworld
		noBed(server);
		// (there first, so the ground there's loaded, then a floor and room to stand)
		server.runCommand("effect give @a minecraft:fire_resistance 60 0 true");
		server.runCommand("execute in minecraft:the_nether run tp @p -6999.5 100 0.5 0 0");
		context.waitTicks(30);
		server.runCommand("execute in minecraft:the_nether run fill -7003 99 -3 -6997 99 3 minecraft:obsidian");
		server.runCommand("execute in minecraft:the_nether run fill -7003 100 -3 -6997 103 3 minecraft:air");
		server.runCommand("execute in minecraft:the_nether run tp @p -6999.5 100 0.5 0 0");
		context.waitTicks(20);
		log("in the Nether: " + where(server));
		drink(context, server);
		log("from the Nether, no bed: " + where(server) + "; " + atBase(server) + " (expect overworld, true, about 2 across, not stuck)");
		server.runCommand("clear @a");
	}
}
