package nanotechbody.bloom;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;

/**
 * A lattice tree (1.19.5): the Bloom's trees, grown by nanites, not wood: a trunk of glowing Lattice, branches that go
 * straight out and turn straight up at right angles, and cube-cluster canopies of Glimleaf at their ends and on top.
 * 5 to 7 blocks of trunk; also what a Lattice Seedling grows into.
 */
public record LatticeTreeFeature() implements Feature {
	public static final MapCodec<LatticeTreeFeature> CODEC = MapCodec.unit(LatticeTreeFeature::new);

	@Override
	public MapCodec<LatticeTreeFeature> codec() {
		return CODEC;
	}

	@Override
	public boolean place(final WorldGenLevel level, final ChunkGenerator chunkGenerator, final RandomSource random, final BlockPos origin) {
		if (!BloomShapes.ground(level.getBlockState(origin.below()))) {
			return false;
		}
		final int height = 5 + random.nextInt(3);
		for (int y = 0; y <= height + 2; y++) {
			if (!BloomShapes.free(level, origin.above(y)) && !(y == 0 && level.getBlockState(origin).is(Bloom.LATTICE_SEEDLING))) {
				return false;
			}
		}
		level.setBlock(origin.below(), Bloom.BLOOM_MOSS.defaultBlockState(), 2);
		for (int y = 0; y < height; y++) {
			level.setBlock(origin.above(y), Bloom.LATTICE.defaultBlockState(), 2);
		}
		// branches: out, then up, a canopy at the end of each
		final int branches = 2 + random.nextInt(2);
		Direction last = null;
		for (int b = 0; b < branches; b++) {
			Direction way = Direction.Plane.HORIZONTAL.getRandomDirection(random);
			if (way == last) {
				way = way.getClockWise();
			}
			last = way;
			final int from = 2 + random.nextInt(Math.max(1, height - 3));
			final int out = 2 + random.nextInt(2);
			final int up = 1 + random.nextInt(2);
			BlockPos at = origin.above(from);
			for (int i = 0; i < out; i++) {
				at = at.relative(way);
				BloomShapes.set(level, at, Bloom.LATTICE.defaultBlockState());
			}
			for (int i = 0; i < up; i++) {
				at = at.above();
				BloomShapes.set(level, at, Bloom.LATTICE.defaultBlockState());
			}
			BloomShapes.cluster(level, at.above(), random, 2 + random.nextInt(2));
		}
		// the crown
		BloomShapes.cluster(level, origin.above(height), random, 3 + random.nextInt(2));
		return true;
	}
}
