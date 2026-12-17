package nanotechbody.bloom;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;

/**
 * Floating cubes (1.19.5): bits of the Bloom the nanites hold up in the air, 4 to 9 blocks over the ground: a shard (a
 * Lattice cube with a corner missing and a tuft of Glimleaf) or a little island (a slab of moss on dirt, with a Cube
 * Bloom growing on it).
 */
public record FloatingCubesFeature() implements Feature {
	public static final MapCodec<FloatingCubesFeature> CODEC = MapCodec.unit(FloatingCubesFeature::new);

	@Override
	public MapCodec<FloatingCubesFeature> codec() {
		return CODEC;
	}

	@Override
	public boolean place(final WorldGenLevel level, final ChunkGenerator chunkGenerator, final RandomSource random, final BlockPos origin) {
		final BlockPos middle = origin.above(4 + random.nextInt(6));
		for (int x = -2; x <= 2; x++) {
			for (int y = -1; y <= 3; y++) {
				for (int z = -2; z <= 2; z++) {
					if (!level.getBlockState(middle.offset(x, y, z)).isAir()) {
						return false;
					}
				}
			}
		}
		if (random.nextInt(5) < 3) {
			// a shard: 2 by 2 by 2 of Lattice, one corner gone, a tuft on top
			final int gone = random.nextInt(8);
			for (int i = 0; i < 8; i++) {
				if (i != gone) {
					level.setBlock(middle.offset(i & 1, i >> 1 & 1, i >> 2 & 1), Bloom.LATTICE.defaultBlockState(), 2);
				}
			}
			level.setBlock(middle.offset(random.nextInt(2), 2, random.nextInt(2)), BloomShapes.leaf(), 2);
		} else {
			// a little island: a plus of moss on dirt, a bloom on it
			final int[][] plus = {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}};
			for (int[] p : plus) {
				level.setBlock(middle.offset(p[0], 0, p[1]), Bloom.BLOOM_MOSS.defaultBlockState(), 2);
			}
			level.setBlock(middle.below(), Blocks.DIRT.defaultBlockState(), 2);
			level.setBlock(middle.above(), Bloom.CUBE_BLOOM.defaultBlockState(), 2);
		}
		return true;
	}
}
