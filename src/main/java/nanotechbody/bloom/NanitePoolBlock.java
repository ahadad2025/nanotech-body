package nanotechbody.bloom;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import nanotechbody.hive.HiveContent;
import nanotechbody.mob.NaniteMobs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * A Nanite Pool (1.28.0): a pool of loose, glowing nanites in the floor of the Deep Bloom, knee deep. You wade through
 * it slowly; standing in it, the nanites in you refill twice as fast; the Bloom's creatures and nanite mobs mend in it.
 * An empty bucket scoops it up (a Bucket of Nanites), to pour out wherever you like, as powder snow.
 * <p>
 * (1.29.0) Cold stops its nanites, as it stops yours: a snowball thrown into it, or a bucket of powder snow poured on it,
 * freezes the whole pool for 30 seconds. Frozen, it mends nothing and no one (the Hive's swarm can't mend in it), refills
 * no one, and can't be scooped up.
 */
public class NanitePoolBlock extends Block implements BucketPickup {
	/**
	 * Wading through it: the block's speed factor (about 0.6 of your walking speed: like soul sand's, kept each tick, so
	 * you keep some way on, unlike a cobweb's catch) and its jump factor.
	 */
	public static final float WADE = 0.75F;
	public static final float WADE_JUMP = 0.8F;
	/** Health a mending creature gets back a tick (1 a second). */
	public static final float MEND = 0.05F;
	/** Energy refills this much faster while you stand in it. */
	public static final float REFILL = 2.0F;
	/** (1.29.0) Frozen (by a snowball or powder snow), for this long (ticks); a frozen pool's blocks, at most. */
	public static final BooleanProperty FROZEN = BooleanProperty.create("frozen");
	public static final int THAW = 600;
	private static final int MOST_FROZEN = 32;

	public NanitePoolBlock(final Properties properties) {
		super(properties);
		this.registerDefaultState(
			this.stateDefinition.any().setValue(FROZEN, false).setValue(Placed.PLACED, false).setValue(PoolFlow.FLOW, 0).setValue(PoolFlow.WAY, Direction.NORTH)
		);
	}

	@Override
	protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FROZEN, Placed.PLACED, PoolFlow.FLOW, PoolFlow.WAY);
	}

	@Override
	protected void onPlace(final BlockState state, final Level level, final BlockPos pos, final BlockState was, final boolean moved) {
		if (!was.is(state.getBlock()) && !state.getValue(FROZEN)) {
			level.scheduleTick(pos, this, PoolFlow.soon(state, true));
		}
	}

	@Override
	protected BlockState updateShape(final BlockState state, final LevelReader level, final ScheduledTickAccess ticks, final BlockPos pos, final Direction side, final BlockPos by, final BlockState beside, final RandomSource random) {
		if (!state.getValue(FROZEN)) {
			ticks.scheduleTick(pos, this, PoolFlow.soon(state, false));
		}

		return super.updateShape(state, level, ticks, pos, side, by, beside, random);
	}

	@Override
	protected boolean canBeReplaced(final BlockState state, final BlockPlaceContext context) {
		return state.getValue(PoolFlow.FLOW) != 0 || super.canBeReplaced(state, context);
	}

	@Override
	protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return PoolFlow.shape(state);
	}

	@Override
	protected boolean skipRendering(final BlockState state, final BlockState beside, final Direction side) {
		return PoolFlow.pool(beside)
				&& beside.getValue(FROZEN) == state.getValue(FROZEN)
				&& (side.getAxis().isVertical() ? side == Direction.UP || PoolFlow.high(beside) == 16 : PoolFlow.high(beside) >= PoolFlow.high(state))
			|| super.skipRendering(state, beside, side);
	}

	/** (1.32.0) Poured out of a bucket by someone: it remembers (see Placed). */
	@Override
	public @org.jspecify.annotations.Nullable BlockState getStateForPlacement(final net.minecraft.world.item.context.BlockPlaceContext context) {
		return Placed.by(super.getStateForPlacement(context), context);
	}

	public static boolean frozen(final BlockState state) {
		return state.getBlock() instanceof NanitePoolBlock && state.getValue(FROZEN);
	}

	/** (Tests: how many pools have frozen.) */
	public static int freezes;

	/** Freezes the pool this block is in (all of it, joined side to side), for THAW ticks. How many blocks froze. */
	public static int freeze(final ServerLevel level, final BlockPos at) {
		Set<BlockPos> seen = new HashSet<>();
		ArrayDeque<BlockPos> open = new ArrayDeque<>();
		open.add(at.immutable());
		int frozen = 0;

		while (!open.isEmpty() && seen.size() < 32) {
			BlockPos pos = open.poll();
			if (seen.add(pos)) {
				BlockState state = level.getBlockState(pos);
				if (state.getBlock() instanceof NanitePoolBlock) {
					if (!state.getValue(FROZEN)) {
						level.getBlockTicks().clearArea(new BoundingBox(pos));
						level.setBlock(pos, state.setValue(FROZEN, true), 3);
						frozen++;
					}

					level.scheduleTick(pos, state.getBlock(), 600);

					for (Direction direction : Direction.values()) {
						open.add(pos.relative(direction));
					}
				}
			}
		}

		if (frozen > 0) {
			freezes++;
			level.playSound(null, at, HiveContent.POOL_FREEZE, SoundSource.BLOCKS, 1.0F, 1.0F);
			level.sendParticles(ParticleTypes.SNOWFLAKE, at.getX() + 0.5, at.getY() + 1.0, at.getZ() + 0.5, 30, 1.0, 0.3, 1.0, 0.02);
		}

		return frozen;
	}

	/** Thawed: the nanites move again. */
	@Override
	protected void tick(final BlockState state, final ServerLevel level, final BlockPos pos, final RandomSource random) {
		if (state.getValue(FROZEN)) {
			level.setBlock(pos, state.setValue(FROZEN, false), Block.UPDATE_ALL);
			level.sendParticles(ParticleTypes.GLOW, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 3, 0.3, 0.1, 0.3, 0.01);
			if (random.nextInt(3) == 0) {
				level.playSound(null, pos, net.minecraft.sounds.SoundEvents.BUCKET_FILL_POWDER_SNOW, net.minecraft.sounds.SoundSource.BLOCKS, 0.4F, 1.4F);
			}

			level.scheduleTick(pos, this, PoolFlow.soon(state, true));
		} else {
			PoolFlow.step(state, level, pos);
		}
	}

	/** Only a snowball meets the pool (to freeze it): everything else goes through the loose nanites. */
	@Override
	protected VoxelShape getCollisionShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return context instanceof EntityCollisionContext entity && entity.getEntity() instanceof Snowball ? PoolFlow.shape(state) : Shapes.empty();
	}

	@Override
	protected void onProjectileHit(final Level level, final BlockState state, final BlockHitResult hit, final Projectile projectile) {
		if (projectile instanceof Snowball && level instanceof ServerLevel server) {
			freeze(server, hit.getBlockPos());
		}
	}

	/** A bucket of powder snow poured on it freezes it too (and you keep the bucket). */
	@Override
	protected InteractionResult useItemOn(final ItemStack stack, final BlockState state, final Level level, final BlockPos pos, final Player player,
		final InteractionHand hand, final BlockHitResult hit) {
		if (!stack.is(Items.POWDER_SNOW_BUCKET) || state.getValue(FROZEN)) {
			return super.useItemOn(stack, state, level, pos, player, hand, hit);
		}
		if (level instanceof ServerLevel server) {
			freeze(server, pos);
			if (!player.getAbilities().instabuild) {
				player.setItemInHand(hand, new ItemStack(Items.BUCKET));
			}
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected void entityInside(final BlockState state, final Level level, final BlockPos pos, final Entity entity, final InsideBlockEffectApplier effects,
		final boolean intersects) {
		if (!level.isClientSide() && !state.getValue(FROZEN) && entity instanceof LivingEntity living && living.isAlive() && living.getHealth() < living.getMaxHealth()
			&& (BloomMobs.bloomCreature(living) || nanotechbody.mob.NaniteMobs.is(living))) {
			living.heal(MEND);
		}
	}

	/** Standing in a Nanite Pool (your feet in one)? */
	public static boolean in(final Player player) {
		final Level level = player.level();
		return thawed(level.getBlockState(player.blockPosition()))
			|| thawed(level.getBlockState(BlockPos.containing(player.getX(), player.getY() + 0.3, player.getZ())));
	}

	private static boolean thawed(final BlockState state) {
		return state.getBlock() instanceof NanitePoolBlock && !state.getValue(FROZEN);
	}

	@Override
	public void animateTick(final BlockState state, final Level level, final BlockPos pos, final RandomSource random) {
		if (state.getValue(FROZEN)) {
			if (random.nextInt(8) == 0 && level.getBlockState(pos.above()).isAir()) {
				level.addParticle(
					ParticleTypes.SNOWFLAKE,
					pos.getX() + random.nextDouble(),
					pos.getY() + PoolFlow.high(state) / 16.0 + 0.08,
					pos.getZ() + random.nextDouble(),
					0.0,
					0.01,
					0.0
				);
			}
			return;
		}
		if (random.nextInt(5) == 0 && level.getBlockState(pos.above()).isAir()) {
			level.addParticle(
					ParticleTypes.GLOW,
					pos.getX() + random.nextDouble(),
					pos.getY() + PoolFlow.high(state) / 16.0 + 0.14,
					pos.getZ() + random.nextDouble(),
					0.0,
					0.02,
					0.0
				);
		}
	}

	@Override
	public ItemStack pickupBlock(final LivingEntity user, final LevelAccessor level, final BlockPos pos, final BlockState state) {
		if (!state.getValue(FROZEN) && PoolFlow.source(state)) {
		level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL_IMMEDIATE);
		if (!level.isClientSide()) {
			level.levelEvent(2001, pos, Block.getId(state));
		}
		return new ItemStack(Bloom.NANITE_POOL_BUCKET);
	} else {
			return ItemStack.EMPTY;
		}
	}

	@Override
	public Optional<SoundEvent> getPickupSound() {
		return Optional.of(SoundEvents.BUCKET_FILL_POWDER_SNOW);
	}
}
