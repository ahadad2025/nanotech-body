package nanotechbody.test;

import com.mojang.datafixers.util.Pair;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/** Test-only (NANOTECH_WORLD=normal): where the mod's places and biomes are in a normal world, and what really stands there. */
final class Places133 {
	private Places133() {
	}

	private record Place(String name, ServerLevel level, BoundingBox box) { }

	private static void say(final String text) {
		System.out.println("[nanotech-test] places133: " + text);
	}

	private static String top(final Map<String, Integer> count, final int most) {
		final StringBuilder out = new StringBuilder();
		count.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(most).forEach(e -> out.append(e.getValue()).append(' ').append(e.getKey()).append(", "));
		return out.toString();
	}

	/** The mod's own blocks (and the containers with loot still in them) between these corners, after making the land. */
	private static String what(final ServerLevel level, final BoundingBox box) {
		final Map<String, Integer> count = new TreeMap<>();
		final Map<String, Integer> loot = new TreeMap<>();
		for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
			for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
				final LevelChunk chunk = level.getChunk(cx, cz);
				final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
				for (int x = Math.max(box.minX(), cx << 4); x <= Math.min(box.maxX(), (cx << 4) + 15); x++) {
					for (int z = Math.max(box.minZ(), cz << 4); z <= Math.min(box.maxZ(), (cz << 4) + 15); z++) {
						for (int y = Math.max(box.minY(), level.getMinY()); y <= Math.min(box.maxY(), level.getMaxY()); y++) {
							final BlockState state = chunk.getBlockState(at.set(x, y, z));
							final Identifier id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
							if (!"minecraft".equals(id.getNamespace())) {
								count.merge(id.getPath(), 1, Integer::sum);
							}
						}
					}
				}
				for (Map.Entry<BlockPos, BlockEntity> e : chunk.getBlockEntities().entrySet()) {
					if (box.isInside(e.getKey()) && e.getValue() instanceof net.minecraft.world.RandomizableContainer c && c.getLootTable() != null) {
						loot.merge(c.getLootTable().identifier().toString(), 1, Integer::sum);
					}
				}
			}
		}
		return count.values().stream().mapToInt(Integer::intValue).sum() + " of the mod's blocks (" + top(count, 7) + ") loot: " + loot;
	}

	static void run(final ClientGameTestContext context, final TestServerContext server) {
		server.runCommand("gamemode spectator @a");
		server.runCommand("effect give @a minecraft:night_vision infinite 0 true");
		context.waitTicks(20);
		final List<Place> places = new ArrayList<>();
		final int[] bad = new int[1];
		// the structures
		final List<ResourceKey<Structure>> all = server.computeOnServer(s -> s.registryAccess().lookupOrThrow(Registries.STRUCTURE).registryKeySet().stream()
			.filter(k -> "nanotechbody".equals(k.identifier().getNamespace())).sorted((a, b) -> a.identifier().compareTo(b.identifier())).toList());
		say(all.size() + " structures");
		for (ResourceKey<Structure> key : all) {
			final String name = key.identifier().getPath();
			server.runOnServer(s -> {
				final Registry<Structure> list = s.registryAccess().lookupOrThrow(Registries.STRUCTURE);
				final Structure structure = list.getValueOrThrow(key);
				boolean any = false;
				for (ServerLevel level : s.getAllLevels()) {
					if (level.getChunkSource().getGenerator().getBiomeSource().possibleBiomes().stream().noneMatch(structure.biomes()::contains)) {
						continue;
					}
					any = true;
					final long t = System.nanoTime();
					final Pair<BlockPos, Holder<Structure>> found = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(list.wrapAsHolder(structure)), new BlockPos(0, 64, 0), 100, false);
					final long ms = (System.nanoTime() - t) / 1000000;
					final String where = level.dimension().identifier().getPath();
					if (found == null) {
						say(name + " in " + where + ": NOT FOUND (" + ms + " ms)");
						bad[0]++;
						continue;
					}
					final ChunkPos c = ChunkPos.containing(found.getFirst());
					final StructureStart start = level.getChunk(c.x(), c.z()).getStartForStructure(structure);
					if (start == null || start.getPieces().isEmpty()) {
						say(name + " in " + where + ": at " + found.getFirst().toShortString() + " but no real start there");
						bad[0]++;
						continue;
					}
					final BoundingBox box = start.getBoundingBox();
					final BoundingBox wide = new BoundingBox(box.minX() - 2, box.minY() - 2, box.minZ() - 2, box.maxX() + 2, box.maxY() + 2, box.maxZ() + 2);
					final String its = what(level, wide);
					say(name + " in " + where + ": " + (box.minX() + box.maxX()) / 2 + " " + box.minY() + ".." + box.maxY() + " " + (box.minZ() + box.maxZ()) / 2 + " (" + ms + " ms), " + start.getPieces().size() + " pieces, " + its);
					if (its.startsWith("0 ") && !"nanite_bunker".equals(name)) {
						bad[0]++; // (the bunker is all of the game's own blocks)
					}
					places.add(new Place(name, level, box));
				}
				if (!any) {
					say(name + ": NO DIMENSION has a biome for it");
					bad[0]++;
				}
			});
			context.waitTicks(5);
		}
		// the biomes
		for (String biome : new String[] {"nanite_bloom", "deep_bloom", "burnt_bloom"}) {
			server.runOnServer(s -> {
				final ResourceKey<Biome> key = ResourceKey.create(Registries.BIOME, Identifier.fromNamespaceAndPath("nanotechbody", biome));
				boolean any = false;
				for (ServerLevel level : s.getAllLevels()) {
					if (level.getChunkSource().getGenerator().getBiomeSource().possibleBiomes().stream().noneMatch(h -> h.is(key))) {
						continue;
					}
					any = true;
					final long t = System.nanoTime();
					final Pair<BlockPos, Holder<Biome>> found = level.findClosestBiome3d(h -> h.is(key), new BlockPos(0, 64, 0), 6400, 32, 64);
					final long ms = (System.nanoTime() - t) / 1000000;
					final String where = level.dimension().identifier().getPath();
					if (found == null) {
						say("biome " + biome + " in " + where + ": NOT FOUND (" + ms + " ms)");
						bad[0]++;
						continue;
					}
					final BlockPos at = found.getFirst();
					final BoundingBox box = new BoundingBox(at.getX() - 32, level.getMinY(), at.getZ() - 32, at.getX() + 31, level.getMaxY(), at.getZ() + 31);
					final String its = what(level, box);
					say("biome " + biome + " in " + where + ": " + at.toShortString() + " (" + ms + " ms), " + its);
					if (its.startsWith("0 ")) {
						bad[0]++;
					}
				}
				if (!any) {
					say("biome " + biome + ": in NO DIMENSION");
					bad[0]++;
				}
			});
			context.waitTicks(5);
		}
		// the strongholds
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final Registry<Structure> list = s.registryAccess().lookupOrThrow(Registries.STRUCTURE);
			final Structure hold = list.getValueOrThrow(net.minecraft.world.level.levelgen.structure.BuiltinStructures.STRONGHOLD);
			for (net.minecraft.world.level.levelgen.structure.StructureSet set : s.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET)) {
				if (set.placement() instanceof net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement rings) {
					final List<ChunkPos> at = level.getChunkSource().getGeneratorState().getRingPositionsFor(rings);
					say("strongholds: " + at.size() + " in the world");
					int wired = 0;
					for (int i = 0; i < 6; i++) {
						final StructureStart start = level.getChunk(at.get(i).x(), at.get(i).z()).getStartForStructure(hold);
						if (start == null || start.getPieces().isEmpty()) {
							say("stronghold " + i + " at " + at.get(i) + ": no start");
							continue;
						}
						final BoundingBox box = start.getBoundingBox();
						final String its = what(level, box);
						if (!its.startsWith("0 ")) {
							wired++;
							if (wired == 1) {
								places.add(new Place("stronghold", level, box));
							}
						}
						say("stronghold " + i + " at " + at.get(i).getMiddleBlockX() + " " + at.get(i).getMiddleBlockZ() + ": " + start.getPieces().size() + " pieces, " + its);
					}
					if (wired == 0) {
						bad[0]++;
					}
				}
			}
		});
		say(bad[0] == 0 ? "all found" : bad[0] + " MISSING or empty");
		if ("0".equals(System.getenv("NANOTECH_PICS"))) {
			return;
		}
		// a while at each, on foot, with mobs about; and a look at it
		context.runOnClient(c -> ActionScreenshots.setHud(c, false));
		for (String rule : new String[] {"doMobSpawning", "minecraft:spawn_mobs", "minecraft:spawn_monsters"}) {
			server.runCommand("gamerule " + rule + " true");
		}
		if (System.getenv("NANOTECH_PLAIN") != null) {
			server.runCommand("gamemode creative @a");
			for (String in : new String[] {"minecraft:overworld", "minecraft:the_nether", "minecraft:the_end"}) {
				server.runCommand("execute in " + in + " run tp @a 3000 " + ("minecraft:the_nether".equals(in) ? 70 : 120) + " -3000");
				context.waitTicks(Integer.parseInt(System.getenv().getOrDefault("NANOTECH_STAY", "240")));
				say("somewhere plain in " + in + ": a tick takes " + server.<String, RuntimeException>computeOnServer(s -> String.format(Locale.ROOT, "%.1f ms", s.getAverageTickTimeNanos() / 1.0E6)));
			}
		}
		for (Place p : places) {
			if ("stronghold".equals(p.name) || !p.name.contains(System.getenv().getOrDefault("NANOTECH_PLACE", ""))) {
				continue;
			}
			final double tx = (p.box.minX() + p.box.maxX()) / 2.0 + 0.5;
			final double tz = (p.box.minZ() + p.box.maxZ()) / 2.0 + 0.5;
			final double w = Math.min(36, Math.max(p.box.getXSpan(), p.box.getZSpan()));
			final String in = p.level.dimension().identifier().toString();
			// (standing beside its middle: on the highest ground inside it that has room over it)
			final BlockPos stand = server.computeOnServer(s -> {
				for (int y = Math.min(p.box.maxY(), p.box.minY() + 14); y > p.box.minY() - 3; y--) {
					for (int k = 0; k < 25; k++) {
						final BlockPos at = BlockPos.containing(tx + k % 5 - 2, y, tz + k / 5 - 2);
						if (!p.level.getBlockState(at.below()).getCollisionShape(p.level, at.below()).isEmpty() && p.level.getBlockState(at).isAir() && p.level.getBlockState(at.above()).isAir()) {
							return at;
						}
					}
				}
				return BlockPos.containing(tx, p.box.maxY() + 1, tz);
			});
			server.runCommand("gamemode creative @a");
			server.runCommand(String.format(Locale.ROOT, "execute in %s run tp @a %.2f %d %.2f 30 5", in, stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5));
			context.waitTicks(Integer.parseInt(System.getenv().getOrDefault("NANOTECH_STAY", "240")));
			final String about = server.computeOnServer(s -> {
				final Map<String, Integer> count = new TreeMap<>();
				for (net.minecraft.world.entity.Entity e : p.level.getAllEntities()) {
					count.merge(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString().replace("minecraft:", ""), 1, Integer::sum);
				}
				return top(count, 12);
			});
			say(p.name + ": stood at " + stand.toShortString() + "; about: " + about);
			say(p.name + ": a tick takes " + server.<String, RuntimeException>computeOnServer(s -> String.format(Locale.ROOT, "%.1f ms", s.getAverageTickTimeNanos() / 1.0E6)));
			say(p.name + ": lying about: " + server.computeOnServer(s -> {
				final StringBuilder items = new StringBuilder();
				for (net.minecraft.world.entity.Entity e : p.level.getAllEntities()) {
					if (e instanceof net.minecraft.world.entity.item.ItemEntity item) {
						items.append(item.getItem()).append(" at ").append(item.blockPosition().toShortString()).append("; ");
					}
				}
				return items.toString();
			}));
			final double d = w * 0.62 + 5;
			FixedCamera.set(stand.getX() + 0.5 - d * 0.7, stand.getY() + 3 + d * 0.42, stand.getZ() + 0.5 - d * 0.7, -45.0F, 24.0F);
			context.waitTicks(5);
			ActionScreenshots.snap(context, "places133-" + p.name + "-" + p.level.dimension().identifier().getPath());
			FixedCamera.active = false;
		}
	}
}
