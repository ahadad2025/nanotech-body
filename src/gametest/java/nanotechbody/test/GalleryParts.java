package nanotechbody.test;

import java.util.List;
import java.util.Locale;
import nanotechbody.client.NanoInput;
import nanotechbody.client.NanoSettings;
import nanotechbody.form.Inside;
import nanotechbody.form.InsideKind;
import nanotechbody.form.Looks;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.form.SuitEnchants;
import nanotechbody.net.NanoPayloads;
import nanotechbody.server.NanoServer;
import nanotechbody.water.HeldWater;
import nanotechbody.water.WaterShape;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.phys.AABB;

/**
 * A gallery of how things look (NANOTECH_ONLY=lookgallery, 1.17.0), the same shots on any version, for before and after:
 * the suit's four styles from the front, three-quarters behind and close on the shoulder, the same with a full set of
 * diamond armor taken in, things inside sheathed on the back, held water (a ball and a floor), and the corner tips just
 * shown and after a while.
 */
final class GalleryParts {
	private GalleryParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -48400;
	private static final double CX = X + 0.5;
	private static final double CZ = 0.5;

	private static void log(final String text) {
		System.out.println("[nanotech-test] gallery: " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static void pick(final ClientGameTestContext context, final int packed) {
		context.runOnClient(client -> {
			NanoSettings.looks = Looks.clean(packed);
			NanoInput.sendLooks();
		});
		context.waitTicks(10);
	}

	private static boolean suited(final ClientGameTestContext context) {
		return context.computeOnClient(client -> NanoAttachments.get(client.player).suited());
	}

	private static void suit(final ClientGameTestContext context, final boolean on) {
		if (suited(context) != on) {
			context.getInput().pressKey(NanoInput.SUIT_KEY);
		}
		context.waitTicks(50);
		log("suited " + suited(context) + " (expect " + on + ")");
	}

	/** Turns the player to face south (toward +z), still. */
	private static void still(final ClientGameTestContext context) {
		context.runOnClient(client -> {
			client.player.setYBodyRot(0.0F);
			client.player.yBodyRotO = 0.0F;
			client.player.setYHeadRot(0.0F);
			client.player.yHeadRotO = 0.0F;
			client.player.setYRot(0.0F);
			client.player.setXRot(0.0F);
		});
	}

	/** The camera at (x, y, z) from the player's feet, looking at a point on the player (height {@code at}). */
	private static void camera(final ClientGameTestContext context, final double dx, final double y, final double dz, final double at) {
		final double x = CX + dx;
		final double z = CZ + dz;
		final double lx = -dx;
		final double lz = -dz;
		final float yaw = (float) Math.toDegrees(Math.atan2(-lx, lz));
		final float pitch = (float) Math.toDegrees(Math.atan2(y - at, Math.hypot(lx, lz)));
		FixedCamera.set(x, GROUND + y, z, yaw, pitch);
		still(context);
		context.waitTicks(4);
	}

	private static void views(final ClientGameTestContext context, final String name) {
		camera(context, 0.55, 1.05, 2.4, 1.0);
		ActionScreenshots.snap(context, "gal-" + name + "-front");
		camera(context, -1.75, 1.35, -1.9, 1.15);
		ActionScreenshots.snap(context, "gal-" + name + "-back");
		camera(context, 1.05, 1.8, 1.0, 1.45);
		ActionScreenshots.snap(context, "gal-" + name + "-shoulder");
	}

	private static void setup(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 0", CX, GROUND, CZ));
		context.waitTicks(40);
		server.runCommand("fill " + (X - 8) + " " + GROUND + " -8 " + (X + 8) + " " + (GROUND + 10) + " 12 minecraft:air");
		server.runCommand("fill " + (X - 8) + " " + (GROUND - 1) + " -8 " + (X + 8) + " " + (GROUND - 1) + " 12 minecraft:grass_block");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("time set noon");
		server.runCommand("weather clear");
		server.runCommand("gamerule advance_time false");
		server.runCommand("clear @a");
		server.runCommand("effect clear @a");
		server.runCommand("gamemode creative @a");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			if (!NanoAttachments.get(p).absorbed()) {
				NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven());
			}
			Inside.set(p, Inside.EMPTY);
		});
		context.runOnClient(client -> {
			NanoSettings.setSuitColors(0, 0);
			ActionScreenshots.setHud(client, false);
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		});
	}

	/**
	 * (1.18.0, NANOTECH_ONLY=suitlook) The suit's light and shape: each style at night (the soft glow round its lights), and
	 * close up in the day (the Symbiote's rounded faces), on its own and with a set of diamond armor taken in.
	 */
	static void suitLook(final ClientGameTestContext context, final TestServerContext server) {
		setup(context, server);
		pick(context, 0);
		suit(context, true);
		final String[] styles = {"sleek", "heavy", "scales", "symbiote"};
		server.runCommand("time set 18000");
		context.waitTicks(10);
		for (int style = 0; style < Looks.STYLES; style++) {
			pick(context, Looks.withStyle(0, style));
			context.waitTicks(60); // (the change's sweep of light over, and the suit settled)
			camera(context, 0.55, 1.05, 2.4, 1.0);
			ActionScreenshots.snap(context, "suitlook-night-" + styles[style] + "-front");
			camera(context, -1.75, 1.35, -1.9, 1.15);
			ActionScreenshots.snap(context, "suitlook-night-" + styles[style] + "-back");
		}
		server.runCommand("time set noon");
		context.waitTicks(10);
		pick(context, Looks.withStyle(0, Looks.SYMBIOTE));
		context.waitTicks(60);
		camera(context, 0.55, 1.05, 2.4, 1.0);
		ActionScreenshots.snap(context, "suitlook-symbiote-front");
		camera(context, 2.3, 1.2, 0.3, 1.1);
		ActionScreenshots.snap(context, "suitlook-symbiote-side");
		camera(context, 0.9, 1.75, 1.0, 1.5);
		ActionScreenshots.snap(context, "suitlook-symbiote-shoulder");
		server.runCommand("item replace entity @a armor.head with minecraft:diamond_helmet");
		server.runCommand("item replace entity @a armor.chest with minecraft:diamond_chestplate");
		server.runCommand("item replace entity @a armor.legs with minecraft:diamond_leggings");
		server.runCommand("item replace entity @a armor.feet with minecraft:diamond_boots");
		context.waitTicks(70);
		camera(context, 0.55, 1.05, 2.4, 1.0);
		ActionScreenshots.snap(context, "suitlook-symbiote-armor-front");
		camera(context, 2.3, 1.2, 0.3, 1.1);
		ActionScreenshots.snap(context, "suitlook-symbiote-armor-side");
		server.runCommand("time set 18000");
		context.waitTicks(10);
		camera(context, 0.55, 1.05, 2.4, 1.0);
		ActionScreenshots.snap(context, "suitlook-night-symbiote-armor-front");
		server.runCommand("clear @a");
		server.runCommand("time set noon");
		server.runCommand("gamerule advance_time true");
		pick(context, 0);
		suit(context, false);
		FixedCamera.active = false;
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, true);
			client.options.setCameraType(CameraType.FIRST_PERSON);
		});
		log("suit look done");
	}

	static void gallery(final ClientGameTestContext context, final TestServerContext server) {
		setup(context, server);
		pick(context, 0);

		// 1. the suit's four styles, its own pieces (no armor)
		suit(context, true);
		final String[] styles = {"sleek", "heavy", "scales", "symbiote"};
		for (int style = 0; style < Looks.STYLES; style++) {
			pick(context, Looks.withStyle(0, style));
			views(context, styles[style]);
		}

		// 2. the same with a full set of diamond armor taken in (in its own colors)
		server.runCommand("item replace entity @a armor.head with minecraft:diamond_helmet");
		server.runCommand("item replace entity @a armor.chest with minecraft:diamond_chestplate");
		server.runCommand("item replace entity @a armor.legs with minecraft:diamond_leggings");
		server.runCommand("item replace entity @a armor.feet with minecraft:diamond_boots");
		context.waitTicks(20);
		for (int style = 0; style < Looks.STYLES; style++) {
			pick(context, Looks.withStyle(0, style));
			views(context, styles[style] + "-armor");
		}
		server.runCommand("clear @a");
		pick(context, 0);
		context.waitTicks(10);

		// 3. things inside, sheathed on the back and hip (the usual way)
		server.runOnServer(s -> Inside.set(player(s), Inside.EMPTY.with(InsideKind.SWORD, new ItemStack(Items.DIAMOND_SWORD))
			.with(InsideKind.PICKAXE, new ItemStack(Items.IRON_PICKAXE)).with(InsideKind.SHIELD, new ItemStack(Items.SHIELD))
			.with(InsideKind.BOW, new ItemStack(Items.BOW))));
		context.waitTicks(10);
		camera(context, 0.35, 1.2, -2.3, 1.05);
		ActionScreenshots.snap(context, "gal-inside-back");
		camera(context, 2.2, 1.15, 0.4, 1.0);
		ActionScreenshots.snap(context, "gal-inside-side");
		camera(context, 0.55, 1.05, 2.4, 1.0);
		ActionScreenshots.snap(context, "gal-inside-front");
		server.runOnServer(s -> Inside.set(player(s), Inside.EMPTY));

		// 4. held water: rain, Riptide, gather; a ball, then a floor
		server.runCommand("weather rain 6000");
		server.runCommand("gamemode survival @a");
		server.runCommand("effect give @a minecraft:resistance 600 4 true");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			NanoServer.setForm(p, NanoAttachments.get(p).withChill(0L));
			NanoAttachments.setEnergy(p, 100.0F);
			SuitEnchants.set(p, new ItemEnchantments.Mutable(ItemEnchantments.EMPTY) {{
				set(s.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.RIPTIDE), 3);
			}}.toImmutable());
		});
		context.waitTicks(60);
		still(context);
		context.runOnClient(client -> nanotechbody.client.water.WaterClient.send(NanoPayloads.Action.WATER_GATHER));
		context.waitTicks(20);
		server.runOnServer(s -> {
			final List<HeldWater> held = player(s).level().getEntitiesOfClass(HeldWater.class, new AABB(player(s).blockPosition()).inflate(20.0),
				w -> w.mode() == HeldWater.HELD);
			log("held water: " + held.size() + (held.isEmpty() ? "" : " (" + held.getFirst().blocks().size() + " blocks, at "
				+ String.format(Locale.ROOT, "%.1f %.1f %.1f", held.getFirst().getX(), held.getFirst().getY(), held.getFirst().getZ()) + ")")
				+ " (expect 1)");
		});
		final double[] at = context.computeOnClient(client -> {
			final var list = client.level.getEntitiesOfClass(HeldWater.class, client.player.getBoundingBox().inflate(20.0), w -> true);
			return list.isEmpty() ? new double[] {CX, GROUND + 1.6, CZ + 3.5}
				: new double[] {list.getFirst().getX(), list.getFirst().getY(), list.getFirst().getZ()};
		});
		FixedCamera.set(at[0] + 3.2, at[1] + 1.0, at[2] - 1.4, 66.4F, 15.0F);
		context.waitTicks(6);
		ActionScreenshots.snap(context, "gal-water-ball");
		FixedCamera.set(at[0] + 1.6, at[1] + 0.3, at[2] - 0.8, 63.4F, 10.0F);
		context.waitTicks(6);
		ActionScreenshots.snap(context, "gal-water-ball-close");
		context.runOnClient(client -> nanotechbody.client.water.WaterClient.send(NanoPayloads.Action.WATER_SHAPE_FIRST + WaterShape.FLOOR.ordinal()));
		context.waitTicks(10);
		FixedCamera.set(at[0] + 4.5, at[1] + 2.6, at[2] - 2.5, 61.0F, 24.0F);
		context.waitTicks(6);
		ActionScreenshots.snap(context, "gal-water-floor");
		context.runOnClient(client -> nanotechbody.client.water.WaterClient.send(NanoPayloads.Action.WATER_SHAPE_FIRST + WaterShape.WALL.ordinal()));
		context.waitTicks(10);
		ActionScreenshots.snap(context, "gal-water-wall");
		server.runCommand("kill @e[type=nanotechbody:held_water]");
		server.runCommand("weather clear");
		server.runCommand("gamemode creative @a");
		context.waitTicks(10);

		// 5. the corner tips, just shown, then after they've said the same for a while
		FixedCamera.active = false;
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, true);
			client.options.setCameraType(CameraType.FIRST_PERSON);
		});
		suit(context, false);
		suit(context, true);
		ActionScreenshots.snap(context, "gal-tips-fresh");
		context.waitTicks(220);
		ActionScreenshots.snap(context, "gal-tips-settled");
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, false);
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		});
		server.runCommand("gamerule advance_time true");
		log("done");
	}

	/** (1.19.0) The forms, suited and not: the shield wall, the ball and the swarm, from the same spot. */
	static void formSuit(final ClientGameTestContext context, final TestServerContext server) {
		setup(context, server);
		pick(context, 0);
		for (int round = 0; round < 2; round++) {
			final boolean on = round == 1;
			suit(context, on);
			final String tag = on ? "suited" : "plain";
			// the shield wall, seen from the side in front of you
			still(context);
			context.runOnClient(client -> net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(
				new NanoPayloads.Action(NanoPayloads.Action.WALL)));
			context.waitTicks(40);
			camera(context, 3.2, 1.6, 3.4, 1.0);
			ActionScreenshots.snap(context, "form-" + tag + "-wall");
			context.runOnClient(client -> net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(
				new NanoPayloads.Action(NanoPayloads.Action.UNWALL)));
			context.waitTicks(30);
			// the ball
			ActionScreenshots.setFormEverywhere(server, NanoForm.BALL);
			context.waitTicks(40);
			camera(context, 1.3, 0.9, 1.6, 0.4);
			ActionScreenshots.snap(context, "form-" + tag + "-ball");
			ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
			context.waitTicks(30);
			// the swarm
			context.runOnClient(client -> net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(
				new NanoPayloads.Action(NanoPayloads.Action.SWARM)));
			context.waitTicks(40);
			camera(context, 2.4, 2.4, 3.0, 1.6);
			ActionScreenshots.snap(context, "form-" + tag + "-swarm");
			context.runOnClient(client -> net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(
				new NanoPayloads.Action(NanoPayloads.Action.UNSWARM)));
			context.waitTicks(40);
			server.runOnServer(s -> log(tag + ": form back to " + NanoAttachments.get(player(s)).form() + " (expect HUMAN)"));
		}
		FixedCamera.active = false;
		server.runCommand("gamerule advance_time true");
		log("forms done");
	}
}
