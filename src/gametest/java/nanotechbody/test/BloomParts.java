package nanotechbody.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import nanotechbody.bloom.Bloom;
import nanotechbody.bloom.BloomKeys;
import nanotechbody.bloom.BloomMobs;
import nanotechbody.bloom.Glimmer;
import nanotechbody.bloom.Sentry;
import nanotechbody.bloom.Shard;
import nanotechbody.bloom.Shardling;
import nanotechbody.bloom.Tumbler;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.pickup.PickupFilter;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * 1.19.5's Nanite Bloom. NANOTECH_ONLY=bloom (in a normal world: NANOTECH_WORLD=normal): /locate finds the biome and a
 * Bloom Heart, with pictures of both by day, at dusk and at night, what grows there counted, and the game's own
 * structures told exactly. NANOTECH_ONLY=bloommobs (any world): a Tumbler tamed with iron nuggets gathers what you'd pick up
 * and leaves what you leave alone; a Shardling aims, fires its five shards and stands bare; a Sentry's light catches you
 * (the alarm, the glow, the Shardlings called) but not when you're invisible; a Glimmer bottled into a jar and let out
 * again; a Lattice Seedling grown; a Bloom Core turning the grass around it to Bloom Moss.
 */
final class BloomParts {
	private BloomParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -46400;
	private static final Pattern WHERE = Pattern.compile("\\[(-?\\d+), (~|-?\\d+), (-?\\d+)\\]");

	private static void log(final String part, final String text) {
		System.out.println("[nanotech-test] " + part + ": " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	/** Runs a command as the player (an operator), and what it said back. */
	private static List<String> run(final MinecraftServer server, final ServerPlayer player, final String command) {
		final List<String> said = new ArrayList<>();
		final CommandSource capture = new CommandSource() {
			@Override
			public void sendSystemMessage(final Component message) {
				said.add(message.getString());
			}

			@Override
			public boolean acceptsSuccess() {
				return true;
			}

			@Override
			public boolean acceptsFailure() {
				return true;
			}

			@Override
			public boolean shouldInformAdmins() {
				return false;
			}
		};
		server.getCommands().performPrefixedCommand(player.createCommandSourceStack().withSource(capture).withPermission(PermissionSet.ALL_PERMISSIONS),
			command);
		return said;
	}

	/** The first [x, y, z] in what a command said (y may be ~), or null. */
	private static int[] where(final List<String> said) {
		for (String line : said) {
			final Matcher m = WHERE.matcher(line);
			if (m.find()) {
				return new int[] {Integer.parseInt(m.group(1)), m.group(2).equals("~") ? Integer.MIN_VALUE : Integer.parseInt(m.group(2)),
					Integer.parseInt(m.group(3))};
			}
		}
		return null;
	}

	private static void look(final TestServerContext server, final double x, final double y, final double z, final double fx, final double fy,
		final double fz) {
		server.runCommand(String.format(Locale.ROOT, "execute anchored eyes run tp @a %.2f %.2f %.2f facing %.2f %.2f %.2f", x, y, z, fx, fy, fz));
	}

	private static int ground(final TestServerContext server, final int x, final int z) {
		return server.computeOnServer(s -> {
			final ServerLevel level = s.overworld();
			level.getChunk(x >> 4, z >> 4);
			return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
		});
	}

	/** Goes to a far place (spectator, high up), lets its chunks make and draw. */
	private static void travel(final ClientGameTestContext context, final TestServerContext server, final int x, final int z) {
		server.runCommand("gamemode spectator @a");
		server.runCommand(String.format(Locale.ROOT, "tp @a %d 180 %d", x, z));
		context.waitTicks(60);
		ActionScreenshots.connection.waitForChunksRender(12000);
		context.waitTicks(20);
	}

	// ---------------------------------------------------------------- the biome and its Heart (a normal world)

	static void bloom(final ClientGameTestContext context, final TestServerContext server) {
		if (!"normal".equals(System.getenv("NANOTECH_WORLD"))) {
			log("bloom", "skipped (it needs a normal world: NANOTECH_WORLD=normal)");
			return;
		}
		server.runCommand("gamerule advance_time false");
		server.runCommand("gamerule spawn_monsters false");
		server.runCommand("weather clear");
		server.runCommand("time set 6000");
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, false);
			client.options.fov().set(70);
		});
		final int[][] found = new int[3][];
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final long start = System.nanoTime();
			final List<String> said = run(s, p, "locate biome nanotechbody:nanite_bloom");
			log("bloom", String.format(Locale.ROOT, "/locate biome nanotechbody:nanite_bloom (%.1f s): %s", (System.nanoTime() - start) / 1e9, said));
			found[0] = where(said);
			final List<String> heart = run(s, p, "locate structure nanotechbody:bloom_heart");
			log("bloom", "/locate structure nanotechbody:bloom_heart: " + heart);
			found[1] = where(heart);
		});
		if (found[0] == null) {
			log("bloom", "FAIL: no Nanite Bloom found");
			return;
		}
		// how far the nearest Bloom is from places all over the world (how common it is)
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final List<String> distances = new ArrayList<>();
			int total = 0;
			int count = 0;
			for (int gx = -2; gx <= 2; gx++) {
				for (int gz = -2; gz <= 2; gz++) {
					final BlockPos from = new BlockPos(gx * 5000, 80, gz * 5000);
					final com.mojang.datafixers.util.Pair<BlockPos, net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome>> near =
						level.findClosestBiome3d(biome -> biome.is(BloomKeys.BIOME), from, 6400, 32, 64);
					if (near == null) {
						distances.add("none");
						continue;
					}
					final int d = (int) Math.sqrt(near.getFirst().distSqr(new BlockPos(from.getX(), near.getFirst().getY(), from.getZ())));
					distances.add(Integer.toString(d));
					total += d;
					count++;
				}
			}
			log("bloom", "the nearest Bloom from 25 places 5000 apart: " + distances + (count > 0 ? " (mean " + total / count + ")" : ""));
		});
		final int bx = found[0][0];
		final int bz = found[0][2];
		travel(context, server, bx, bz);
		// how big it is, and what grows in it
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			int columns = 0;
			int bloom = 0;
			int moss = 0;
			int lattice = 0;
			int glimleaf = 0;
			int flowers = 0;
			int grass = 0;
			int tallest = 0;
			final int r = 64;
			for (int dx = -r; dx <= r; dx += 2) {
				for (int dz = -r; dz <= r; dz += 2) {
					final int x = bx + dx;
					final int z = bz + dz;
					level.getChunk(x >> 4, z >> 4);
					final int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
					columns++;
					if (level.getBiome(new BlockPos(x, top, z)).is(BloomKeys.BIOME)) {
						bloom++;
					}
					final BlockState surface = level.getBlockState(new BlockPos(x, top - 1, z));
					if (surface.is(Bloom.BLOOM_MOSS)) {
						moss++;
					} else if (surface.is(Blocks.GRASS_BLOCK)) {
						grass++;
					}
					int run = 0;
					for (int y = top - 1; y < top + 30; y++) {
						final BlockState state = level.getBlockState(new BlockPos(x, y, z));
						if (state.is(Bloom.LATTICE)) {
							lattice++;
							run++;
							tallest = Math.max(tallest, run);
						} else {
							run = 0;
						}
						if (state.is(Bloom.GLIMLEAF)) {
							glimleaf++;
						}
						if (state.is(Bloom.CUBE_BLOOM)) {
							flowers++;
						}
					}
				}
			}
			log("bloom", String.format(Locale.ROOT, "around %d %d: %d of %d columns are Nanite Bloom; surface: %d Bloom Moss, %d grass; %d lattice"
				+ " (tallest run %d), %d glimleaf, %d cube blooms (every 2nd column)", bx, bz, bloom, columns, moss, grass, lattice, tallest, glimleaf, flowers));
			final AABB box = new AABB(bx - 96, -64, bz - 96, bx + 96, 320, bz + 96);
			log("bloom", String.format(Locale.ROOT, "mobs within 96: %d tumblers, %d glimmers, %d shardlings, %d sentries",
				level.getEntitiesOfClass(Tumbler.class, box).size(), level.getEntitiesOfClass(Glimmer.class, box).size(),
				level.getEntitiesOfClass(Shardling.class, box).size(), level.getEntitiesOfClass(Sentry.class, box).size()));
		});
		final int gy = ground(server, bx, bz);
		log("bloom", "ground at its middle: " + gy);
		shoot(context, server, "bloom-01-day-overview", 6000, bx - 34, gy + 28, bz - 34, bx, gy + 2, bz);
		shoot(context, server, "bloom-02-day-ground", 6000, bx - 14, gy + 2.2, bz, bx + 10, gy + 3, bz);
		shoot(context, server, "bloom-03-day-ground-2", 6000, bx + 14, gy + 2.2, bz + 6, bx - 10, gy + 3, bz - 4);
		shoot(context, server, "bloom-04-dusk-overview", 12600, bx - 34, gy + 28, bz - 34, bx, gy + 2, bz);
		shoot(context, server, "bloom-05-night-overview", 18000, bx - 34, gy + 28, bz - 34, bx, gy + 2, bz);
		shoot(context, server, "bloom-06-night-ground", 18000, bx - 14, gy + 2.2, bz, bx + 10, gy + 3, bz);
		shoot(context, server, "bloom-07-night-ground-2", 18000, bx + 14, gy + 2.2, bz + 6, bx - 10, gy + 3, bz - 4);
		// a lattice tree up close
		final BlockPos[] tree = new BlockPos[1];
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			double best = Double.MAX_VALUE;
			for (BlockPos pos : BlockPos.betweenClosed(bx - 40, gy - 6, bz - 40, bx + 40, gy + 20, bz + 40)) {
				if (level.getBlockState(pos).is(Bloom.GLIMLEAF)) {
					final double d = pos.distSqr(new BlockPos(bx, gy, bz));
					if (d < best) {
						best = d;
						tree[0] = pos.immutable();
					}
				}
			}
		});
		if (tree[0] != null) {
			final BlockPos t = tree[0];
			shoot(context, server, "bloom-08-day-tree", 6000, t.getX() - 9, t.getY() - 1, t.getZ() - 7, t.getX(), t.getY() - 2, t.getZ());
			shoot(context, server, "bloom-09-night-tree", 18000, t.getX() - 9, t.getY() - 1, t.getZ() - 7, t.getX(), t.getY() - 2, t.getZ());
		} else {
			log("bloom", "no glimleaf (no lattice tree) within 40 blocks");
		}
		// the Bloom Heart
		if (found[1] != null) {
			final int hx = found[1][0];
			final int hz = found[1][2];
			travel(context, server, hx, hz);
			final int hy = ground(server, hx, hz);
			server.runOnServer(s -> {
				final ServerLevel level = s.overworld();
				int cores = 0;
				int chests = 0;
				int lecterns = 0;
				int jars = 0;
				String loot = "";
				for (BlockPos pos : BlockPos.betweenClosed(hx - 14, hy - 8, hz - 14, hx + 14, hy + 14, hz + 14)) {
					final BlockState state = level.getBlockState(pos);
					if (state.is(Bloom.BLOOM_CORE)) {
						cores++;
					} else if (state.is(Blocks.CHEST)) {
						chests++;
						if (level.getBlockEntity(pos) instanceof ChestBlockEntity chest) {
							chest.unpackLootTable(player(s));
							final StringBuilder b = new StringBuilder();
							for (int i = 0; i < chest.getContainerSize(); i++) {
								if (!chest.getItem(i).isEmpty()) {
									b.append(chest.getItem(i).getCount()).append(' ').append(chest.getItem(i).getItem()).append(", ");
								}
							}
							loot = b.toString();
						}
					} else if (state.is(Blocks.LECTERN)) {
						lecterns++;
					} else if (state.is(Bloom.GLIMMER_JAR)) {
						jars++;
					}
				}
				final AABB box = new AABB(hx - 24, hy - 10, hz - 24, hx + 24, hy + 30, hz + 24);
				log("bloom", String.format(Locale.ROOT, "Bloom Heart at %d %d %d: %d core, %d chest (%s), %d lectern, %d jars; %d sentries, %d shardlings", hx, hy,
					hz, cores, chests, loot, lecterns, jars, level.getEntitiesOfClass(Sentry.class, box).size(),
					level.getEntitiesOfClass(Shardling.class, box).size()));
			});
			shoot(context, server, "bloom-10-heart-day", 6000, hx - 18, hy + 12, hz - 18, hx, hy + 1, hz);
			shoot(context, server, "bloom-11-heart-day-in", 6000, hx - 7, hy + 2.5, hz - 3, hx, hy + 2.5, hz);
			shoot(context, server, "bloom-12-heart-night", 18000, hx - 18, hy + 12, hz - 18, hx, hy + 1, hz);
			shoot(context, server, "bloom-13-heart-night-in", 18000, hx - 7, hy + 2.5, hz - 3, hx, hy + 2.5, hz);
		}
		// the game's own structures, told exactly (/locate)
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			log("bloom", "/locate structure minecraft:village_plains: " + run(s, p, "locate structure minecraft:village_plains") + " (expect x, y, z)");
			log("bloom", "/locate structure nanotechbody:nanite_camp: " + run(s, p, "locate structure nanotechbody:nanite_camp") + " (expect x, y, z)");
			log("bloom", "/locate structure minecraft:stronghold: " + run(s, p, "locate structure minecraft:stronghold")
				+ " (expect x, y, z and its end portal room)");
		});
		server.runCommand("time set 6000");
		server.runCommand("gamerule spawn_monsters true");
	}

	/** The lowest height from y up where a camera has air round it (so a picture isn't taken from inside a tree). */
	private static double free(final TestServerContext server, final double x, final double y, final double z) {
		return server.computeOnServer(s -> {
			final ServerLevel level = s.overworld();
			for (int up = 0; up < 24; up++) {
				boolean clear = true;
				for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(x - 1, y + up - 1, z - 1), BlockPos.containing(x + 1, y + up + 1, z + 1))) {
					if (!level.getBlockState(pos).isAir()) {
						clear = false;
						break;
					}
				}
				if (clear) {
					return y + up;
				}
			}
			return y + 24;
		});
	}

	/** A still from a free camera at the time of day given. */
	private static void shoot(final ClientGameTestContext context, final TestServerContext server, final String name, final int time, final double x,
		final double y0, final double z, final double fx, final double fy, final double fz) {
		final double y = free(server, x, y0, z);
		server.runCommand("time set " + time);
		server.runCommand("gamemode spectator @a");
		look(server, x, y, z, fx, fy, fz);
		context.waitTicks(30);
		ActionScreenshots.connection.waitForChunksRender(12000);
		context.waitTicks(10);
		ActionScreenshots.snap(context, name);
	}

	/**
	 * NANOTECH_ONLY=bloomlook (a normal world): the Bloom's mobs where they live, for pictures: Glimmers drifting over the
	 * moss, a Tumbler with what it gathered, a Sentry's light sweeping the ground and a Shardling near it; at dusk, at night
	 * and by day.
	 */
	static void look(final ClientGameTestContext context, final TestServerContext server) {
		if (!"normal".equals(System.getenv("NANOTECH_WORLD"))) {
			log("bloomlook", "skipped (it needs a normal world: NANOTECH_WORLD=normal)");
			return;
		}
		server.runCommand("gamerule advance_time false");
		server.runCommand("gamerule spawn_monsters false");
		server.runCommand("weather clear");
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, false);
			client.options.fov().set(70);
		});
		final int[] spot = spot(server, "bloomlook");
		if (spot == null) {
			return;
		}
		final int x = spot[0];
		final int y = spot[1];
		final int z = spot[2];
		log("bloomlook", "the spot: " + x + " " + y + " " + z);
		lookAt(context, server, x, y, z);
	}

	/** The flattest open spot near the nearest Bloom's middle, on its moss (null, said in the log, if there's none). */
	private static int[] spot(final TestServerContext server, final String part) {
		final int[] at = server.computeOnServer(s -> where(run(s, player(s), "locate biome nanotechbody:nanite_bloom")));
		if (at == null) {
			log(part, "FAIL: no Nanite Bloom found");
			return null;
		}
		final int[] spot = server.computeOnServer(s -> {
			final ServerLevel level = s.overworld();
			int[] best = null;
			int bestScore = Integer.MAX_VALUE;
			for (int dx = -40; dx <= 40; dx += 4) {
				for (int dz = -40; dz <= 40; dz += 4) {
					final int x = at[0] + dx;
					final int z = at[2] + dz;
					level.getChunk(x >> 4, z >> 4);
					final int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
					if (!level.getBlockState(new BlockPos(x, y - 1, z)).is(Bloom.BLOOM_MOSS)) {
						continue;
					}
					int rough = 0;
					int leaves = 0;
					for (int ex = -6; ex <= 6; ex += 3) {
						for (int ez = -6; ez <= 6; ez += 3) {
							rough += Math.abs(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x + ex, z + ez) - y);
							leaves += level.getHeight(Heightmap.Types.MOTION_BLOCKING, x + ex, z + ez) > y + 2 ? 1 : 0;
						}
					}
					final int score = rough * 3 + leaves * 2 + Math.abs(dx) / 8 + Math.abs(dz) / 8;
					if (score < bestScore) {
						bestScore = score;
						best = new int[] {x, y, z};
					}
				}
			}
			return best;
		});
		if (spot == null) {
			log(part, "FAIL: no open moss near " + at[0] + " " + at[2]);
		}
		return spot;
	}

	private static void lookAt(final ClientGameTestContext context, final TestServerContext server, final int x, final int y, final int z) {
		travel(context, server, x, z);
		server.runCommand("kill @e[type=!player]");
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final ServerPlayer p = player(s);
			for (int i = 0; i < 10; i++) {
				final Glimmer g = BloomMobs.GLIMMER.spawn(level, new BlockPos(x + 2 + (i % 4), y + 2 + i % 3, z - 3 + i / 4 * 2), EntitySpawnReason.SPAWN_ITEM_USE);
			}
			final Tumbler t = BloomMobs.TUMBLER.spawn(level, new BlockPos(x - 2, y, z + 2), EntitySpawnReason.COMMAND);
			t.tame(p);
			t.setOrderedToSit(false);
			level.addFreshEntity(new ItemEntity(level, x - 1.5, y + 0.2, z + 2.5, new ItemStack(Items.AMETHYST_SHARD, 3)));
			final Sentry sentry = BloomMobs.SENTRY.spawn(level, new BlockPos(x + 7, y + 4, z + 6), EntitySpawnReason.COMMAND);
			sentry.setYRot(200.0F);
			sentry.setYHeadRot(200.0F);
			sentry.yBodyRot = 200.0F;
			final Shardling sh = BloomMobs.SHARDLING.spawn(level, new BlockPos(x + 9, y + 3, z + 2), EntitySpawnReason.COMMAND);
			sh.setNoAi(true);
		});
		context.waitTicks(60);
		shoot(context, server, "look-01-dusk", 12800, x - 9, y + 3.5, z - 7, x + 3, y + 1.5, z + 2);
		shoot(context, server, "look-02-night", 18000, x - 9, y + 3.5, z - 7, x + 3, y + 1.5, z + 2);
		shoot(context, server, "look-03-night-sentry", 18000, x - 2, y + 4.0, z - 4, x + 7, y + 1.0, z + 8);
		shoot(context, server, "look-04-night-glimmers", 18000, x - 2, y + 2.6, z - 5, x + 3.5, y + 3.0, z - 1);
		shoot(context, server, "look-05-night-tumbler", 18000, x - 4.5, y + 1.6, z + 0.5, x - 1.5, y + 0.5, z + 2.5);
		shoot(context, server, "look-06-day", 6000, x - 9, y + 3.5, z - 7, x + 3, y + 1.5, z + 2);
		shoot(context, server, "look-07-day-sentry", 6000, x - 2, y + 4.0, z - 4, x + 7, y + 1.0, z + 8);
		server.runCommand("kill @e[type=!player]");
		server.runCommand("time set 6000");
	}

	/** Puts the (spectator) camera at a place, looking at a point, and lets what's there draw. */
	private static void camera(final ClientGameTestContext context, final TestServerContext server, final double x, final double y, final double z,
		final double fx, final double fy, final double fz) {
		server.runCommand("gamemode spectator @a");
		look(server, x, y, z, fx, fy, fz);
		context.waitTicks(20);
		ActionScreenshots.connection.waitForChunksRender(12000);
		context.waitTicks(5);
	}

	/**
	 * NANOTECH_ONLY=bloomportraits (a normal world): each of the Bloom's creatures up close where it lives, at night, for
	 * the preview pictures: a flock of Glimmers, a tame Tumbler with what it gathered, a Shardling taking aim, a Sentry's
	 * light on the moss, a lattice tree, and long reach digging the moss.
	 */
	static void portraits(final ClientGameTestContext context, final TestServerContext server) {
		if (!"normal".equals(System.getenv("NANOTECH_WORLD"))) {
			log("bloomportraits", "skipped (it needs a normal world: NANOTECH_WORLD=normal)");
			return;
		}
		server.runCommand("gamerule advance_time false");
		server.runCommand("gamerule spawn_monsters false");
		server.runCommand("weather clear");
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, false);
			client.options.fov().set(60);
		});
		final int[] spot = spot(server, "bloomportraits");
		if (spot == null) {
			return;
		}
		final int x = spot[0];
		final int y = spot[1];
		final int z = spot[2];
		log("bloomportraits", "the spot: " + x + " " + y + " " + z);
		travel(context, server, x, z);
		server.runCommand("kill @e[type=!player]");
		server.runCommand("time set 18000");
		// 1. a flock of Glimmers, close
		camera(context, server, x - 0.5, y + 0.1, z - 0.5, x + 1.6, y + 1.9, z + 3.2);
		server.runOnServer(s -> {
			for (int i = 0; i < 10; i++) {
				BloomMobs.GLIMMER.spawn(s.overworld(), new BlockPos(x + i % 3, y + 1 + i % 3, z + 2 + i / 3), EntitySpawnReason.SPAWN_ITEM_USE);
			}
		});
		context.waitTicks(12);
		ActionScreenshots.snap(context, "portrait-1-glimmers");
		server.runCommand("tp @e[type=nanotechbody:glimmer] ~ -100 ~");
		server.runCommand("kill @e[type=nanotechbody:glimmer]");
		// 2. a tame Tumbler, what it gathered turning in its frame
		final int[] tumbler = new int[1];
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final Tumbler t = BloomMobs.TUMBLER.spawn(level, new BlockPos(x + 2, y, z + 2), EntitySpawnReason.COMMAND);
			t.tame(player(s));
			t.setOrderedToSit(false);
			tumbler[0] = t.getId();
			level.addFreshEntity(new ItemEntity(level, x + 3.5, y + 0.2, z + 2.5, new ItemStack(Items.AMETHYST_SHARD, 2)));
		});
		context.waitTicks(100);
		server.runOnServer(s -> {
			final Entity e = s.overworld().getEntity(tumbler[0]);
			if (e instanceof Tumbler t) {
				t.setNoAi(true);
				t.teleportTo(x + 2.5, y, z + 2.5);
				log("bloomportraits", "the Tumbler shows " + t.shown().getItem() + " (expect amethyst_shard)");
			}
		});
		// (the grass between the camera and it cleared, so it isn't seen through a thicket)
		server.runCommand("fill " + (x - 1) + " " + y + " " + (z - 1) + " " + (x + 4) + " " + (y + 1) + " " + (z + 4) + " minecraft:air replace #minecraft:replaceable");
		camera(context, server, x + 1.0, y - 0.55, z + 0.9, x + 2.5, y + 0.4, z + 2.5);
		ActionScreenshots.snap(context, "portrait-2-tumbler");
		server.runCommand("tp @e[type=nanotechbody:tumbler] ~ -100 ~");
		server.runCommand("kill @e[type=nanotechbody:tumbler]");
		// 3. a Shardling taking aim (at a stand-in by the camera, as spectators aren't seen)
		final int[] ids = new int[2];
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final net.minecraft.world.entity.monster.zombie.Zombie target = net.minecraft.world.entity.EntityTypes.ZOMBIE.spawn(level,
				new BlockPos(x, y, z), EntitySpawnReason.COMMAND);
			target.setNoAi(true);
			target.setSilent(true);
			target.setInvisible(true);
			target.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 2400, 4, false, false));
			ids[0] = target.getId();
			final Shardling sh = BloomMobs.SHARDLING.spawn(level, new BlockPos(x + 5, y + 2, z + 4), EntitySpawnReason.COMMAND);
			sh.setTarget(target);
			ids[1] = sh.getId();
		});
		boolean aimed = false;
		for (int tick = 0; tick < 300 && !aimed; tick++) {
			context.waitTicks(1);
			aimed = server.computeOnServer(s -> s.overworld().getEntity(ids[1]) instanceof Shardling sh && sh.state() == Shardling.AIMING
				&& sh.stateTicks() >= Shardling.AIM - 10);
		}
		final double[] at = server.computeOnServer(s -> {
			final Entity e = s.overworld().getEntity(ids[1]);
			return e == null ? new double[] {x + 5, y + 2, z + 4} : new double[] {e.getX(), e.getY() + 0.4, e.getZ()};
		});
		log("bloomportraits", "the Shardling aimed: " + aimed + " (expect true)");
		server.runCommand("gamemode spectator @a");
		{
			// halfway along its line of aim, a step and a half to one side
			final double dx = x + 0.5 - at[0];
			final double dz = z + 0.5 - at[2];
			final double len = Math.max(0.01, Math.sqrt(dx * dx + dz * dz));
			final double cx = at[0] + dx * 0.45 - dz / len * 1.8;
			final double cz = at[2] + dz * 0.45 + dx / len * 1.8;
			look(server, cx, at[1] - 1.3, cz, at[0], at[1] - 0.1, at[2]);
		}
		context.waitTicks(2);
		ActionScreenshots.snap(context, "portrait-3-shardling-aiming");
		server.runCommand("tp @e[type=nanotechbody:shardling] ~ -100 ~");
		server.runCommand("kill @e[type=nanotechbody:shardling]");
		server.runCommand("kill @e[type=nanotechbody:shard]");
		server.runCommand("tp @e[type=zombie] ~ -100 ~");
		server.runCommand("kill @e[type=zombie]");
		// 4. a Sentry's light on the moss
		camera(context, server, x - 3.5, y + 2.5, z - 4.5, x + 2.5, y + 2.0, z + 3.0);
		server.runOnServer(s -> {
			final Sentry sentry = BloomMobs.SENTRY.spawn(s.overworld(), new BlockPos(x + 3, y + 4, z + 5), EntitySpawnReason.COMMAND);
			sentry.setYRot(200.0F);
			sentry.setYHeadRot(200.0F);
			sentry.yBodyRot = 200.0F;
		});
		context.waitTicks(30);
		ActionScreenshots.snap(context, "portrait-4-sentry");
		server.runCommand("tp @e[type=nanotechbody:sentry] ~ -100 ~");
		server.runCommand("kill @e[type=nanotechbody:sentry]");
		// 5. a lattice tree
		final BlockPos[] tree = new BlockPos[1];
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			double best = Double.MAX_VALUE;
			for (BlockPos pos : BlockPos.betweenClosed(x - 30, y - 4, z - 30, x + 30, y + 20, z + 30)) {
				if (level.getBlockState(pos).is(Bloom.LATTICE) && level.getBlockState(pos.below()).is(Bloom.BLOOM_MOSS)) {
					final double d = pos.distSqr(new BlockPos(x, y, z));
					if (d < best) {
						best = d;
						tree[0] = pos.immutable();
					}
				}
			}
		});
		if (tree[0] != null) {
			final BlockPos t = tree[0];
			log("bloomportraits", "a lattice tree at " + t.toShortString());
			shoot(context, server, "portrait-5-tree", 18000, t.getX() - 8.5, t.getY() + 1.5, t.getZ() - 7.5, t.getX() + 0.5, t.getY() + 4.0,
				t.getZ() + 0.5);
		} else {
			log("bloomportraits", "FAIL: no lattice tree near");
		}
		// 6. long reach in the Bloom: the moss 6 blocks off, outlined, then dug along a strand of cubes
		final int rz = z + 6;
		final int ry = ground(server, x, rz);
		server.runCommand("fill " + (x - 2) + " " + (ry - 1) + " " + (z + 1) + " " + (x + 2) + " " + (ry + 1) + " " + (rz - 1) + " minecraft:air replace #minecraft:replaceable");
		server.runCommand("setblock " + x + " " + ry + " " + rz + " minecraft:amethyst_block");
		server.runCommand("gamemode survival @a");
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			if (!NanoAttachments.get(p).absorbed()) {
				nanotechbody.server.NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven());
			}
			p.getInventory().clearContent();
		});
		server.runCommand("time set 6000");
		server.runCommand(String.format(Locale.ROOT, "execute anchored eyes run tp @a %.2f %d %.2f facing %.2f %.2f %.2f", x + 0.5,
			ground(server, x, z), z + 0.5, x + 0.5, ry + 0.5, rz + 0.5));
		context.waitTicks(20);
		ActionScreenshots.connection.waitForChunksRender(12000);
		context.waitTicks(10);
		ActionScreenshots.snap(context, "portrait-6-reach-outline");
		context.getInput().holdKey(options -> options.keyAttack);
		context.waitTicks(4);
		ActionScreenshots.snap(context, "portrait-7-reach-digging");
		context.waitTicks(60);
		context.getInput().releaseKey(options -> options.keyAttack);
		server.runOnServer(s -> log("bloomportraits", "the amethyst 6 blocks off, after digging at it by hand for 4 s: "
			+ s.overworld().getBlockState(new BlockPos(x, ry, rz)).getBlock().getDescriptionId()));
		server.runCommand("gamemode creative @a");
		server.runCommand("time set 6000");
		context.runOnClient(client -> client.options.fov().set(70));
	}

	// ---------------------------------------------------------------- the mobs and blocks (any world)

	private static void flat(final ClientGameTestContext context, final TestServerContext server, final int x) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %d %.2f -90 0", x + 0.5, GROUND, 0.5));
		context.waitTicks(40);
		for (int y = GROUND; y <= GROUND + 20; y += 7) {
			server.runCommand("fill " + (x - 30) + " " + y + " -30 " + (x + 30) + " " + Math.min(GROUND + 20, y + 6) + " 30 minecraft:air");
		}
		server.runCommand("fill " + (x - 30) + " " + (GROUND - 3) + " -30 " + (x + 30) + " " + (GROUND - 2) + " 30 minecraft:dirt");
		server.runCommand("fill " + (x - 30) + " " + (GROUND - 1) + " -30 " + (x + 30) + " " + (GROUND - 1) + " 30 minecraft:grass_block");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("gamemode survival @a");
		server.runCommand("time set 6000");
		server.runCommand("gamerule advance_time false");
		server.runCommand("gamerule spawn_monsters false");
		context.runOnClient(client -> ActionScreenshots.setHud(client, false));
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			p.getInventory().clearContent();
			p.setHealth(p.getMaxHealth());
			p.removeAllEffects();
		});
		context.waitTicks(20);
	}

	static void mobs(final ClientGameTestContext context, final TestServerContext server) {
		final int x = X;
		flat(context, server, x);
		tumbler(context, server, x);
		flat(context, server, x);
		shardling(context, server, x);
		flat(context, server, x);
		sentry(context, server, x);
		flat(context, server, x);
		glimmer(context, server, x);
		flat(context, server, x);
		plants(context, server, x);
		server.runCommand("kill @e[type=!player]");
		server.runCommand("gamerule advance_time true");
		server.runCommand("gamerule spawn_monsters true");
		server.runCommand("gamerule random_tick_speed 3");
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> {
			player(s).removeAllEffects();
			player(s).getInventory().clearContent();
			player(s).setAttached(NanoAttachments.PICKUP, PickupFilter.DEFAULT);
		});
	}

	private static void tumbler(final ClientGameTestContext context, final TestServerContext server, final int x) {
		final int[] id = new int[1];
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final ServerPlayer p = player(s);
			final Tumbler t = BloomMobs.TUMBLER.spawn(level, new BlockPos(x + 3, GROUND, 0), EntitySpawnReason.COMMAND);
			id[0] = t.getId();
			t.setNoAi(true);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_NUGGET, 64));
			int used = 0;
			while (!t.isTame() && used < 40) {
				t.interact(p, InteractionHand.MAIN_HAND, t.position());
				used++;
			}
			log("tumbler", "tamed with " + used + " iron nuggets: " + t.isTame() + " (expect true, about 3 on average)"
				+ "; nuggets left " + p.getMainHandItem().getCount());
			t.setNoAi(false);
			p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			// you leave dirt alone: so does it
			p.setAttached(NanoAttachments.PICKUP, PickupFilter.DEFAULT.with(Items.DIRT, PickupFilter.LEAVE));
		});
		context.waitTicks(10);
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			level.addFreshEntity(new ItemEntity(level, x + 8.5, GROUND + 0.2, 4.5, new ItemStack(Items.DIAMOND, 2)));
			level.addFreshEntity(new ItemEntity(level, x + 7.5, GROUND + 0.2, -4.5, new ItemStack(Items.COBBLESTONE, 5)));
			level.addFreshEntity(new ItemEntity(level, x + 6.5, GROUND + 0.2, 0.5, new ItemStack(Items.DIRT, 3)));
		});
		server.runCommand("gamemode spectator @a");
		look(server, x - 2.5, GROUND + 3.0, -6.5, x + 5.5, GROUND + 0.5, 0.5);
		context.waitTicks(25);
		ActionScreenshots.snap(context, "tumbler-01-tamed");
		// (till it has gathered both, or 30 s: a busy test server can fall well behind the clock)
		for (int waited = 0; waited < 600; waited += 20) {
			context.waitTicks(20);
			final int kinds = server.computeOnServer(s -> {
				final Tumbler t = (Tumbler) s.overworld().getEntity(id[0]);
				int n = 0;
				for (int i = 0; t != null && i < t.getInventory().getContainerSize(); i++) {
					n += t.getInventory().getItem(i).isEmpty() ? 0 : 1;
				}
				return n;
			});
			if (kinds >= 2 && waited >= 100) {
				break;
			}
		}
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final Tumbler t = (Tumbler) level.getEntity(id[0]);
			final StringBuilder carried = new StringBuilder();
			for (int i = 0; i < t.getInventory().getContainerSize(); i++) {
				if (!t.getInventory().getItem(i).isEmpty()) {
					carried.append(t.getInventory().getItem(i).getCount()).append(' ').append(t.getInventory().getItem(i).getItem()).append(", ");
				}
			}
			final List<ItemEntity> left = level.getEntitiesOfClass(ItemEntity.class, new AABB(x - 20, GROUND - 2, -20, x + 20, GROUND + 5, 20));
			log("tumbler", "it carries: " + carried + " (expect the diamonds and the cobblestone); still on the ground: "
				+ left.stream().map(e -> e.getItem().getCount() + " " + e.getItem().getItem()).toList() + " (expect the dirt only); shows "
				+ t.shown().getItem());
		});
		// a close look at it carrying (the item turns inside its frame)
		server.runOnServer(s -> {
			final Tumbler t = (Tumbler) s.overworld().getEntity(id[0]);
			t.setOrderedToSit(true);
			t.teleportTo(x + 4.5, GROUND, 0.5);
		});
		context.waitTicks(30);
		look(server, x + 2.2, GROUND + 1.2, -1.6, x + 4.5, GROUND + 0.45, 0.5);
		context.waitTicks(15);
		ActionScreenshots.snap(context, "tumbler-02-carrying");
		server.runCommand("time set 18000");
		context.waitTicks(15);
		ActionScreenshots.snap(context, "tumbler-03-carrying-night");
		server.runCommand("time set 6000");
		server.runCommand("gamemode survival @a");
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %d %.2f -90 0", x + 2.5, GROUND, 0.5));
		context.waitTicks(10);
		// crouch with an empty hand: what it carries, to you; then with an empty hand it stands up (it sat down above)
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final Tumbler t = (Tumbler) s.overworld().getEntity(id[0]);
			p.setShiftKeyDown(true);
			t.interact(p, InteractionHand.MAIN_HAND, t.position());
			p.setShiftKeyDown(false);
			log("tumbler", "crouch + empty hand: you have " + p.getInventory().countItem(Items.DIAMOND) + " diamonds, "
				+ p.getInventory().countItem(Items.COBBLESTONE) + " cobblestone (expect 2 and 5); it shows " + t.shown().getItem() + " (expect air)");
			t.interact(p, InteractionHand.MAIN_HAND, t.position());
			log("tumbler", "empty hand: sitting " + t.isOrderedToSit() + " (expect false: it sat for the picture, this stands it up)");
		});
		server.runOnServer(s -> player(s).setAttached(NanoAttachments.PICKUP, PickupFilter.DEFAULT));
	}

	private static void shardling(final ClientGameTestContext context, final TestServerContext server, final int x) {
		final int[] id = new int[1];
		final float[] health = new float[1];
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final ServerPlayer p = player(s);
			p.setHealth(p.getMaxHealth());
			health[0] = p.getHealth() + p.getAbsorptionAmount();
			final Shardling sh = BloomMobs.SHARDLING.spawn(level, new BlockPos(x + 9, GROUND + 2, 0), EntitySpawnReason.COMMAND);
			id[0] = sh.getId();
			sh.setTarget(p);
		});
		// watch it: aiming, the volley, bare
		final float[] lowest = {Float.MAX_VALUE};
		boolean aimed = false;
		boolean bare = false;
		int shards = 0;
		boolean shotAim = false;
		boolean shotVolley = false;
		boolean shotBare = false;
		for (int tick = 0; tick < 200; tick += 2) {
			context.waitTicks(2);
			final byte[] state = new byte[1];
			final int[] flying = new int[1];
			server.runOnServer(s -> {
				final Entity e = s.overworld().getEntity(id[0]);
				state[0] = e instanceof Shardling sh ? sh.state() : -1;
				flying[0] = s.overworld().getEntitiesOfClass(Shard.class, new AABB(x - 20, GROUND - 2, -20, x + 30, GROUND + 20, 20)).size();
				final ServerPlayer p = player(s);
				lowest[0] = Math.min(lowest[0], p.getHealth() + p.getAbsorptionAmount());
			});
			shards = Math.max(shards, flying[0]);
			if (state[0] == Shardling.AIMING) {
				aimed = true;
				if (!shotAim) {
					context.waitTicks(12);
					ActionScreenshots.snap(context, "shardling-01-aiming");
					shotAim = true;
				}
			}
			if (flying[0] > 0 && !shotVolley) {
				ActionScreenshots.snap(context, "shardling-02-volley");
				shotVolley = true;
			}
			if (state[0] == Shardling.BARE) {
				bare = true;
				if (!shotBare) {
					context.waitTicks(6);
					ActionScreenshots.snap(context, "shardling-03-bare");
					shotBare = true;
				}
			}
			if (aimed && bare && tick > 100) {
				break;
			}
		}
		final boolean a = aimed;
		final boolean b = bare;
		final int most = shards;
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			log("shardling", String.format(Locale.ROOT, "aimed %s, up to %d shards in the air (expect 5), bare after %s, you went from %.1f to %.1f health"
				+ " (lowest %.1f)", a, most, b, health[0], p.getHealth() + p.getAbsorptionAmount(), lowest[0]));
		});
		// one shard straight at you, and one at a pig, from 2 blocks off: does it hurt?
		final int[] pig = new int[1];
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final ServerPlayer p = player(s);
			p.setHealth(p.getMaxHealth());
			final net.minecraft.world.entity.animal.pig.Pig target = net.minecraft.world.entity.EntityTypes.PIG.spawn(level, new BlockPos(x + 0, GROUND, 6),
				EntitySpawnReason.COMMAND);
			target.setNoAi(true);
			pig[0] = target.getId();
			final Entity owner = s.overworld().getEntity(id[0]);
			for (Entity at : List.of((Entity) p, target)) {
				final Shard shard = new Shard(BloomMobs.SHARD, level);
				shard.setOwner(owner);
				final Vec3 aim = at.getBoundingBox().getCenter();
				shard.setPos(aim.x + 2.0, aim.y, aim.z);
				shard.shoot(-1.0, 0.0, 0.0, 1.25F, 0.0F);
				level.addFreshEntity(shard);
			}
		});
		context.waitTicks(10);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final Entity target = s.overworld().getEntity(pig[0]);
			log("shardling", String.format(Locale.ROOT, "a shard from 2 blocks: you %.1f of %.1f, a pig %.1f of %.1f (expect 3 less each); your last hurt: %s",
				p.getHealth(), p.getMaxHealth(), target instanceof net.minecraft.world.entity.LivingEntity l ? l.getHealth() : -1.0F,
				target instanceof net.minecraft.world.entity.LivingEntity l2 ? l2.getMaxHealth() : -1.0F,
				p.getLastDamageSource() == null ? "none" : p.getLastDamageSource().getMsgId()));
			if (target != null) {
				target.discard();
			}
		});
		// a close look at one (pictures in the day and at night)
		server.runCommand("kill @e[type=nanotechbody:shard]");
		server.runOnServer(s -> {
			final Entity e = s.overworld().getEntity(id[0]);
			if (e instanceof Shardling sh) {
				sh.setTarget(null);
				sh.setNoAi(true);
				sh.teleportTo(x + 5.5, GROUND + 1.6, 0.5);
			}
		});
		server.runCommand("gamemode spectator @a");
		look(server, x + 2.0, GROUND + 2.2, -1.5, x + 5.5, GROUND + 1.9, 0.5);
		context.waitTicks(20);
		ActionScreenshots.snap(context, "shardling-04-close");
		server.runCommand("time set 18000");
		context.waitTicks(15);
		ActionScreenshots.snap(context, "shardling-05-close-night");
		server.runCommand("time set 6000");
		server.runCommand("gamemode survival @a");
	}

	private static void sentry(final ClientGameTestContext context, final TestServerContext server, final int x) {
		final int[] ids = new int[2];
		// a Shardling far off (but within the 32 it calls), and the Sentry in front of you
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final ServerPlayer p = player(s);
			p.teleportTo(level, x + 0.5, GROUND, 0.5, java.util.Set.of(), -90.0F, 0.0F, true);
			final Shardling far = BloomMobs.SHARDLING.spawn(level, new BlockPos(x - 20, GROUND + 2, 12), EntitySpawnReason.COMMAND);
			far.setNoAi(true);
			ids[1] = far.getId();
			final Sentry sentry = BloomMobs.SENTRY.spawn(level, new BlockPos(x + 8, GROUND + 4, 0), EntitySpawnReason.COMMAND);
			sentry.setYRot(90.0F);
			sentry.setYHeadRot(90.0F);
			sentry.yBodyRot = 90.0F;
			ids[0] = sentry.getId();
		});
		server.runCommand("gamemode spectator @a");
		look(server, x - 3.5, GROUND + 3.5, -7.5, x + 8.5, GROUND + 3.0, 0.5);
		context.waitTicks(10);
		ActionScreenshots.snap(context, "sentry-01-day");
		server.runCommand("time set 18000");
		context.waitTicks(25);
		ActionScreenshots.snap(context, "sentry-02-night");
		context.waitTicks(15);
		ActionScreenshots.snap(context, "sentry-03-night-sweep");
		// invisible first: its light passes over you
		server.runCommand("gamemode survival @a");
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %d %.2f -90 0", x + 0.5, GROUND, 0.5));
		server.runOnServer(s -> player(s).addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 400, 0, false, false)));
		context.waitTicks(200);
		server.runOnServer(s -> {
			final Sentry sentry = (Sentry) s.overworld().getEntity(ids[0]);
			log("sentry", "invisible for 10 s in front of it: alarm " + sentry.alarmed() + ", glowing " + player(s).hasEffect(MobEffects.GLOWING)
				+ " (expect 0, false)");
			player(s).removeEffect(MobEffects.INVISIBILITY);
		});
		// then seen
		boolean caught = false;
		for (int tick = 0; tick < 400 && !caught; tick += 5) {
			context.waitTicks(5);
			final boolean[] now = new boolean[1];
			server.runOnServer(s -> {
				final Entity e = s.overworld().getEntity(ids[0]);
				now[0] = e instanceof Sentry sentry && sentry.alarmed() > 0;
			});
			caught = now[0];
		}
		final boolean c = caught;
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final Shardling far = (Shardling) s.overworld().getEntity(ids[1]);
			log("sentry", "seen: alarm " + c + ", glowing " + p.hasEffect(MobEffects.GLOWING) + ", the far Shardling's target is you "
				+ (far != null && far.getTarget() == p) + " (expect true, true, true)");
			if (far != null) {
				far.discard();
			}
		});
		server.runCommand("gamemode spectator @a");
		look(server, x - 3.5, GROUND + 3.5, -7.5, x + 8.5, GROUND + 3.0, 0.5);
		context.waitTicks(4);
		ActionScreenshots.snap(context, "sentry-04-alarm-night");
		server.runCommand("time set 6000");
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> player(s).removeAllEffects());
	}

	private static void glimmer(final ClientGameTestContext context, final TestServerContext server, final int x) {
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			for (int i = 0; i < 6; i++) {
				BloomMobs.GLIMMER.spawn(level, new BlockPos(x + 6 + (i % 3), GROUND + 2 + i % 2, -1 + i / 3 * 2), EntitySpawnReason.COMMAND);
			}
		});
		server.runCommand("time set 18000");
		server.runCommand("gamemode spectator @a");
		look(server, x + 0.5, GROUND + 2.5, 0.5, x + 7.0, GROUND + 2.5, 0.0);
		context.waitTicks(30);
		ActionScreenshots.snap(context, "glimmer-01-night");
		server.runCommand("time set 6000");
		server.runCommand("gamemode survival @a");
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %d %.2f -90 0", x + 0.5, GROUND, 0.5));
		context.waitTicks(5);
		final BlockPos jar = new BlockPos(x + 3, GROUND, 3);
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final ServerPlayer p = player(s);
			final List<Glimmer> near = level.getEntitiesOfClass(Glimmer.class, new AABB(x - 20, GROUND - 2, -20, x + 30, GROUND + 30, 20));
			final Glimmer g = near.getFirst();
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE, 2));
			g.interact(p, InteractionHand.MAIN_HAND, g.position());
			log("glimmer", "a bottle on it: you have " + p.getInventory().countItem(Bloom.GLIMMER_JAR_ITEM) + " Glimmer Jar, " + p.getInventory().countItem(
				Items.GLASS_BOTTLE) + " bottle, it's gone " + g.isRemoved() + " (expect 1, 1, true)");
			level.setBlockAndUpdate(jar, Bloom.GLIMMER_JAR.defaultBlockState());
			p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			p.getInventory().clearContent();
			final int before = level.getEntitiesOfClass(Glimmer.class, new AABB(jar).inflate(4)).size();
			level.getBlockState(jar).useWithoutItem(level, p, new BlockHitResult(Vec3.atCenterOf(jar), Direction.UP, jar, false));
			final int after = level.getEntitiesOfClass(Glimmer.class, new AABB(jar).inflate(4)).size();
			log("glimmer", "the jar used with an empty hand: the block is now " + level.getBlockState(jar).getBlock() + ", glimmers by it " + before + " -> "
				+ after + ", you got " + p.getInventory().countItem(Items.GLASS_BOTTLE) + " bottle (expect air, one more, 1)");
			// (Dec 17) a gold one keeps its color: in the jar item, in the jar set down, in the glimmer let out, in the jar it breaks into
			for (Glimmer one : level.getEntitiesOfClass(Glimmer.class, new AABB(jar).inflate(4))) {
				one.discard();
			}
			final Glimmer gold = BloomMobs.GLIMMER.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
			gold.snapTo(jar.getX() + 0.5, GROUND + 1.5, jar.getZ() + 0.5, 0.0F, 0.0F);
			gold.setVariant(Glimmer.GOLD);
			level.addFreshEntity(gold);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE, 1));
			gold.interact(p, InteractionHand.MAIN_HAND, gold.position());
			ItemStack caught = ItemStack.EMPTY;
			for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
				if (p.getInventory().getItem(i).is(Bloom.GLIMMER_JAR_ITEM)) {
					caught = p.getInventory().getItem(i);
				}
			}
			final net.minecraft.world.item.component.BlockItemStateProperties held = caught.get(net.minecraft.core.component.DataComponents.BLOCK_STATE);
			log("glimmer", "a gold one caught: its jar holds " + (held == null ? "cyan" : held.get(nanotechbody.bloom.GlimmerJarBlock.GLIMMER)) + " (expect gold)");
			level.setBlockAndUpdate(jar, held != null ? held.apply(Bloom.GLIMMER_JAR.defaultBlockState()) : Bloom.GLIMMER_JAR.defaultBlockState());
			final net.minecraft.world.level.block.state.BlockState set = level.getBlockState(jar);
			final List<ItemStack> drops = net.minecraft.world.level.block.Block.getDrops(set, level, jar, null, null, ItemStack.EMPTY);
			final net.minecraft.world.item.component.BlockItemStateProperties dropped = drops.isEmpty() ? null
				: drops.getFirst().get(net.minecraft.core.component.DataComponents.BLOCK_STATE);
			log("glimmer", "  set down: " + set.getValue(nanotechbody.bloom.GlimmerJarBlock.GLIMMER) + "; broken, it drops " + drops.size() + " jar holding "
				+ (dropped == null ? "cyan" : dropped.get(nanotechbody.bloom.GlimmerJarBlock.GLIMMER)) + " (expect gold, 1, gold)");
			p.getInventory().clearContent();
			set.useWithoutItem(level, p, new BlockHitResult(Vec3.atCenterOf(jar), Direction.UP, jar, false));
			final List<Glimmer> out = level.getEntitiesOfClass(Glimmer.class, new AABB(jar).inflate(4));
			log("glimmer", "  let out: " + out.size() + " glimmer, color " + (out.isEmpty() ? "-" : nanotechbody.bloom.GlimmerJarBlock.Color.of(out.getFirst().variant()))
				+ " (expect 1, gold); a cyan jar breaks into the plain item: "
				+ net.minecraft.world.level.block.Block.getDrops(Bloom.GLIMMER_JAR.defaultBlockState(), level, jar, null, null, ItemStack.EMPTY).getFirst().getComponentsPatch().isEmpty()
				+ " (expect true)");
			for (Glimmer one : out) {
				one.discard();
			}
			level.setBlockAndUpdate(jar, Bloom.GLIMMER_JAR.defaultBlockState());
			level.setBlockAndUpdate(jar.east(2), Blocks.OAK_FENCE.defaultBlockState());
			level.setBlockAndUpdate(jar.east(2).above(), Blocks.OAK_FENCE.defaultBlockState());
			level.setBlockAndUpdate(jar.east(2).above(2), Blocks.OAK_PLANKS.defaultBlockState());
			level.setBlockAndUpdate(jar.east(2).above(1).north(), Bloom.GLIMMER_JAR.defaultBlockState().setValue(
				net.minecraft.world.level.block.LanternBlock.HANGING, true));
		});
		server.runCommand("kill @e[type=nanotechbody:glimmer]");
		server.runCommand("gamemode spectator @a");
		look(server, jar.getX() - 1.5, GROUND + 1.4, jar.getZ() - 2.5, jar.getX() + 1.5, GROUND + 0.6, jar.getZ() + 0.0);
		context.waitTicks(15);
		ActionScreenshots.snap(context, "glimmer-02-jars-day");
		server.runCommand("time set 18000");
		context.waitTicks(15);
		ActionScreenshots.snap(context, "glimmer-03-jars-night");
		server.runCommand("time set 6000");
		server.runCommand("gamemode survival @a");
	}

	private static void plants(final ClientGameTestContext context, final TestServerContext server, final int x) {
		// a seedling grown on Bloom Moss, a Bloom Core greening the grass around it, the blocks in a row
		final BlockPos seedling = new BlockPos(x + 8, GROUND, -6);
		final BlockPos core = new BlockPos(x + 8, GROUND - 1, 8);
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			level.setBlockAndUpdate(seedling.below(), Bloom.BLOOM_MOSS.defaultBlockState());
			level.setBlockAndUpdate(seedling, Bloom.LATTICE_SEEDLING.defaultBlockState());
			int tries = 0;
			while (level.getBlockState(seedling).is(Bloom.LATTICE_SEEDLING) && tries < 40) {
				((SaplingBlock) Bloom.LATTICE_SEEDLING).performBonemeal(level, level.getRandom(), seedling, level.getBlockState(seedling), BonemealSource.INTERACTION);
				tries++;
			}
			int lattice = 0;
			int leaves = 0;
			for (BlockPos pos : BlockPos.betweenClosed(seedling.offset(-6, 0, -6), seedling.offset(6, 16, 6))) {
				final BlockState state = level.getBlockState(pos);
				lattice += state.is(Bloom.LATTICE) ? 1 : 0;
				leaves += state.is(Bloom.GLIMLEAF) ? 1 : 0;
			}
			log("plants", "a Lattice Seedling bonemealed " + tries + " times: " + lattice + " lattice, " + leaves + " glimleaf (expect a tree: both > 0)");
			level.setBlockAndUpdate(core, Bloom.BLOOM_CORE.defaultBlockState());
			// a row of the blocks
			final BlockPos row = new BlockPos(x + 3, GROUND, 4);
			level.setBlockAndUpdate(row, Bloom.LATTICE.defaultBlockState());
			level.setBlockAndUpdate(row.south(), Bloom.GLIMLEAF.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true));
			level.setBlockAndUpdate(row.south(2).below(), Bloom.BLOOM_MOSS.defaultBlockState());
			level.setBlockAndUpdate(row.south(2), Bloom.CUBE_BLOOM.defaultBlockState());
			level.setBlockAndUpdate(row.south(3), Bloom.POTTED_CUBE_BLOOM.defaultBlockState());
			level.setBlockAndUpdate(row.south(4), Bloom.POTTED_LATTICE_SEEDLING.defaultBlockState());
			level.setBlockAndUpdate(row.south(5), Bloom.GLIMMER_JAR.defaultBlockState());
		});
		server.runCommand("gamerule random_tick_speed 400");
		context.waitTicks(200);
		server.runCommand("gamerule random_tick_speed 3");
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			int moss = 0;
			int flowers = 0;
			for (BlockPos pos : BlockPos.betweenClosed(core.offset(-7, -1, -7), core.offset(7, 1, 7))) {
				moss += level.getBlockState(pos).is(Bloom.BLOOM_MOSS) ? 1 : 0;
				flowers += level.getBlockState(pos).is(Bloom.CUBE_BLOOM) ? 1 : 0;
			}
			log("plants", "a Bloom Core after 10 s of fast ticks: " + moss + " Bloom Moss, " + flowers + " cube blooms around it (expect moss > 0)");
		});
		server.runCommand("gamemode spectator @a");
		look(server, x - 2.5, GROUND + 3.5, -14.5, x + 8.5, GROUND + 3.0, -6.5);
		context.waitTicks(20);
		ActionScreenshots.snap(context, "plants-01-tree-day");
		server.runCommand("time set 18000");
		context.waitTicks(15);
		ActionScreenshots.snap(context, "plants-02-tree-night");
		server.runCommand("time set 6000");
		look(server, x - 1.5, GROUND + 2.0, 6.5, x + 3.5, GROUND + 0.5, 6.5);
		context.waitTicks(15);
		ActionScreenshots.snap(context, "plants-03-blocks-day");
		server.runCommand("time set 18000");
		context.waitTicks(15);
		ActionScreenshots.snap(context, "plants-04-blocks-night");
		server.runCommand("time set 6000");
		look(server, x + 1.5, GROUND + 6.0, 2.5, x + 8.5, GROUND - 1.0, 8.5);
		context.waitTicks(15);
		ActionScreenshots.snap(context, "plants-05-core");
		server.runCommand("gamemode survival @a");
	}
}
