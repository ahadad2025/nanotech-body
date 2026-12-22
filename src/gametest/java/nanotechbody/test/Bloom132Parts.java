package nanotechbody.test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import nanotechbody.bloom.Bloom;
import nanotechbody.bloom.BloomKeys;
import nanotechbody.bloom.Lurker;
import nanotechbody.form.NanoForm;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * 1.32.0's checks of the Bloom's nights and the Hive's company (NANOTECH_ONLY=bloomnight in a normal world: NANOTECH_WORLD=normal):
 * how dark the Bloom counts as for monsters, what comes there in three minutes of night, and how many Lurkers someone
 * walking through it meets.
 */
final class Bloom132Parts {
	private Bloom132Parts() {
	}

	private static void log(final String text) {
		System.out.println("[nanotech-test] bloom132: " + text);
	}

	/** Does the Bloom's own spawner (1.32.0) run? */
	private static boolean own = true;

	private static ServerPlayer player(final net.minecraft.server.MinecraftServer server) {
		return server.getPlayerList().getPlayers().get(0);
	}

	/** The world on a tick, without its players' games (thousands of ticks in a moment); and the Bloom's own spawner, where there is one. */
	private static void tick(final ServerLevel level) {
		level.tick(() -> true);
		if (!own) {
			return;
		}
		try {
			Class.forName("nanotechbody.bloom.BloomNights").getMethod("tick", ServerLevel.class).invoke(null, level);
		} catch (ClassNotFoundException e) {
			// (before 1.32.0)
		} catch (ReflectiveOperationException e) {
			throw new RuntimeException(e);
		}
	}

	private static boolean bloom(final ServerLevel level, final BlockPos pos) {
		return level.getBiome(pos).is(BloomKeys.BIOME);
	}

	private static BlockPos ground(final ServerLevel level, final int x, final int z) {
		return new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
	}

	/** The land round here loaded, near enough for monsters to come (the player looks on from above it); how long it took goes in the log. */
	private static void go(final ClientGameTestContext context, final TestServerContext server, final int mx, final int y, final int mz) {
		WorldCache.restore(server);
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		for (String command : new String[] {"time set midnight", "weather clear", "difficulty normal", "gamerule advance_time false", "gamerule spawn_mobs true",
			"gamerule spawn_monsters true", "gamerule spawn_phantoms false", "gamerule spawn_patrols false", "gamemode spectator @a",
			String.format(Locale.ROOT, "tp @a %d %d %d 0 -90", mx, y, mz)}) {
			server.runCommand(command);
		}
		// (a game of your own takes its distances from your options, every tick; looking straight up, there's next to nothing to draw)
		context.runOnClient(client -> {
			client.options.renderDistance().set(11);
			client.options.simulationDistance().set(10);
		});
		final long start = System.nanoTime();
		int left = 1;
		while (left > 0 && System.nanoTime() - start < 400e9) {
			context.waitTicks(20);
			left = server.computeOnServer(s -> {
				int missing = 0;
				for (int cx = (mx >> 4) - 8; cx <= (mx >> 4) + 8; cx++) {
					for (int cz = (mz >> 4) - 8; cz <= (mz >> 4) + 8; cz++) {
						if (!s.overworld().hasChunk(cx, cz) || !s.overworld().isPositionEntityTicking(new BlockPos(cx << 4, 80, cz << 4))) {
							missing++;
						}
					}
				}
				return missing;
			});
		}
		log(String.format(Locale.ROOT, "the place loaded after %.0f s (%d of 289 chunks not)", (System.nanoTime() - start) / 1.0E9, left));
	}

	static void night(final ClientGameTestContext context, final TestServerContext server) {
		go(context, server, -704, 120, 737);
		// how big it is, and how dark it counts as
		final List<BlockPos> spots = new ArrayList<>();
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final int[] box = {Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE};
			int moss = 0;
			for (int x = -704 - 128; x <= -704 + 128; x += 4) {
				for (int z = 737 - 128; z <= 737 + 128; z += 4) {
					final BlockPos at = ground(level, x, z);
					if (bloom(level, at)) {
						box[0] = Math.min(box[0], x);
						box[1] = Math.max(box[1], x);
						box[2] = Math.min(box[2], z);
						box[3] = Math.max(box[3], z);
						if (level.getBlockState(at.below()).is(Bloom.BLOOM_MOSS)) {
							moss++;
						}
						spots.add(at);
					}
				}
			}
			log(String.format(Locale.ROOT, "the Bloom: x %d to %d, z %d to %d, about %d blocks of ground, %d%% of it moss", box[0], box[1], box[2], box[3],
				spots.size() * 16, spots.isEmpty() ? 0 : moss * 100 / spots.size()));
			final int[] lights = new int[16];
			double pass = 0.0;
			for (BlockPos at : spots) {
				lights[level.getBrightness(LightLayer.BLOCK, at)]++;
				int ok = 0;
				for (int i = 0; i < 200; i++) {
					ok += Monster.isDarkEnoughToSpawn(level, at, level.getRandom()) ? 1 : 0;
				}
				pass += ok / 200.0;
			}
			final StringBuilder line = new StringBuilder();
			for (int i = 0; i < 16; i++) {
				if (lights[i] > 0) {
					line.append(i).append(": ").append(Math.round(lights[i] * 100.0 / spots.size())).append("%  ");
				}
			}
			log("light from blocks on its ground: " + line);
			log(String.format(Locale.ROOT, "at midnight a spot there is dark enough %.1f%% of the tries (a meadow with no light of its own: 26.6%%)", pass * 100.0
				/ Math.max(1, spots.size())));
		});
		// (its middle: the spot of its ground nearest the middle of all of it)
		final double ax = spots.stream().mapToInt(BlockPos::getX).average().orElse(-704.0);
		final double az = spots.stream().mapToInt(BlockPos::getZ).average().orElse(737.0);
		spots.sort(java.util.Comparator.comparingDouble(p -> (p.getX() - ax) * (p.getX() - ax) + (p.getZ() - az) * (p.getZ() - az)));
		final int mx = spots.get(0).getX();
		final int mz = spots.get(0).getZ();
		for (boolean with : new boolean[] {false, true}) {
			own = with;
			log(with ? "--- with the Bloom's own spawner" : "--- the game's own spawning alone");
			stand(context, server, mx, mz);
			walk(context, server, mx, mz, spots);
		}
		server.runCommand("effect clear @a");
		server.runCommand("kill @e[type=!player]");
		log("night done");
	}

	/** Three minutes of night with someone standing in it: what comes. */
	private static void stand(final ClientGameTestContext context, final TestServerContext server, final int mx, final int mz) {
		// three minutes of night, someone standing in the middle
		server.runCommand(String.format(Locale.ROOT, "tp @a %d %d %d 0 -90", mx, server.computeOnServer(s -> ground(s.overworld(), mx, mz).getY()), mz));
		server.runCommand("gamemode creative @a");
		server.runCommand("kill @e[type=!player]");
		context.waitTicks(30);
		final Set<UUID> seen = new HashSet<>();
		final Map<String, int[]> came = new TreeMap<>();
		for (int slice = 0; slice < 36; slice++) {
			server.runOnServer(s -> {
				final ServerLevel level = s.overworld();
				for (int i = 0; i < 100; i++) {
					tick(level);
					if (i % 10 == 9) {
						for (Entity entity : level.getAllEntities()) {
							if (entity instanceof Mob mob && seen.add(mob.getUUID())) {
								final boolean up = level.canSeeSky(mob.blockPosition()) || mob.getY() >= level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
									mob.getBlockX(), mob.getBlockZ()) - 2;
								final int[] n = came.computeIfAbsent(BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getPath() + (mob instanceof Enemy ? "" : " (not a monster)"),
									k -> new int[4]);
								n[bloom(level, mob.blockPosition()) ? up ? 0 : 1 : up ? 2 : 3]++;
							}
						}
					}
				}
			});
			context.waitTick();
		}
		final StringBuilder table = new StringBuilder();
		came.forEach((type, n) -> table.append(type).append(' ').append(n[0]).append('/').append(n[1]).append('/').append(n[2]).append('/').append(n[3]).append("  "));
		log("came in 3 minutes of night (on the Bloom's ground / in caves under it / on other ground / in other caves): " + table);
		server.runOnServer(s -> {
			final Map<String, Integer> now = new TreeMap<>();
			for (Entity entity : s.overworld().getAllEntities()) {
				if (entity instanceof Enemy && bloom(s.overworld(), entity.blockPosition()) && entity.getY() >= s.overworld().getHeight(
					Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, entity.getBlockX(), entity.getBlockZ()) - 3) {
					now.merge(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getPath(), 1, Integer::sum);
				}
			}
			log("monsters on its ground at the end: " + now);
		});
	}

	/** Five minutes of night with someone walking about in it: what they meet. */
	private static void walk(final ClientGameTestContext context, final TestServerContext server, final int mx, final int mz, final List<BlockPos> spots) {
		// five minutes of walking about in it, as someone would (4.3 blocks a second), from one spot of its ground to another
		server.runCommand("kill @e[type=!player]");
		server.runCommand("gamemode survival @a");
		server.runCommand("effect give @a minecraft:resistance infinite 255 true");
		context.waitTicks(20);
		final double[] walk = {0.0, 0.0};
		final double[] me = {mx + 0.5, mz + 0.5, mx + 0.5, mz + 0.5};
		final java.util.Random random = new java.util.Random(7L);
		final int[] met = new int[4];
		final Map<UUID, Boolean> shut = new HashMap<>();
		final StringBuilder where = new StringBuilder();
		final Map<String, Integer> reached = new TreeMap<>();
		for (int slice = 0; slice < 60; slice++) {
			server.runOnServer(s -> {
				final ServerLevel level = s.overworld();
				final ServerPlayer player = player(s);
				for (int i = 0; i < 100; i++) {
					double dx = me[2] - me[0];
					double dz = me[3] - me[1];
					while (dx * dx + dz * dz < 1.0) {
						final BlockPos next = spots.get(random.nextInt(spots.size()));
						me[2] = next.getX() + 0.5;
						me[3] = next.getZ() + 0.5;
						dx = me[2] - me[0];
						dz = me[3] - me[1];
					}
					final double far = Math.sqrt(dx * dx + dz * dz);
					me[0] += dx / far * 0.216;
					me[1] += dz / far * 0.216;
					walk[0] += 0.216;
					final int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(me[0]), (int) Math.floor(me[1]));
					player.setPos(me[0], y, me[1]);
					player.setYRot((float) Math.toDegrees(Math.atan2(-dx, dz)));
					player.setXRot(0.0F);
					player.setHealth(player.getMaxHealth());
					if (bloom(level, player.blockPosition())) {
						walk[1] += 0.216;
					}
					tick(level);
					for (Lurker lurker : level.getEntitiesOfClass(Lurker.class, player.getBoundingBox().inflate(48.0))) {
						final Boolean before = shut.put(lurker.getUUID(), lurker.hidden());
						if (before == null) {
							met[1]++;
						}
						if (Boolean.TRUE.equals(before) && !lurker.hidden() && lurker.distanceTo(player) < 7.0) {
							met[0]++;
							where.append(String.format(Locale.ROOT, "%.0f ", walk[0]));
							lurker.discard();
						}
					}
					// (whatever else comes at it is out of the way: it's only counted)
					for (Mob mob : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(6.0), m -> m instanceof Enemy && !(m instanceof Lurker))) {
						reached.merge(BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getPath(), 1, Integer::sum);
						mob.discard();
					}
				}
				met[3] = level.getEntitiesOfClass(Lurker.class, player.getBoundingBox().inflate(48.0)).size();
			});
			context.waitTick();
		}
		log(String.format(Locale.ROOT, "walked %.0f blocks at night (%.0f of them in the Bloom): %d Lurkers woke for it (after %s), %d came within 48 blocks of it, %d near it at "
			+ "the end; other monsters that reached it: %s", walk[0], walk[1], met[0], where, met[1], met[3], reached));
	}

	// ---------------------------------------------------------------- the Hive

	/** Is it inside the Hive's own walls (not in a cave in the rock round it)? */
	private static boolean in(final net.minecraft.world.level.levelgen.structure.BoundingBox box, final Entity entity) {
		final BlockPos middle = nanotechbody.hive.HivePiece.middle(box);
		return Math.hypot(entity.getX() - middle.getX() - 0.5, entity.getZ() - middle.getZ() - 0.5) < 24.0 && Math.abs(entity.getY() - middle.getY() - 6.0) < 9.0;
	}

	/** What's in the Hive now, by kind (and how many of them are nanite mobs or made of nanites to begin with). */
	private static String inside(final ServerLevel level, final net.minecraft.world.level.levelgen.structure.BoundingBox box) {
		final Map<String, Integer> kinds = new TreeMap<>();
		int nanites = 0;
		int all = 0;
		for (Entity entity : level.getAllEntities()) {
			if (entity instanceof Mob mob && mob.isAlive() && in(box, mob)) {
				kinds.merge(BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getPath(), 1, Integer::sum);
				all++;
				nanites += nanotechbody.mob.NaniteMobs.is(mob) || !nanotechbody.mob.NaniteMobs.canBe(mob) ? 1 : 0;
			}
		}
		return kinds + ", " + nanites + " of " + all + " nanites";
	}

	/**
	 * (NANOTECH_ONLY=hivenight, in a normal world) The Hive's company: how dark its floors count as, what comes there in three
	 * minutes of someone standing in one of its halls, and what The Unbound calls up out of its pools as it's hurt.
	 */
	static void hive(final ClientGameTestContext context, final TestServerContext server) {
		go(context, server, -632, 32, 1416);
		final net.minecraft.world.level.levelgen.structure.BoundingBox box = server.computeOnServer(s -> nanotechbody.hive.HiveRules.hiveAt(s.overworld(),
			new BlockPos(-632, 29, 1416)).orElse(null));
		if (box == null) {
			log("no Hive there");
			return;
		}
		final BlockPos middle = nanotechbody.hive.HivePiece.middle(box);
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final int[] lights = new int[16];
			int spots = 0;
			double pass = 0.0;
			int ok = 0;
			for (int x = box.minX(); x <= box.maxX(); x++) {
				for (int z = box.minZ(); z <= box.maxZ(); z++) {
					final BlockPos at = new BlockPos(x, middle.getY(), z);
					if (!level.getBlockState(at).isAir() || !nanotechbody.hive.HiveRules.inHive(level, at)) {
						continue;
					}
					spots++;
					lights[level.getBrightness(LightLayer.BLOCK, at)]++;
					int dark = 0;
					for (int i = 0; i < 50; i++) {
						dark += Monster.isDarkEnoughToSpawn(level, at, level.getRandom()) ? 1 : 0;
					}
					pass += dark / 50.0;
					ok += net.minecraft.world.entity.SpawnPlacements.isSpawnPositionOk(net.minecraft.world.entity.EntityTypes.ZOMBIE, level, at) ? 1 : 0;
				}
			}
			final StringBuilder line = new StringBuilder();
			for (int i = 0; i < 16; i++) {
				if (lights[i] > 0) {
					line.append(i).append(": ").append(Math.round(lights[i] * 100.0 / Math.max(1, spots))).append("%  ");
				}
			}
			log("the Hive at " + middle.toShortString() + ": " + spots + " blocks of floor, a mob can stand on " + ok + ", light from blocks there: " + line);
			log(String.format(Locale.ROOT, "dark enough for a monster on %.0f%% of it (all but by its Glimmer Jars, expected)", pass * 100.0 / Math.max(1, spots)));
			log("in it as it comes: " + inside(level, box));
		});
		// the game's own spawning alone: a minute with someone in its east hall
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 90 0", middle.getX() + 20.5, middle.getY(), middle.getZ() + 0.5));
		server.runCommand("gamemode survival @a");
		server.runCommand("effect give @a minecraft:resistance infinite 255 true");
		server.runCommand("kill @e[type=!player]");
		context.waitTicks(5);
		own = false;
		for (int slice = 0; slice < 12; slice++) {
			server.runOnServer(s -> {
				for (int i = 0; i < 100; i++) {
					tick(s.overworld());
				}
			});
			context.waitTick();
		}
		own = true;
		server.runOnServer(s -> log("a minute of the game's own spawning alone: " + inside(s.overworld(), box)));
		// its guards: a minute and a half with the jars standing, killing none, then half a minute without one of the jars
		server.runCommand("kill @e[type=!player]");
		context.waitTicks(25);
		server.runOnServer(s -> nanotechbody.hive.HiveHelp.guards = 0);
		for (int half = 0; half < 3; half++) {
			context.waitTicks(600);
			final int n = half;
			server.runOnServer(s -> {
				final ServerLevel level = s.overworld();
				final StringBuilder far = new StringBuilder();
				for (Entity entity : level.getAllEntities()) {
					if (entity instanceof Mob mob && mob.isAlive() && in(box, mob)) {
						far.append(String.format(Locale.ROOT, "%.0f ", mob.distanceTo(player(s))));
					}
				}
				log(String.format(Locale.ROOT, "%d s with the jars standing: %d guards came; in it: %s; how far from you: %s", (n + 1) * 30, nanotechbody.hive.HiveHelp.guards,
					inside(level, box), far));
			});
		}
		server.runCommand("kill @e[type=!player]");
		server.runOnServer(s -> {
			s.overworld().setBlockAndUpdate(nanotechbody.hive.HivePiece.jar(box, 0), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
			nanotechbody.hive.HiveHelp.guards = 0;
		});
		context.waitTicks(600);
		server.runOnServer(s -> {
			log("30 s with a jar gone: " + nanotechbody.hive.HiveHelp.guards + " guards came (expect 0)");
			s.overworld().setBlockAndUpdate(nanotechbody.hive.HivePiece.jar(box, 0), Bloom.GLIMMER_JAR.defaultBlockState());
		});
		// The Unbound's calls
		server.runCommand("kill @e[type=!player]");
		context.waitTicks(30);
		server.runCommand("gamemode survival @a");
		server.runCommand("effect give @a minecraft:resistance infinite 255 true");
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 90 -10", middle.getX() + 4.5, middle.getY(), middle.getZ() + 4.5));
		context.waitTicks(5);
		server.runOnServer(s -> {
			if (Gallery129Parts.swarms(s.overworld(), middle).isEmpty()) {
				nanotechbody.hive.HiveRules.rise(s.overworld(), box);
			}
		});
		context.waitTicks(nanotechbody.hive.HiveSwarm.RISE + 20);
		final float[] shares = {0.74F, 0.49F, 0.24F};
		for (int call = 0; call < 3; call++) {
			final int n = call;
			server.runOnServer(s -> {
				final ServerLevel level = s.overworld();
				nanotechbody.hive.HiveHelp.called = 0;
				if (n == 1) {
					// (two of its pools frozen: only the other two can send anything)
					nanotechbody.bloom.NanitePoolBlock.freeze(level, nanotechbody.hive.HivePiece.pool(box, 0));
					nanotechbody.bloom.NanitePoolBlock.freeze(level, nanotechbody.hive.HivePiece.pool(box, 2));
				}
				if (n == 2) {
					for (int k = 0; k < 4; k++) {
						nanotechbody.bloom.NanitePoolBlock.freeze(level, nanotechbody.hive.HivePiece.pool(box, k));
					}
				}
				final List<nanotechbody.hive.HiveSwarm> swarms = Gallery129Parts.swarms(level, middle);
				for (nanotechbody.hive.HiveSwarm swarm : swarms) {
					swarm.setHealth(nanotechbody.hive.HiveSwarm.WHOLE * shares[n] / swarms.size());
				}
			});
			for (int t = 0; t < 130 && server.computeOnServer(s -> nanotechbody.hive.HiveHelp.called) == 0; t += 2) {
				context.waitTicks(2);
			}
			context.waitTicks(4);
			if (n == 0) {
				context.runOnClient(client -> ActionScreenshots.setHud(client, false));
				ActionScreenshots.snap(context, "hive132-call");
			}
			context.waitTicks(36);
			server.runOnServer(s -> {
				final ServerLevel level = s.overworld();
				final List<Mob> about = nanotechbody.hive.HiveHelp.about(level, middle);
				final StringBuilder who = new StringBuilder();
				for (Mob mob : about) {
					who.append(String.format(Locale.ROOT, "%s%s at %.1f %.1f %.1f from the middle%s; ", nanotechbody.mob.NaniteMobs.is(mob) ? "nanite " : "",
						BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getPath(), mob.getX() - middle.getX() - 0.5, mob.getY() - middle.getY(),
						mob.getZ() - middle.getZ() - 0.5, mob.getTarget() instanceof ServerPlayer ? ", after you" : ""));
				}
				final List<nanotechbody.hive.HiveSwarm> swarms = Gallery129Parts.swarms(level, middle);
				log(String.format(Locale.ROOT, "call %d (at %.0f%% health, %s): %d came (expect %s), %d about: %s its count: %s", n + 1, shares[n] * 100.0F,
					n == 0 ? "no pool frozen" : n == 1 ? "two frozen" : "all frozen", nanotechbody.hive.HiveHelp.called, n == 0 ? "3 on Normal" : n == 1 ? "2" : "0",
					about.size(), who, swarms.stream().map(w -> String.valueOf(w.calls())).toList()));
				if (n == 0 && !about.isEmpty() && !swarms.isEmpty()) {
					final nanotechbody.hive.HiveSwarm boss = swarms.get(0);
					final float before = boss.getHealth();
					final boolean hurt = boss.hurtServer(level, level.damageSources().mobAttack(about.get(0)), 10.0F);
					log(String.format(Locale.ROOT, "one of them hits it: hurt %s, %.0f health less (expect false, 0)", hurt, before - boss.getHealth()));
				}
			});
		}
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			for (nanotechbody.hive.HiveSwarm swarm : Gallery129Parts.swarms(level, middle)) {
				swarm.setHealth(1.0F);
				swarm.hurtServer(level, level.damageSources().playerAttack(player(s)), 50.0F);
			}
			log("beaten: swarms left " + Gallery129Parts.swarms(level, middle).stream().filter(w -> w.isAlive()).count() + ", of what it called left "
				+ nanotechbody.hive.HiveHelp.about(level, middle).size() + " (expect 0, 0)");
		});
		server.runCommand("effect clear @a");
		server.runCommand("kill @e[type=!player]");
		log("hive done");
	}

	// ---------------------------------------------------------------- the light of its blocks, and who placed them

	private static final int X = -72000;
	private static final int GROUND = ActionScreenshots.GROUND;

	/** How often (percent) a spot at midnight is dark enough for a monster, with this rule. */
	private static double pass(final ServerLevel level, final BlockPos at) {
		int ok = 0;
		for (int i = 0; i < 2000; i++) {
			ok += Monster.isDarkEnoughToSpawn(level, at, level.getRandom()) ? 1 : 0;
		}
		return ok / 20.0;
	}

	/**
	 * (NANOTECH_ONLY=glow132) The light of the Bloom's own blocks: one that grew there doesn't keep monsters away in the Bloom, one
	 * you placed does (as a torch does), under each of /nanoworld bloomlight's settings; outside the Bloom all of it counts, but
	 * with "never". Each block really placed, from the hand; and the block remembers it through a save, a charge and a freeze.
	 */
	static void glow(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		for (String command : new String[] {"gamemode creative @a", String.format(Locale.ROOT, "tp @a %d %d 0 0 20", X, GROUND), "time set midnight", "weather clear",
			"gamerule advance_time false", "difficulty normal", "gamerule spawn_mobs false"}) {
			server.runCommand(command);
		}
		context.waitTicks(40);
		for (int part = 0; part < 2; part++) {
			// a Bloom, then a plain meadow beside it
			final int x = X + part * 48;
			server.runCommand(String.format(Locale.ROOT, "fill %d %d -12 %d %d 12 minecraft:air", x - 12, GROUND, x + 12, GROUND + 8));
			server.runCommand(String.format(Locale.ROOT, "fill %d %d -12 %d %d 12 nanotechbody:bloom_moss", x - 12, GROUND - 1, x + 12, GROUND - 1));
			server.runCommand(String.format(Locale.ROOT, "fillbiome %d %d -12 %d %d 12 %s", x - 12, GROUND - 4, x + 12, GROUND + 20, part == 0 ? "nanotechbody:nanite_bloom"
				: "minecraft:plains"));
		}
		context.waitTicks(20);
		final net.minecraft.world.level.block.Block[] blocks = {Bloom.LATTICE, Bloom.GLIMLEAF, Bloom.CUBE_BLOOM, Bloom.BLOOMSTONE, Bloom.BLOOM_CORE, Bloom.NANITE_POOL,
			net.minecraft.world.level.block.Blocks.TORCH};
		final net.minecraft.world.item.Item[] items = {Bloom.LATTICE_ITEM, Bloom.GLIMLEAF_ITEM, Bloom.CUBE_BLOOM_ITEM, Bloom.BLOOMSTONE_ITEM, Bloom.BLOOM_CORE_ITEM,
			Bloom.NANITE_POOL_BUCKET, net.minecraft.world.item.Items.TORCH};
		for (String rule : new String[] {"placed", "always", "never"}) {
			server.runCommand("nanoworld bloomlight " + rule);
			for (int part = 0; part < 2; part++) {
				final int x = X + part * 48;
				final StringBuilder line = new StringBuilder();
				for (int b = 0; b < blocks.length; b++) {
					final int which = b;
					for (boolean byHand : new boolean[] {false, true}) {
						final BlockPos at = new BlockPos(x, GROUND, 0);
						server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 180 45", x + 0.5, GROUND, 3.5));
						context.waitTicks(2);
						server.runOnServer(s -> {
							final ServerLevel level = s.overworld();
							level.setBlockAndUpdate(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
							if (byHand) {
								final ServerPlayer p = player(s);
								p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(items[which]));
								p.gameMode.useItemOn(p, level, p.getMainHandItem(), net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(
									net.minecraft.world.phys.Vec3.atCenterOf(at.below()).add(0.0, 0.5, 0.0), net.minecraft.core.Direction.UP, at.below(), false));
							} else {
								level.setBlockAndUpdate(at, blocks[which].defaultBlockState());
							}
						});
						context.waitTicks(4);
						final double[] dark = new double[1];
						server.runOnServer(s -> {
							final ServerLevel level = s.overworld();
							dark[0] = pass(level, at.offset(2, 0, 0));
							final boolean there = level.getBlockState(at).is(blocks[which]);
							line.append(String.format(Locale.ROOT, "%s %s%s light %d: %.0f%%; ", BuiltInRegistries.BLOCK.getKey(blocks[which]).getPath(), byHand ? "placed" : "grown",
								!there ? " (NOT THERE)" : which < 6 && nanotechbody.bloom.Placed.is(level.getBlockState(at)) != byHand ? " (REMEMBERED WRONG)" : "",
								level.getBrightness(LightLayer.BLOCK, at.offset(2, 0, 0)), dark[0]));
						});
					}
				}
				log("glow, " + rule + ", in " + (part == 0 ? "the Bloom" : "a meadow") + " (27% is as dark as it gets): " + line);
			}
		}
		server.runCommand("nanoworld bloomlight placed");
		// what a placed one goes through: a charge and a freeze keep it placed
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final BlockPos a = new BlockPos(X + 4, GROUND, 4);
			level.setBlockAndUpdate(a, nanotechbody.bloom.Placed.set(Bloom.LATTICE.defaultBlockState()));
			nanotechbody.bloom.LatticeBlock.charge(level, a);
			final BlockPos b = new BlockPos(X + 6, GROUND - 1, 4);
			level.setBlockAndUpdate(b, nanotechbody.bloom.Placed.set(Bloom.NANITE_POOL.defaultBlockState()));
			nanotechbody.bloom.NanitePoolBlock.freeze(level, b);
			final net.minecraft.nbt.CompoundTag tag = (net.minecraft.nbt.CompoundTag) net.minecraft.world.level.block.state.BlockState.CODEC.encodeStart(
				net.minecraft.nbt.NbtOps.INSTANCE, level.getBlockState(a)).getOrThrow();
			final net.minecraft.nbt.CompoundTag before = tag.copy();
			for (String key : List.copyOf(before.keySet())) {
				before.getCompound(key).ifPresent(properties -> properties.remove("placed"));
			}
			final var old = net.minecraft.world.level.block.state.BlockState.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, before).getOrThrow();
			log("charged, still placed: " + nanotechbody.bloom.Placed.is(level.getBlockState(a)) + "; frozen, still placed: " + nanotechbody.bloom.Placed.is(level.getBlockState(b))
				+ "; saved as " + tag + "; one saved before 1.32.0 (" + before + ") loads as " + old + " (expect true, true, placed true, placed false)");
		});
		server.runCommand("gamerule spawn_mobs true");
		log("glow done");
	}
}
