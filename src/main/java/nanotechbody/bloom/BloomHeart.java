package nanotechbody.bloom;

import com.mojang.serialization.MapCodec;
import java.util.Optional;
import nanotechbody.NanotechBody;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/**
 * A Bloom Heart (1.19.5): the ruin a bloom grows from, only in the Nanite Bloom. A round court sunk into the ground,
 * floored in deepslate tiles with lines of Lattice running out from the middle like spokes; six dark pylons round it, lit
 * at the top; in the middle, on a pedestal, the Bloom Core floating; a chest, and a lectern with the researcher's Bloom
 * notes. Sentries keep watch over it and Shardlings drift about it (and more come at night). Built in code, block by
 * block: see BloomHeartPiece.
 */
public class BloomHeart extends Structure {
	public static final MapCodec<BloomHeart> CODEC = simpleCodec(BloomHeart::new);

	public static final StructureType<BloomHeart> TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE,
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "bloom_heart"), () -> CODEC);
	public static final StructurePieceType PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE,
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "bloom_heart"), (StructurePieceType.ContextlessType) BloomHeartPiece::new);

	public BloomHeart(final StructureSettings settings) {
		super(settings);
	}

	@Override
	protected Optional<GenerationStub> findGenerationPoint(final GenerationContext context) {
		final ChunkPos chunk = context.chunkPos();
		final int x = chunk.getMiddleBlockX();
		final int z = chunk.getMiddleBlockZ();
		final int surface = context.chunkGenerator().getFirstFreeHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
		final int floor = context.chunkGenerator().getFirstFreeHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
		if (surface != floor || surface <= context.chunkGenerator().getSeaLevel()) {
			return Optional.empty();
		}
		return Optional.of(new GenerationStub(new BlockPos(x, surface, z), pieces -> pieces.addPiece(new BloomHeartPiece(context.random(), x, surface, z))));
	}

	@Override
	public StructureType<?> type() {
		return TYPE;
	}

	static void init() {
		// (the fields above register themselves when this class loads)
	}
}
