package nanotechbody.world;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationContext;

public final class DryLand {
	private static final int WET = Integer.MIN_VALUE;
	private static final double ASIDE = 9.0;

	private DryLand() {
	}

	public static Optional<BlockPos> near(final GenerationContext context, final int x, final int z, final int half) {
		for (int k = 0; k < 9; k++) {
			int atX = x + (k == 0 ? 0 : (int)Math.round(9.0 * Math.cos(k * Math.PI / 4.0)));
			int atZ = z + (k == 0 ? 0 : (int)Math.round(9.0 * Math.sin(k * Math.PI / 4.0)));
			int y = height(context, atX, atZ);
			if (y != Integer.MIN_VALUE && dry(context, atX, atZ, half + 1)) {
				return Optional.of(new BlockPos(atX, y, atZ));
			}
		}

		return Optional.empty();
	}

	private static boolean dry(final GenerationContext context, final int x, final int z, final int half) {
		for (int k = 0; k < 25; k++) {
			if (height(context, x + (k % 5 - 2) * half / 2, z + (k / 5 - 2) * half / 2) == Integer.MIN_VALUE) {
				return false;
			}
		}

		return true;
	}

	private static int height(final GenerationContext context, final int x, final int z) {
		int surface = context.chunkGenerator().getFirstFreeHeight(x, z, Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
		int floor = context.chunkGenerator().getFirstFreeHeight(x, z, Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
		return surface == floor && surface > context.chunkGenerator().getSeaLevel() ? surface : Integer.MIN_VALUE;
	}
}
