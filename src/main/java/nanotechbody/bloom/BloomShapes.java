package nanotechbody.bloom;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

/** What the Bloom's growing shapes share: what they may grow into, and clusters of glimleaf. */
final class BloomShapes {
	private BloomShapes() {
	}

	/** May a shape grow here (air, or something soft like grass or a flower)? */
	static boolean free(final WorldGenLevel level, final BlockPos pos) {
		final BlockState state = level.getBlockState(pos);
		return state.isAir() || state.canBeReplaced() && !state.liquid() || state.is(BlockTags.LEAVES) && !state.is(Bloom.GLIMLEAF);
	}

	static void set(final WorldGenLevel level, final BlockPos pos, final BlockState state) {
		if (free(level, pos)) {
			level.setBlock(pos, state, 2);
		}
	}

	static BlockState leaf() {
		return Bloom.GLIMLEAF.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
	}

	/** Is this good ground to grow from? */
	static boolean ground(final BlockState state) {
		return state.is(Bloom.BLOOM_MOSS) || state.is(Blocks.GRASS_BLOCK) || state.is(BlockTags.DIRT);
	}

	/**
	 * A cluster of glimleaf cubes round `middle`: a box (2 to 4 across, 2 or 3 high) with its corners nibbled off, and a few
	 * loose cubes beside it.
	 */
	static void cluster(final WorldGenLevel level, final BlockPos middle, final RandomSource random, final int size) {
		final int sx = size;
		final int sy = 2 + random.nextInt(2);
		final int sz = Math.max(2, size + random.nextInt(3) - 1);
		final int x0 = middle.getX() - sx / 2;
		final int y0 = middle.getY() - sy / 2;
		final int z0 = middle.getZ() - sz / 2;
		for (int x = 0; x < sx; x++) {
			for (int y = 0; y < sy; y++) {
				for (int z = 0; z < sz; z++) {
					final boolean cornerX = x == 0 || x == sx - 1;
					final boolean cornerY = y == 0 || y == sy - 1;
					final boolean cornerZ = z == 0 || z == sz - 1;
					if (cornerX && cornerY && cornerZ && random.nextInt(3) != 0) {
						continue;
					}
					set(level, new BlockPos(x0 + x, y0 + y, z0 + z), leaf());
				}
			}
		}
		for (int i = 0; i < 1 + random.nextInt(3); i++) {
			final BlockPos loose = new BlockPos(x0 - 1 + random.nextInt(sx + 2), y0 + random.nextInt(sy + 1), z0 - 1 + random.nextInt(sz + 2));
			set(level, loose, leaf());
		}
	}
}
