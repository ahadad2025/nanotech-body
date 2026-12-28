package nanotechbody.lost;

import com.mojang.serialization.MapCodec;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationContext;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationStub;
import net.minecraft.world.level.levelgen.structure.Structure.StructureSettings;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

public class LostSignal extends Structure {
	public static final MapCodec<LostSignal> CODEC = simpleCodec(LostSignal::new);
	public static final StructureType<LostSignal> TYPE = Registry.register(
		BuiltInRegistries.STRUCTURE_TYPE, Identifier.fromNamespaceAndPath("nanotechbody", "lost_signal"), () -> CODEC
	);
	public static final StructurePieceType PIECE = Registry.register(
		BuiltInRegistries.STRUCTURE_PIECE, Identifier.fromNamespaceAndPath("nanotechbody", "lost_signal"), (StructurePieceType.ContextlessType) LostSignalPiece::new
	);
	private static final int FROM_THE_MIDDLE = 200;
	private static final int HANGS = 64;

	public LostSignal(final StructureSettings settings) {
		super(settings);
	}

	@Override
	protected Optional<GenerationStub> findGenerationPoint(final GenerationContext context) {
		int x = context.chunkPos().getMiddleBlockX();
		int z = context.chunkPos().getMiddleBlockZ();
		int low = 1000;
		int high = 0;

		for (int k = 0; k < 9; k++) {
			int y = context.chunkGenerator()
				.getFirstOccupiedHeight(x + (k % 3 - 1) * 13, z + (k / 3 - 1) * 13, Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
			low = Math.min(low, y);
			high = Math.max(high, y);
		}

		if ((long)x * x + (long)z * z < 40000L) {
			return Optional.empty();
		}

		BlockPos at = new BlockPos(x, low >= 45 && high - low <= 14 ? (low + high) / 2 : (high < 45 ? 64 : high), z);
		return Optional.of(new GenerationStub(at, pieces -> pieces.addPiece(new LostSignalPiece(at.getX(), at.getY(), at.getZ()))));
	}

	@Override
	public StructureType<?> type() {
		return TYPE;
	}

	static void init() {
	}
}
