package nanotechbody.test;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import nanotechbody.bloom.Bloom;
import nanotechbody.form.EnergyRules;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.form.NanoForm;
import nanotechbody.form.Upgrades;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import nanotechbody.bloom.BloomKeys;
import nanotechbody.hive.Hive;
import nanotechbody.hive.HiveContent;
import nanotechbody.hive.HiveCube;
import nanotechbody.hive.HivePiece;
import nanotechbody.hive.HiveRules;
import nanotechbody.hive.HiveSwarm;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** 1.29.0: the Hive and its boss. heart129: the Swarm Heart, and level IV of an upgrade. */
final class Gallery129Parts {
	private Gallery129Parts() {
	}

	private static final int X = -67000;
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

	private static void setup(final ClientGameTestContext context, final TestServerContext server, final int x) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		tp(server, x + 0.5, GROUND, 0.5, 0.0F, 10.0F);
		context.waitTicks(30);
		server.runCommand("fill " + (x - 16) + " " + GROUND + " -16 " + (x + 16) + " " + (GROUND + 14) + " 16 minecraft:air");
		server.runCommand("fill " + (x - 16) + " " + (GROUND - 1) + " -16 " + (x + 16) + " " + (GROUND - 1) + " 16 minecraft:grass_block");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("effect clear @a");
		server.runCommand("clear @a");
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			NanoServer.setForm(p, NanoAttachments.get(p).withForm(NanoForm.HUMAN).withAbsorbed(true).withStarterGiven()
				.withFeatures(NanoFeatures.ALL).withSuited(false).withChill(0L));
			p.getFoodData().setFoodLevel(20);
		});
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		context.waitTicks(10);
	}

	private static String levels(final int packed) {
		final StringBuilder out = new StringBuilder();
		for (Upgrades.Track track : Upgrades.Track.values()) {
			out.append(out.isEmpty() ? "" : " ").append(track.id).append(' ').append(Upgrades.level(packed, track));
		}
		return out.toString();
	}

	/**
	 * (NANOTECH_ONLY=heart129) The Swarm Heart: a track at III takes it to IV (Capacity IV: 200 energy), from the
	 * Upgrades page (anywhere in the inventory) or crouch + N holding it; a track at IV or below III doesn't; the packing:
	 * the old levels read the same, IV sits above them and comes off again; /nanoworld max gives IV everywhere.
	 */
	static void heart(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "heart129";
		setup(context, server, X);
		// the packing, first: an old save's levels (3, 3, 1, 2, 0) read the same, and IV comes and goes on its own
		int old = 0;
		old = Upgrades.with(old, Upgrades.Track.CAPACITY, 3);
		old = Upgrades.with(old, Upgrades.Track.REFILL, 3);
		old = Upgrades.with(old, Upgrades.Track.SCAN, 1);
		old = Upgrades.with(old, Upgrades.Track.THRUST, 2);
		final int iv = Upgrades.with(old, Upgrades.Track.CAPACITY, Upgrades.TOP);
		final int back = Upgrades.with(iv, Upgrades.Track.CAPACITY, 3);
		log(part, String.format(Locale.ROOT, "packing: old %d [%s]; Capacity to IV: [%s]; back to III: [%s], the same int %s; total %d (expect 3 3 1 2 0,"
			+ " then 4 3 1 2 0, then the old again, true, 10)", old, levels(old), levels(iv), levels(back), back == old, Upgrades.total(iv)));
		// energy costs on for this part (an earlier part may have left them off), put back as they were at the end
		final boolean wasFree = nanotechbody.form.WorldPowers.freePlay;
		server.runCommand("op @a");
		server.runCommand("nanoworld costs on");
		context.waitTicks(5);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			log(part, "costs count here: " + EnergyRules.fair(p) + " (was free play: " + wasFree + ")");
			p.setAttached(NanoAttachments.UPGRADES, Upgrades.with(Upgrades.with(0, Upgrades.Track.CAPACITY, 3), Upgrades.Track.REFILL, 3));
			p.getInventory().add(new ItemStack(Bloom.SWARM_HEART, 2));
			log(part, String.format(Locale.ROOT, "before: [%s], the energy ceiling %.0f, Swarm Hearts %d (expect 3 3 0 0 0, 175, 2)",
				levels(Upgrades.of(p)), EnergyRules.ceiling(p), p.getInventory().countItem(Bloom.SWARM_HEART)));
			nanotechbody.server.UpgradeServer.feedFromInventory(p, Upgrades.Track.CAPACITY);
			log(part, String.format(Locale.ROOT, "Capacity fed from the Upgrades page: [%s], the ceiling %.0f, hearts %d (expect 4 3 0 0 0, 200, 1)",
				levels(Upgrades.of(p)), EnergyRules.ceiling(p), p.getInventory().countItem(Bloom.SWARM_HEART)));
			nanotechbody.server.UpgradeServer.feedFromInventory(p, Upgrades.Track.CAPACITY);
			nanotechbody.server.UpgradeServer.feedFromInventory(p, Upgrades.Track.SCAN);
			log(part, String.format(Locale.ROOT, "Capacity again, and Scan (at 0, no amethyst): [%s], hearts %d (expect 4 3 0 0 0, 1: a heart only goes from III)",
				levels(Upgrades.of(p)), p.getInventory().countItem(Bloom.SWARM_HEART)));
			// crouch + N holding it: the one track at III (Refill) takes it
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Bloom.SWARM_HEART));
			p.getInventory().removeItem(Bloom.SWARM_HEART.getDefaultInstance());
			nanotechbody.server.UpgradeServer.feedHeart(p, InteractionHand.MAIN_HAND);
			log(part, String.format(Locale.ROOT, "held, crouch + N: [%s], the heart in hand %d, refill a second %.0f (expect 4 4 0 0 0, 0, 36)",
				levels(Upgrades.of(p)), p.getMainHandItem().getCount(), Upgrades.refill(Upgrades.level(p, Upgrades.Track.REFILL))));
			// food for a track at III: told about the heart, nothing eaten
			p.setAttached(NanoAttachments.UPGRADES, Upgrades.with(Upgrades.of(p), Upgrades.Track.THRUST, 3));
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BLAZE_ROD, 16));
			nanotechbody.server.UpgradeServer.feedFromHand(p, InteractionHand.MAIN_HAND, Upgrades.Track.THRUST);
			log(part, String.format(Locale.ROOT, "blaze rods for Thrust at III: [%s], rods left %d (expect Thrust still 3, 16)", levels(Upgrades.of(p)),
				p.getMainHandItem().getCount()));
			// two at III and a heart in hand: the Upgrades page picks
			p.setAttached(NanoAttachments.UPGRADES, Upgrades.with(Upgrades.of(p), Upgrades.Track.SCAN, 3));
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Bloom.SWARM_HEART));
			nanotechbody.server.UpgradeServer.feedHeart(p, InteractionHand.MAIN_HAND);
			log(part, String.format(Locale.ROOT, "held, with Scan and Thrust both at III: [%s], the heart in hand %d (expect no change, 1)",
				levels(Upgrades.of(p)), p.getMainHandItem().getCount()));
			log(part, "\"Off the charts\" " + (nanotechbody.server.Advance.done(p, "level_four") ? "done" : "not done") + " (expect done)");
		});
		// /nanoworld max: IV everywhere, on the Nanites item
		server.runCommand("nanoworld max @a");
		context.waitTicks(5);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			Integer packed = null;
			for (int slot = 0; slot < p.getInventory().getContainerSize(); slot++) {
				final ItemStack stack = p.getInventory().getItem(slot);
				if (stack.is(nanotechbody.item.NanoItems.NANITES) && stack.has(nanotechbody.item.NanoItems.UPGRADES)) {
					packed = stack.get(nanotechbody.item.NanoItems.UPGRADES);
				}
			}
			log(part, "/nanoworld max: the Nanites item's upgrades [" + (packed == null ? "none" : levels(packed)) + "] (expect 4 4 4 4 4)");
		});
		server.runCommand("clear @a");
		if (wasFree) {
			server.runCommand("nanoworld costs off");
		}
		log(part, "done");
	}

	// ---------------------------------------------------------------- the Hive itself

	/** The Hive's piece's box in this chunk's start, if it has one. */
	static BoundingBox hiveIn(final ServerLevel level, final ChunkPos chunk) {
		final var structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValueOrThrow(Hive.KEY);
		final StructureStart start = level.getChunk(chunk.x(), chunk.z(), net.minecraft.world.level.chunk.status.ChunkStatus.STRUCTURE_STARTS)
			.getStartForStructure(structure);
		if (start == null) {
			return null;
		}
		for (var piece : start.getPieces()) {
			if (piece instanceof HivePiece) {
				return piece.getBoundingBox();
			}
		}
		return null;
	}

	/** The nearest Hive to the player (its piece's box), found the way /locate finds one. */
	static BoundingBox nearestHive(final TestServerContext server, final String part) {
		final BoundingBox[] box = new BoundingBox[1];
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final var holder = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(Hive.KEY);
			final long from = System.nanoTime();
			final var found = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(holder), player(s).blockPosition(), 160,
				false);
			log(part, "the nearest Hive: " + (found == null ? "none within 160 chunks" : found.getFirst().toShortString() + ", "
				+ Math.round(Math.sqrt(found.getFirst().distSqr(player(s).blockPosition().atY(0)))) + " blocks away") + " (search "
				+ (System.nanoTime() - from) / 1000000L + " ms)");
			if (found != null) {
				box[0] = hiveIn(level, ChunkPos.containing(found.getFirst()));
			}
		});
		return box[0];
	}

	private static int count(final ServerLevel level, final BoundingBox box, final Block block) {
		int n = 0;
		for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
			if (level.getBlockState(p).is(block)) {
				n++;
			}
		}
		return n;
	}

	/**
	 * (NANOTECH_WORLD=normal NANOTECH_ONLY=hive129) The nearest real Hive: where it is and how deep, what it's built of
	 * (the arena's 36 pool blocks, four jars on their pedestals, the vault, two chests, its guards), the biome round it;
	 * pictures (as a spectator, so nothing rises): the arena from its north-east doorway, the dome, the vault room, a hall,
	 * a tunnel out.
	 */
	static void hive(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "hive129";
		server.runCommand("gamemode spectator @a");
		server.runCommand("gamerule advance_time false");
		server.runCommand("time set noon");
		BoundingBox box = nearestHive(server, part);
		if (box == null) {
			log(part, "done");
			return;
		}
		final BlockPos middle = HivePiece.middle(box);
		tp(server, middle.getX() + 0.5, middle.getY() + 6.0, middle.getZ() + 0.5, 0.0F, 30.0F);
		context.waitTicks(260);
		final BoundingBox hive = box;
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final int ground = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, middle.getX(), middle.getZ());
			log(part, String.format(Locale.ROOT, "its middle %s, its floor at y %d, the ground over it at y %d (%d blocks of rock over the dome's top); biome"
				+ " at its middle: %s; over it: %s", middle.toShortString(), middle.getY() - 1, ground, ground - (hive.minY() + 17),
				level.getBiome(middle.above(3)).unwrapKey().map(k -> k.identifier().toString()).orElse("?"),
				level.getBiome(middle.atY(ground)).unwrapKey().map(k -> k.identifier().toString()).orElse("?")));
			int jars = 0;
			for (int k = 0; k < 4; k++) {
				jars += level.getBlockState(HivePiece.jar(hive, k)).is(nanotechbody.bloom.Bloom.GLIMMER_JAR) ? 1 : 0;
			}
			int pools = 0;
			for (int k = 0; k < 4; k++) {
				for (BlockPos p : BlockPos.betweenClosed(HivePiece.pool(hive, k).offset(-1, 0, -1), HivePiece.pool(hive, k).offset(1, 0, 1))) {
					pools += level.getBlockState(p).is(nanotechbody.bloom.Bloom.NANITE_POOL) ? 1 : 0;
				}
			}
			final var swarms = level.getEntitiesOfClass(nanotechbody.mob.NaniteSwarm.class, net.minecraft.world.phys.AABB.of(hive)).size();
			final var sentries = level.getEntitiesOfClass(nanotechbody.bloom.Sentry.class, net.minecraft.world.phys.AABB.of(hive)).size();
			log(part, String.format(Locale.ROOT, "built: %d Lattice, %d Bloomstone, %d Glimroots, pool blocks by the arena %d (expect 36), jars on the"
				+ " pedestals %d (expect 4), the vault %s, chests %d (expect 2), Nanite Swarms %d, Sentries %d; HiveRules finds it from the middle: %s,"
				+ " the middle is in the arena: %s", count(level, hive, nanotechbody.bloom.Bloom.LATTICE), count(level, hive, nanotechbody.bloom.Bloom.BLOOMSTONE),
				count(level, hive, nanotechbody.bloom.Bloom.GLIMROOT), pools, jars,
				level.getBlockState(HivePiece.vault(hive)).is(HiveContent.HIVE_VAULT) ? "there" : "MISSING",
				count(level, hive, net.minecraft.world.level.block.Blocks.CHEST), swarms, sentries, HiveRules.hiveAt(level, middle).isPresent(),
				HivePiece.inArena(hive, net.minecraft.world.phys.Vec3.atBottomCenterOf(middle))));
		});
		// the pictures
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, false);
			client.options.setCameraType(CameraType.FIRST_PERSON);
		});
		final double mx = middle.getX() + 0.5;
		final double mz = middle.getZ() + 0.5;
		final double y = middle.getY();
		// from the north-east doorway, looking in at the middle
		tp(server, mx + 9.5, y + 0.5, mz - 9.5, 45.0F, 5.0F);
		context.waitTicks(60);
		context.takeScreenshot(part + "-arena");
		// from high in the dome, looking down over the floor and pools
		tp(server, mx - 6.0, y + 11.0, mz + 6.0, 225.0F, 50.0F);
		context.waitTicks(30);
		context.takeScreenshot(part + "-dome");
		// the vault room, from its east doorway
		tp(server, mx + 4.5, y + 0.2, mz - HivePiece.VAULT_OUT, 90.0F, 10.0F);
		context.waitTicks(30);
		context.takeScreenshot(part + "-vault");
		// a hall of the honeycomb, south-west
		tp(server, mx - 12.0, y + 0.6, mz + 12.0, 225.0F, 0.0F);
		context.waitTicks(30);
		context.takeScreenshot(part + "-hall");
		// the east tunnel, looking out
		tp(server, mx + 22.5, y + 0.2, mz, 270.0F, 0.0F);
		context.waitTicks(30);
		context.takeScreenshot(part + "-tunnel");
		log(part, "done");
	}

	/**
	 * (NANOTECH_WORLD=normal NANOTECH_ONLY=hivespread129) How often there's a Hive: every place the Hive's placement offers
	 * within 4000 blocks, checked the way the game checks it (Hive.floorAt), against the Deep Bloom's patches there (where
	 * it is at 50 blocks down, every 32 blocks: patches joined side to side). About one Hive to four patches is the aim.
	 */
	static void spread(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "hivespread129";
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final var generator = level.getChunkSource().getGenerator();
			final var state = level.getChunkSource().getGeneratorState();
			final var random = state.randomState();
			final var holder = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(Hive.KEY);
			final RandomSpreadStructurePlacement placement = (RandomSpreadStructurePlacement) state.getPlacementsForStructure(holder).getFirst();
			final var resolver = generator.getBiomeSource().createUncachedResolver(random);
			final Hive.Biomes biomes = resolver::getNoiseBiome;
			final int reach = 4000;
			final int cells = reach / (placement.spacing() * 16) + 1;
			int offered = 0;
			int hives = 0;
			final StringBuilder where = new StringBuilder();
			for (int cx = -cells; cx <= cells; cx++) {
				for (int cz = -cells; cz <= cells; cz++) {
					final ChunkPos chunk = placement.getPotentialStructureChunk(state.getLevelSeed(), cx * placement.spacing(), cz * placement.spacing());
					final int x = chunk.getMiddleBlockX();
					final int z = chunk.getMiddleBlockZ();
					if (Math.abs(x) > reach || Math.abs(z) > reach) {
						continue;
					}
					offered++;
					if (Hive.floorAt(generator, level, random, biomes, x, z).isPresent()) {
						hives++;
						if (where.length() < 4000) {
							where.append(where.isEmpty() ? "" : " ").append(x).append(',').append(z);
						}
					}
				}
			}
			// the Blooms (on the ground, every 32 blocks; joined side to side), and which of them have a Hive under them
			final int step = 32;
			final int n = reach * 2 / step + 1;
			final boolean[][] bloom = new boolean[n][n];
			for (int i = 0; i < n; i++) {
				for (int j = 0; j < n; j++) {
					final int x = -reach + i * step;
					final int z = -reach + j * step;
					final int ground = generator.getFirstOccupiedHeight(x, z, net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG, level, random);
					bloom[i][j] = biomes.at(net.minecraft.core.QuartPos.fromBlock(x), net.minecraft.core.QuartPos.fromBlock(ground),
						net.minecraft.core.QuartPos.fromBlock(z)).is(BloomKeys.BIOME);
				}
			}
			final int[][] patch = new int[n][n];
			int patches = 0;
			int big = 0;
			final java.util.Map<Integer, Integer> sizes = new java.util.HashMap<>();
			for (int i = 0; i < n; i++) {
				for (int j = 0; j < n; j++) {
					if (!bloom[i][j] || patch[i][j] != 0) {
						continue;
					}
					patches++;
					int size = 0;
					final ArrayDeque<int[]> open = new ArrayDeque<>();
					open.add(new int[] {i, j});
					patch[i][j] = patches;
					while (!open.isEmpty()) {
						final int[] at = open.poll();
						size++;
						for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
							final int a2 = at[0] + d[0];
							final int b2 = at[1] + d[1];
							if (a2 >= 0 && b2 >= 0 && a2 < n && b2 < n && bloom[a2][b2] && patch[a2][b2] == 0) {
								patch[a2][b2] = patches;
								open.add(new int[] {a2, b2});
							}
						}
					}
					sizes.put(patches, size);
					big += size >= 4 ? 1 : 0;
				}
			}
			// which Bloom each Hive is under (the nearest patch point within 48 blocks)
			final Set<Integer> withHive = new HashSet<>();
			for (String spot : where.toString().split(" ")) {
				if (spot.isEmpty()) {
					continue;
				}
				final int x = Integer.parseInt(spot.split(",")[0]);
				final int z = Integer.parseInt(spot.split(",")[1]);
				final int i0 = Math.round((x + reach) / (float) step);
				final int j0 = Math.round((z + reach) / (float) step);
				int found = 0;
				for (int di = -2; di <= 2 && found == 0; di++) {
					for (int dj = -2; dj <= 2 && found == 0; dj++) {
						final int i = i0 + di;
						final int j = j0 + dj;
						if (i >= 0 && j >= 0 && i < n && j < n && patch[i][j] != 0) {
							found = patch[i][j];
						}
					}
				}
				if (found != 0) {
					withHive.add(found);
				}
			}
			int bigWithHive = 0;
			for (int id : withHive) {
				bigWithHive += sizes.get(id) >= 4 ? 1 : 0;
			}
			log(part, String.format(Locale.ROOT, "within %d blocks: %d places offered (spacing %d chunks), %d Hives; Blooms: %d (%d of them 4 points or more,"
				+ " about 64 by 64 blocks): %d have a Hive under them (%d of the big ones): %.2f of the big ones; Hives at %s", reach, offered,
				placement.spacing(), hives, patches, big, withHive.size(), bigWithHive, big == 0 ? 0.0 : bigWithHive / (double) big, where));
		});
		log(part, "done");
	}

	// ---------------------------------------------------------------- the fight

	static HiveSwarm boss(final ServerLevel level, final BlockPos middle) {
		HiveSwarm best = null;
		for (HiveSwarm swarm : level.getEntitiesOfClass(HiveSwarm.class, new net.minecraft.world.phys.AABB(middle).inflate(48.0), HiveSwarm::isAlive)) {
			if (best == null || swarm.size() > best.size()) {
				best = swarm;
			}
		}
		return best;
	}

	static java.util.List<HiveSwarm> swarms(final ServerLevel level, final BlockPos middle) {
		return level.getEntitiesOfClass(HiveSwarm.class, new net.minecraft.world.phys.AABB(middle).inflate(48.0), HiveSwarm::isAlive);
	}

	static String modeName(final int mode) {
		return switch (mode) {
			case HiveSwarm.RISING -> "rising";
			case HiveSwarm.CIRCLING -> "circling";
			case HiveSwarm.WINDUP -> "winding up";
			case HiveSwarm.DIVING -> "diving";
			case HiveSwarm.TO_POOL -> "going to a pool";
			case HiveSwarm.POURING -> "pouring";
			case HiveSwarm.STUNNED -> "stunned";
			case HiveSwarm.SEEPING -> "seeping";
			case HiveSwarm.HUNTING -> "hunting";
			case HiveSwarm.GATHERING -> "gathering";
			case HiveSwarm.CHARGING -> "aiming its spear";
			default -> "?" + mode;
		};
	}

	private static int frozenBlocks(final ServerLevel level, final BlockPos pool) {
		int n = 0;
		for (BlockPos p : BlockPos.betweenClosed(pool.offset(-1, 0, -1), pool.offset(1, 0, 1))) {
			n += nanotechbody.bloom.NanitePoolBlock.frozen(level.getBlockState(p)) ? 1 : 0;
		}
		return n;
	}

	/**
	 * (NANOTECH_WORLD=normal NANOTECH_ONLY=hivefight129) The fight, in the nearest real Hive: walking into the arena (the
	 * jars standing) wakes it; it rises (and can't be hurt meanwhile), circles, streams cubes and dives at you; fire, water
	 * and arrows hurt it as they should; hurt, it pours into a pool to mend, and a snowball freezing that pool throws it out
	 * stunned and hurt; at half its health it splits in three, and the pieces join up again; beaten, it leaves a Swarm Heart,
	 * the advancement, and the Hive Vault opens for you once; four new jars call it again; and hiding in a box of
	 * cobblestone doesn't keep it off you for long. Pictures along the way.
	 */
	static void fight(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "hivefight129";
		server.runCommand("gamemode spectator @a");
		server.runCommand("gamerule advance_time false");
		server.runCommand("time set noon");
		server.runCommand("difficulty normal");
		final BoundingBox box = nearestHive(server, part);
		if (box == null) {
			log(part, "done");
			return;
		}
		final BlockPos middle = HivePiece.middle(box);
		final double mx = middle.getX() + 0.5;
		final double mz = middle.getZ() + 0.5;
		final double y = middle.getY();
		// to its north-east doorway first, ready: survival, armor, a sword
		tp(server, mx + 10.5, y, mz - 10.5, 45.0F, 0.0F);
		context.waitTicks(260);
		server.runCommand("gamemode survival @a");
		server.runCommand("clear @a");
		server.runCommand("item replace entity @a armor.head with minecraft:diamond_helmet");
		server.runCommand("item replace entity @a armor.chest with minecraft:diamond_chestplate");
		server.runCommand("item replace entity @a armor.legs with minecraft:diamond_leggings");
		server.runCommand("item replace entity @a armor.feet with minecraft:diamond_boots");
		server.runCommand("item replace entity @a weapon.mainhand with minecraft:diamond_sword");
		server.runCommand("effect give @a minecraft:resistance 600 2 true");
		server.runCommand("effect give @a minecraft:regeneration 600 2 true");
		server.runCommand("effect give @a minecraft:night_vision 600 0 true");
		final int rises = HiveRules.rises;
		server.runOnServer(s -> log(part, "at the doorway: rises so far " + (HiveRules.rises - rises) + " (expect 0: not in the arena yet), jars set "
			+ HiveRules.jarsSet(s.overworld(), box)));
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, false);
			client.options.setCameraType(CameraType.FIRST_PERSON);
		});
		// into the arena: it wakes
		tp(server, mx + 5.5, y, mz - 5.5, 45.0F, -12.0F);
		context.waitTicks(30);
		final UUID[] group = new UUID[1];
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final HiveSwarm boss = boss(level, middle);
			group[0] = boss == null ? null : boss.group();
			log(part, String.format(Locale.ROOT, "in the arena: rises %d (expect 1), the jars left %s (expect false), the swarm %s, %s, %.0f of %.0f health"
				+ " (expect 400), its home is the middle: %s", HiveRules.rises - rises, HiveRules.jarsSet(level, box), boss == null ? "MISSING" : "here",
				boss == null ? "-" : modeName(boss.mode()), boss == null ? 0.0F : boss.getHealth(), boss == null ? 0.0F : boss.getMaxHealth(),
				boss != null && middle.equals(boss.home())));
			if (boss != null) {
				final float before = boss.getHealth();
				boss.hurtServer(level, level.damageSources().playerAttack(player(s)), 20.0F);
				log(part, "hit while rising: " + (before - boss.getHealth()) + " (expect 0)");
			}
		});
		context.takeScreenshot(part + "-rising");
		context.waitTicks(80);
		server.runOnServer(s -> {
			final HiveSwarm boss = boss(s.overworld(), middle);
			log(part, "risen: " + (boss == null ? "-" : modeName(boss.mode())) + "; its bar seen by " + (boss == null ? 0 : boss.barSeenBy())
				+ " (expect 1); it's " + (boss == null ? "-" : String.format(Locale.ROOT, "%.1f", boss.getBbWidth())) + " blocks across");
		});
		context.takeScreenshot(part + "-risen");
		// the fight: standing in the arena for 15 seconds
		final int cubesBefore = HiveCube.hits;
		final int divesBefore = HiveSwarm.dives;
		final int diveHitsBefore = HiveSwarm.diveHits;
		final float[] health = new float[1];
		server.runOnServer(s -> health[0] = player(s).getHealth());
		for (int i = 0; i < 12; i++) {
			context.waitTicks(25);
			// (in the open, four blocks from the middle: back there if its cubes knocked you away)
			tp(server, mx + 2.8, y, mz - 2.8, 45.0F, -12.0F);
			server.runOnServer(s -> {
				final HiveSwarm boss = boss(s.overworld(), middle);
				if (boss != null && boss.getTarget() != null) {
					// (look at it, as you would)
					player(s).lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, boss.getBoundingBox().getCenter());
				}
			});
			if (i == 4) {
				context.takeScreenshot(part + "-fight");
			}
		}
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final HiveSwarm boss = boss(level, middle);
			log(part, String.format(Locale.ROOT, "15 seconds in the arena: cubes that hit %d, dives %d (that hit %d), you %.1f health (from %.1f), it %s, its"
				+ " target you: %s", HiveCube.hits - cubesBefore, HiveSwarm.dives - divesBefore, HiveSwarm.diveHits - diveHitsBefore, player(s).getHealth(),
				health[0], boss == null ? "-" : modeName(boss.mode()), boss != null && boss.getTarget() == player(s)));
			if (boss == null) {
				return;
			}
			log(part, String.format(Locale.ROOT, "the last dive ended: %s, its middle came within %.1f of yours (%s)", HiveSwarm.diveEnd, HiveSwarm.diveNearest,
				HiveSwarm.diveTrace));
		});
		// what hurts it how much: fire twice, splash water 12, arrows three quarters, magic as it is (each 12 ticks apart: past its hurt immunity)
		final float[] hurt = new float[4];
		final String[] kinds = {"fire 4", "an arrow's 8", "magic 8", "a splash water bottle"};
		for (int k = 0; k < 4; k++) {
			final int kind = k;
			server.runOnServer(s -> {
				final ServerLevel level = s.overworld();
				final HiveSwarm boss = boss(level, middle);
				if (boss == null) {
					return;
				}
				boss.setHealth(390.0F); // (1.30.1: above three quarters of 400, so it doesn't go off to mend meanwhile)
				health[0] = boss.getHealth();
				switch (kind) {
					case 0 -> boss.hurtServer(level, level.damageSources().onFire(), 4.0F);
					case 1 -> boss.hurtServer(level, level.damageSources().arrow(new net.minecraft.world.entity.projectile.arrow.Arrow(level, player(s),
						new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ARROW), null), player(s)), 8.0F);
					case 2 -> boss.hurtServer(level, level.damageSources().magic(), 8.0F);
					default -> {
						final net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion potion =
							new net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion(level, player(s),
								net.minecraft.world.item.alchemy.PotionContents.createItemStack(net.minecraft.world.item.Items.SPLASH_POTION,
									net.minecraft.world.item.alchemy.Potions.WATER));
						final net.minecraft.world.phys.Vec3 at = boss.getBoundingBox().getCenter();
						potion.setPos(at.x, at.y + 1.6, at.z);
						potion.setDeltaMovement(0.0, -0.6, 0.0);
						level.addFreshEntity(potion);
					}
				}
			});
			context.waitTicks(12);
			server.runOnServer(s -> {
				final HiveSwarm boss = boss(s.overworld(), middle);
				hurt[kind] = boss == null ? 0.0F : health[0] - boss.getHealth();
			});
		}
		log(part, String.format(Locale.ROOT, "hurt by: %s -> %.1f (expect 8), %s -> %.1f (expect about 6, less its armor), %s -> %.1f (expect 8), %s ->"
			+ " %.1f (expect 12)", kinds[0], hurt[0], kinds[1], hurt[1], kinds[2], hurt[2], kinds[3], hurt[3]));
		// mending: hurt below three quarters, it goes to a pool and pours itself in
		server.runOnServer(s -> {
			final HiveSwarm boss = boss(s.overworld(), middle);
			if (boss != null) {
				boss.setHealth(280.0F);
				boss.mendAnytime();
			}
		});
		final int[] pool = {-1};
		final float[] pourFrom = new float[1];
		for (int i = 0; i < 20 && pool[0] < 0; i++) {
			context.waitTicks(10);
			server.runOnServer(s -> {
				final HiveSwarm boss = boss(s.overworld(), middle);
				if (boss != null && boss.mode() == HiveSwarm.POURING) {
					pool[0] = boss.poolIndex();
					pourFrom[0] = boss.getHealth();
				}
			});
		}
		context.waitTicks(25);
		context.takeScreenshot(part + "-pouring");
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final HiveSwarm boss = boss(level, middle);
			log(part, String.format(Locale.ROOT, "below three quarters: it went to pool %d and poured in (%s), mending %.1f in 25 ticks (expect about 15)",
				pool[0], boss == null ? "-" : modeName(boss.mode()), boss == null ? 0.0F : boss.getHealth() - pourFrom[0]));
			if (boss == null || pool[0] < 0) {
				return;
			}
			// a snowball at it, pouring in that pool: the pool freezes, the swarm's thrown out
			final net.minecraft.world.phys.Vec3 at = boss.getBoundingBox().getCenter();
			final net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball snowball =
				new net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball(level, player(s),
					new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SNOWBALL));
			snowball.setPos(at.x, at.y + 3.0, at.z);
			snowball.setDeltaMovement(0.0, -1.0, 0.0);
			level.addFreshEntity(snowball);
			health[0] = boss.getHealth();
		});
		final int thrownBefore = HiveRules.thrownOut;
		context.waitTicks(12);
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final HiveSwarm boss = boss(level, middle);
			if (pool[0] < 0) {
				log(part, "(it never poured: no freezing to check)");
				return;
			}
			final BlockPos into = HivePiece.pool(box, pool[0]);
			log(part, String.format(Locale.ROOT, "a snowball at it, pouring in pool %d: %d of its 9 blocks frozen (expect 9), a thaw on its way %s; the swarm thrown out %d"
				+ " (expect 1), %s, hurt %.1f by the cold (expect about 15), can it mend there now: %s (expect false)", pool[0], frozenBlocks(level, into),
				level.getBlockTicks().hasScheduledTick(into, nanotechbody.bloom.Bloom.NANITE_POOL), HiveRules.thrownOut - thrownBefore,
				boss == null ? "-" : modeName(boss.mode()), boss == null ? 0.0F : health[0] - boss.getHealth(), boss != null && boss.poolUsable(level, pool[0])));
		});
		context.takeScreenshot(part + "-frozen");
		// a bucket of powder snow freezes another pool too
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final int other = (Math.max(0, pool[0]) + 2) % 4;
			final BlockPos target = HivePiece.pool(box, other);
			final net.minecraft.world.InteractionResult result = level.getBlockState(target).useItemOn(
				new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.POWDER_SNOW_BUCKET), level, player(s),
				net.minecraft.world.InteractionHand.MAIN_HAND,
				new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(target), net.minecraft.core.Direction.UP, target, false));
			log(part, "powder snow on pool " + other + ": " + frozenBlocks(level, target) + " of 9 frozen (" + result.getClass().getSimpleName() + ")");
			final BlockPos third = HivePiece.pool(box, (Math.max(0, pool[0]) + 1) % 4);
			final net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball snowball =
				new net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball(level, player(s),
					new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SNOWBALL));
			snowball.setPos(third.getX() + 0.5, third.getY() + 4.0, third.getZ() + 0.5);
			snowball.setDeltaMovement(0.0, -1.0, 0.0);
			level.addFreshEntity(snowball);
		});
		context.waitTicks(10);
		server.runOnServer(s -> {
			final BlockPos third = HivePiece.pool(box, (Math.max(0, pool[0]) + 1) % 4);
			log(part, "a snowball into an empty pool: " + frozenBlocks(s.overworld(), third) + " of 9 frozen (expect 9)");
		});
		// half its health: it splits in three
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final HiveSwarm boss = boss(level, middle);
			if (boss == null) {
				return;
			}
			boss.setHealth(202.0F);
			boss.setInvulnerableTime(0);
			boss.hurtServer(level, level.damageSources().magic(), 5.0F);
		});
		context.waitTicks(10);
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final java.util.List<HiveSwarm> all = swarms(level, middle);
			final StringBuilder pieces = new StringBuilder();
			for (HiveSwarm piece : all) {
				pieces.append(String.format(Locale.ROOT, " [size %d, %.0f of %.0f, %s, bar seen by %d, same group %s]", piece.size(), piece.getHealth(),
					piece.getMaxHealth(), modeName(piece.mode()), piece.barSeenBy(), piece.group().equals(group[0])));
			}
			log(part, "at half its health: " + all.size() + " pieces (expect 3, each about 66 of 133, hunting)" + pieces);
		});
		context.takeScreenshot(part + "-split");
		// the pieces join up again (you out of their way, as a spectator, until they've gathered)
		server.runCommand("gamemode spectator @a");
		tp(server, mx + 10.5, y + 1.0, mz - 10.5, 45.0F, 10.0F);
		for (int i = 0; i < 30; i++) {
			context.waitTicks(20);
			final boolean[] one = new boolean[1];
			server.runOnServer(s -> one[0] = swarms(s.overworld(), middle).size() <= 1);
			if (one[0]) {
				break;
			}
		}
		server.runOnServer(s -> {
			final java.util.List<HiveSwarm> all = swarms(s.overworld(), middle);
			final HiveSwarm whole = all.isEmpty() ? null : all.getFirst();
			log(part, String.format(Locale.ROOT, "after gathering: %d left (expect 1), %s", all.size(), whole == null ? "-" : String.format(Locale.ROOT,
				"size %d, %.0f of %.0f, %s", whole.size(), whole.getHealth(), whole.getMaxHealth(), modeName(whole.mode()))));
		});
		// beaten: back in the arena, and the last of it killed
		server.runCommand("gamemode survival @a");
		tp(server, mx + 4.5, y, mz + 4.5, 135.0F, 0.0F);
		context.waitTicks(10);
		final int beatenBefore = HiveRules.beaten;
		server.runCommand("kill @e[type=nanotechbody:hive_swarm]");
		context.waitTicks(40);
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			int hearts = 0;
			for (net.minecraft.world.entity.item.ItemEntity item : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
				new net.minecraft.world.phys.AABB(middle).inflate(40.0))) {
				hearts += item.getItem().is(nanotechbody.bloom.Bloom.SWARM_HEART) ? item.getItem().getCount() : 0;
			}
			final nanotechbody.hive.HiveVaultBlockEntity vault = (nanotechbody.hive.HiveVaultBlockEntity) level.getBlockEntity(HivePiece.vault(box));
			log(part, String.format(Locale.ROOT, "beaten: %d times (expect 1), Swarm Hearts dropped %d (expect 1), \"%s\" %s, the vault earned by you: %s",
				HiveRules.beaten - beatenBefore, hearts, "Scattered", nanotechbody.server.Advance.done(player(s), "hive_beaten") ? "done" : "not done",
				vault != null && vault.earned(player(s).getUUID())));
		});
		server.runCommand("kill @e[type=item]");
		// the vault: it opens for you once
		final int openedBefore = HiveRules.vaultsOpened;
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final nanotechbody.hive.HiveVaultBlockEntity vault = (nanotechbody.hive.HiveVaultBlockEntity) level.getBlockEntity(HivePiece.vault(box));
			if (vault != null) {
				vault.use(level, player(s));
				vault.use(level, player(s));
			}
		});
		context.waitTicks(10);
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final StringBuilder got = new StringBuilder();
			for (net.minecraft.world.entity.item.ItemEntity item : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
				new net.minecraft.world.phys.AABB(HivePiece.vault(box)).inflate(4.0))) {
				got.append(' ').append(item.getItem().getCount()).append(' ').append(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item.getItem().getItem()).getPath());
			}
			log(part, "the vault, used twice: opened " + (HiveRules.vaultsOpened - openedBefore) + " time(s) (expect 1), gave:" + got);
		});
		server.runCommand("kill @e[type=item]");
		// four jars on the pedestals again: it rises again
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			for (int k = 0; k < 4; k++) {
				level.setBlockAndUpdate(HivePiece.jar(box, k), nanotechbody.bloom.Bloom.GLIMMER_JAR.defaultBlockState());
			}
		});
		context.waitTicks(30);
		server.runOnServer(s -> log(part, "four jars set again: rises " + (HiveRules.rises - rises) + " (expect 2), a swarm here: "
			+ (boss(s.overworld(), middle) != null)));
		context.waitTicks(90);
		// hiding in a box of cobblestone
		final int seepsBefore = HiveSwarm.seeps;
		final int bitesBefore = HiveSwarm.seepBites;
		final BlockPos[] hut = new BlockPos[1];
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final BlockPos at = player(s).blockPosition();
			hut[0] = at;
			for (BlockPos p : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 2, 1))) {
				if (Math.abs(p.getX() - at.getX()) == 1 || Math.abs(p.getZ() - at.getZ()) == 1 || p.getY() == at.getY() - 1 || p.getY() == at.getY() + 2) {
					level.setBlockAndUpdate(p, net.minecraft.world.level.block.Blocks.COBBLESTONE.defaultBlockState());
				}
			}
		});
		context.waitTicks(260);
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final BlockPos at = hut[0];
			int left = 0;
			for (BlockPos p : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 2, 1))) {
				left += level.getBlockState(p).is(net.minecraft.world.level.block.Blocks.COBBLESTONE) ? 1 : 0;
			}
			final HiveSwarm boss = boss(level, middle);
			log(part, String.format(Locale.ROOT, "13 seconds hiding in cobblestone: it seeped %d time(s) (expect 1 or more), bit you %d times, cobblestone left"
				+ " %d of 34 (some picked apart), you %s in the box, it's %s", HiveSwarm.seeps - seepsBefore, HiveSwarm.seepBites - bitesBefore, left,
				player(s).blockPosition().equals(at) ? "still" : "no longer (at " + player(s).blockPosition().toShortString() + ")",
				boss == null ? "-" : modeName(boss.mode())));
		});
		server.runCommand("kill @e[type=nanotechbody:hive_swarm]");
		server.runOnServer(s -> {
			for (BlockPos p : BlockPos.betweenClosed(hut[0].offset(-1, -1, -1), hut[0].offset(1, 2, 1))) {
				if (s.overworld().getBlockState(p).is(net.minecraft.world.level.block.Blocks.COBBLESTONE)) {
					s.overworld().setBlockAndUpdate(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
				}
			}
		});
		server.runCommand("kill @e[type=item]");
		server.runCommand("effect clear @a");
		server.runCommand("clear @a");
		server.runCommand("gamemode creative @a");
		log(part, "done");
	}

	// ---------------------------------------------------------------- pictures of it

	/** The spectator's camera turned to look at the swarm (the biggest piece of it) from where it is. */
	private static void faceIt(final ClientGameTestContext context, final TestServerContext server, final BlockPos middle) {
		final float[] look = new float[2];
		server.runOnServer(s -> {
			final HiveSwarm boss = boss(s.overworld(), middle);
			final net.minecraft.world.phys.Vec3 at = boss == null ? net.minecraft.world.phys.Vec3.atCenterOf(middle) : boss.getBoundingBox().getCenter();
			final net.minecraft.world.phys.Vec3 eye = player(s).getEyePosition();
			final double dx = at.x - eye.x;
			final double dy = at.y - eye.y;
			final double dz = at.z - eye.z;
			look[0] = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
			look[1] = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
		});
		context.runOnClient(client -> {
			client.player.setYRot(look[0]);
			client.player.setXRot(look[1]);
			client.player.yRotO = look[0];
			client.player.xRotO = look[1];
		});
	}

	/**
	 * (NANOTECH_WORLD=normal NANOTECH_ONLY=hivepics129) Pictures of the Hive's swarm, from a spectator's place in the arena:
	 * rising out of the pools (three moments), circling, diving at a stand-in (a husk that can't move), pouring itself into a
	 * pool, thrown out of a frozen one, split in three, its pieces gathering, and falling apart.
	 */
	static void pictures(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "hivepics129";
		server.runCommand("gamemode spectator @a");
		server.runCommand("gamerule advance_time false");
		server.runCommand("time set noon");
		server.runCommand("difficulty normal");
		final BoundingBox box = nearestHive(server, part);
		if (box == null) {
			log(part, "done");
			return;
		}
		final BlockPos middle = HivePiece.middle(box);
		final double mx = middle.getX() + 0.5;
		final double mz = middle.getZ() + 0.5;
		final double y = middle.getY();
		tp(server, mx - 9.0, y + 2.5, mz + 6.0, 0.0F, 0.0F);
		context.waitTicks(260);
		server.runCommand("effect give @a minecraft:night_vision 900 0 true");
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, false);
			client.options.setCameraType(CameraType.FIRST_PERSON);
		});
		server.runCommand("kill @e[type=nanotechbody:hive_swarm]");
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			for (int k = 0; k < 4; k++) {
				level.setBlockAndUpdate(HivePiece.jar(box, k), nanotechbody.bloom.Bloom.GLIMMER_JAR.defaultBlockState());
			}
			HiveRules.rise(level, box);
		});
		for (int moment : new int[] {18, 40, 64}) {
			context.waitTicks(moment == 18 ? 18 : moment - (moment == 40 ? 18 : 40));
			faceIt(context, server, middle);
			context.takeScreenshot(part + "-rise-" + moment);
		}
		context.waitTicks(40);
		// a stand-in for it to go for: an iron golem that can't move (so it doesn't fight back), mended now and then
		final net.minecraft.world.entity.animal.golem.IronGolem[] golem = new net.minecraft.world.entity.animal.golem.IronGolem[1];
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			golem[0] = net.minecraft.world.entity.EntityTypes.IRON_GOLEM.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
			if (golem[0] != null) {
				golem[0].snapTo(mx + 3.0, y, mz - 2.0, 0.0F, 0.0F);
				golem[0].setNoAi(true);
				golem[0].setPersistenceRequired();
				level.addFreshEntity(golem[0]);
				final HiveSwarm boss = boss(level, middle);
				if (boss != null) {
					boss.setTarget(golem[0]);
				}
			}
		});
		context.waitTicks(30);
		faceIt(context, server, middle);
		context.takeScreenshot(part + "-circling");
		// a dive: wait for one
		final int dives = HiveSwarm.dives;
		for (int i = 0; i < 80; i++) {
			context.waitTicks(5);
			final boolean[] diving = new boolean[1];
			server.runOnServer(s -> {
				if (golem[0] != null) {
					golem[0].setHealth(golem[0].getMaxHealth());
				}
				final HiveSwarm boss = boss(s.overworld(), middle);
				diving[0] = boss != null && boss.mode() == HiveSwarm.DIVING && HiveSwarm.dives > dives;
			});
			if (diving[0]) {
				faceIt(context, server, middle);
				context.takeScreenshot(part + "-dive");
				break;
			}
		}
		context.waitTicks(30);
		server.runOnServer(s -> log(part, "dives " + (HiveSwarm.dives - dives) + ", the last: " + HiveSwarm.diveEnd + ", within "
			+ String.format(Locale.ROOT, "%.1f", HiveSwarm.diveNearest) + " (dive hits so far " + HiveSwarm.diveHits + ")"));
		// pouring into a pool
		server.runOnServer(s -> {
			final HiveSwarm boss = boss(s.overworld(), middle);
			if (boss != null) {
				boss.setHealth(280.0F);
				boss.mendAnytime();
			}
		});
		for (int i = 0; i < 40; i++) {
			context.waitTicks(5);
			final boolean[] pouring = new boolean[1];
			server.runOnServer(s -> {
				final HiveSwarm boss = boss(s.overworld(), middle);
				pouring[0] = boss != null && boss.mode() == HiveSwarm.POURING;
			});
			if (pouring[0]) {
				break;
			}
		}
		context.waitTicks(25);
		faceIt(context, server, middle);
		context.takeScreenshot(part + "-pouring");
		// thrown out of the pool as it freezes
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final HiveSwarm boss = boss(level, middle);
			if (boss != null && boss.poolIndex() >= 0) {
				nanotechbody.bloom.NanitePoolBlock.freeze(level, HivePiece.pool(box, boss.poolIndex()));
			}
		});
		context.waitTicks(15);
		faceIt(context, server, middle);
		context.takeScreenshot(part + "-stunned");
		context.waitTicks(60);
		// split in three
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final HiveSwarm boss = boss(level, middle);
			if (boss != null) {
				boss.setHealth(202.0F);
				boss.hurtServer(level, level.damageSources().magic(), 5.0F);
			}
		});
		context.waitTicks(25);
		tp(server, mx, y + 9.0, mz + 10.0, 180.0F, 45.0F);
		context.waitTicks(5);
		context.takeScreenshot(part + "-split");
		// gathering (when the time comes round)
		for (int i = 0; i < 40; i++) {
			context.waitTicks(5);
			final boolean[] gathering = new boolean[1];
			server.runOnServer(s -> {
				for (HiveSwarm piece : swarms(s.overworld(), middle)) {
					gathering[0] |= piece.mode() == HiveSwarm.GATHERING;
				}
			});
			if (gathering[0]) {
				break;
			}
		}
		context.waitTicks(30);
		context.takeScreenshot(part + "-gathering");
		// falling apart
		server.runCommand("kill @e[type=nanotechbody:hive_swarm]");
		context.waitTicks(8);
		context.takeScreenshot(part + "-beaten");
		context.waitTicks(40);
		server.runCommand("kill @e[type=minecraft:iron_golem]");
		server.runCommand("kill @e[type=item]");
		log(part, "done");
	}
}
