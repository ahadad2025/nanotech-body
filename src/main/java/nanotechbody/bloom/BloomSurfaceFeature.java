package nanotechbody.bloom;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;

/** The Bloom's ground (1.19.5): over its whole biome, the grass on top is Bloom Moss (run once a chunk, last of all). */
public record BloomSurfaceFeature() implements Feature {
	public static final MapCodec<BloomSurfaceFeature> CODEC = MapCodec.unit(BloomSurfaceFeature::new);

	@Override
	public MapCodec<BloomSurfaceFeature> codec() {
		return CODEC;
	}

	@Override
	public boolean place(final WorldGenLevel level, final ChunkGenerator chunkGenerator, final RandomSource random, final BlockPos origin) {
		final int x0 = origin.getX() & ~15;
		final int z0 = origin.getZ() & ~15;
		final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
		boolean any = false;
		for (int x = x0; x < x0 + 16; x++) {
			for (int z = z0; z < z0 + 16; z++) {
				final int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
				at.set(x, top, z);
				if (level.getBlockState(at).is(Blocks.GRASS_BLOCK) && level.getBiome(at).is(Bloom.BIOME)) {
					level.setBlock(at, Bloom.BLOOM_MOSS.defaultBlockState(), 2);
					any = true;
				}
			}
		}
		return any;
	}
}
