package nanotechbody.test;

import java.util.Locale;
import nanotechbody.base.BaseItems;
import nanotechbody.base.Bases;
import nanotechbody.base.Dome;
import nanotechbody.base.NaniteBeacons;
import nanotechbody.base.Rods;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.item.NanoItems;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The Nanite Beacon (NANOTECH_ONLY=beacon): Seed Nanites used on a beacon (by hand), paying for two powers at once on a
 * 1-level pyramid (and one that needs more refused), the powers given together, and a dome nearby rising by 25.
 */
final class BeaconParts {
	private BeaconParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -40800;

	private static void log(final String text) {
		System.out.println("[nanotech-test] beacon: " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	static void beacon(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %d %.2f 0 0", X + 0.5, GROUND, 4.5));
		context.waitTicks(40);
		server.runCommand("fill " + (X - 30) + " " + GROUND + " -30 " + (X + 30) + " " + (GROUND + 20) + " 30 minecraft:air");
		server.runCommand("fill " + (X - 30) + " " + (GROUND - 3) + " -30 " + (X + 30) + " " + (GROUND - 1) + " 30 minecraft:grass_block");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("gamemode survival @a");
		server.runCommand("time set 6000");
		// a 1-level pyramid, its beacon on top
		server.runCommand("fill " + (X - 1) + " " + GROUND + " -1 " + (X + 1) + " " + GROUND + " 1 minecraft:iron_block");
		server.runCommand("setblock " + X + " " + (GROUND + 1) + " 0 minecraft:beacon");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			if (!NanoAttachments.get(p).absorbed()) {
				NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven());
			}
			p.getInventory().clearContent();
			p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(NanoItems.SEED_NANITES, 4));
			p.getInventory().add(new ItemStack(Items.IRON_INGOT, 3));
		});
		context.waitTicks(80); // (the beacon sees its pyramid)

		// 1. Seed Nanites on the beacon, by hand: it's a Nanite Beacon (its screen opens)
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %d %.2f 180 25", X + 0.5, GROUND + 1, 2.6));
		context.waitTicks(5);
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(10);
		final BlockPos pos = new BlockPos(X, GROUND + 1, 0);
		server.runOnServer(s -> log("Seed Nanites used on it: a Nanite Beacon " + Bases.get(s.overworld()).beacons().stream().anyMatch(b -> b.pos().equals(pos))
			+ " (expect true), seeds left " + player(s).getMainHandItem().getCount() + " (expect 3)"));
		context.runOnClient(client -> log("  screen: " + (client.gui.screen() == null ? "none" : client.gui.screen().getClass().getSimpleName())
			+ " (expect NaniteBeaconScreen)"));
		ActionScreenshots.snap(context, "beacon-1-screen");
		context.runOnClient(client -> client.gui.setScreen(null));

		// 2. pay for Speed and Haste (a 1-level pyramid has both), and Strength is refused (it needs 3 levels)
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			NaniteBeacons.actForTest(p, pos, NaniteBeacons.PAY, 0);
			NaniteBeacons.actForTest(p, pos, NaniteBeacons.PAY, 1);
			NaniteBeacons.actForTest(p, pos, NaniteBeacons.PAY, 4);
			final int powers = Bases.get(s.overworld()).beacons().stream().filter(b -> b.pos().equals(pos)).findFirst().map(b -> b.powers()).orElse(-1);
			log("paid for Speed, Haste and Strength: powers bits " + powers + " (expect 3), iron left " + p.getInventory().countItem(Items.IRON_INGOT)
				+ " (expect 1)");
		});
		context.waitTicks(90);
		server.runOnServer(s -> log("4 s later: Speed " + player(s).hasEffect(MobEffects.SPEED) + ", Haste " + player(s).hasEffect(MobEffects.HASTE)
			+ " (expect both true)"));

		// 3. a dome next to it is 25 higher
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final ServerPlayer p = player(s);
			ItemStack item = new ItemStack(BaseItems.ITEM);
			final int[][] spots = {{-20, -20}, {20, -20}, {20, 20}, {-20, 20}};
			for (int[] spot : spots) {
				final BlockPos rod = new BlockPos(X + spot[0], GROUND, spot[1]);
				level.setBlockAndUpdate(rod, BaseItems.ROD.defaultBlockState());
				final java.util.UUID id = Rods.placed(level, p, rod, item);
				item = item.copy();
				item.set(BaseItems.ROD_SET, id);
			}
			final Dome dome = Bases.get(level).domes().stream().filter(d -> d.box.contains(X, GROUND + 2, 0)).findFirst().orElse(null);
			log(dome == null ? "no dome" : String.format(Locale.ROOT, "a dome around it: %d Nanite Beacon near, top at %.0f (expect %d)", dome.beacons, dome.top,
				GROUND + 101 + 25));
		});
		server.runCommand("fill " + (X - 21) + " " + GROUND + " -21 " + (X + 21) + " " + (GROUND + 2) + " 21 minecraft:air");
		context.waitTicks(110); // (the rods are found missing: the dome goes)
		server.runCommand("kill @e[type=item]");
		// (its screen closed: left open, the parts after this one pressed their keys into it)
		context.runOnClient(client -> client.gui.setScreen(null));
		context.waitTicks(2);
	}
}
