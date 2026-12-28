package nanotechbody.bloom;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Plane;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

public final class PoolFlow {
	public static final IntegerProperty FLOW = IntegerProperty.create("flow", 0, 4);
	public static final int REACH = 3;
	public static final int FALLS = 4;
	public static final EnumProperty<Direction> WAY = BlockStateProperties.HORIZONTAL_FACING;
	private static final int SPREAD = 12;
	private static final int DROP = 5;
	private static final int DRAIN = 7;
	private static final int[] HIGH = new int[]{14, 10, 7, 4, 16};
	private static final VoxelShape[] SHAPES = new VoxelShape[HIGH.length];

	private PoolFlow() {
	}

	public static boolean pool(final BlockState state) {
		return state.getBlock() instanceof NanitePoolBlock;
	}

	public static boolean source(final BlockState state) {
		return pool(state) && state.getValue(FLOW) == 0;
	}

	public static int high(final BlockState state) {
		return HIGH[state.getValue(FLOW)];
	}

	public static VoxelShape shape(final BlockState state) {
		return SHAPES[state.getValue(FLOW)];
	}

	static int soon(final BlockState state, final boolean placed) {
		return state.getValue(FLOW) == 4 ? 5 : (placed ? 12 : 7);
	}

	static boolean open(final BlockGetter level, final BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return !pool(state) && state.canBeReplaced() && state.getFluidState().isEmpty();
	}

	private static boolean rests(final BlockGetter level, final BlockPos pos) {
		BlockState below = level.getBlockState(pos.below());
		return pool(below) ? below.getValue(FLOW) == 0 : !open(level, pos.below());
	}

	private static int out(final BlockState state) {
		int flow = state.getValue(FLOW);
		return flow == 4 ? 0 : flow;
	}

	static void step(BlockState state, final ServerLevel level, final BlockPos pos) {
		if (state.getValue(FLOW) != 0) {
			BlockState now = fed(level, pos, state);
			if (now == null) {
				level.sendParticles(ParticleTypes.GLOW, pos.getX() + 0.5, pos.getY() + 0.2, pos.getZ() + 0.5, 2, 0.3, 0.1, 0.3, 0.01);
				level.removeBlock(pos, false);
				return;
			}

			if (now != state) {
				level.setBlock(pos, now, 3);
				state = now;
			}
		}

		if (open(level, pos.below())) {
			run(level, pos.below(), state, 4, state.getValue(WAY));
		} else if (rests(level, pos) && out(state) < 3) {
			boolean edge = false;

			for (Direction side : Plane.HORIZONTAL) {
				BlockPos to = pos.relative(side);
				edge |= level.isLoaded(to) && open(level, to) && open(level, to.below());
			}

			for (Direction side : Plane.HORIZONTAL) {
				BlockPos to = pos.relative(side);
				if (level.isLoaded(to) && open(level, to) && (!edge || open(level, to.below()))) {
					run(level, to, state, out(state) + 1, side);
				}
			}
		}
	}

	private static @Nullable BlockState fed(final ServerLevel level, final BlockPos pos, final BlockState state) {
		BlockState above = level.getBlockState(pos.above());
		if (pool(above)) {
			return state.setValue(FLOW, 4).setValue(WAY, above.getValue(WAY));
		}

		int least = 4;
		Direction way = state.getValue(WAY);

		for (Direction side : Plane.HORIZONTAL) {
			BlockPos by = pos.relative(side);
			BlockState one = level.getBlockState(by);
			if (pool(one) && out(one) + 1 <= least && out(one) < 3 && rests(level, by) && (out(one) + 1 < least || side.getOpposite() == state.getValue(WAY))) {
				least = out(one) + 1;
				way = side.getOpposite();
			}
		}

		return least > 3 ? null : state.setValue(FLOW, least).setValue(WAY, way);
	}

	private static void run(final ServerLevel level, final BlockPos to, final BlockState from, final int flow, final Direction way) {
		if (!level.getBlockState(to).isAir()) {
			level.destroyBlock(to, true);
		}

		level.setBlock(to, from.setValue(NanitePoolBlock.FROZEN, false).setValue(FLOW, flow).setValue(WAY, way), 3);
	}

	static {
		for (int k = 0; k < HIGH.length; k++) {
			SHAPES[k] = Block.box(0.0, 0.0, 0.0, 16.0, HIGH[k], 16.0);
		}
	}
}
