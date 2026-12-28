package nanotechbody.bloom;

import com.mojang.serialization.MapCodec;
import java.util.Optional;
import nanotechbody.NanotechBody;
import nanotechbody.world.DryLand;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationContext;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationStub;
import net.minecraft.world.level.levelgen.structure.Structure.StructureSettings;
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
		ChunkPos chunk = context.chunkPos();
		int x = chunk.getMiddleBlockX();
		int z = chunk.getMiddleBlockZ();
		return DryLand.near(context, x, z, 10)
			.map(at -> new GenerationStub(at, pieces -> pieces.addPiece(new BloomHeartPiece(context.random(), at.getX(), at.getY(), at.getZ()))));
	}

	@Override
	public StructureType<?> type() {
		return TYPE;
	}

	static void init() {
		// (the fields above register themselves when this class loads)
	}
}
