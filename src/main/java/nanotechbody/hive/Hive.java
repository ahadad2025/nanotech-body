package nanotechbody.hive;

import com.mojang.serialization.MapCodec;
import java.util.Optional;
import java.util.OptionalInt;
import nanotechbody.NanotechBody;
import nanotechbody.bloom.BloomKeys;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/**
 * The Hive (1.29.0): the nanites' own nest, deep in the Deep Bloom (about one in four has one). Halls of cells like a
 * honeycomb, lit along their seams by Lattice, round a domed arena: four Nanite Pools at the arena's edge, a Glimmer Jar
 * standing on a pedestal by each, and in the Hive's biggest cell, the Hive Vault. Walk into the arena while the four jars
 * stand and the Hive's swarm rises out of the pools (see HiveRules, HiveSwarm). Built in code, block by block: see
 * HivePiece. /locate structure nanotechbody:hive finds one.
 */
public class Hive extends Structure {
	public static final MapCodec<Hive> CODEC = simpleCodec(Hive::new);

	public static final ResourceKey<Structure> KEY = ResourceKey.create(Registries.STRUCTURE, id("hive"));
	public static final StructureType<Hive> TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, id("hive"), () -> CODEC);
	public static final StructurePieceType PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, id("hive"),
		(StructurePieceType.ContextlessType) HivePiece::new);

	/**
	 * How far under the ground its floor goes, tried in this order: the first that's in the Deep Bloom (in the middle, and
	 * at three of the four points 14 blocks out) is where it's built.
	 */
	private static final int[] DOWN = {48, 56, 40, 64};
	private static final int OUT = 14;

	public Hive(final StructureSettings settings) {
		super(settings);
	}

	static Identifier id(final String name) {
		return Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, name);
	}

	/** A biome lookup by quarter-block (the game's own resolvers, whichever kind this version has). */
	@FunctionalInterface
	public interface Biomes {
		Holder<Biome> at(int quartX, int quartY, int quartZ);
	}

	private static boolean deep(final Biomes biomes, final int x, final int y, final int z) {
		return biomes.at(QuartPos.fromBlock(x), QuartPos.fromBlock(y), QuartPos.fromBlock(z)).is(BloomKeys.DEEP);
	}

	/** (1.33.1) A quick look for the Swarm Compass: could one be here at all? (The Deep Bloom, at the depths a Hive lies in.) */
	public static boolean maybe(final Biomes biomes, final int x, final int z) {
		return deep(biomes, x, 24, z) || deep(biomes, x, 72, z) || deep(biomes, x, -8, z);
	}

	/** Where a Hive's floor would go with its middle here (or none: not in the Deep Bloom, or too near the bottom). */
	public static OptionalInt floorAt(final ChunkGenerator generator, final LevelHeightAccessor height, final RandomState random, final Biomes biomes,
		final int x, final int z) {
		final int ground = generator.getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, height, random);
		for (int down : DOWN) {
			final int floor = ground - down;
			if (floor < height.getMinY() + 10) {
				continue;
			}
			final int y = floor + 5;
			if (!deep(biomes, x, y, z)) {
				continue;
			}
			int around = 0;
			around += deep(biomes, x + OUT, y, z) ? 1 : 0;
			around += deep(biomes, x - OUT, y, z) ? 1 : 0;
			around += deep(biomes, x, y, z + OUT) ? 1 : 0;
			around += deep(biomes, x, y, z - OUT) ? 1 : 0;
			if (around >= 3) {
				return OptionalInt.of(floor);
			}
		}
		return OptionalInt.empty();
	}

	@Override
	protected Optional<GenerationStub> findGenerationPoint(final GenerationContext context) {
		final ChunkPos chunk = context.chunkPos();
		final int x = chunk.getMiddleBlockX();
		final int z = chunk.getMiddleBlockZ();
		final var resolver = context.biomeSource().createResolver(context.climateSampler());
		final OptionalInt floor = floorAt(context.chunkGenerator(), context.heightAccessor(), context.randomState(), resolver::getNoiseBiome, x, z);
		if (floor.isEmpty()) {
			return Optional.empty();
		}
		final int y = floor.getAsInt();
		return Optional.of(new GenerationStub(new BlockPos(x, y + 5, z), pieces -> pieces.addPiece(new HivePiece(context.random(), x, y, z))));
	}

	@Override
	public StructureType<?> type() {
		return TYPE;
	}

	public static void init() {
		// (the fields above register themselves when this class loads; the rest of the Hive's things with them)
		HiveContent.init();
	}
}
