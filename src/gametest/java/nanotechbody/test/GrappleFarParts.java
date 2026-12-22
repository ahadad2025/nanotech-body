package nanotechbody.test;

import java.util.Locale;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.form.NanoForm;
import nanotechbody.form.WorldPowers;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/**
 * The grapple arm's reach (NANOTECH_ONLY=grapplefar; 1.16.1): 64 blocks as usual, a real right-click at a wall 60 blocks
 * off; then an op's /nanoworld grapple 120 and a wall 110 off; then one past the reach (it says so); and back to 64.
 */
final class GrappleFarParts {
	private GrappleFarParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = 4096;
	private static final int Z = 4096;

	private static void log(final String text) {
		System.out.println("[nanotech-test] grapplefar: " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static void wall(final TestServerContext server, final int at, final String block) {
		server.runCommand("fill " + (X + at) + " " + GROUND + " " + (Z - 3) + " " + (X + at) + " " + (GROUND + 10) + " " + (Z + 3) + " " + block);
	}

	/** Stand at the start looking east at the middle of a wall this far off, right-click, and see where the arm takes you. */
	private static void shot(final ClientGameTestContext context, final TestServerContext server, final int at, final String what) {
		final float pitch = (float) -Math.toDegrees(Math.atan2(5.5 - 1.62, at - 0.5));
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %d %.2f -90 %.2f", X + 0.5, GROUND, Z + 0.5, pitch));
		context.waitTicks(30);
		// (1.32.0: held, and jump held to reel in; let go of once it's got you as far as it will)
		ActionScreenshots.reelStart(context);
		int ticks = 0;
		boolean grabbed = false;
		while (ticks < 260) {
			context.waitTicks(5);
			ticks += 5;
			final NanoForm form = context.computeOnClient(client -> NanoAttachments.get(client.player).form());
			if (form == NanoForm.GRAPPLE) {
				grabbed = true;
			} else if (grabbed || ticks > 40) {
				break;
			}
			if (grabbed && context.computeOnClient(client -> client.player.getDeltaMovement().length()) < 0.05 && ticks > 20) {
				break; // (there, still holding on)
			}
		}
		ActionScreenshots.reelStop(context);
		final boolean took = grabbed;
		final int waited = ticks;
		context.runOnClient(client -> {
			final net.minecraft.network.chat.Component said = ((nanotechbody.client.mixin.HudAccessor) client.gui.hud).nanotech$getOverlayMessage();
			log(String.format(Locale.ROOT, "%s: grabbed %b, after %d ticks %.1f blocks from the start (the wall is %d off), on screen: %s", what,
				took, waited, client.player.getX() - X - 0.5, at, said == null ? "-" : said.getString()));
		});
		server.runOnServer(s -> log("  health " + player(s).getHealth()));
	}

	static void grappleFar(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand("gamemode survival @a");
		server.runCommand("clear @a");
		server.runCommand("time set 6000");
		server.runCommand("weather clear");
		server.runCommand("effect give @a minecraft:saturation 600 1 true");
		server.runCommand("effect give @a minecraft:resistance 600 4 true");
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %d %.2f -90 0", X + 0.5, GROUND, Z + 0.5));
		context.waitTicks(40);
		server.runCommand("fill " + (X - 8) + " " + GROUND + " " + (Z - 8) + " " + (X + 140) + " " + (GROUND + 20) + " " + (Z + 8) + " minecraft:air");
		server.runCommand("fill " + (X - 8) + " " + (GROUND - 1) + " " + (Z - 8) + " " + (X + 140) + " " + (GROUND - 1) + " " + (Z + 8) + " minecraft:grass_block");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven().withFeatures(NanoFeatures.ALL).withChill(0L));
			p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		});
		context.runOnClient(client -> {
			client.options.setCameraType(CameraType.FIRST_PERSON);
			ActionScreenshots.setHud(client, true);
		});
		context.waitTicks(40);
		context.runOnClient(client -> log("this game's grapple reach: " + WorldPowers.grappleRange + " (expect 64)"));

		// 1. 60 blocks off, as usual
		wall(server, 60, "minecraft:stone");
		shot(context, server, 60, "a wall 60 blocks off (reach 64)");

		// 2. an op sets 120: a wall 110 off
		server.runCommand("nanoworld grapple");
		server.runCommand("nanoworld grapple 120");
		context.waitTicks(5);
		context.runOnClient(client -> log("after /nanoworld grapple 120, this game's reach: " + WorldPowers.grappleRange + " (expect 120)"));
		wall(server, 60, "minecraft:air");
		wall(server, 110, "minecraft:stone");
		shot(context, server, 110, "a wall 110 blocks off (reach 120)");

		// 3. past the reach: a wall 130 off
		wall(server, 110, "minecraft:air");
		wall(server, 130, "minecraft:stone");
		shot(context, server, 130, "a wall 130 blocks off (reach 120: too far)");

		server.runCommand("nanoworld grapple 64");
		context.waitTicks(5);
		context.runOnClient(client -> log("back to /nanoworld grapple 64: " + WorldPowers.grappleRange + " (expect 64)"));
		wall(server, 130, "minecraft:air");
	}
}
