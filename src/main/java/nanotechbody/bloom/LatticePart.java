package nanotechbody.bloom;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import nanotechbody.form.NanoAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DiodeBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

public abstract class LatticePart extends TransparentBlock {
	public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;
	public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
	private static final Direction[] SIDES = Direction.values();

	protected LatticePart(final Properties properties) {
		super(properties);
	}

	static @Nullable BlockState with(final ItemStack stack, final Player player) {
		if (stack.isEmpty()) {
			return null;
		}

		Block block = switch (BuiltInRegistries.ITEM.getKey(stack.getItem()).toString()) {
			case "minecraft:repeater" -> Bloom.LATTICE_REPEATER;
			case "minecraft:comparator" -> Bloom.LATTICE_COMPARATOR;
			case "minecraft:redstone_torch" -> Bloom.LATTICE_TORCH;
			case "minecraft:observer" -> Bloom.LATTICE_OBSERVER;
			default -> null;
		};
		Direction way = Direction.orderedByNearest(player)[0];
		if (block != null) {
			return block.defaultBlockState().setValue(FACING, way);
		}

		int bulb = LatticePart.Bulb.KINDS.indexOf(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
		return bulb < 0 ? null : Bloom.LATTICE_BULB.defaultBlockState().setValue(FACING, way).setValue(LatticePart.Bulb.KIND, bulb);
	}

	@Override
	protected BlockState rotate(final BlockState state, final Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(final BlockState state, final Mirror mirror) {
		return state.rotate(mirror.getRotation(state.getValue(FACING)));
	}

	@Override
	protected VoxelShape getCollisionShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return context instanceof EntityCollisionContext entity && entity.getEntity() instanceof Player player && NanoAttachments.latticeRiding(player)
			? Shapes.empty()
			: super.getCollisionShape(state, level, pos, context);
	}

	static int behind(final Level level, final BlockPos pos, final BlockState state) {
		Direction back = state.getValue(FACING).getOpposite();
		return level.getSignal(pos.relative(back), back);
	}

	void tell(final Level level, final BlockPos pos, final Direction out) {
		level.updateNeighborsAt(pos, this);
		level.updateNeighborsAt(pos.relative(out), this);
	}

	abstract void check(final ServerLevel var1, final BlockPos var2, final BlockState var3);

	abstract int gives(final BlockState var1, final Direction var2);

	Direction out(final BlockState state) {
		return state.getValue(FACING);
	}

	@Override
	protected void onPlace(final BlockState state, final Level level, final BlockPos pos, final BlockState old, final boolean moved) {
		if (!old.is(this) && level instanceof ServerLevel server) {
			this.check(server, pos, state);
			this.tell(level, pos, this.out(state));
		}
	}

	@Override
	protected void affectNeighborsAfterRemoval(final BlockState state, final ServerLevel level, final BlockPos pos, final boolean moved) {
		if (!moved) {
			this.tell(level, pos, this.out(state));
		}
	}

	@Override
	protected void neighborChanged(final BlockState state, final Level level, final BlockPos pos, final Block block, @Nullable final Orientation orientation, final boolean moved) {
		if (level instanceof ServerLevel server) {
			this.check(server, pos, state);
		}
	}

	@Override
	protected boolean isSignalSource(final BlockState state) {
		return true;
	}

	@Override
	protected int getSignal(final BlockState state, final BlockGetter level, final BlockPos pos, final Direction direction) {
		return this.gives(state, direction.getOpposite());
	}

	@Override
	protected int getDirectSignal(final BlockState state, final BlockGetter level, final BlockPos pos, final Direction direction) {
		return direction.getOpposite() == this.out(state) ? this.gives(state, this.out(state)) : 0;
	}

	static int intoSide(final Level level, final BlockPos pos, final Direction side) {
		BlockPos at = pos.relative(side);
		BlockState state = level.getBlockState(at);
		return !(state.getBlock() instanceof DiodeBlock)
				&& !(state.getBlock() instanceof LatticePart.Repeater)
				&& !(state.getBlock() instanceof LatticePart.Comparator)
			? 0
			: state.getSignal(level, at, side);
	}

	public static final class Bulb extends LatticePart {
		public static final BooleanProperty LIT = BlockStateProperties.LIT;
		public static final IntegerProperty KIND = IntegerProperty.create("kind", 0, 7);
		static final List<String> KINDS = List.of(
			"minecraft:copper_bulb",
			"minecraft:exposed_copper_bulb",
			"minecraft:weathered_copper_bulb",
			"minecraft:oxidized_copper_bulb",
			"minecraft:waxed_copper_bulb",
			"minecraft:waxed_exposed_copper_bulb",
			"minecraft:waxed_weathered_copper_bulb",
			"minecraft:waxed_oxidized_copper_bulb"
		);
		private static final int[] LIGHT = new int[]{15, 12, 8, 4};

		public Bulb(final Properties properties) {
			super(properties);
			this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false).setValue(POWERED, false).setValue(KIND, 0));
		}

		@Override
		protected void createBlockStateDefinition(final Builder<Block, BlockState> builder) {
			builder.add(FACING, LIT, POWERED, KIND);
		}

		static int light(final BlockState state) {
			return state.getValue(LIT) ? LIGHT[state.getValue(KIND) & 3] : 6;
		}

		@Override
		void check(final ServerLevel level, final BlockPos pos, final BlockState state) {
			boolean in = behind(level, pos, state) > 0;
			if (in != state.getValue(POWERED)) {
				boolean lit = in ? !state.getValue(LIT) : state.getValue(LIT);
				level.setBlock(pos, state.setValue(POWERED, in).setValue(LIT, lit), 2);
				if (lit != state.getValue(LIT)) {
					level.playSound(null, pos, lit ? SoundEvents.COPPER_BULB_TURN_ON : SoundEvents.COPPER_BULB_TURN_OFF, SoundSource.BLOCKS, 1.0F, 1.0F);
					this.tell(level, pos, state.getValue(FACING));
				}
			}
		}

		@Override
		int gives(final BlockState state, final Direction to) {
			return state.getValue(LIT) && to == state.getValue(FACING) ? 15 : 0;
		}
	}

	public static final class Comparator extends LatticePart {
		public static final BooleanProperty SUBTRACT = BooleanProperty.create("subtract");
		public static final IntegerProperty POWER = BlockStateProperties.POWER;

		public Comparator(final Properties properties) {
			super(properties);
			this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(SUBTRACT, false).setValue(POWER, 0));
		}

		@Override
		protected void createBlockStateDefinition(final Builder<Block, BlockState> builder) {
			builder.add(FACING, SUBTRACT, POWER);
		}

		@Override
		protected InteractionResult useWithoutItem(final BlockState state, final Level level, final BlockPos pos, final Player player, final BlockHitResult hit) {
			if (level instanceof ServerLevel server) {
				BlockState now = state.cycle(SUBTRACT);
				server.setBlock(pos, now, 3);
				server.playSound(null, pos, SoundEvents.COMPARATOR_CLICK, SoundSource.BLOCKS, 0.3F, now.getValue(SUBTRACT) ? 0.55F : 0.5F);
				server.scheduleTick(pos, this, 2);
			}

			return InteractionResult.SUCCESS;
		}

		static int now(final Level level, final BlockPos pos, final BlockState state) {
			Direction back = state.getValue(FACING).getOpposite();
			int in = behind(level, pos, state);
			BlockPos next = pos.relative(back);
			BlockState there = level.getBlockState(next);
			if (there.hasAnalogOutputSignal()) {
				in = reads(there, level, next, back);
			} else if (in < 15 && there.isRedstoneConductor(level, next)) {
				BlockState beyond = level.getBlockState(next.relative(back));
				if (beyond.hasAnalogOutputSignal()) {
					in = Math.max(in, reads(beyond, level, next.relative(back), back));
				}
			}

			int side = 0;

			for (Direction to : LatticePart.SIDES) {
				if (to.getAxis() != back.getAxis()) {
					side = Math.max(side, atSide(level, pos.relative(to), to));
				}
			}

			return state.getValue(SUBTRACT) ? Math.max(0, in - side) : (in >= side ? in : 0);
		}

		private static int reads(final BlockState there, final Level level, final BlockPos at, final Direction back) {
			return there.getAnalogOutputSignal(level, at, back.getOpposite());
		}

		private static int atSide(final Level level, final BlockPos at, final Direction to) {
			BlockState state = level.getBlockState(at);
			return state.is(Blocks.REDSTONE_BLOCK)
				? 15
				: (
					!state.is(Blocks.REDSTONE_WIRE)
							&& !(state.getBlock() instanceof LatticeBlock)
							&& !(state.getBlock() instanceof LatticePart)
							&& !(state.getBlock() instanceof DiodeBlock)
						? 0
						: state.getSignal(level, at, to)
				);
		}

		@Override
		void check(final ServerLevel level, final BlockPos pos, final BlockState state) {
			if (now(level, pos, state) != state.getValue(POWER)) {
				level.scheduleTick(pos, this, 2);
			}
		}

		@Override
		protected void tick(final BlockState state, final ServerLevel level, final BlockPos pos, final RandomSource random) {
			int now = now(level, pos, state);
			if (now != state.getValue(POWER)) {
				level.setBlock(pos, state.setValue(POWER, now), 2);
				this.tell(level, pos, state.getValue(FACING));
			}
		}

		@Override
		int gives(final BlockState state, final Direction to) {
			return to == state.getValue(FACING) ? state.getValue(POWER) : 0;
		}
	}

	public static final class Observer extends LatticePart {
		public Observer(final Properties properties) {
			super(properties);
			this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POWERED, false));
		}

		@Override
		protected void createBlockStateDefinition(final Builder<Block, BlockState> builder) {
			builder.add(FACING, POWERED);
		}

		@Override
		Direction out(final BlockState state) {
			return state.getValue(FACING).getOpposite();
		}

		@Override
		void check(final ServerLevel level, final BlockPos pos, final BlockState state) {
		}

		@Override
		protected BlockState updateShape(final BlockState state, final LevelReader level, final ScheduledTickAccess ticks, final BlockPos pos, final Direction side, final BlockPos by, final BlockState beside, final RandomSource random) {
			if (side == state.getValue(FACING) && !state.getValue(POWERED) && !level.isClientSide() && !ticks.getBlockTicks().hasScheduledTick(pos, this)) {
				ticks.scheduleTick(pos, this, 2);
			}

			return state;
		}

		@Override
		protected void tick(final BlockState state, final ServerLevel level, final BlockPos pos, final RandomSource random) {
			boolean on = !state.getValue(POWERED);
			level.setBlock(pos, state.setValue(POWERED, on), 2);
			if (on) {
				level.scheduleTick(pos, this, 2);
			}

			this.tell(level, pos, this.out(state));
		}

		@Override
		int gives(final BlockState state, final Direction to) {
			return state.getValue(POWERED) && to == this.out(state) ? 15 : 0;
		}
	}

	public static final class Repeater extends LatticePart {
		public static final IntegerProperty DELAY = BlockStateProperties.DELAY;

		public Repeater(final Properties properties) {
			super(properties);
			this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POWERED, false).setValue(DELAY, 1));
		}

		@Override
		protected void createBlockStateDefinition(final Builder<Block, BlockState> builder) {
			builder.add(FACING, POWERED, DELAY);
		}

		@Override
		protected InteractionResult useWithoutItem(final BlockState state, final Level level, final BlockPos pos, final Player player, final BlockHitResult hit) {
			if (level instanceof ServerLevel server) {
				server.setBlock(pos, state.cycle(DELAY), 3);
			}

			return InteractionResult.SUCCESS;
		}

		static boolean held(final Level level, final BlockPos pos, final BlockState state) {
			for (Direction side : LatticePart.SIDES) {
				if (side.getAxis() != state.getValue(FACING).getAxis() && intoSide(level, pos, side) > 0) {
					return true;
				}
			}

			return false;
		}

		@Override
		void check(final ServerLevel level, final BlockPos pos, final BlockState state) {
			if (!held(level, pos, state) && behind(level, pos, state) > 0 != state.getValue(POWERED)) {
				level.scheduleTick(pos, this, state.getValue(DELAY) * 2);
			}
		}

		@Override
		protected void tick(final BlockState state, final ServerLevel level, final BlockPos pos, final RandomSource random) {
			if (!held(level, pos, state)) {
				boolean on = state.getValue(POWERED);
				boolean should = behind(level, pos, state) > 0;
				if (on && !should) {
					this.set(level, pos, state, false);
				} else if (!on) {
					this.set(level, pos, state, true);
					if (!should) {
						level.scheduleTick(pos, this, state.getValue(DELAY) * 2);
					}
				}
			}
		}

		private void set(final ServerLevel level, final BlockPos pos, final BlockState state, final boolean on) {
			level.setBlock(pos, state.setValue(POWERED, on), 2);
			this.tell(level, pos, state.getValue(FACING));
		}

		@Override
		int gives(final BlockState state, final Direction to) {
			return state.getValue(POWERED) && to == state.getValue(FACING) ? 15 : 0;
		}
	}

	public static final class Torch extends LatticePart {
		public static final BooleanProperty LIT = BlockStateProperties.LIT;
		private static final int WITHIN = 60;
		private static final int MOST = 8;
		private static final int OUT = 160;
		private static final Map<Level, Map<BlockPos, List<Long>>> SWITCHED = new WeakHashMap<>();

		public Torch(final Properties properties) {
			super(properties);
			this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, true));
		}

		@Override
		protected void createBlockStateDefinition(final Builder<Block, BlockState> builder) {
			builder.add(FACING, LIT);
		}

		@Override
		void check(final ServerLevel level, final BlockPos pos, final BlockState state) {
			if (behind(level, pos, state) > 0 == state.getValue(LIT)) {
				level.scheduleTick(pos, this, 2);
			}
		}

		@Override
		protected void tick(final BlockState state, final ServerLevel level, final BlockPos pos, final RandomSource random) {
			boolean in = behind(level, pos, state) > 0;
			if (in == state.getValue(LIT)) {
				long time = level.getGameTime();
				List<Long> times = SWITCHED.computeIfAbsent(level, l -> new HashMap<>()).computeIfAbsent(pos.immutable(), p -> new ArrayList<>());
				times.removeIf(t -> time - t > 60L);
				if (in) {
					times.add(time);
					this.set(level, pos, state, false);
					if (times.size() >= 8) {
						level.playSound(
							null, pos, SoundEvents.REDSTONE_TORCH_BURNOUT, SoundSource.BLOCKS, 0.5F, 2.6F + (random.nextFloat() - random.nextFloat()) * 0.8F
						);
						level.scheduleTick(pos, this, 160);
					}
				} else if (times.size() < 8) {
					this.set(level, pos, state, true);
				}
			}
		}

		private void set(final ServerLevel level, final BlockPos pos, final BlockState state, final boolean lit) {
			level.setBlock(pos, state.setValue(LIT, lit), 2);
			this.tell(level, pos, state.getValue(FACING));
		}

		@Override
		int gives(final BlockState state, final Direction to) {
			return state.getValue(LIT) && to != state.getValue(FACING).getOpposite() ? 15 : 0;
		}
	}
}
