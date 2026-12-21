package nanotechbody.test;

import java.util.Locale;
import nanotechbody.bloom.Bloom;
import nanotechbody.bloom.BloomMobs;
import nanotechbody.bloom.Shard;
import nanotechbody.bloom.ShardArrow;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.form.NanoForm;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 1.26.0: the Bloom's creatures give more. The Shardling Crystal and what it makes (Shard Glass and its pane, Shard
 * Arrows).
 */
final class Gallery126Parts {
	private Gallery126Parts() {
	}

	private static final int X = -62000;
	private static final int GROUND = ActionScreenshots.GROUND;

	private static void log(final String part, final String text) {
		System.out.println("[nanotech-test] " + part + ": " + text);
	}

	private static ServerPlayer player(final net.minecraft.server.MinecraftServer s) {
		return s.getPlayerList().getPlayers().getFirst();
	}

	private static void tp(final TestServerContext server, final double x, final double y, final double z, final float yaw, final float pitch) {
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f %.1f %.1f", x, y, z, yaw, pitch));
	}

	/** A flat patch 33 blocks across, empty above, you in survival with nanites in you. */
	private static void setup(final ClientGameTestContext context, final TestServerContext server, final int x, final String time) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		tp(server, x + 0.5, GROUND, 0.5, 0.0F, 10.0F);
		context.waitTicks(30);
		server.runCommand("fill " + (x - 16) + " " + GROUND + " -16 " + (x + 16) + " " + (GROUND + 12) + " 16 minecraft:air");
		server.runCommand("fill " + (x - 16) + " " + (GROUND - 1) + " -16 " + (x + 16) + " " + (GROUND - 1) + " 16 minecraft:grass_block");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("effect clear @a");
		server.runCommand("clear @a");
		server.runCommand("weather clear");
		server.runCommand("gamerule advance_time false");
		server.runCommand("time set " + time);
		server.runCommand("difficulty normal");
		server.runCommand("gamemode survival @a");
		server.runCommand("effect give @a minecraft:instant_health 1 5 true");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			NanoServer.setForm(p, NanoAttachments.get(p).withForm(NanoForm.HUMAN).withAbsorbed(true).withStarterGiven()
				.withFeatures(NanoFeatures.ALL).withSuited(false).withChill(0L));
		});
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, false);
			client.options.setCameraType(CameraType.FIRST_PERSON);
		});
		context.waitTicks(10);
	}

	private static int items(final ServerLevel level, final Vec3 at, final double r, final net.minecraft.world.item.Item item) {
		int n = 0;
		for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, new AABB(at, at).inflate(r))) {
			if (e.getItem().is(item)) {
				n += e.getItem().getCount();
			}
		}
		return n;
	}

	private static Mob zombie(final ServerLevel level, final double x, final double z) {
		final Mob zombie = net.minecraft.world.entity.EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
		zombie.snapTo(x, GROUND, z, 180.0F, 0.0F);
		zombie.setNoAi(true);
		zombie.setPersistenceRequired();
		level.addFreshEntity(zombie);
		return zombie;
	}

	// ------------------------------------------------------------------------------------------------ Shard things

	/**
	 * (NANOTECH_ONLY=shards126) Shardlings leave crystals; the recipes; Shard Glass glows (light 6) and its pane joins it;
	 * a Shard Arrow into a line of zombies bursts on the first and its shards hit the ones behind; into a wall it bursts
	 * back out and leaves nothing to pick up; a dispenser shoots them.
	 */
	static void shards(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "shards126";
		final int x = X;
		setup(context, server, x, "noon");
		// what Shardlings leave: 20 killed by you
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final ServerPlayer p = player(s);
			for (int i = 0; i < 20; i++) {
				final Mob shardling = BloomMobs.SHARDLING.spawn(level, BlockPos.containing(x - 8.5, GROUND, -8.5), EntitySpawnReason.COMMAND);
				shardling.hurtServer(level, level.damageSources().playerAttack(p), 1000.0F);
			}
			log(part, "20 Shardlings killed by you left " + items(level, new Vec3(x - 8.5, GROUND, -8.5), 5.0, Bloom.SHARDLING_CRYSTAL)
				+ " crystals (expect about 10)");
			for (String r : new String[] {"shard_glass", "shard_glass_pane", "shard_arrow"}) {
				log(part, "the recipe " + r + " is there: " + s.getRecipeManager().byKey(net.minecraft.resources.ResourceKey.create(
					net.minecraft.core.registries.Registries.RECIPE, net.minecraft.resources.Identifier.fromNamespaceAndPath("nanotechbody", r))).isPresent());
			}
		});
		server.runCommand("kill @e[type=!player]");
		// glass and a pane at night
		server.runCommand("time set midnight");
		final BlockPos glass = new BlockPos(x, GROUND, 6);
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			for (int dx = -2; dx <= 2; dx++) {
				for (int dy = 0; dy < 3; dy++) {
					if (dx != 0) {
						level.setBlockAndUpdate(glass.offset(dx, dy, 0), Bloom.SHARD_GLASS.defaultBlockState());
					}
				}
			}
			// the pane last, joined to the glass on both sides as placing it by hand would
			for (int dy = 0; dy < 3; dy++) {
				final BlockPos at = glass.offset(0, dy, 0);
				level.setBlockAndUpdate(at, net.minecraft.world.level.block.Block.updateFromNeighbourShapes(Bloom.SHARD_GLASS_PANE.defaultBlockState(), level, at));
			}
		});
		context.waitTicks(10);
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final var pane = level.getBlockState(glass);
			log(part, String.format(Locale.ROOT, "Shard Glass: block light beside it %d (expect 5: it gives 6); the pane joins the glass east %s west %s (expect true true)",
				level.getBrightness(LightLayer.BLOCK, glass.offset(-3, 0, 0)), pane.getValue(net.minecraft.world.level.block.IronBarsBlock.EAST),
				pane.getValue(net.minecraft.world.level.block.IronBarsBlock.WEST)));
		});
		tp(server, x + 0.5, GROUND, 1.5, 0.0F, 5.0F);
		context.waitTicks(20);
		ActionScreenshots.snap(context, "shards126-glass-night");
		server.runCommand("time set noon");
		server.runCommand("fill " + (x - 3) + " " + GROUND + " 6 " + (x + 3) + " " + (GROUND + 3) + " 6 minecraft:air");
		// a Shard Arrow into a line of three zombies
		final Mob[] z = new Mob[3];
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			for (int i = 0; i < 3; i++) {
				z[i] = zombie(level, x + 0.5, 8.5 + i * 1.6);
			}
			final ServerPlayer p = player(s);
			final ShardArrow arrow = new ShardArrow(level, p, new ItemStack(Bloom.SHARD_ARROW), null);
			arrow.setPos(x + 0.5, GROUND + 1.2, 3.0);
			arrow.shoot(0.0, 0.0, 1.0, 2.0F, 0.0F);
			level.addFreshEntity(arrow);
		});
		context.waitTicks(3);
		server.runOnServer(s -> log(part, "shards in the air just after it hit: " + s.overworld().getEntitiesOfClass(Shard.class,
			new AABB(x - 10, GROUND - 2, 0, x + 10, GROUND + 8, 20)).size() + " (expect 5)"));
		context.waitTicks(30);
		server.runOnServer(s -> log(part, String.format(Locale.ROOT, "zombies' health after one Shard Arrow: %.1f, %.1f, %.1f (expect the first hit by the arrow, the ones behind by shards, all below 20)",
			z[0].getHealth(), z[1].getHealth(), z[2].getHealth())));
		server.runCommand("kill @e[type=!player]");
		// into a wall
		server.runCommand("fill " + (x - 3) + " " + GROUND + " 10 " + (x + 3) + " " + (GROUND + 3) + " 10 minecraft:stone");
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final ShardArrow arrow = new ShardArrow(level, player(s), new ItemStack(Bloom.SHARD_ARROW), null);
			arrow.setPos(x + 0.5, GROUND + 1.2, 4.0);
			arrow.shoot(0.0, 0.0, 1.0, 2.0F, 0.0F);
			level.addFreshEntity(arrow);
		});
		context.waitTicks(4);
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final var shards = level.getEntitiesOfClass(Shard.class, new AABB(x - 10, GROUND - 2, 0, x + 10, GROUND + 8, 20));
			final long back = shards.stream().filter(sh -> sh.getDeltaMovement().z < 0).count();
			log(part, "into a stone wall: " + shards.size() + " shards, " + back + " flying back out (expect 5, 5); arrows left: "
				+ level.getEntitiesOfClass(ShardArrow.class, new AABB(x - 10, GROUND - 2, 0, x + 10, GROUND + 8, 20)).size() + " (expect 0)");
		});
		context.waitTicks(80);
		server.runOnServer(s -> log(part, "nothing to pick up: " + items(s.overworld(), new Vec3(x + 0.5, GROUND, 9.0), 4.0, Bloom.SHARD_ARROW) + " arrows (expect 0)"));
		server.runCommand("fill " + (x - 3) + " " + GROUND + " 10 " + (x + 3) + " " + (GROUND + 3) + " 10 minecraft:air");
		// a dispenser
		final BlockPos d = new BlockPos(x + 6, GROUND, 0);
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			level.setBlockAndUpdate(d, net.minecraft.world.level.block.Blocks.DISPENSER.defaultBlockState()
				.setValue(net.minecraft.world.level.block.DispenserBlock.FACING, Direction.SOUTH));
			if (level.getBlockEntity(d) instanceof net.minecraft.world.level.block.entity.DispenserBlockEntity box) {
				box.setItem(0, new ItemStack(Bloom.SHARD_ARROW, 4));
			}
			level.setBlockAndUpdate(d.north(), net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState());
		});
		context.waitTicks(6);
		server.runOnServer(s -> log(part, "a dispenser with Shard Arrows, powered: " + s.overworld().getEntitiesOfClass(ShardArrow.class,
			new AABB(d).inflate(12.0)).size() + " Shard Arrow out (expect 1)"));
		server.runCommand("kill @e[type=!player]");
		server.runCommand("fill " + (x + 5) + " " + GROUND + " -1 " + (x + 7) + " " + (GROUND + 1) + " 1 minecraft:air");
		log(part, "done");
	}

	// ------------------------------------------------------------------------------------------------ the Cube Cache

	private static String tumblers(final java.util.List<nanotechbody.bloom.Tumbler> list, final BlockPos cache) {
		final StringBuilder out = new StringBuilder();
		for (nanotechbody.bloom.Tumbler t : list) {
			out.append(String.format(Locale.ROOT, "[home %s, %.1f blocks from the cache, carrying %d] ", t.cache() == null ? "none" : t.cache().equals(cache) ? "the cache" : "elsewhere",
				Math.sqrt(t.distanceToSqr(cache.getX() + 0.5, cache.getY(), cache.getZ() + 0.5)), t.getInventory().countItem(net.minecraft.world.item.Items.COBBLESTONE)
					+ t.getInventory().countItem(net.minecraft.world.item.Items.IRON_INGOT)));
		}
		return out.toString().trim();
	}

	private static int stored(final ServerLevel level, final BlockPos cache) {
		int n = 0;
		if (level.getBlockEntity(cache) instanceof net.minecraft.world.Container box) {
			for (int i = 0; i < box.getContainerSize(); i++) {
				n += box.getItem(i).getCount();
			}
		}
		return n;
	}

	/**
	 * (NANOTECH_ONLY=cache126) Two tamed Tumblers called home to a Cube Cache with a real crouch + right-click; you go
	 * far off and they stay; things scattered round the cache end up in it; a comparator reads it; broken, the
	 * Tumblers forget it and come back to you.
	 */
	static void cache(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "cache126";
		final int x = X + 60;
		setup(context, server, x, "noon");
		final BlockPos cache = new BlockPos(x, GROUND, 4);
		final java.util.List<nanotechbody.bloom.Tumbler> mine = new java.util.ArrayList<>();
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			level.setBlockAndUpdate(cache, Bloom.CUBE_CACHE.defaultBlockState());
			level.setBlockAndUpdate(cache.east(), net.minecraft.world.level.block.Blocks.COMPARATOR.defaultBlockState()
				.setValue(net.minecraft.world.level.block.ComparatorBlock.FACING, Direction.WEST));
			for (int i = 0; i < 2; i++) {
				final nanotechbody.bloom.Tumbler t = BloomMobs.TUMBLER.spawn(level, new BlockPos(x - 3 + i * 6, GROUND, 0), EntitySpawnReason.COMMAND);
				t.tame(player(s));
				t.setPersistenceRequired();
				mine.add(t);
			}
			player(s).setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		});
		// crouch and right-click the cache, the way a player does (facing south, to it; crouched, your eyes are lower)
		tp(server, x + 0.5, GROUND, 1.6, 0.0F, 20.0F);
		context.waitTicks(5);
		context.getInput().holdKey(options -> options.keyShift);
		context.waitTicks(4);
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(6);
		context.getInput().releaseKey(options -> options.keyShift);
		server.runOnServer(s -> log(part, "crouch + right-click on the cache: " + tumblers(mine, cache) + " (expect home the cache for both)"));
		ActionScreenshots.snap(context, "cache126-called");
		// you go 40 blocks off; things lie scattered round the cache
		tp(server, x + 0.5, GROUND, -40.5, 0.0F, 10.0F);
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final java.util.Random r = new java.util.Random(126);
			for (int i = 0; i < 12; i++) {
				final ItemEntity item = new ItemEntity(level, x + 0.5 + (r.nextDouble() - 0.5) * 30.0, GROUND + 0.5, 4.5 + (r.nextDouble() - 0.5) * 24.0,
					new ItemStack(i % 3 == 0 ? net.minecraft.world.item.Items.IRON_INGOT : net.minecraft.world.item.Items.COBBLESTONE, 4));
				item.setPickUpDelay(0);
				level.addFreshEntity(item);
			}
		});
		context.waitTicks(200);
		server.runOnServer(s -> log(part, "10 seconds later, you 40 blocks off: " + tumblers(mine, cache) + " (expect still home, near the cache, gathering)"));
		context.waitTicks(1400);
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final long lying = level.getEntitiesOfClass(ItemEntity.class, new AABB(cache).inflate(26.0)).stream().mapToLong(e -> e.getItem().getCount()).sum();
			log(part, String.format(Locale.ROOT, "80 seconds later: %d items in the cache, %d still lying about (of 48), Tumblers: %s; the comparator %s (expect most in it, lit)",
				stored(level, cache), lying, tumblers(mine, cache), level.getBlockState(cache.east()).getValue(net.minecraft.world.level.block.ComparatorBlock.POWERED)
					? "lit" : "dark"));
		});
		tp(server, x + 0.5, GROUND + 2, -3.5, 0.0F, 25.0F);
		context.waitTicks(10);
		ActionScreenshots.snap(context, "cache126-home");
		// broken: they forget it and come back to you
		server.runCommand("setblock " + cache.getX() + " " + cache.getY() + " " + cache.getZ() + " minecraft:air destroy");
		context.waitTicks(140);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			log(part, "the cache broken, 7 seconds later: " + tumblers(mine, cache) + String.format(Locale.ROOT, "; %.1f and %.1f blocks from you (expect home none, coming to you)",
				mine.get(0).distanceTo(p), mine.get(1).distanceTo(p)));
		});
		server.runCommand("kill @e[type=!player]");
		server.runCommand("fill " + (x - 2) + " " + GROUND + " 2 " + (x + 2) + " " + (GROUND + 1) + " 6 minecraft:air");
		log(part, "done");
	}

	// ------------------------------------------------------------------------------------------------ riding a Bloomback

	/** Light blocks of the Bloomback's level (12) within 6 blocks of it. */
	private static int lights(final ServerLevel level, final net.minecraft.world.entity.Entity near) {
		int n = 0;
		for (BlockPos at : BlockPos.betweenClosed(near.blockPosition().offset(-6, -3, -6), near.blockPosition().offset(6, 3, 6))) {
			final net.minecraft.world.level.block.state.BlockState state = level.getBlockState(at);
			if (state.is(net.minecraft.world.level.block.Blocks.LIGHT) && state.getValue(net.minecraft.world.level.block.LightBlock.LEVEL) == 12) {
				n++;
			}
		}
		return n;
	}

	/** The block light at the Bloomback's own light block (-1: none). */
	private static int lightAt(final ServerLevel level, final net.minecraft.world.entity.Entity near) {
		for (BlockPos at : BlockPos.betweenClosed(near.blockPosition().offset(-6, -3, -6), near.blockPosition().offset(6, 3, 6))) {
			final net.minecraft.world.level.block.state.BlockState state = level.getBlockState(at);
			if (state.is(net.minecraft.world.level.block.Blocks.LIGHT) && state.getValue(net.minecraft.world.level.block.LightBlock.LEVEL) == 12) {
				return level.getBrightness(LightLayer.BLOCK, at);
			}
		}
		return -1;
	}

	private static void look(final ClientGameTestContext context, final float yaw, final float pitch) {
		context.runOnClient(client -> {
			client.player.setYRot(yaw);
			client.player.setXRot(pitch);
			client.player.yRotO = yaw;
			client.player.xRotO = pitch;
		});
	}

	private static String where(final net.minecraft.world.entity.Entity e) {
		return String.format(Locale.ROOT, "(%.1f, %.2f, %.1f)", e.getX(), e.getY(), e.getZ());
	}

	/**
	 * (NANOTECH_ONLY=ride126) Riding a Bloomback: a saddle on with a real right-click (not on a little one), up with an
	 * empty hand; with a Cube Bloom on a Stick it goes where you look, a little faster than a walk, steps up a full block,
	 * and trots when you right-click (the stick worn 7); at night its garden lights the way (one light, moving with it,
	 * gone when you get off) and "Garden path"; a second rider sits behind, a third can't get on; a Lurker stays shut for
	 * a rider at a walk and wakes for a trot; a brush still brushes it and a Cube Bloom still regrows it (neither puts you
	 * on), shears take the saddle off, and it drops its saddle when it dies (its light gone with it).
	 */
	static void ride(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "ride126";
		final int x = X + 120;
		setup(context, server, x, "noon");
		server.runCommand("fill " + (x - 12) + " " + GROUND + " -40 " + (x + 12) + " " + (GROUND + 10) + " 16 minecraft:air");
		server.runCommand("fill " + (x - 12) + " " + (GROUND - 1) + " -40 " + (x + 12) + " " + (GROUND - 1) + " 16 minecraft:grass_block");
		server.runCommand("effect give @a minecraft:resistance 600 4 true");
		final nanotechbody.bloom.Bloomback[] ride = new nanotechbody.bloom.Bloomback[2];
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			for (int i = 0; i < 2; i++) {
				final nanotechbody.bloom.Bloomback b = BloomMobs.BLOOMBACK.create(level, EntitySpawnReason.COMMAND);
				b.snapTo(x + 0.5 + i * 4.0, GROUND, 8.5, 180.0F, 0.0F);
				b.setYHeadRot(180.0F);
				b.setYBodyRot(180.0F);
				b.setNoAi(true);
				b.setPersistenceRequired();
				if (i == 1) {
					b.setAge(-24000);
				}
				level.addFreshEntity(b);
				ride[i] = b;
			}
			player(s).setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.SADDLE, 2));
		});
		// a saddle on, with a real right-click; then the little one (it won't take one)
		tp(server, x - 1.5, GROUND, 8.5, 270.0F, 25.0F);
		context.waitTicks(10);
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(6);
		tp(server, x + 2.5, GROUND, 8.5, 90.0F, 40.0F);
		context.waitTicks(10);
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(6);
		server.runOnServer(s -> log(part, String.format(Locale.ROOT, "right-clicked with a saddle: the grown one %s, the little one %s; saddles left %d (expect saddled, not, 1)",
			ride[0].isSaddled() ? "saddled" : "not saddled", ride[1].isSaddled() ? "saddled" : "not saddled", player(s).getMainHandItem().getCount())));
		server.runOnServer(s -> ride[1].discard());
		tp(server, x + 4.5, GROUND + 1, 6.0, 135.0F, 20.0F);
		context.waitTicks(10);
		ActionScreenshots.snap(context, "ride126-saddled");
		// up, with an empty hand
		server.runOnServer(s -> player(s).setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY));
		tp(server, x - 1.5, GROUND, 8.5, 270.0F, 25.0F);
		context.waitTicks(10);
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(10);
		server.runOnServer(s -> log(part, "right-clicked with an empty hand: you " + (player(s).getVehicle() == ride[0] ? "ride it" : "don't ride it")
			+ String.format(Locale.ROOT, ", sitting %.2f above its feet (expect ride it, about 0.4)", player(s).getY() - ride[0].getY())));
		// steered with a Cube Bloom on a Stick: straight ahead (north) for 2 seconds
		server.runOnServer(s -> {
			player(s).setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Bloom.CUBE_BLOOM_ON_A_STICK));
			ride[0].setNoAi(false);
		});
		look(context, 180.0F, 15.0F);
		context.waitTicks(20);
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		final double[] at = new double[4];
		server.runOnServer(s -> {
			at[0] = ride[0].getX();
			at[1] = ride[0].getZ();
		});
		context.waitTicks(40);
		ActionScreenshots.snap(context, "ride126-riding");
		server.runOnServer(s -> {
			final double d = Math.hypot(ride[0].getX() - at[0], ride[0].getZ() - at[1]);
			log(part, String.format(Locale.ROOT, "2 seconds holding the stick, looking north: %.1f blocks (%.1f a second), %s, now at %s (expect about 5 a second, north)",
				d, d / 2.0, ride[0].getZ() < at[1] - 1.0 ? "north" : "not north", where(ride[0])));
		});
		// a step up a full block (a raised floor from z = -10 on)
		server.runCommand("fill " + (x - 12) + " " + GROUND + " -40 " + (x + 12) + " " + GROUND + " -10 minecraft:grass_block");
		context.waitTicks(60);
		server.runOnServer(s -> log(part, String.format(Locale.ROOT, "3 seconds on: at %s, %.2f above the old ground (expect on the raised floor: 1.00)",
			where(ride[0]), ride[0].getY() - GROUND)));
		// turned east (look east): it goes east
		server.runOnServer(s -> at[2] = ride[0].getX());
		look(context, 270.0F, 15.0F);
		context.waitTicks(30);
		server.runOnServer(s -> log(part, String.format(Locale.ROOT, "looking east 1.5 seconds: %.1f blocks east (expect about 7)", ride[0].getX() - at[2])));
		// a trot: right-click the stick
		look(context, 90.0F, 15.0F);
		context.waitTicks(10);
		server.runOnServer(s -> {
			at[0] = ride[0].getX();
			at[1] = ride[0].getZ();
		});
		context.waitTicks(20);
		server.runOnServer(s -> {
			final double d = Math.hypot(ride[0].getX() - at[0], ride[0].getZ() - at[1]);
			at[3] = d;
			at[0] = ride[0].getX();
			at[1] = ride[0].getZ();
		});
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(20);
		server.runOnServer(s -> {
			final double d = Math.hypot(ride[0].getX() - at[0], ride[0].getZ() - at[1]);
			log(part, String.format(Locale.ROOT, "a second at a walk: %.1f blocks; right-clicked the stick: the next second %.1f blocks, trotting %s; the stick worn %d (expect faster, yes, 7)",
				at[3], d, ride[0].trotting() ? "yes" : "no", player(s).getMainHandItem().getDamageValue()));
		});
		// night: its garden lights the way
		look(context, 180.0F, 15.0F);
		server.runCommand("time set 18000");
		context.waitTicks(20);
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			log(part, String.format(Locale.ROOT, "midnight, riding: %d light(s) round it, block light at its back %d (expect 1, 12)",
				lights(level, ride[0]), lightAt(level, ride[0])));
		});
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		context.waitTicks(30);
		ActionScreenshots.snap(context, "ride126-night");
		server.runOnServer(s -> log(part, String.format(Locale.ROOT, "1.5 seconds on: %d light(s) round it, \"Garden path\" %s (expect 1, done)",
			lights(s.overworld(), ride[0]), nanotechbody.server.Advance.done(player(s), "garden_path") ? "done" : "not done")));
		// off (crouch): its light goes
		context.getInput().holdKey(options -> options.keyShift);
		context.waitTicks(4);
		context.getInput().releaseKey(options -> options.keyShift);
		context.waitTicks(16);
		server.runOnServer(s -> log(part, String.format(Locale.ROOT, "crouched off: you %s; %d light(s) round it (expect off, 0)",
			player(s).getVehicle() == null ? "off" : "still on", lights(s.overworld(), ride[0]))));
		// two riders: you and a villager behind; a third can't get on
		final net.minecraft.world.entity.Entity[] riders = new net.minecraft.world.entity.Entity[1];
		final boolean[] got = new boolean[2];
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			ride[0].setNoAi(true);
			player(s).startRiding(ride[0], true, true);
			final net.minecraft.world.entity.npc.villager.Villager v = net.minecraft.world.entity.EntityTypes.VILLAGER.create(level, EntitySpawnReason.COMMAND);
			v.snapTo(ride[0].getX(), ride[0].getY(), ride[0].getZ() + 1.0, 0.0F, 0.0F);
			level.addFreshEntity(v);
			final boolean second = v.startRiding(ride[0]);
			final net.minecraft.world.entity.npc.villager.Villager w = net.minecraft.world.entity.EntityTypes.VILLAGER.create(level, EntitySpawnReason.COMMAND);
			w.snapTo(ride[0].getX(), ride[0].getY(), ride[0].getZ() + 1.0, 0.0F, 0.0F);
			level.addFreshEntity(w);
			final boolean third = w.startRiding(ride[0]);
			riders[0] = v;
			got[0] = second;
			got[1] = third;
		});
		context.waitTicks(2);
		server.runOnServer(s -> {
			final Vec3 facing = Vec3.directionFromRotation(0.0F, ride[0].getYRot());
			log(part, String.format(Locale.ROOT, "a villager gets on: %s; another: %s; riders %d; the villager %.2f behind you (expect yes, no, 2, about 0.65)",
				got[0] ? "yes" : "no", got[1] ? "yes" : "no", ride[0].getPassengers().size(), player(s).position().subtract(riders[0].position()).dot(facing)));
		});
		server.runCommand("time set noon");
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		context.waitTicks(20);
		ActionScreenshots.snap(context, "ride126-two");
		server.runOnServer(s -> {
			player(s).stopRiding();
			ride[0].ejectPassengers();
		});
		server.runCommand("kill @e[type=minecraft:villager]");
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		// Lurkers by the path at night: a walk past one (it stays shut), a trot past another (it wakes). On a fresh
		// Bloomback (the first may still be on its trot from the stick: one lasts 7 to 49 seconds, as a pig's), with
		// the Lurkers put 3 blocks to the side of the way it will go, where it really is.
		final nanotechbody.bloom.Lurker[] lurk = new nanotechbody.bloom.Lurker[2];
		final nanotechbody.bloom.Bloomback[] walker = new nanotechbody.bloom.Bloomback[1];
		server.runCommand("time set 18000");
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final nanotechbody.bloom.Bloomback b = BloomMobs.BLOOMBACK.create(level, EntitySpawnReason.COMMAND);
			b.snapTo(x + 0.5, GROUND + 1, -14.5, 180.0F, 0.0F);
			b.setYHeadRot(180.0F);
			b.setYBodyRot(180.0F);
			b.setPersistenceRequired();
			level.addFreshEntity(b);
			b.setItemSlot(net.minecraft.world.entity.EquipmentSlot.SADDLE, new ItemStack(net.minecraft.world.item.Items.SADDLE));
			walker[0] = b;
		});
		context.waitTicks(10);
		final double[] start = new double[3];
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			start[0] = walker[0].getX();
			start[1] = walker[0].getY();
			start[2] = walker[0].getZ();
			for (int i = 0; i < 2; i++) {
				final nanotechbody.bloom.Lurker l = BloomMobs.LURKER.create(level, EntitySpawnReason.COMMAND);
				// the first a little ahead (passed at a walk), the second well beyond it (passed at a trot)
				l.snapTo(Math.floor(start[0] + 3.0) + 0.5, start[1], Math.floor(start[2] - 6.0 - i * 16.0) + 0.5, 0.0F, 0.0F);
				l.setPersistenceRequired();
				level.addFreshEntity(l);
				l.setHidden(true);
				lurk[i] = l;
			}
			player(s).startRiding(walker[0], true, true);
		});
		context.waitTicks(5);
		look(context, 180.0F, 15.0F);
		context.waitTicks(50);
		server.runOnServer(s -> log(part, String.format(Locale.ROOT, "walked past a Lurker 3 blocks off at midnight (from %.1f to %s, trotting %s): it's %s (expect shut)",
			start[2], where(player(s)), walker[0].trotting() ? "yes" : "no", lurk[0].hidden() ? "shut" : "awake")));
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(40);
		server.runOnServer(s -> log(part, String.format(Locale.ROOT, "trotted past another (you at %s, it at %s, trotting %s): it's %s (expect awake)",
			where(player(s)), where(lurk[1]), walker[0].trotting() ? "yes" : "no", lurk[1].hidden() ? "shut" : "awake")));
		server.runOnServer(s -> {
			player(s).stopRiding();
			walker[0].discard();
			for (nanotechbody.bloom.Lurker l : lurk) {
				l.discard();
			}
		});
		server.runCommand("time set noon");
		// a brush still brushes it and a Cube Bloom regrows it (neither puts you on); shears take the saddle off
		server.runOnServer(s -> {
			ride[0].setNoAi(true);
			ride[0].snapTo(x + 0.5, GROUND + 1, -20.5, 180.0F, 0.0F);
			player(s).setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.BRUSH));
		});
		tp(server, x - 1.5, GROUND + 1, -20.5, 270.0F, 25.0F);
		context.waitTicks(10);
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(6);
		server.runOnServer(s -> log(part, String.format(Locale.ROOT, "brushed (saddled): %s, you %s, %d Glow Nanites (expect bare, on foot, 1)",
			ride[0].bare() ? "bare" : "not bare", player(s).getVehicle() == null ? "on foot" : "riding",
			items(s.overworld(), ride[0].position(), 4.0, nanotechbody.gadget.Gadgets.GLOW_NANITES))));
		tp(server, x + 3.5, GROUND + 2, -18.5, 135.0F, 25.0F);
		context.waitTicks(10);
		ActionScreenshots.snap(context, "ride126-bare");
		server.runOnServer(s -> player(s).setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Bloom.CUBE_BLOOM_ITEM)));
		tp(server, x - 1.5, GROUND + 1, -20.5, 270.0F, 25.0F);
		context.waitTicks(10);
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(6);
		server.runOnServer(s -> {
			log(part, String.format(Locale.ROOT, "a Cube Bloom (saddled, bare): %s, you %s (expect grown, on foot)", ride[0].bare() ? "still bare" : "grown",
				player(s).getVehicle() == null ? "on foot" : "riding"));
			player(s).setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.SHEARS));
		});
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(10);
		server.runOnServer(s -> log(part, String.format(Locale.ROOT, "shears: %s, %d saddle(s) on the ground (expect not saddled, 1)",
			ride[0].isSaddled() ? "still saddled" : "not saddled", items(s.overworld(), ride[0].position(), 5.0, net.minecraft.world.item.Items.SADDLE))));
		// saddled again and ridden at night, then it dies: its saddle drops, and its light goes with it
		server.runCommand("kill @e[type=minecraft:item]");
		server.runCommand("time set 18000");
		server.runOnServer(s -> {
			ride[0].setItemSlot(net.minecraft.world.entity.EquipmentSlot.SADDLE, new ItemStack(net.minecraft.world.item.Items.SADDLE));
			ride[0].setGuaranteedDrop(net.minecraft.world.entity.EquipmentSlot.SADDLE);
			player(s).startRiding(ride[0], true, true);
		});
		context.waitTicks(20);
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final int before = lights(level, ride[0]);
			final Vec3 there = ride[0].position();
			ride[0].kill(level);
			// off and away at once, so you don't pick its saddle up before it's counted
			player(s).stopRiding();
			player(s).teleportTo(there.x + 12.0, there.y, there.z);
			at[0] = before;
			at[1] = there.x;
			at[2] = there.y;
			at[3] = there.z;
		});
		context.waitTicks(30);
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final Vec3 there = new Vec3(at[1], at[2], at[3]);
			int left = 0;
			for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(there).offset(-6, -3, -6), BlockPos.containing(there).offset(6, 3, 6))) {
				if (level.getBlockState(p).is(net.minecraft.world.level.block.Blocks.LIGHT)) {
					left++;
				}
			}
			log(part, String.format(Locale.ROOT, "killed while ridden at night: lights %d before, %d after; %d saddle(s) dropped (expect 1, 0, 1)",
				(int) at[0], left, items(level, there, 5.0, net.minecraft.world.item.Items.SADDLE)));
		});
		server.runCommand("time set noon");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("fill " + (x - 12) + " " + GROUND + " -40 " + (x + 12) + " " + GROUND + " -10 minecraft:air");
		log(part, "done");
	}
}
