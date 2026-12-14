package nanotechbody.test;

import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.item.NanoItems;
import nanotechbody.seed.SeedServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;

/**
 * See-through blocks as nanites (NANOTECH_ONLY=seethrough, 1.8.0 fix): walking through your own seeded wall of stained
 * glass, ice and slime, the parting nanites are as see-through as the blocks were (they used to turn solid): pictures
 * from behind, and from inside.
 */
final class SeeThroughParts {
	private SeeThroughParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -23200;
	private static final double CX = X + 0.5;

	static void walls(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand("tp @a " + CX + " " + GROUND + " 0.5 0 0");
		context.waitTicks(40);
		server.runCommand("fill " + (X - 10) + " " + (GROUND - 3) + " -6 " + (X + 10) + " " + (GROUND - 1) + " 16 minecraft:grass_block");
		server.runCommand("fill " + (X - 10) + " " + GROUND + " -6 " + (X + 10) + " " + (GROUND + 10) + " 16 minecraft:air");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("gamemode survival @a");
		server.runCommand("time set 6000");
		server.runOnServer(s -> {
			final var p = s.getPlayerList().getPlayers().getFirst();
			if (!NanoAttachments.get(p).absorbed()) {
				nanotechbody.server.NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven());
			}
		});
		// a wall: slime, magenta stained glass (an End city's), ice; something bright behind it to see through to
		final String[] columns = {"minecraft:slime_block", "minecraft:magenta_stained_glass", "minecraft:ice"};
		for (int c = 0; c < 3; c++) {
			server.runCommand("fill " + (X - 1 + c) + " " + GROUND + " 3 " + (X - 1 + c) + " " + (GROUND + 2) + " 3 " + columns[c]);
		}
		server.runCommand("fill " + (X - 1) + " " + GROUND + " 6 " + (X + 1) + " " + (GROUND + 2) + " 6 minecraft:gold_block");
		server.runOnServer(s -> {
			final var p = s.getPlayerList().getPlayers().getFirst();
			for (int c = 0; c < 3; c++) {
				for (int y = 0; y < 3; y++) {
					SeedServer.seedBlock(p, new BlockPos(X - 1 + c, GROUND + y, 3), Direction.NORTH, new ItemStack(NanoItems.SEED_NANITES, 16));
				}
			}
		});
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		context.waitTicks(10);
		ActionScreenshots.snap(context, "seethrough-wall-closed");
		// walk into the glass: it opens round you
		context.getInput().holdKey(options -> options.keyUp);
		for (int t = 0; t < 60; t++) {
			context.waitTick();
			// (until you're halfway into the glass)
			if (server.computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getZ()) >= 3.3) {
				break;
			}
		}
		context.getInput().releaseKey(options -> options.keyUp);
		context.waitTicks(3);
		ActionScreenshots.snap(context, "seethrough-wall-open");
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		context.waitTicks(4);
		ActionScreenshots.snap(context, "seethrough-wall-inside");
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		server.runOnServer(s -> System.out.println("[nanotech-test] seethrough: inside the wall at z=" + String.format(java.util.Locale.ROOT, "%.2f",
			s.getPlayerList().getPlayers().getFirst().getZ()) + " (about 3.5), the glass block there now "
			+ s.overworld().getBlockState(new BlockPos(X, GROUND, 3)).getBlock().getName().getString() + " (open: not the glass)"));
		context.getInput().holdKey(options -> options.keyUp);
		context.waitTicks(30);
		context.getInput().releaseKey(options -> options.keyUp);
		context.waitTicks(40);
		server.runCommand("fill " + (X - 1) + " " + GROUND + " 3 " + (X + 1) + " " + (GROUND + 2) + " 6 minecraft:air");
	}
}
