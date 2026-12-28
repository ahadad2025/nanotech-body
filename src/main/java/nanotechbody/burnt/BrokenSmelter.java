package nanotechbody.burnt;

import com.mojang.serialization.MapCodec;
import java.util.Optional;
import nanotechbody.Versions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationContext;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationStub;
import net.minecraft.world.level.levelgen.structure.Structure.StructureSettings;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

public class BrokenSmelter extends Structure {
	public static final MapCodec<BrokenSmelter> CODEC = simpleCodec(BrokenSmelter::new);
	public static final StructureType<BrokenSmelter> TYPE = Registry.register(
		BuiltInRegistries.STRUCTURE_TYPE, Identifier.fromNamespaceAndPath("nanotechbody", "broken_smelter"), () -> CODEC
	);
	public static final StructurePieceType PIECE = Registry.register(
		BuiltInRegistries.STRUCTURE_PIECE, Identifier.fromNamespaceAndPath("nanotechbody", "broken_smelter"), (StructurePieceType.ContextlessType) BrokenSmelterPiece::new
	);

	public BrokenSmelter(final StructureSettings settings) {
		super(settings);
	}

	@Override
	protected Optional<GenerationStub> findGenerationPoint(final GenerationContext context) {
		ChunkPos chunk = context.chunkPos();
		BlockPos best = null;
		int least = 7;

		for (int k = 0; k < 6; k++) {
			int x = chunk.getMinBlockX() + context.random().nextInt(16);
			int z = chunk.getMinBlockZ() + context.random().nextInt(16);
			int y = Versions.floorBelow(context, x, z, 40 + context.random().nextInt(60), 10);
			if (y >= 34) {
				int low = y;
				int high = y;

				for (int side = 0; side < 4; side++) {
					int there = Versions.floorBelow(context, x + (side == 0 ? 7 : (side == 1 ? -7 : 0)), z + (side == 2 ? 7 : (side == 3 ? -7 : 0)), y + 6, 4);
					low = Math.min(low, there);
					high = Math.max(high, there);
				}

				if (low > 32 && high - low < least) {
					least = high - low;
					best = new BlockPos(x, (y + low) / 2, z);
				}
			}
		}

		if (best == null) {
			return Optional.empty();
		}

		BlockPos at = best;
		return Optional.of(new GenerationStub(at, pieces -> pieces.addPiece(new BrokenSmelterPiece(at.getX(), at.getY(), at.getZ()))));
	}

	@Override
	public StructureType<?> type() {
		return TYPE;
	}

	static void init() {
	}
}
