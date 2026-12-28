package nanotechbody.bloom;

import nanotechbody.NanoSounds;
import nanotechbody.form.NanoAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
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

/**
 * Lattice: a frame of cubes round a pane of glass, glowing softly, what the Bloom's trees are made of. (1.27.0) Lightning
 * charges it: struck lattice, and the lattice joined to it, blazes for a minute (light 12, sparks crackling over it),
 * gives a full redstone signal all round, and feeds a little energy to anyone with nanites in them beside it. (1.32.0) It
 * remembers whether someone placed it (see Placed).
 */
public class LatticeBlock extends TransparentBlock {
	public static final BooleanProperty CHARGED = BooleanProperty.create("charged");
	public static final IntegerProperty POWER = BlockStateProperties.POWER;
	public static final EnumProperty<LatticeColor> COLOR = EnumProperty.create("color", LatticeColor.class);
	/** How long a charge lasts (ticks). */
	public static final int CHARGE = 1200;

	public LatticeBlock(final Properties properties) {
		super(properties);
		this.registerDefaultState(
			this.stateDefinition.any().setValue(CHARGED, false).setValue(Placed.PLACED, false).setValue(POWER, 0).setValue(COLOR, LatticeColor.NONE)
		);
	}

	@Override
	protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(CHARGED, Placed.PLACED, POWER, COLOR);
	}

	@Override
	public @org.jspecify.annotations.Nullable BlockState getStateForPlacement(final net.minecraft.world.item.context.BlockPlaceContext context) {
		BlockState state = Placed.by(super.getStateForPlacement(context), context);
		BlockState against = context.getLevel().getBlockState(context.getClickedPos().relative(context.getClickedFace().getOpposite()));
		return state != null && against.getBlock() instanceof LatticeBlock ? state.setValue(COLOR, against.getValue(COLOR)) : state;
	}

	/** Charged: on, and off again in a minute (or a little more: they don't all go out at once). */
	public static void charge(final ServerLevel level, final BlockPos pos) {
		LatticeLines.charge(level, pos, 1200 + level.getRandom().nextInt(40));
	}

	@Override
	protected void onPlace(final BlockState state, final Level level, final BlockPos pos, final BlockState old, final boolean moved) {
		if (!old.is(this) && level instanceof ServerLevel server) {
			LatticeLines.stir(server, pos);
		}
	}

	@Override
	protected void affectNeighborsAfterRemoval(final BlockState state, final ServerLevel level, final BlockPos pos, final boolean moved) {
		LatticeLines.gone(level, pos, state);
	}

	@Override
	protected void neighborChanged(final BlockState state, final Level level, final BlockPos pos, final Block block, @Nullable final Orientation orientation, final boolean moved) {
		if (!(block instanceof LatticeBlock) && level instanceof ServerLevel server) {
			LatticeLines.stir(server, pos);
		}
	}

	@Override
	protected void tick(final BlockState state, final ServerLevel level, final BlockPos pos, final RandomSource random) {
		LatticeLines.stir(level, pos);
	}

	@Override
	protected InteractionResult useItemOn(final ItemStack stack, final BlockState state, final Level level, final BlockPos pos, final Player player, final InteractionHand hand, final BlockHitResult hit) {
		return this.usedOn(stack, state, level, pos, player, hand, hit);
	}

	private InteractionResult usedOn(final ItemStack stack, final BlockState state, final Level level, final BlockPos pos, final Player player, final InteractionHand hand, final BlockHitResult hit) {
		LatticeColor color = LatticeColor.of(stack);
		if (color != null) {
			if (level instanceof ServerLevel server) {
				if (!LatticeLines.dye(server, pos, state, color)) {
					return InteractionResult.CONSUME;
				}

				server.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
				if (!player.hasInfiniteMaterials()) {
					stack.shrink(1);
				}
			}

			return InteractionResult.SUCCESS;
		} else {
			BlockState part = LatticePart.with(stack, player);
			if (part == null) {
				return InteractionResult.TRY_WITH_EMPTY_HAND;
			}

			if (level instanceof ServerLevel server) {
				nanotechbody.seed.SeedServer.effect(server, pos, nanotechbody.seed.SeedPayloads.Effect.TAKEN_IN, Block.getId(state));
				server.setBlock(pos, part, 3);
				server.playSound(null, pos, NanoSounds.ABSORB_SMALL, SoundSource.BLOCKS, 0.7F, 1.3F);
				if (!player.hasInfiniteMaterials()) {
					stack.shrink(1);
				}
			}

			return InteractionResult.SUCCESS;
		}
	}

	@Override
	public void animateTick(final BlockState state, final Level level, final BlockPos pos, final RandomSource random) {
		if (!state.getValue(CHARGED)) {
			return;
		}
		if (random.nextInt(3) == 0) {
			final Direction face = Direction.getRandom(random);
			final double x = pos.getX() + 0.5 + face.getStepX() * 0.52 + (face.getStepX() == 0 ? random.nextDouble() - 0.5 : 0.0);
			final double y = pos.getY() + 0.5 + face.getStepY() * 0.52 + (face.getStepY() == 0 ? random.nextDouble() - 0.5 : 0.0);
			final double z = pos.getZ() + 0.5 + face.getStepZ() * 0.52 + (face.getStepZ() == 0 ? random.nextDouble() - 0.5 : 0.0);
			level.addParticle(ParticleTypes.ELECTRIC_SPARK, x, y, z, face.getStepX() * 0.05, face.getStepY() * 0.05, face.getStepZ() * 0.05);
		}
		if (random.nextInt(60) == 0) {
			level.playLocalSound(pos, nanotechbody.NanoSounds.LATTICE_CRACKLE, SoundSource.BLOCKS, 0.3F, 0.8F + random.nextFloat() * 0.4F, false);
		}
	}

	/** (1.27.0) Riding the Lattice as a swarm, you go through it (see LatticeRideRules); anything else bumps into it. */
	@Override
	protected net.minecraft.world.phys.shapes.VoxelShape getCollisionShape(final BlockState state, final BlockGetter level, final BlockPos pos,
		final net.minecraft.world.phys.shapes.CollisionContext context) {
		if (context instanceof net.minecraft.world.phys.shapes.EntityCollisionContext entity
			&& entity.getEntity() instanceof net.minecraft.world.entity.player.Player player && nanotechbody.form.NanoAttachments.latticeRiding(player)) {
			return net.minecraft.world.phys.shapes.Shapes.empty();
		}
		return super.getCollisionShape(state, level, pos, context);
	}

	@Override
	protected boolean isSignalSource(final BlockState state) {
		return true;
	}

	@Override
	protected int getSignal(final BlockState state, final BlockGetter level, final BlockPos pos, final Direction direction) {
		return state.getValue(CHARGED) ? 15 : state.getValue(POWER);
	}
}
