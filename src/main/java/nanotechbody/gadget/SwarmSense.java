package nanotechbody.gadget;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import nanotechbody.NanotechBody;
import nanotechbody.form.NanoAttachments;
import nanotechbody.hive.Hive;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureCheckResult;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import org.jspecify.annotations.Nullable;

/**
 * (1.33.1) What a Swarm Compass feels: the nearest Hive, where The Unbound lives, and in the End the nearest Lost Signal,
 * where the Echo rises. It asks the world's own noise for every place one could stand, nearest first, away from the
 * server's thread, so nobody notices; only the best few are then looked up in the world itself (land that was there
 * before the mod has none). What a player has beaten, or asked it to pass over, isn't felt any more.
 */
public final class SwarmSense {
	private SwarmSense() {
	}

	/** What there is to feel, and the structure it lives in. */
	public enum Kind {
		HIVE(Hive.KEY),
		SIGNAL(ResourceKey.create(Registries.STRUCTURE, Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "lost_signal")));

		final ResourceKey<Structure> key;

		Kind(final ResourceKey<Structure> key) {
			this.key = key;
		}
	}

	/** How far it feels (blocks). */
	public static final int REACH = 6400;
	/** How many it brings back at a time, and how far you go before it feels again. */
	private static final int WANT = 4;
	private static final int AGAIN = 96;
	/** The most places a player's nanites remember to pass over. */
	private static final int REMEMBER = 64;

	/** What one player's compass is at: kept while they're here. */
	private static final class Sense {
		@Nullable ResourceKey<Level> world;
		BlockPos from = BlockPos.ZERO;
		@Nullable CompletableFuture<List<BlockPos>> asking;
		@Nullable BlockPos at;
		boolean known;
		/** Someone wants to hear what comes back. */
		boolean tell;
		/** Places the noise would have one, but the world hasn't (older land). */
		final Set<Long> none = new HashSet<>();
		int rounds;
	}

	private static final Map<UUID, Sense> SENSES = new HashMap<>();
	/** (Tests: how often it asked, and how long the last search took.) */
	public static int asked;
	public static volatile long lastNanos;

	static void init() {
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> SENSES.remove(handler.player.getUUID()));
	}

	private static Holder.@Nullable Reference<Structure> structure(final ServerLevel level, final Kind kind) {
		return level.registryAccess().lookupOrThrow(Registries.STRUCTURE).get(kind.key).orElse(null);
	}

	/** How this world spreads them (null: it has none at all). */
	private static @Nullable RandomSpreadStructurePlacement spread(final ServerLevel level, final Kind kind) {
		final Holder.Reference<Structure> structure = structure(level, kind);
		if (structure == null || !level.structureManager().shouldGenerateStructures()) {
			return null;
		}
		for (StructurePlacement placement : level.getChunkSource().getGeneratorState().getPlacementsForStructure(structure)) {
			if (placement instanceof RandomSpreadStructurePlacement spread) {
				return spread;
			}
		}
		return null;
	}

	/** What there is to feel in this world (null: nothing). */
	public static @Nullable Kind kind(final ServerLevel level) {
		for (Kind kind : Kind.values()) {
			if (spread(level, kind) != null) {
				return kind;
			}
		}
		return null;
	}

	private static double far(final BlockPos a, final BlockPos b) {
		final double x = a.getX() - b.getX();
		final double z = a.getZ() - b.getZ();
		return Math.sqrt(x * x + z * z);
	}

	/** One place, as this player's nanites remember it: which world, and which chunk. */
	private static GlobalPos note(final ResourceKey<Level> world, final BlockPos at) {
		return GlobalPos.of(world, new BlockPos(SectionPos.blockToSectionCoord(at.getX()), 0, SectionPos.blockToSectionCoord(at.getZ())));
	}

	private static Set<Long> passed(final ServerPlayer player, final ResourceKey<Level> world) {
		final Set<Long> chunks = new HashSet<>();
		final List<GlobalPos> all = player.getAttached(NanoAttachments.COMPASS_PASSED);
		if (all != null) {
			for (GlobalPos one : all) {
				if (one.dimension().equals(world)) {
					chunks.add(chunk(one.pos().getX(), one.pos().getZ()));
				}
			}
		}
		return chunks;
	}

	private static long chunk(final int x, final int z) {
		return x & 0xFFFFFFFFL | (z & 0xFFFFFFFFL) << 32;
	}

	private static long chunkOf(final BlockPos at) {
		return chunk(SectionPos.blockToSectionCoord(at.getX()), SectionPos.blockToSectionCoord(at.getZ()));
	}

	/** Every place one could stand, nearest first (away from the server's thread: only the noise is asked, never the world). */
	private static List<BlockPos> search(final ServerLevel level, final Kind kind, final Structure structure, final RandomSpreadStructurePlacement spread,
		final BlockPos from, final Set<Long> without) {
		final long began = System.nanoTime();
		final ChunkGeneratorStructureState state = level.getChunkSource().getGeneratorState();
		final ChunkGenerator generator = level.getChunkSource().getGenerator();
		// (its own sampler: it remembers what it was last asked, so no two threads may share one)
		final Climate.Sampler climate = state.randomState().createClimateSampler(SamplerContext.builder().enableCaches().build());
		final var biomes = generator.getBiomeSource().createResolver(climate);
		final int spacing = spread.spacing();
		final int cell = spacing * 16;
		final int cellX = Math.floorDiv(SectionPos.blockToSectionCoord(from.getX()), spacing);
		final int cellZ = Math.floorDiv(SectionPos.blockToSectionCoord(from.getZ()), spacing);
		final Comparator<BlockPos> nearest = Comparator.comparingDouble(at -> far(at, from));
		final List<BlockPos> found = new ArrayList<>();
		for (int r = 0; r <= Math.max(2, REACH / cell); r++) {
			found.sort(nearest);
			if (found.size() >= WANT && far(found.get(WANT - 1), from) <= (r - 1.0) * cell) {
				// (nothing on this ring or beyond can be nearer)
				break;
			}
			for (int i = -r; i <= r; i++) {
				for (int j = -r; j <= r; j += Math.abs(i) == r ? 1 : Math.max(1, 2 * r)) {
					final ChunkPos chunk = spread.getPotentialStructureChunk(state.getLevelSeed(), (cellX + i) * spacing, (cellZ + j) * spacing);
					if (without.contains(chunk(chunk.x(), chunk.z())) || !spread.isStructureChunk(state, chunk.x(), chunk.z())) {
						continue;
					}
					if (kind == Kind.HIVE && !Hive.maybe(biomes::getNoiseBiome, chunk.getMiddleBlockX(), chunk.getMiddleBlockZ())) {
						// (a quick look at the climate first: no Deep Bloom there, no Hive)
						continue;
					}
					structure.findValidGenerationPoint(new Structure.GenerationContext(level.registryAccess(), generator, generator.getBiomeSource(), climate,
						state.randomState(), level.getStructureTemplateManager(), state.getLevelSeed(), chunk, level, structure.biomes()::contains))
						.ifPresent(stub -> found.add(stub.position().immutable()));
				}
			}
		}
		found.sort(nearest);
		lastNanos = System.nanoTime() - began;
		return found.size() > WANT ? new ArrayList<>(found.subList(0, WANT)) : found;
	}

	/** Does it really stand there (or will it, once that land is made)? */
	private static boolean stands(final ServerLevel level, final Structure structure, final StructurePlacement spread, final BlockPos at) {
		return level.structureManager().checkStructurePresence(ChunkPos.containing(at), structure, spread, false) != StructureCheckResult.START_NOT_PRESENT;
	}

	private static void ask(final ServerPlayer player, final ServerLevel level, final Sense sense) {
		final Kind kind = kind(level);
		sense.world = level.dimension();
		sense.from = player.blockPosition();
		sense.known = false;
		if (kind == null) {
			sense.at = null;
			sense.known = true;
			return;
		}
		final Structure structure = structure(level, kind).value();
		final RandomSpreadStructurePlacement spread = spread(level, kind);
		final BlockPos from = sense.from;
		final Set<Long> without = passed(player, level.dimension());
		without.addAll(sense.none);
		asked++;
		sense.asking = CompletableFuture.supplyAsync(() -> search(level, kind, structure, spread, from, without), Util.backgroundExecutor());
	}

	/** Once a tick for whoever carries a compass; what it points to right now (null: nothing, or it doesn't know yet). */
	static @Nullable BlockPos feel(final ServerPlayer player, final ServerLevel level) {
		final Sense sense = SENSES.computeIfAbsent(player.getUUID(), k -> new Sense());
		if (sense.world != level.dimension()) {
			sense.at = null;
			sense.asking = null;
			sense.none.clear();
			sense.rounds = 0;
			ask(player, level, sense);
		} else if (sense.asking != null && sense.asking.isDone()) {
			List<BlockPos> places;
			try {
				places = sense.asking.join();
			} catch (RuntimeException e) {
				NanotechBody.LOG.warn("The Swarm Compass couldn't look around", e);
				places = List.of();
			}
			sense.asking = null;
			final Kind kind = kind(level);
			BlockPos best = null;
			if (kind != null) {
				final Structure structure = structure(level, kind).value();
				final RandomSpreadStructurePlacement spread = spread(level, kind);
				for (BlockPos place : places) {
					if (stands(level, structure, spread, place)) {
						best = place;
						break;
					}
					sense.none.add(chunkOf(place));
				}
			}
			if (best == null && !places.isEmpty() && ++sense.rounds < 24) {
				// (all of them in older land: the next ones, then)
				ask(player, level, sense);
			} else {
				sense.at = best;
				sense.known = true;
				sense.rounds = 0;
				if (sense.tell) {
					sense.tell = false;
					SwarmCompassItem.tell(player, level, best);
				}
			}
		} else if (sense.asking == null && far(sense.from, player.blockPosition()) > AGAIN) {
			ask(player, level, sense);
		}
		return sense.at;
	}

	/** Has it an answer for where this player is (rather than still feeling about)? */
	static boolean known(final ServerPlayer player, final ServerLevel level) {
		final Sense sense = SENSES.get(player.getUUID());
		return sense != null && sense.world == level.dimension() && sense.known;
	}

	/** This one's needle, set to what it feels. */
	static void point(final ItemStack stack, final ServerLevel level, final @Nullable BlockPos at) {
		final LodestoneTracker was = stack.get(DataComponents.LODESTONE_TRACKER);
		if (at == null) {
			if (was != null) {
				stack.remove(DataComponents.LODESTONE_TRACKER);
			}
			return;
		}
		final GlobalPos to = GlobalPos.of(level.dimension(), at);
		if (was == null || was.target().isEmpty() || !was.target().get().equals(to)) {
			stack.set(DataComponents.LODESTONE_TRACKER, new LodestoneTracker(Optional.of(to), false));
		}
	}

	/** From now on this player's compasses pass over the one that stands here (beaten, or they asked for another). */
	public static void pass(final ServerPlayer player, final ServerLevel level, final BlockPos at) {
		final GlobalPos note = note(level.dimension(), at);
		final List<GlobalPos> was = player.getAttached(NanoAttachments.COMPASS_PASSED);
		if (was != null && was.contains(note)) {
			return;
		}
		final List<GlobalPos> now = was != null ? new ArrayList<>(was) : new ArrayList<>();
		now.add(note);
		while (now.size() > REMEMBER) {
			now.remove(0);
		}
		player.setAttached(NanoAttachments.COMPASS_PASSED, now);
		ask(player, level, SENSES.computeIfAbsent(player.getUUID(), k -> new Sense()));
	}

	/** Forgets what it was to pass over in this world: the nearest counts again. */
	static void forget(final ServerPlayer player, final ServerLevel level) {
		final List<GlobalPos> was = player.getAttached(NanoAttachments.COMPASS_PASSED);
		if (was != null) {
			final List<GlobalPos> now = new ArrayList<>(was);
			now.removeIf(one -> one.dimension().equals(level.dimension()));
			player.setAttached(NanoAttachments.COMPASS_PASSED, now);
		}
		ask(player, level, SENSES.computeIfAbsent(player.getUUID(), k -> new Sense()));
	}

	/** Has this player any it passes over here? */
	static boolean passes(final ServerPlayer player, final ServerLevel level) {
		return !passed(player, level.dimension()).isEmpty();
	}

	/** Says what it feels as soon as it knows (feeling anew, if it isn't at it already). */
	static void tell(final ServerPlayer player, final ServerLevel level) {
		final Sense sense = SENSES.computeIfAbsent(player.getUUID(), k -> new Sense());
		sense.tell = true;
		if (sense.asking == null) {
			ask(player, level, sense);
		}
	}
}
