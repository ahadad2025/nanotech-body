package nanotechbody.test;

import java.util.Locale;
import nanotechbody.base.BaseData;
import nanotechbody.base.BaseItems;
import nanotechbody.base.Bases;
import nanotechbody.base.Dome;
import nanotechbody.client.base.ClientDomes;
import nanotechbody.client.base.DomeSky;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * The dome's sky (NANOTECH_ONLY=domesky): a dome with water inside and outside, at midnight; the real sky, then "always
 * day", logging the sky's shift every tick and taking pictures of the water and the sky; then from outside looking in.
 */
final class DomeSkyParts {
	private DomeSkyParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -38400;
	private static final int Z = 0;
	private static final int HALF = 7;

	private static void log(final String text) {
		System.out.println("[nanotech-test] domesky: " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static void tp(final TestServerContext server, final double x, final double y, final double z, final float yaw, final float pitch) {
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f %.1f %.1f", x, y, z, yaw, pitch));
	}

	private static Dome dome(final TestServerContext server) {
		final Dome[] found = {null};
		server.runOnServer(s -> {
			final java.util.List<Dome> domes = Bases.get(s.overworld()).domes();
			found[0] = domes.isEmpty() ? null : domes.getFirst();
		});
		return found[0];
	}

	private static void placeRod(final ClientGameTestContext context, final TestServerContext server, final int x, final int z) {
		tp(server, x + 0.5, GROUND, z + 1.6, 180.0F, 50.0F);
		context.waitTicks(4);
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(6);
	}

	private static void sky(final TestServerContext server, final Dome dome, final int sky) {
		server.runOnServer(s -> {
			final Bases bases = Bases.get(s.overworld());
			final BaseData.RodSet set = bases.set(dome.set);
			bases.put(set.look(sky, set.bright()));
		});
	}

	private static void shiftLog(final ClientGameTestContext context, final String what, final int ticks) {
		final StringBuilder line = new StringBuilder();
		for (int i = 0; i < ticks; i++) {
			context.runOnClient(client -> {
				final long real = Math.floorMod(client.level.getDefaultClockTime(), 24000L);
				final long shift = DomeSky.shift();
				line.append(String.format(Locale.ROOT, " %d", Math.floorMod(real + shift, 24000L)));
			});
			context.waitTicks(1);
		}
		log(what + ": time the sky shows, each tick:" + line);
	}

	static void domeSky(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		tp(server, X + 0.5, GROUND, Z + 0.5, 0.0F, 0.0F);
		context.waitTicks(40);
		server.runCommand("fill " + (X - 40) + " " + GROUND + " " + (Z - 40) + " " + (X + 40) + " " + (GROUND + 30) + " " + (Z + 40) + " minecraft:air");
		server.runCommand("fill " + (X - 40) + " " + (GROUND - 3) + " " + (Z - 40) + " " + (X + 40) + " " + (GROUND - 1) + " " + (Z + 40) + " minecraft:grass_block");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("clear @a");
		server.runCommand("gamemode survival @a");
		server.runCommand("time set 6000");
		server.runCommand("weather clear");
		server.runCommand("gamerule advance_time false");
		server.runCommand("effect give @a minecraft:saturation 900 1 true");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			if (!NanoAttachments.get(p).absorbed()) {
				NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven());
			}
			p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(BaseItems.ITEM));
		});
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, false);
			client.options.setCameraType(CameraType.FIRST_PERSON);
		});
		context.waitTicks(10);
		placeRod(context, server, X - HALF, Z - HALF);
		placeRod(context, server, X + HALF, Z - HALF);
		placeRod(context, server, X + HALF, Z + HALF);
		placeRod(context, server, X - HALF, Z + HALF);
		context.waitTicks(10);
		final Dome dome = dome(server);
		log("dome: " + (dome != null) + " (expect true)");
		if (dome == null) {
			return;
		}
		server.runOnServer(s -> player(s).setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY));
		// a pool inside by the east wall, and a pond outside past it
		server.runCommand("fill " + (X + 2) + " " + (GROUND - 1) + " " + (Z - 3) + " " + (X + 5) + " " + (GROUND - 1) + " " + (Z + 3) + " minecraft:water");
		server.runCommand("fill " + (X + HALF + 3) + " " + (GROUND - 1) + " " + (Z - 5) + " " + (X + HALF + 12) + " " + (GROUND - 1) + " " + (Z + 5) + " minecraft:water");
		server.runCommand("time set 18000");
		context.waitTicks(20);

		// 1. the real sky: midnight
		tp(server, X - 4.5, GROUND, Z + 0.5, -90.0F, 18.0F);
		context.waitTicks(30);
		ActionScreenshots.snap(context, "domesky-1-real-water");
		tp(server, X - 4.5, GROUND, Z + 0.5, -90.0F, -55.0F);
		context.waitTicks(10);
		ActionScreenshots.snap(context, "domesky-2-real-sky");

		// 2. always day
		sky(server, dome, 1);
		context.waitTicks(4);
		context.runOnClient(client -> log("this game's dome sky: " + (ClientDomes.domes().isEmpty() ? "?" : ClientDomes.domes().getFirst().sky)
			+ " (expect 1)"));
		shiftLog(context, "always day, first 60 ticks", 60);
		ActionScreenshots.snap(context, "domesky-3-day-sky-a");
		context.waitTicks(3);
		ActionScreenshots.snap(context, "domesky-3-day-sky-b");
		context.waitTicks(3);
		ActionScreenshots.snap(context, "domesky-3-day-sky-c");
		shiftLog(context, "always day, 60 ticks later", 40);
		tp(server, X - 4.5, GROUND, Z + 0.5, -90.0F, 18.0F);
		context.waitTicks(10);
		ActionScreenshots.snap(context, "domesky-4-day-water-a");
		context.waitTicks(5);
		ActionScreenshots.snap(context, "domesky-4-day-water-b");

		// 3. from outside, looking in (the real sky out here)
		tp(server, X + HALF + 16.5, GROUND, Z + 0.5, 90.0F, 15.0F);
		context.waitTicks(20);
		ActionScreenshots.snap(context, "domesky-5-outside-looking-in");

		// 4. the dome switched off: the same view from inside, to compare the water
		server.runOnServer(s -> {
			final Bases bases = Bases.get(s.overworld());
			bases.put(bases.set(dome.set).switched(false));
		});
		tp(server, X - 4.5, GROUND, Z + 0.5, -90.0F, 18.0F);
		context.waitTicks(30);
		ActionScreenshots.snap(context, "domesky-6-off-water");
		server.runCommand("gamerule advance_time true");
		server.runCommand("time set 6000");
	}
}
