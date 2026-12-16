package nanotechbody.test;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import nanotechbody.base.BaseItems;
import nanotechbody.base.BasePayloads;
import nanotechbody.base.BaseScreenServer;
import nanotechbody.base.Bases;
import nanotechbody.base.Dome;
import nanotechbody.base.Rods;
import nanotechbody.client.base.ClientDomes;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Two domes side by side (NANOTECH_ONLY=domemerge; 1.16.1): one owner's touching domes become one dome, on the world's
 * side and in the player's game; inside where the wall between them stood; its sky changed from the second set's rods
 * changes for all of it; one dome taken down leaves the other standing on its own.
 */
final class DomeMergeParts {
	private DomeMergeParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -38400;
	private static final int Z = 0;
	private static final int HALF = 7;

	private static void log(final String text) {
		System.out.println("[nanotech-test] domemerge: " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	/** A set of 4 rods put down by the world's own rules (as right-clicks do), around x0..x1, z0..z1. */
	private static UUID set(final ServerLevel level, final ServerPlayer p, final int x0, final int x1) {
		final BlockPos[] spots = {new BlockPos(x0, GROUND, Z - HALF), new BlockPos(x1, GROUND, Z - HALF), new BlockPos(x1, GROUND, Z + HALF),
			new BlockPos(x0, GROUND, Z + HALF)};
		ItemStack next = new ItemStack(BaseItems.ITEM);
		UUID id = null;
		for (BlockPos spot : spots) {
			final net.minecraft.network.chat.Component why = Rods.whyNot(level, p, next, spot);
			if (why != null) {
				log("  a rod at " + spot.toShortString() + " refused: " + why.getString());
				return id;
			}
			level.setBlock(spot, BaseItems.ITEM instanceof net.minecraft.world.item.BlockItem block ? block.getBlock().defaultBlockState()
				: net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
			id = Rods.placed(level, p, spot, next);
			next = next.copy();
			next.set(BaseItems.ROD_SET, id);
		}
		return id;
	}

	static void domeMerge(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %d %.2f 0 0", X + 8.5, GROUND, Z + 0.5));
		context.waitTicks(40);
		server.runCommand("fill " + (X - 40) + " " + GROUND + " " + (Z - 40) + " " + (X + 60) + " " + (GROUND + 30) + " " + (Z + 40) + " minecraft:air");
		server.runCommand("fill " + (X - 40) + " " + (GROUND - 3) + " " + (Z - 40) + " " + (X + 60) + " " + (GROUND - 1) + " " + (Z + 40) + " minecraft:grass_block");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("gamemode survival @a");
		server.runCommand("time set 6000");
		server.runCommand("weather clear");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			if (!NanoAttachments.get(p).absorbed()) {
				NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven());
			}
		});
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, false);
			client.options.setCameraType(CameraType.FIRST_PERSON);
		});
		server.runOnServer(s -> {
			// a clean slate: domes left by earlier parts (domesky's, at the same spot) come down first, so only this
			// part's domes are counted
			final Bases bases = Bases.get(s.overworld());
			for (nanotechbody.base.BaseData.RodSet earlier : List.copyOf(bases.sets())) {
				bases.put(earlier.withRods(List.of()));
			}
			log("earlier domes taken down: " + bases.domes().size() + " left (expect 0)");
		});
		context.waitTicks(4);
		final UUID[] ids = new UUID[2];
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			ids[0] = set(level, player(s), X - HALF, X + HALF);
			log("first dome: " + Bases.get(level).domes().size() + " dome(s) (expect 1)");
			// the second right beside it, its rods a block past the first's
			ids[1] = set(level, player(s), X + HALF + 1, X + HALF + 15);
			final List<Dome> domes = Bases.get(level).domes();
			log("second dome beside it: " + domes.size() + " dome(s) (expect 1, merged), standing on " + (domes.isEmpty() ? 0 : domes.getFirst().members.size())
				+ " sets (expect 2), " + (domes.isEmpty() ? "-" : String.format(Locale.ROOT, "%.0f by %.0f", domes.getFirst().box.getXsize(),
				domes.getFirst().box.getZsize())));
			final Dome dome = Bases.get(level).dome(ids[1]);
			log("  where the wall between them stood (" + (X + HALF + 0.5) + "): inside " + (dome != null && dome.contains(X + HALF + 0.5, GROUND + 1.0, Z + 0.5))
				+ " (expect true); the second set's dome is the merged one " + (dome != null && dome.has(ids[0]) && dome.has(ids[1])));
		});
		context.waitTicks(20);
		context.runOnClient(client -> log("this game: " + ClientDomes.domes().size() + " dome(s) (expect 1), standing on "
			+ (ClientDomes.domes().isEmpty() ? 0 : ClientDomes.domes().getFirst().members.size()) + " sets (expect 2)"));
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %d %.2f 90 -10", X + HALF + 12.5, GROUND, Z + 0.5));
		context.waitTicks(30);
		ActionScreenshots.snap(context, "domemerge-1-one-dome");
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %d %.2f -90 -5", X - HALF - 25.5, GROUND + 6, Z + 0.5));
		context.waitTicks(30);
		ActionScreenshots.snap(context, "domemerge-2-from-outside");

		// the sky, from the second set's rods (the Base screen): the whole merged dome
		context.runOnClient(client -> ClientPlayNetworking.send(new BasePayloads.Act(ids[1], BaseScreenServer.SKY, 2, client.player.getUUID(), "")));
		context.waitTicks(10);
		server.runOnServer(s -> {
			final Bases bases = Bases.get(s.overworld());
			log("sunset set from the second set's screen: the first set's sky " + bases.set(ids[0]).sky() + ", the second's " + bases.set(ids[1]).sky()
				+ ", the dome's " + bases.dome(ids[0]).sky + " (expect 2, 2, 2)");
		});

		// the second dome taken down (two of its rods up): the first stands alone again
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			for (BlockPos rod : List.of(new BlockPos(X + HALF + 15, GROUND, Z - HALF), new BlockPos(X + HALF + 15, GROUND, Z + HALF))) {
				level.getBlockState(rod).getBlock().playerWillDestroy(level, rod, level.getBlockState(rod), player(s));
				level.removeBlock(rod, false);
			}
			final List<Dome> domes = Bases.get(level).domes();
			log("the second dome down: " + domes.size() + " dome(s) (expect 1), standing on " + (domes.isEmpty() ? 0 : domes.getFirst().members.size())
				+ " set (expect 1), " + (domes.isEmpty() ? "-" : String.format(Locale.ROOT, "%.0f by %.0f", domes.getFirst().box.getXsize(),
				domes.getFirst().box.getZsize())));
		});
		server.runCommand("kill @e[type=item]");
		server.runCommand("time set 6000");
		// (the Base screen opened above is closed, so the next part starts with nothing open)
		context.runOnClient(client -> client.gui.setScreen(null));
		context.waitTicks(2);
	}
}
