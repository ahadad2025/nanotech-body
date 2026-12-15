package nanotechbody.test;

import java.util.Locale;
import nanotechbody.client.NanoSettings;
import nanotechbody.client.look.BridgeRide;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;

/**
 * Riding the bridge's wave (NANOTECH_ONLY=bridgewave, 1.8.0): raised at an edge, you ride it: forward carries you along
 * it faster than a sprint, sideways doesn't move you off it, it rolls up behind you, and at the far end you step off
 * onto the ground (then the rest of it goes); jump pops you out, standing on it (no more rolling up); up a slope; the
 * view behind and above the wave, and plain first person with the wave view off.
 */
final class BridgeWaveParts {
	private BridgeWaveParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -28000;
	/** The cliffs' tops (the floor you stand on is one below your feet). */
	private static final int CLIFF = GROUND + 4;

	private static void log(final String text) {
		System.out.println("[nanotech-test] bridgewave: " + text);
	}

	private static int blocks(final MinecraftServer server, final int y, final int fromZ, final int toZ) {
		int count = 0;
		for (int z = fromZ; z <= toZ; z++) {
			for (int dy = -1; dy <= 4; dy++) {
				count += server.overworld().getBlockState(new BlockPos(X, y + dy, z)).is(nanotechbody.block.NanoBlocks.NANITE) ? 1 : 0;
			}
		}
		return count;
	}

	/** Near cliff z 0..5, a gap of {@code gap} blocks, far cliff after it, {@code rise} blocks higher. */
	private static void cliffs(final TestServerContext server, final int gap, final int rise) {
		server.runCommand("fill " + (X - 4) + " " + (GROUND - 3) + " -4 " + (X + 4) + " " + (CLIFF + 12) + " 30 minecraft:air");
		server.runCommand("fill " + (X - 4) + " " + (GROUND - 3) + " -4 " + (X + 4) + " " + (GROUND - 1) + " 30 minecraft:grass_block");
		server.runCommand("fill " + (X - 2) + " " + GROUND + " 0 " + (X + 2) + " " + (CLIFF - 1) + " 5 minecraft:stone");
		final int far = 6 + gap;
		server.runCommand("fill " + (X - 2) + " " + GROUND + " " + far + " " + (X + 2) + " " + (CLIFF - 1 + rise) + " " + (far + 5) + " minecraft:stone");
	}

	private static void raise(final ClientGameTestContext context, final TestServerContext server) {
		raise(context, server, 25);
	}

	/** (Looking down {@code pitch} degrees: up, to a higher cliff, it's what you look at that it goes to.) */
	private static void raise(final ClientGameTestContext context, final TestServerContext server, final int pitch) {
		server.runCommand("tp @a " + (X + 0.5) + " " + CLIFF + " 5.6 0 " + pitch);
		context.waitTicks(20);
		context.getInput().holdKey(options -> options.keyShift);
		context.getInput().holdKey(options -> options.keyUp);
		for (int t = 0; t < 30 && context.computeOnClient(client -> NanoAttachments.get(client.player).form()) != NanoForm.BRIDGE; t++) {
			context.waitTick();
		}
		context.getInput().releaseKey(options -> options.keyShift);
		context.getInput().releaseKey(options -> options.keyUp);
		context.waitTicks(3);
	}

	static void wave(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand("gamemode survival @a");
		server.runCommand("nanoworld costs off");
		server.runCommand("effect give @a minecraft:resistance 600 4 true");
		server.runOnServer(s -> s.getPlayerList().getPlayers().forEach(p -> {
			if (!NanoAttachments.get(p).absorbed()) {
				NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven());
			}
		}));
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		server.runCommand("tp @a " + (X + 0.5) + " " + (CLIFF + 2) + " 0.5 0 25"); // (there first: the ground's built where it's loaded)
		context.waitTicks(40);
		cliffs(server, 8, 0);

		// 1. raised, ridden across: fast, straight, rolling up behind, off at the far end
		raise(context, server);
		context.runOnClient(client -> log(String.format(Locale.ROOT, "raised: form %s, riding %s (along %.2f), at z %.2f",
			NanoAttachments.get(client.player).form(), BridgeRide.riding(client.player), BridgeRide.along(), client.player.getZ())));
		server.runOnServer(s -> log("  its blocks: " + blocks(s, CLIFF - 1, 6, 13) + " across the 8-block gap (expect 8)"));
		context.getInput().holdKey(options -> options.keyUp);
		context.getInput().holdKey(options -> options.keyRight); // (pushing sideways too: it shouldn't take you off the side)
		final double[] before = new double[2];
		context.waitTicks(4);
		context.runOnClient(client -> {
			before[0] = client.player.getZ();
			before[1] = client.player.getX();
		});
		context.waitTicks(6);
		context.runOnClient(client -> log(String.format(Locale.ROOT, "riding forward: %.1f blocks a second (expect about 9: faster than a sprint's 5.6);"
			+ " sideways drift %.2f (expect 0)", (client.player.getZ() - before[0]) * 20.0 / 6.0, Math.abs(client.player.getX() - before[1]))));
		ActionScreenshots.snap(context, "bridgewave-riding");
		server.runOnServer(s -> log("  behind you: blocks left " + blocks(s, CLIFF - 1, 6, 13) + " (fewer than 8: rolling up)"));
		context.waitTicks(20);
		context.getInput().releaseKey(options -> options.keyUp);
		context.getInput().releaseKey(options -> options.keyRight);
		context.runOnClient(client -> log(String.format(Locale.ROOT, "at the far end: z %.2f (expect past 14: on the far cliff), y %.2f above the cliff top"
			+ " (expect 0), riding %s (expect false)", client.player.getZ(), client.player.getY() - CLIFF, BridgeRide.riding(client.player))));
		context.waitTicks(40);
		server.runOnServer(s -> log("  then: the bridge's blocks " + blocks(s, CLIFF - 1, 6, 13) + " (expect 0), your form "
			+ NanoAttachments.get(s.getPlayerList().getPlayers().getFirst()).form() + " (expect HUMAN)"));

		// 2. jump pops you out, standing on it: it stops rolling up, and stays while you're on it
		raise(context, server);
		context.getInput().holdKey(options -> options.keyUp);
		context.waitTicks(7);
		context.getInput().releaseKey(options -> options.keyUp);
		context.waitTicks(4);
		context.getInput().holdKeyFor(options -> options.keyJump, 3);
		context.waitTicks(14);
		context.runOnClient(client -> log(String.format(Locale.ROOT, "jumped mid-way: riding %s (expect false), form %s (expect BRIDGE), standing at z %.2f, on the ground %s",
			BridgeRide.riding(client.player), NanoAttachments.get(client.player).form(), client.player.getZ(), client.player.onGround())));
		server.runOnServer(s -> log("  the bridge's blocks " + blocks(s, CLIFF - 1, 6, 13)));
		context.waitTicks(40);
		server.runOnServer(s -> log("  two seconds later, still standing on it: blocks " + blocks(s, CLIFF - 1, 6, 13) + " (the same: it stays while you're on it)"));
		context.getInput().holdKey(options -> options.keyUp);
		context.waitTicks(30);
		context.getInput().releaseKey(options -> options.keyUp);
		context.waitTicks(40);
		server.runOnServer(s -> log("  walked off the far end: blocks " + blocks(s, CLIFF - 1, 6, 13) + " (expect 0)"));

		// 3. up a slope: the far cliff 3 blocks higher
		cliffs(server, 8, 3);
		raise(context, server, -9);
		server.runOnServer(s -> log("a bridge up to a cliff 3 higher: blocks " + blocks(s, CLIFF - 1, 6, 13)));
		context.getInput().holdKey(options -> options.keyUp);
		final double[] heights = new double[24];
		for (int t = 0; t < heights.length; t++) {
			context.waitTick();
			final int k = t;
			context.runOnClient(client -> heights[k] = client.player.getY() - CLIFF);
		}
		context.getInput().releaseKey(options -> options.keyUp);
		final StringBuilder climb = new StringBuilder();
		for (double h : heights) {
			climb.append(String.format(Locale.ROOT, "%.1f ", h));
		}
		log("  riding up it, your height above the near cliff each tick: " + climb + "(expect up to 3, a step at a time)");
		context.runOnClient(client -> log(String.format(Locale.ROOT, "  at the top: z %.2f (expect past 14), riding %s", client.player.getZ(),
			BridgeRide.riding(client.player))));
		context.waitTicks(40);

		// 4. the view: plain first person (1.9.0: the usual); with the wave view switched on, behind and above the wave
		cliffs(server, 8, 0);
		raise(context, server);
		context.runOnClient(client -> ActionScreenshots.setHud(client, true));
		context.getInput().holdKey(options -> options.keyUp);
		context.waitTicks(5);
		context.getInput().releaseKey(options -> options.keyUp);
		context.waitTicks(3);
		context.runOnClient(client -> log(String.format(Locale.ROOT, "the usual view (the wave view %s): the camera %.2f from your eyes (expect off, 0: first person)",
			NanoSettings.waveView ? "on" : "off", client.gameRenderer.mainCamera().position().distanceTo(client.player.getEyePosition()))));
		ActionScreenshots.snap(context, "bridgewave-first-person");
		context.runOnClient(client -> NanoSettings.waveView = true);
		context.waitTicks(3);
		context.runOnClient(client -> log(String.format(Locale.ROOT, "the wave view switched on: the camera %.1f blocks behind your eyes and %.1f above (expect about 4 and 1)",
			client.gameRenderer.mainCamera().position().distanceTo(client.player.getEyePosition()) , client.gameRenderer.mainCamera().position().y - client.player.getEyeY())));
		ActionScreenshots.snap(context, "bridgewave-view");
		context.runOnClient(client -> {
			NanoSettings.waveView = false;
			ActionScreenshots.setHud(client, false);
		});
		context.getInput().holdKey(options -> options.keyUp);
		context.waitTicks(30);
		context.getInput().releaseKey(options -> options.keyUp);
		context.waitTicks(40);
		server.runCommand("effect clear @a");
	}
}
