package nanotechbody.test;

import java.util.Locale;
import nanotechbody.client.NanoInput;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.net.NanoPayloads;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Switching straight from form to form (1.9.0, NANOTECH_ONLY=formswitch), driven by the keys and gestures a player uses:
 * a block to a cow (double-tap at it), the cow to the swarm (crouch + jump), the swarm to the ball (its key), the ball to
 * the thrusters (their key), the thrusters to the swarm, but never from the air into a block; out of a shield wall into
 * the swarm (the wall comes down); out of a bridge with someone on it (it stays up under them, then comes in); a block
 * jumping twice into the thrusters; the glider into the swarm; and the power wheel greying out what can't be reached.
 */
final class FormSwitchParts {
	private FormSwitchParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -36800;
	private static final double CX = X + 0.5;

	private static void log(final String text) {
		System.out.println("[nanotech-test] formswitch: " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static void tp(final TestServerContext server, final double x, final double y, final double z, final float yaw, final float pitch) {
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f %.1f %.1f", x, y, z, yaw, pitch));
	}

	private static void bind(final KeyMapping key, final int code) {
		key.setKey(com.mojang.blaze3d.platform.InputConstants.Type.KEYBOARD.getOrCreate(code));
		KeyMapping.resetMapping();
	}

	private static String form(final TestServerContext server) {
		final String[] out = {""};
		server.runOnServer(s -> {
			final var state = NanoAttachments.get(player(s));
			out[0] = state.form() + (state.mob().isPresent() ? " (" + state.mob().get().type().getDescription().getString() + ")" : "")
				+ (state.form() == NanoForm.BLOCK ? " (" + state.block().getBlock().getName().getString() + ")" : "");
		});
		return out[0];
	}

	/** How many nanite blocks (a wall or a bridge) stand in the test area. */
	private static int naniteBlocks(final TestServerContext server) {
		final int[] count = {0};
		server.runOnServer(s -> {
			for (BlockPos pos : BlockPos.betweenClosed(X - 12, GROUND - 4, -12, X + 12, GROUND + 6, 40)) {
				if (player(s).level().getBlockState(pos).is(nanotechbody.block.NanoBlocks.NANITE)) {
					count[0]++;
				}
			}
		});
		return count[0];
	}

	private static void doubleTapCrouch(final ClientGameTestContext context) {
		context.getInput().pressKey(options -> options.keyShift);
		context.waitTicks(2);
		context.getInput().pressKey(options -> options.keyShift);
		context.waitTicks(14);
	}

	private static void crouchJump(final ClientGameTestContext context) {
		context.getInput().holdKey(options -> options.keyShift);
		context.waitTicks(2);
		context.getInput().pressKey(options -> options.keyJump);
		context.waitTicks(2);
		context.getInput().releaseKey(options -> options.keyShift);
		context.waitTicks(16);
	}

	private static void reset(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		context.waitTicks(10);
	}

	static void formSwitch(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		tp(server, CX, GROUND, 0.5, 0.0F, 0.0F);
		context.waitTicks(40);
		server.runCommand("fill " + (X - 12) + " " + GROUND + " -12 " + (X + 12) + " " + (GROUND + 30) + " 40 minecraft:air");
		server.runCommand("fill " + (X - 12) + " " + (GROUND - 4) + " -12 " + (X + 12) + " " + (GROUND - 1) + " 40 minecraft:grass_block");
		// a gap 6 wide and 4 deep to bridge (z 14 to 19), and stone on the ground to look at
		server.runCommand("fill " + (X - 3) + " " + (GROUND - 4) + " 14 " + (X + 3) + " " + (GROUND - 1) + " 19 minecraft:air");
		server.runCommand("setblock " + X + " " + (GROUND - 1) + " 3 minecraft:stone");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("clear @a");
		server.runCommand("gamemode survival @a");
		server.runCommand("nanoworld costs off");
		server.runCommand("time set 6000");
		server.runCommand("weather clear");
		server.runCommand("effect give @a minecraft:resistance 600 4 true");
		server.runCommand("effect give @a minecraft:saturation 600 1 true");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			if (!NanoAttachments.get(p).absorbed()) {
				NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven());
			}
			NanoServer.setForm(p, NanoAttachments.get(p).withChill(0L));
		});
		context.runOnClient(client -> {
			client.options.setCameraType(CameraType.FIRST_PERSON);
			bind(NanoInput.COPY_KEY, com.mojang.blaze3d.platform.InputConstants.KEY_K);
			bind(NanoInput.BALL_KEY, com.mojang.blaze3d.platform.InputConstants.KEY_U);
			bind(NanoInput.SWARM_KEY, com.mojang.blaze3d.platform.InputConstants.KEY_Y);
			bind(NanoInput.THRUST_KEY, com.mojang.blaze3d.platform.InputConstants.KEY_M);
			bind(NanoInput.GLIDE_KEY, com.mojang.blaze3d.platform.InputConstants.KEY_COMMA);
			bind(NanoInput.BRIDGE_KEY, com.mojang.blaze3d.platform.InputConstants.KEY_SEMICOLON);
		});
		server.runCommand("summon minecraft:cow " + CX + " " + GROUND + " 6.5 {NoAI:1b,PersistenceRequired:1b,Rotation:[180f,0f]}");
		context.waitTicks(10);

		// 1. a block, then straight to the cow: double-tap crouch at it
		tp(server, CX, GROUND, 0.5, 0.0F, 30.0F);
		context.waitTicks(4);
		doubleTapCrouch(context);
		log("double-tap at the stone: " + form(server) + " (expect BLOCK)");
		// (a block's eyes are low: level with the cow's middle)
		tp(server, CX, GROUND, 0.5, 0.0F, -1.0F);
		context.waitTicks(4);
		doubleTapCrouch(context);
		log("as a block, double-tap at the cow: " + form(server) + " (expect MOB (Cow): straight from the block)");
		ActionScreenshots.snap(context, "formswitch-1-cow");

		// 2. the cow straight into the swarm: crouch + jump
		crouchJump(context);
		log("as the cow, crouch + jump: " + form(server) + " (expect SWARM)");

		// 3. the swarm straight into the ball: its key
		context.getInput().pressKey(NanoInput.BALL_KEY);
		context.waitTicks(12);
		log("as the swarm, the ball key: " + form(server) + " (expect BALL)");

		// 4. the ball straight into the thrusters: their key, on the ground (a hop, then they light)
		context.getInput().pressKey(NanoInput.THRUST_KEY);
		context.waitTicks(12);
		log("as the ball, the thrusters key: " + form(server) + " (expect THRUST)");

		// 5. up in the air on thrusters: no block disguise (you'd only fall as a block), but the swarm, yes
		tp(server, CX, GROUND + 6, 0.5, 0.0F, 60.0F);
		context.waitTicks(4);
		context.getInput().pressKey(NanoInput.COPY_KEY);
		context.waitTicks(10);
		log("on thrusters, the copy key at the ground: " + form(server) + " (expect THRUST: no copies in the air)");
		context.runOnClient(client -> nanotechbody.client.PowerWheel.open(client, client.player));
		context.waitTicks(4);
		context.runOnClient(client -> log("  the power wheel on thrusters, greyed out: "
			+ (client.gui.screen() instanceof nanotechbody.client.PowerWheel wheel ? wheel.greyed() : "no wheel")
			+ " (expect the wall, the bridge and the copy greyed: land first)"));
		ActionScreenshots.snap(context, "formswitch-5-wheel-thrust");
		context.runOnClient(client -> client.gui.setScreen(null));
		context.waitTicks(4);
		context.getInput().pressKey(NanoInput.SWARM_KEY);
		context.waitTicks(12);
		log("on thrusters, the swarm key: " + form(server) + " (expect SWARM)");
		context.waitTicks(30);
		crouchJump(context);
		log("the swarm, crouch + jump: " + form(server) + " (expect HUMAN: pulled back together)");
		reset(context, server);

		// 6. out of a shield wall straight into the swarm: the wall comes down
		tp(server, CX, GROUND, 0.5, 0.0F, 0.0F);
		context.waitTicks(4);
		context.getInput().holdKey(options -> NanoInput.WALL_KEY);
		context.waitTicks(12);
		log("holding the wall key: " + form(server) + ", nanite blocks up " + naniteBlocks(server) + " (expect WALL, some)");
		context.getInput().pressKey(NanoInput.SWARM_KEY);
		context.waitTicks(12);
		log("in the wall, the swarm key: " + form(server) + ", nanite blocks up " + naniteBlocks(server) + " (expect SWARM, 0)");
		context.getInput().releaseKey(options -> NanoInput.WALL_KEY);
		context.waitTicks(6);
		log("  let go of the wall key as the swarm: " + form(server) + " (expect SWARM: still)");
		reset(context, server);

		// 7. a bridge with someone on it: into the swarm, it stays up under them, then comes in once they're off
		tp(server, CX, GROUND, 12.7, 0.0F, 10.0F);
		context.waitTicks(6);
		context.getInput().pressKey(NanoInput.BRIDGE_KEY);
		context.waitTicks(20);
		final int bridge = naniteBlocks(server);
		log("the bridge key at the gap's edge: " + form(server) + ", nanite blocks " + bridge + " (expect BRIDGE, some)");
		server.runCommand("summon minecraft:armor_stand " + CX + " " + GROUND + " 16.5 {NoGravity:0b}");
		context.waitTicks(10);
		context.getInput().pressKey(NanoInput.SWARM_KEY);
		context.waitTicks(12);
		log("the bridge, a friend on it, the swarm key: " + form(server) + ", nanite blocks " + naniteBlocks(server) + " (expect SWARM, the bridge still up)");
		context.getInput().holdKey(options -> NanoInput.WALL_KEY);
		context.waitTicks(10);
		log("  meanwhile, the wall key: " + form(server) + " (expect SWARM: not while the bridge is still up)");
		context.getInput().releaseKey(options -> NanoInput.WALL_KEY);
		tp(server, CX + 8, GROUND + 1, 0.5, 0.0F, 0.0F);
		context.waitTicks(80);
		log("  flown off, the friend still on it, 4 seconds on: nanite blocks " + naniteBlocks(server) + " (expect the bridge still up)");
		server.runCommand("kill @e[type=minecraft:armor_stand]");
		context.waitTicks(70);
		log("  the friend gone: nanite blocks " + naniteBlocks(server) + " (expect 0: it came in)");
		reset(context, server);

		// 8. a block jumping twice: straight onto thrusters
		tp(server, CX, GROUND, 0.5, 0.0F, 30.0F);
		context.waitTicks(4);
		doubleTapCrouch(context);
		log("double-tap at the stone again: " + form(server) + " (expect BLOCK)");
		tp(server, CX, GROUND, 0.5, 0.0F, 0.0F);
		context.waitTicks(4);
		context.getInput().pressKey(options -> options.keyJump);
		context.waitTicks(3);
		context.getInput().holdKeyFor(options -> options.keyJump, 6);
		context.waitTicks(8);
		log("as a block, jump twice: " + form(server) + " (expect THRUST: the disguise drops as the jets light)");
		ActionScreenshots.snap(context, "formswitch-8-block-thrust");
		context.getInput().pressKey(NanoInput.THRUST_KEY);
		context.waitTicks(30);
		reset(context, server);

		// 9. the glider straight into the swarm: crouch + jump
		tp(server, CX, GROUND + 14, 0.5, 0.0F, 10.0F);
		context.waitTicks(3);
		context.getInput().pressKey(NanoInput.GLIDE_KEY);
		context.waitTicks(6);
		log("the glider key up high: " + form(server) + " (expect GLIDER)");
		crouchJump(context);
		log("gliding, crouch + jump: " + form(server) + " (expect SWARM)");
		context.waitTicks(30);
		reset(context, server);

		// 10. a mob copy into a block (the wheel's disguise sends it straight)
		tp(server, CX, GROUND, 0.5, 0.0F, 8.0F);
		context.waitTicks(4);
		doubleTapCrouch(context);
		log("double-tap at the cow: " + form(server) + " (expect MOB (Cow))");
		context.runOnClient(client -> NanoInput.send(new NanoPayloads.Disguise(new BlockPos(X, GROUND - 1, 3))));
		context.waitTicks(10);
		log("as the cow, the wheel's disguise as the stone: " + form(server) + " (expect BLOCK (Stone))");
		doubleTapCrouch(context);
		log("as the stone, double-tap looking at it: " + form(server) + " (expect HUMAN: changing back still works)");
		reset(context, server);

		// 11. the ball's double tap of crouch is two taps of its own (stand up), not a copy
		tp(server, CX, GROUND, 0.5, 0.0F, 8.0F);
		context.waitTicks(4);
		context.getInput().pressKey(NanoInput.BALL_KEY);
		context.waitTicks(12);
		doubleTapCrouch(context);
		log("as the ball, double-tap crouch at the cow: " + form(server) + " (expect HUMAN: stood up, not a cow)");

		server.runCommand("kill @e[type=!player]");
		reset(context, server);
	}
}
