package nanotechbody.test;

import java.util.Locale;
import nanotechbody.form.Inside;
import nanotechbody.form.InsideKind;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.form.NanoForm;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * 1.16.0's pictures (NANOTECH_ONLY=v116): flying on an elytra inside your nanites, opened with two jumps and boosted with
 * sprint (the digital firework bursting behind), and the corner's controls for it. Real presses, as in ElytraRealParts.
 */
final class V116Parts {
	private V116Parts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -47600;
	private static final double CX = X + 0.5;

	private static void log(final String text) {
		System.out.println("[nanotech-test] v116: " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static String state(final TestServerContext server) {
		final String[] out = new String[1];
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			out[0] = String.format(Locale.ROOT, "form %s, gliding %b, energy %.0f", NanoAttachments.get(p).form(), p.isFallFlying(),
				NanoAttachments.energy(p));
		});
		return out[0];
	}

	/** High up, the elytra inside, then one press of jump: the wings open. */
	private static void open(final ClientGameTestContext context, final TestServerContext server, final int yaw) {
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			p.stopFallFlying();
			NanoServer.setForm(p, NanoAttachments.get(p).withForm(NanoForm.HUMAN));
			NanoAttachments.setEnergy(p, 100.0F);
		});
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d 0.5 %d 12", CX, GROUND + 45, yaw));
		context.waitTicks(6);
		context.getInput().holdKeyFor(options -> options.keyJump, 3);
		context.waitTicks(12);
		log("opened: " + state(server));
	}

	static void v116(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d 0.5 0 0", CX, GROUND));
		context.waitTicks(40);
		server.runCommand("kill @e[type=!player]");
		server.runCommand("gamemode survival @a");
		server.runCommand("nanoworld costs on");
		server.runCommand("time set 1000");
		server.runCommand("effect give @a minecraft:resistance 600 4 true");
		server.runCommand("clear @a");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven().withFeatures(NanoFeatures.ALL));
			Inside.set(p, Inside.EMPTY.with(InsideKind.ELYTRA, new ItemStack(Items.ELYTRA)));
		});
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, true);
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		});

		// 1. the wings open (third person, from behind)
		open(context, server, 0);
		context.runOnClient(client -> ActionScreenshots.setHud(client, false));
		ActionScreenshots.snap(context, "v116-1-elytra-glide");

		// 2. sprint: the boost, and the digital firework bursting behind a moment later
		context.getInput().holdKeyFor(options -> options.keySprint, 3);
		context.waitTicks(4);
		log("boosted: " + state(server));
		ActionScreenshots.snap(context, "v116-2-elytra-boost");
		context.waitTicks(6);
		ActionScreenshots.snap(context, "v116-3-elytra-burst");
		context.waitTicks(30);

		// 3. first person: the corner's controls while flying on it
		open(context, server, 90);
		context.runOnClient(client -> {
			client.options.setCameraType(CameraType.FIRST_PERSON);
			ActionScreenshots.setHud(client, true);
		});
		context.waitTicks(3);
		ActionScreenshots.snap(context, "v116-4-elytra-hints");
		context.waitTicks(40);

		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			p.stopFallFlying();
			NanoServer.setForm(p, NanoAttachments.get(p).withForm(NanoForm.HUMAN));
			Inside.set(p, Inside.EMPTY);
		});
		server.runCommand("nanoworld costs off");
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d 0.5 0 0", CX, GROUND));
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		context.waitTicks(10);
		log("done");
	}
}
