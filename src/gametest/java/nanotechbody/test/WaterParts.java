package nanotechbody.test;

import java.util.List;
import java.util.Locale;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.form.SuitEnchants;
import nanotechbody.net.NanoPayloads;
import nanotechbody.server.NanoServer;
import nanotechbody.water.HeldWater;
import nanotechbody.water.SolidWaterBlock;
import nanotechbody.water.WaterBlocks;
import nanotechbody.water.WaterShape;
import nanotechbody.client.water.WaterClient;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/**
 * Gathered water (NANOTECH_ONLY=water, 1.9.0): with Riptide, the power wheel gathers rain (or the sea); held, it takes
 * the shapes and stretches; set in the rain it hangs in the air as solid water you can stand on, and when the rain stops
 * it splashes down and is gone; sea water has to rest on something; thrown, it bursts on a blaze (hurt) and puts out a
 * fire; let go, it splashes; and no real water is ever left anywhere.
 */
final class WaterParts {
	private WaterParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -33200;
	private static final double CX = X + 0.5;

	private static void log(final String text) {
		System.out.println("[nanotech-test] water: " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static List<HeldWater> held(final ServerPlayer p) {
		return p.level().getEntitiesOfClass(HeldWater.class, new AABB(p.blockPosition()).inflate(40.0), w -> true);
	}

	private static String heldText(final ServerPlayer p) {
		final List<HeldWater> all = held(p);
		if (all.isEmpty()) {
			return "none held";
		}
		final HeldWater w = all.getFirst();
		return String.format(Locale.ROOT, "%s water, %s, stretch %d, %d blocks, %.1f blocks off", w.rain() ? "rain" : "sea", w.shape(), w.stretch(),
			w.blocks().size(), w.position().distanceTo(p.getEyePosition()));
	}

	/** Solid water blocks around (and real water outside the pool, which there should never be). */
	private static int[] count(final ServerPlayer p) {
		int solid = 0;
		int rain = 0;
		int water = 0;
		for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(X - 10, GROUND, -10), new BlockPos(X + 10, GROUND + 14, 24))) {
			final var state = p.level().getBlockState(pos);
			if (state.is(WaterBlocks.SOLID_WATER)) {
				solid++;
				rain += state.getValue(SolidWaterBlock.RAIN) ? 1 : 0;
			} else if (state.is(Blocks.WATER) && !(pos.getZ() >= 16 && pos.getZ() <= 22 && Math.abs(pos.getX() - X) <= 3 && pos.getY() < GROUND + 2)) {
				water++;
			}
		}
		return new int[] {solid, rain, water};
	}

	private static void act(final ClientGameTestContext context, final int action) {
		context.runOnClient(client -> WaterClient.send(action));
		context.waitTicks(4);
	}

	private static void look(final TestServerContext server, final double y, final double z, final float yaw, final float pitch) {
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %.2f %.1f %.1f %.1f", CX, y, z, yaw, pitch));
	}

	static void water(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		look(server, GROUND, 0.5, 0.0F, 0.0F);
		context.waitTicks(40);
		server.runCommand("fill " + (X - 10) + " " + GROUND + " -10 " + (X + 10) + " " + (GROUND + 20) + " 30 minecraft:air");
		server.runCommand("fill " + (X - 10) + " " + (GROUND - 1) + " -10 " + (X + 10) + " " + (GROUND - 1) + " 30 minecraft:grass_block");
		// a little pond, 2 deep, dug into the ground in a glass lining (z 16 to 22), its top level with the ground
		server.runCommand("fill " + (X - 4) + " " + (GROUND - 3) + " 15 " + (X + 4) + " " + (GROUND - 1) + " 23 minecraft:glass");
		server.runCommand("fill " + (X - 3) + " " + (GROUND - 2) + " 16 " + (X + 3) + " " + (GROUND - 1) + " 22 minecraft:water");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("clear @a");
		server.runCommand("gamemode survival @a");
		server.runCommand("nanoworld costs on");
		server.runCommand("time set 6000");
		server.runCommand("weather rain 6000");
		server.runCommand("effect give @a minecraft:saturation 600 1 true");
		server.runCommand("effect give @a minecraft:resistance 600 4 true");
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			if (!NanoAttachments.get(p).absorbed()) {
				NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven());
			}
			NanoServer.setForm(p, NanoAttachments.get(p).withChill(0L));
			NanoAttachments.setEnergy(p, 100.0F);
			SuitEnchants.set(p, new ItemEnchantments.Mutable(ItemEnchantments.EMPTY) {{
				set(s.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.RIPTIDE), 3);
			}}.toImmutable());
		});
		context.waitTicks(60); // (the rain takes a moment to start)

		// 1. the power wheel: gather rain
		context.runOnClient(client -> nanotechbody.client.PowerWheel.open(client, client.player));
		context.waitTicks(4);
		context.runOnClient(client -> {
			if (client.gui.screen() instanceof nanotechbody.client.PowerWheel wheel) {
				log("the power wheel, in the rain, with Riptide: has Gather rain " + wheel.names().contains("Gather rain") + "; it says: "
					+ wheel.describe("Gather rain"));
				log("  picking it: " + wheel.click("Gather rain"));
			}
		});
		context.waitTicks(8);
		context.runOnClient(client -> client.gui.setScreen(null));
		server.runOnServer(s -> log("gathered: " + heldText(player(s)) + " (expect rain water, BALL, 3.5 blocks off); energy " + (int) NanoAttachments.energy(player(s))
			+ " (expect 98)"));
		context.runOnClient(client -> {
			final var hint = WaterClient.hint(client);
			log("  this game holds it: " + (WaterClient.holding(client) != null) + "; the hints: " + (hint == null ? "none" : hint.title() + " " + hint.lines().size() + " lines"));
		});
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		context.waitTicks(6);
		ActionScreenshots.snap(context, "water-held-ball");
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));

		// 2. shapes and stretches
		act(context, NanoPayloads.Action.WATER_SHAPE_FIRST + WaterShape.FLOOR.ordinal());
		server.runOnServer(s -> log("a floor: " + heldText(player(s)) + " (expect 25 blocks)"));
		act(context, NanoPayloads.Action.WATER_STRETCH);
		server.runOnServer(s -> log("  stretched: " + heldText(player(s)) + " (expect stretch 1, 28 blocks)"));
		act(context, NanoPayloads.Action.WATER_SQUASH);
		act(context, NanoPayloads.Action.WATER_SQUASH);
		server.runOnServer(s -> log("  squashed: " + heldText(player(s)) + " (expect stretch -1)"));
		act(context, NanoPayloads.Action.WATER_STRETCH);
		act(context, NanoPayloads.Action.WATER_GATHER);
		server.runOnServer(s -> log("  the water key again: " + heldText(player(s)) + " (expect the next shape, WALL)"));
		act(context, NanoPayloads.Action.WATER_SHAPE_FIRST + WaterShape.FLOOR.ordinal());
		act(context, NanoPayloads.Action.WATER_FARTHER);
		act(context, NanoPayloads.Action.WATER_FARTHER);
		context.waitTicks(10);
		server.runOnServer(s -> log("  farther: " + heldText(player(s)) + " (expect 5.5 blocks off)"));

		// 3. set in the rain: a floor of solid water hanging in the air, to stand on
		look(server, GROUND, 0.5, 0.0F, -25.0F);
		context.waitTicks(10);
		final float[] before = {0.0F};
		server.runOnServer(s -> before[0] = NanoAttachments.energy(player(s)));
		act(context, NanoPayloads.Action.WATER_SET);
		context.waitTicks(4);
		server.runOnServer(s -> {
			final int[] n = count(player(s));
			log(String.format(Locale.ROOT, "set in the rain: %s; solid water blocks %d (rain %d), real water outside the pond %d (expect none held, 25, 25, 0); "
				+ "energy %.1f -> %.1f (expect 5 less: 0.2 a block)", heldText(player(s)), n[0], n[1], n[2], before[0], NanoAttachments.energy(player(s))));
		});
		final double[] top = {GROUND};
		server.runOnServer(s -> {
			for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(X - 10, GROUND, -10), new BlockPos(X + 10, GROUND + 14, 24))) {
				if (player(s).level().getBlockState(pos).is(WaterBlocks.SOLID_WATER)) {
					top[0] = Math.max(top[0], pos.getY() + 1.0);
				}
			}
		});
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %.1f 4.5 180 20", CX, top[0] + 0.1));
		context.waitTicks(30);
		server.runOnServer(s -> log(String.format(Locale.ROOT, "standing on it: %.1f blocks over the ground, on it %s (expect %.1f, true)",
			player(s).getY() - GROUND, player(s).onGround(), top[0] - GROUND)));
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		context.waitTicks(6);
		ActionScreenshots.snap(context, "water-standing-on-rain");
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		look(server, GROUND, 0.5, 0.0F, 0.0F);

		// 4. the rain stops: it splashes down and is gone
		server.runCommand("weather clear");
		context.waitTicks(140);
		server.runOnServer(s -> {
			final int[] n = count(player(s));
			log("the rain over: solid water " + n[0] + ", real water outside the pond " + n[2] + " (expect 0, 0)");
		});

		// 5. the sea (no rain now): gathered from the pond; set in the air it's refused; against the ground it's set
		look(server, GROUND, 13.5, 0.0F, 30.0F);
		context.waitTicks(6);
		act(context, NanoPayloads.Action.WATER_GATHER);
		server.runOnServer(s -> log("looking at the pond: " + heldText(player(s)) + " (expect sea water, BALL)"));
		look(server, GROUND, 12.5, 180.0F, -40.0F);
		context.waitTicks(10);
		final float[] energyBefore = {0.0F};
		server.runOnServer(s -> energyBefore[0] = NanoAttachments.energy(player(s)));
		act(context, NanoPayloads.Action.WATER_SET);
		server.runOnServer(s -> log(String.format(Locale.ROOT, "  set up in the air, out of the rain: %s; solid water %d (expect still held, 0: it needs something to rest on);"
			+ " energy %.1f -> %.1f (expect no change: nothing set, nothing paid)", heldText(player(s)), count(player(s))[0], energyBefore[0], NanoAttachments.energy(player(s)))));
		look(server, GROUND, 12.5, 180.0F, 8.0F);
		context.waitTicks(10);
		act(context, NanoPayloads.Action.WATER_SET);
		server.runOnServer(s -> {
			final int[] n = count(player(s));
			log("  set on the ground: " + heldText(player(s)) + "; solid water " + n[0] + " (rain " + n[1] + "), real water " + n[2] + " (expect none held, 19, 0, 0)");
		});
		server.runCommand("fill " + (X - 10) + " " + GROUND + " -10 " + (X + 10) + " " + (GROUND + 14) + " 14 minecraft:air replace nanotechbody:solid_water");

		// 6. thrown at a blaze by a fire: the blaze is hurt, the fire goes out
		server.runCommand("setblock " + (X + 1) + " " + GROUND + " 6 minecraft:fire");
		server.runCommand("summon minecraft:blaze " + CX + " " + GROUND + " 6.5 {NoAI:1b}");
		// (and your pet wolf right by it: spared, the way the mace smash spares pets)
		final double[] wolfAt = new double[3];
		server.runOnServer(s -> {
			final net.minecraft.world.entity.animal.wolf.Wolf wolf = new net.minecraft.world.entity.animal.wolf.Wolf(net.minecraft.world.entity.EntityTypes.WOLF, s.overworld());
			wolf.setPos(CX - 1.2, GROUND, 6.5); // (on the other side from the fire)
			wolf.setNoAi(true);
			wolf.tame(player(s));
			wolf.addTag("waterpet");
			s.overworld().addFreshEntity(wolf);
			wolfAt[0] = wolf.getX();
			wolfAt[1] = wolf.getY();
			wolfAt[2] = wolf.getZ();
		});
		look(server, GROUND, 13.5, 0.0F, 30.0F);
		context.waitTicks(6);
		act(context, NanoPayloads.Action.WATER_GATHER);
		look(server, GROUND, 12.5, 180.0F, 8.0F);
		context.waitTicks(8);
		server.runOnServer(s -> log("aiming at the blaze: " + heldText(player(s)) + "; the fire there " + player(s).level().getBlockState(new BlockPos(X + 1, GROUND, 6)).getBlock()));
		act(context, NanoPayloads.Action.WATER_THROW);
		context.waitTicks(16);
		server.runOnServer(s -> {
			final List<LivingEntity> blazes = player(s).level().getEntitiesOfClass(LivingEntity.class, new AABB(player(s).blockPosition()).inflate(30.0),
				e -> e.getType() == net.minecraft.world.entity.EntityTypes.BLAZE);
			log("thrown: " + heldText(player(s)) + "; the blaze " + (blazes.isEmpty() ? "gone" : String.format(Locale.ROOT, "%.1f of 20 health", blazes.getFirst().getHealth()))
				+ " (expect hurt); the fire " + player(s).level().getBlockState(new BlockPos(X + 1, GROUND, 6)).getBlock() + " (expect air: put out); real water " + count(player(s))[2]
				+ " (expect 0)");
		});
		server.runOnServer(s -> {
			final List<net.minecraft.world.entity.animal.wolf.Wolf> wolves = player(s).level().getEntitiesOfClass(net.minecraft.world.entity.animal.wolf.Wolf.class,
				new AABB(player(s).blockPosition()).inflate(30.0), w -> w.entityTags().contains("waterpet"));
			log(wolves.isEmpty() ? "  your wolf: gone (expect still there)" : String.format(Locale.ROOT, "  your wolf by it: moved %.2f blocks, health %.1f of %.1f (expect 0, unhurt: spared)",
				wolves.getFirst().position().distanceTo(new net.minecraft.world.phys.Vec3(wolfAt[0], wolfAt[1], wolfAt[2])), wolves.getFirst().getHealth(), wolves.getFirst().getMaxHealth()));
		});
		server.runCommand("kill @e[type=minecraft:blaze]");
		server.runCommand("kill @e[tag=waterpet]");

		// 7. let go: it splashes down, and nothing's left
		act(context, NanoPayloads.Action.WATER_GATHER);
		act(context, NanoPayloads.Action.WATER_LET_GO);
		context.waitTicks(10);
		server.runOnServer(s -> {
			final int[] n = count(player(s));
			log("let go: " + heldText(player(s)) + "; solid water " + n[0] + ", real water " + n[2] + " (expect none held, 0, 0)");
		});

		// 8. no Riptide: nothing to gather
		server.runOnServer(s -> SuitEnchants.set(player(s), ItemEnchantments.EMPTY));
		act(context, NanoPayloads.Action.WATER_GATHER);
		server.runOnServer(s -> log("without Riptide: " + heldText(player(s)) + " (expect none held)"));
	}
}
