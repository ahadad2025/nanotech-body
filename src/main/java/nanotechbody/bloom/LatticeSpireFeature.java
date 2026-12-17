package nanotechbody.bloom;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;

/**
 * A lattice spire (1.19.5): a slim dark pylon the nanites raised, 8 to 15 blocks tall: deepslate tiles on a little
 * platform, a ring of Lattice round it every few blocks, and a lit tip (now and then a Glimmer Jar).
 */
public record LatticeSpireFeature() implements Feature {
	public static final MapCodec<LatticeSpireFeature> CODEC = MapCodec.unit(LatticeSpireFeature::new);

	@Override
	public MapCodec<LatticeSpireFeature> codec() {
		return CODEC;
	}

	@Override
	public boolean place(final WorldGenLevel level, final ChunkGenerator chunkGenerator, final RandomSource random, final BlockPos origin) {
		if (!BloomShapes.ground(level.getBlockState(origin.below()))) {
			return false;
		}
		final int height = 8 + random.nextInt(8);
		for (int y = 0; y <= height + 1; y++) {
			if (!BloomShapes.free(level, origin.above(y))) {
				return false;
			}
		}
		// the platform
		for (int x = -1; x <= 1; x++) {
			for (int z = -1; z <= 1; z++) {
				level.setBlock(origin.offset(x, -1, z), Blocks.POLISHED_DEEPSLATE.defaultBlockState(), 2);
			}
		}
		for (int y = 0; y < height; y++) {
			final BlockPos at = origin.above(y);
			level.setBlock(at, (y % 4 == 3 ? Bloom.LATTICE : Blocks.DEEPSLATE_TILES).defaultBlockState(), 2);
			if (y % 4 == 2 && y > 0 && y < height - 2) {
				// a ring of Lattice round it
				for (int x = -1; x <= 1; x++) {
					for (int z = -1; z <= 1; z++) {
						if ((x != 0 || z != 0) && (x == 0 || z == 0 || random.nextBoolean())) {
							BloomShapes.set(level, at.offset(x, 0, z), Bloom.LATTICE.defaultBlockState());
						}
					}
				}
			}
		}
		final BlockPos tip = origin.above(height);
		level.setBlock(tip, Bloom.LATTICE.defaultBlockState(), 2);
		if (random.nextInt(4) == 0) {
			level.setBlock(tip.above(), Bloom.GLIMMER_JAR.defaultBlockState().setValue(LanternBlock.HANGING, false), 2);
		}
		return true;
	}
}
