package nanotechbody.bloom;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * A Bloom Core (1.19.5): what a bloom grows from, found floating over the pedestal of a Bloom Heart. Wherever it is, the
 * grass round it (6 blocks) slowly turns to Bloom Moss, and now and then a Cube Bloom comes up on the moss; motes of
 * light rise from it.
 */
public class BloomCoreBlock extends Block {
	/** How far round it the ground blooms (blocks). */
	public static final int REACH = 6;

	public BloomCoreBlock(final Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(Placed.PLACED, false));
	}

	@Override
	protected void createBlockStateDefinition(final net.minecraft.world.level.block.state.StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(Placed.PLACED);
	}

	/** (1.32.0) Set down by someone: it remembers (see Placed). What blooms round it grew there. */
	@Override
	public @org.jspecify.annotations.Nullable BlockState getStateForPlacement(final net.minecraft.world.item.context.BlockPlaceContext context) {
		return Placed.by(super.getStateForPlacement(context), context);
	}

	@Override
	protected void randomTick(final BlockState state, final ServerLevel level, final BlockPos pos, final RandomSource random) {
		final int x = pos.getX() + random.nextInt(REACH * 2 + 1) - REACH;
		final int z = pos.getZ() + random.nextInt(REACH * 2 + 1) - REACH;
		final int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
		if (Math.abs(top - pos.getY()) > REACH) {
			return;
		}
		final BlockPos ground = new BlockPos(x, top, z);
		final BlockState there = level.getBlockState(ground);
		if (there.is(Blocks.GRASS_BLOCK)) {
			level.setBlockAndUpdate(ground, Bloom.BLOOM_MOSS.defaultBlockState());
		} else if (there.is(Bloom.BLOOM_MOSS) && level.getBlockState(ground.above()).isAir() && random.nextInt(4) == 0) {
			level.setBlockAndUpdate(ground.above(), Bloom.CUBE_BLOOM.defaultBlockState());
		}
	}

	@Override
	public void animateTick(final BlockState state, final Level level, final BlockPos pos, final RandomSource random) {
		for (int i = 0; i < 2; i++) {
			level.addParticle(new DustParticleOptions(random.nextInt(5) == 0 ? 0xE8FFFF : Bloom.CYAN, 0.6F + random.nextFloat() * 0.4F),
				pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 1.4, pos.getY() + 0.5 + (random.nextDouble() - 0.5) * 1.4,
				pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 1.4, 0.0, 0.03, 0.0);
		}
	}
}
