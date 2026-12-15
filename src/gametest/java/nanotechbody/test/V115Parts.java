package nanotechbody.test;

import java.util.List;
import java.util.Locale;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.form.NanoForm;
import nanotechbody.item.NanoItems;
import nanotechbody.seed.SeedGrowth;
import nanotechbody.server.BoatRide;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * 1.15.0 (NANOTECH_ONLY=v115): Seed Nanites on crops (a growing one grows a stage, the 3 by 3 around it over the next 10
 * seconds; a grown one is seeded as before; stems, berries and saplings), a friend in your boat form (sitting in the back,
 * only on a boat, gone when you dive, set down on the shore when you run aground), and the ball's trail.
 */
final class V115Parts {
	private V115Parts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -46000;

	private static void log(final String text) {
		System.out.println("[nanotech-test] v115: " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static void stand(final ClientGameTestContext context, final TestServerContext server, final double x, final double y, final double z,
		final float yaw, final float pitch) {
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f %.1f %.1f", x, y, z, yaw, pitch));
		context.waitTicks(10);
	}

	/** Right-clicks a block with what's in the main hand (the way a click does, through the network). */
	private static void useOn(final ClientGameTestContext context, final BlockPos pos) {
		context.runOnClient(client -> client.gameMode.useItemOn(client.player, InteractionHand.MAIN_HAND,
			new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)));
		context.waitTicks(4);
	}

	private static String age(final BlockState state) {
		if (state.getBlock() instanceof CropBlock crop) {
			return String.valueOf(crop.getAge(state));
		}
		if (state.getBlock() instanceof StemBlock) {
			return String.valueOf(state.getValue(StemBlock.AGE));
		}
		if (state.getBlock() instanceof SweetBerryBushBlock) {
			return String.valueOf(state.getValue(SweetBerryBushBlock.AGE));
		}
		if (state.getBlock() instanceof SaplingBlock) {
			return "stage " + state.getValue(SaplingBlock.STAGE);
		}
		return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
	}

	static void v115(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 0", X + 0.5, GROUND, 0.5));
		context.waitTicks(40);
		server.runCommand("fill " + (X - 24) + " " + GROUND + " -24 " + (X + 40) + " " + (GROUND + 12) + " 24 minecraft:air");
		server.runCommand("fill " + (X - 24) + " " + (GROUND - 3) + " -24 " + (X + 40) + " " + (GROUND - 1) + " 24 minecraft:grass_block");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("clear @a");
		server.runCommand("gamemode survival @a");
		server.runCommand("time set 6000");
		server.runCommand("weather clear");
		server.runCommand("effect give @a minecraft:saturation 900 1 true");
		server.runCommand("effect give @a minecraft:resistance 900 4 true");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven().withFeatures(NanoFeatures.ALL));
			NanoAttachments.setEnergy(p, 100.0F);
		});
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, true);
			client.options.setCameraType(CameraType.FIRST_PERSON);
			nanotechbody.client.NanoSettings.firstSteps |= nanotechbody.client.look.FirstSteps.FINISHED;
		});
		context.waitTicks(10);

		crops(context, server);
		boat(context, server);
		trail(context, server);

		server.runCommand("kill @e[type=!player]");
		server.runCommand("clear @a");
		server.runCommand("gamerule random_tick_speed 3");
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		log("done");
	}

	// ------------------------------------------------------------------ crops

	private static void crops(final ClientGameTestContext context, final TestServerContext server) {
		server.runCommand("gamerule random_tick_speed 0"); // (nothing grows by itself while we watch)
		// a field: 5 by 5 of wheat just sown (one more square past the 3 by 3 all round), water beside it; and beside that a
		// grown wheat, a melon stem, a berry bush and an oak sapling
		final int fx = X + 2;
		server.runCommand("fill " + fx + " " + (GROUND - 1) + " 2 " + (fx + 4) + " " + (GROUND - 1) + " 6 minecraft:farmland[moisture=7]");
		server.runCommand("fill " + fx + " " + GROUND + " 2 " + (fx + 4) + " " + GROUND + " 6 minecraft:wheat[age=0]");
		server.runCommand("setblock " + (fx + 5) + " " + (GROUND - 1) + " 4 minecraft:water");
		server.runCommand("setblock " + (fx + 7) + " " + (GROUND - 1) + " 2 minecraft:farmland[moisture=7]");
		server.runCommand("setblock " + (fx + 7) + " " + GROUND + " 2 minecraft:wheat[age=7]");
		server.runCommand("setblock " + (fx + 7) + " " + (GROUND - 1) + " 4 minecraft:farmland[moisture=7]");
		server.runCommand("setblock " + (fx + 7) + " " + GROUND + " 4 minecraft:melon_stem[age=2]");
		server.runCommand("setblock " + (fx + 7) + " " + GROUND + " 6 minecraft:sweet_berry_bush[age=1]");
		server.runCommand("setblock " + (fx + 9) + " " + GROUND + " 4 minecraft:oak_sapling[stage=0]");
		server.runCommand("item replace entity @a weapon.mainhand with nanotechbody:seed_nanites 16");
		stand(context, server, fx + 2.5, GROUND, 0.0, 0.0F, 45.0F);
		final BlockPos center = new BlockPos(fx + 2, GROUND, 4);

		// 1. the middle one: a stage at once; the 3 by 3 around it waiting
		useOn(context, center);
		ActionScreenshots.snap(context, "v115-1-crops-shimmer");
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			log("crops: Seed Nanites on the middle wheat: its age " + age(level.getBlockState(center)) + " (expect 1), waiting around it "
				+ SeedGrowth.waiting() + " (expect 8), seeds left " + player(s).getMainHandItem().getCount() + " (expect 15)");
		});
		context.waitTicks(4 * 20);
		server.runOnServer(s -> log("crops: 4 s later, still waiting " + SeedGrowth.waiting() + " (expect fewer than 8, more than 0)"));
		context.waitTicks(7 * 20);
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final StringBuilder rows = new StringBuilder();
			for (int z = 2; z <= 6; z++) {
				rows.append(z == 2 ? "" : " / ");
				for (int x = fx; x <= fx + 4; x++) {
					rows.append(age(level.getBlockState(new BlockPos(x, GROUND, z))));
				}
			}
			log("crops: 11 s later, the field's ages: " + rows + " (expect 00000 / 01110 / 01110 / 01110 / 00000), still waiting " + SeedGrowth.waiting()
				+ " (expect 0)");
		});
		ActionScreenshots.snap(context, "v115-2-crops-patch");

		// 2. a grown one: seeded the way any block is
		stand(context, server, fx + 7.5, GROUND, 0.5, 0.0F, 45.0F);
		useOn(context, new BlockPos(fx + 7, GROUND, 2));
		server.runOnServer(s -> log("crops: grown wheat still " + age(s.overworld().getBlockState(new BlockPos(fx + 7, GROUND, 2))) + " (expect 7), seeded "
			+ (nanotechbody.seed.SeedData.of(s.overworld()).get(new BlockPos(fx + 7, GROUND, 2).asLong()) != null) + ", seeds " + player(s).getMainHandItem().getCount()
			+ " (expect true, 14: like any block)"));

		// 3. a stem, a berry bush, a sapling (standing next to each)
		for (BlockPos plant : List.of(new BlockPos(fx + 7, GROUND, 4), new BlockPos(fx + 7, GROUND, 6), new BlockPos(fx + 9, GROUND, 4))) {
			final String before = server.computeOnServer(s -> age(s.overworld().getBlockState(plant)));
			stand(context, server, plant.getX() + 0.5, GROUND, plant.getZ() - 1.5, 0.0F, 45.0F);
			useOn(context, plant);
			server.runOnServer(s -> log("crops: " + s.overworld().getBlockState(plant).getBlock().getName().getString() + ": " + before + " -> "
				+ age(s.overworld().getBlockState(plant))));
		}
		log("crops: (expect the melon stem 2 -> 3, the berry bush 1 -> 2, the sapling stage 0 -> stage 1)");

		// 4. without nanites in you: it still works (it's a gadget)
		stand(context, server, fx + 2.5, GROUND, 0.0, 0.0F, 45.0F);
		server.runOnServer(s -> NanoServer.setForm(player(s), NanoAttachments.get(player(s)).withAbsorbed(false)));
		server.runCommand("setblock " + center.getX() + " " + GROUND + " " + center.getZ() + " minecraft:wheat[age=0]");
		context.waitTicks(3);
		useOn(context, center);
		server.runOnServer(s -> log("crops: without nanites in you: the middle wheat " + age(s.overworld().getBlockState(center)) + " (expect 1)"));
		server.runOnServer(s -> NanoServer.setForm(player(s), NanoAttachments.get(player(s)).withAbsorbed(true)));
		context.waitTicks(11 * 20); // (the patch it started finishes)
		server.runCommand("clear @a");
		server.runCommand("gamerule random_tick_speed 3");
	}

	// ------------------------------------------------------------------ the boat

	private static void boat(final ClientGameTestContext context, final TestServerContext server) {
		// a pond with a shore
		final int px = X + 14;
		server.runCommand("fill " + px + " " + (GROUND - 3) + " -6 " + (px + 14) + " " + (GROUND - 1) + " 6 minecraft:water");
		stand(context, server, px + 2.5, GROUND - 0.6, 0.5, -90.0F, 10.0F);
		int waited = 0;
		while (waited < 80 && !server.computeOnServer(s -> NanoAttachments.get(player(s)).form() == NanoForm.BOAT)) {
			context.waitTicks(4);
			waited += 4;
		}
		server.runOnServer(s -> log("boat: in the pond: form " + NanoAttachments.get(player(s)).form() + " (expect BOAT)"));

		// 1. someone in the back (a mannequin stands in for a friend in the picture: the seat is the same for any rider)
		server.runCommand(String.format(Locale.ROOT, "summon minecraft:mannequin %.1f %d %.1f", px + 2.5, GROUND, 2.5));
		context.waitTicks(5);
		server.runOnServer(s -> {
			final ServerPlayer boat = player(s);
			final Mannequin friend = s.overworld().getEntitiesOfClass(Mannequin.class, boat.getBoundingBox().inflate(8.0)).getFirst();
			log("boat: a rider climbs in: " + friend.startRiding(boat, true, true));
		});
		context.waitTicks(10);
		server.runOnServer(s -> {
			final ServerPlayer boat = player(s);
			final Mannequin friend = s.overworld().getEntitiesOfClass(Mannequin.class, boat.getBoundingBox().inflate(8.0)).getFirst();
			final Vec3 seat = BoatRide.seat(boat);
			log(String.format(Locale.ROOT, "boat: riding %b, at %.2f %.2f %.2f from you (the seat %.2f %.2f %.2f, less how the rider sits)",
				friend.getVehicle() == boat, friend.getX() - boat.getX(), friend.getY() - boat.getY(), friend.getZ() - boat.getZ(),
				seat.x - boat.getX(), seat.y - boat.getY(), seat.z - boat.getZ()));
		});
		// what your own game shows: the friend sitting in you, at the seat (not left floating where they climbed in)
		final String seen = context.computeOnClient(client -> {
			final var riders = client.player.getPassengers();
			if (riders.isEmpty()) {
				return "nobody";
			}
			final Vec3 seat = BoatRide.seat(client.player);
			return String.format(Locale.ROOT, "%d, %.2f from the seat", riders.size(), riders.getFirst().position().distanceTo(seat));
		});
		log("boat: in your own game, riding in you: " + seen + " (expect 1, about 0.6: where the server has them)");
		// (from behind and above, so the camera stays out of the water; a teleport would tip the rider out)
		context.runOnClient(client -> {
			client.player.setXRot(35.0F);
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		});
		context.waitTicks(10);
		ActionScreenshots.snap(context, "v115-3-boat-friend");
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		// rowing on with them in it
		context.getInput().holdKey(options -> options.keyUp);
		context.waitTicks(15);
		ActionScreenshots.snap(context, "v115-4-boat-rowing");
		context.getInput().releaseKey(options -> options.keyUp);
		context.waitTicks(10);
		server.runOnServer(s -> {
			final ServerPlayer boat = player(s);
			final Mannequin friend = s.overworld().getEntitiesOfClass(Mannequin.class, boat.getBoundingBox().inflate(8.0)).getFirst();
			log(String.format(Locale.ROOT, "boat: after rowing: still riding %b, %.2f blocks from you (expect true, about 0.4)", friend.getVehicle() == boat,
				friend.position().distanceTo(boat.position())));
		});
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));

		// 2. who can climb in: a player (not crouching), only one, only into a boat (a stand-in player: the rules only)
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final ServerPlayer boat = player(s);
			final net.fabricmc.fabric.api.entity.FakePlayer friend = net.fabricmc.fabric.api.entity.FakePlayer.get(level);
			friend.setPos(boat.getX(), boat.getY(), boat.getZ() + 1.5);
			log("boat: a player could climb in while someone's in it: " + BoatRide.canBoard(friend, boat) + " (expect false)");
			level.getEntitiesOfClass(Mannequin.class, boat.getBoundingBox().inflate(8.0)).forEach(m -> m.stopRiding());
			friend.setShiftKeyDown(true);
			log("boat: a crouching player could climb in: " + BoatRide.canBoard(friend, boat) + " (expect false)");
			friend.setShiftKeyDown(false);
			log("boat: a player could climb into the empty boat: " + BoatRide.canBoard(friend, boat) + " (expect true)");
			log("boat: a player could climb into a player who isn't a boat: " + BoatRide.canBoard(boat, friend) + " (expect false)");
		});
		context.waitTicks(5);
		// 3. dive (crouch): the rider is left at the surface
		server.runOnServer(s -> s.overworld().getEntitiesOfClass(Mannequin.class, player(s).getBoundingBox().inflate(8.0)).getFirst()
			.startRiding(player(s), true, true));
		context.waitTicks(5);
		context.getInput().holdKey(options -> options.keyShift);
		context.waitTicks(8);
		context.getInput().releaseKey(options -> options.keyShift);
		context.waitTicks(3);
		server.runOnServer(s -> {
			final Mannequin friend = s.overworld().getEntitiesOfClass(Mannequin.class, player(s).getBoundingBox().inflate(8.0)).getFirst();
			log("boat: you dived: form " + NanoAttachments.get(player(s)).form() + ", the rider riding " + friend.isPassenger() + ", in the water "
				+ friend.isInWater() + " (expect not BOAT, false, true)");
		});
		// 4. a boat isn't a boat on land: the rider is set down on the shore
		stand(context, server, px + 4.5, GROUND - 0.6, 0.5, -90.0F, 10.0F);
		waited = 0;
		while (waited < 80 && !server.computeOnServer(s -> NanoAttachments.get(player(s)).form() == NanoForm.BOAT)) {
			context.waitTicks(4);
			waited += 4;
		}
		server.runOnServer(s -> log("boat: back in: " + s.overworld().getEntitiesOfClass(Mannequin.class, player(s).getBoundingBox().inflate(12.0)).getFirst()
			.startRiding(player(s), true, true)));
		context.waitTicks(5);
		// the boat comes up onto the shore (just past the pond's edge)
		stand(context, server, px - 1.5, GROUND, 0.5, 0.0F, 10.0F);
		context.waitTicks(20);
		server.runOnServer(s -> {
			final Mannequin friend = s.overworld().getEntitiesOfClass(Mannequin.class, player(s).getBoundingBox().inflate(12.0)).getFirst();
			final BlockPos at = friend.blockPosition();
			log("boat: on land: form " + NanoAttachments.get(player(s)).form() + ", the rider riding " + friend.isPassenger() + ", standing on "
				+ s.overworld().getBlockState(at.below()).getBlock().getName().getString() + ", in water " + !s.overworld().getFluidState(at).isEmpty()
				+ " (expect HUMAN, false, a solid block, false)");
		});
		server.runCommand("kill @e[type=mannequin]");
	}

	// ------------------------------------------------------------------ the ball's trail

	private static void trail(final ClientGameTestContext context, final TestServerContext server) {
		stand(context, server, X - 20.5, GROUND, -20.5, -45.0F, 10.0F);
		ActionScreenshots.setFormEverywhere(server, NanoForm.BALL);
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		context.getInput().holdKey(options -> options.keySprint);
		context.getInput().holdKey(options -> options.keyUp);
		context.waitTicks(25);
		ActionScreenshots.snap(context, "v115-5-ball-trail");
		context.getInput().releaseKey(options -> options.keyUp);
		context.getInput().releaseKey(options -> options.keySprint);
		context.runOnClient(client -> log("trail: the setting " + nanotechbody.client.NanoSettings.trail + " (expect true)"));
		context.waitTicks(20);
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		context.waitTicks(10);
	}
}
