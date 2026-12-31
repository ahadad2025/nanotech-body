package nanotechbody.bloom;

import nanotechbody.NanoSounds;
import nanotechbody.Txt;
import nanotechbody.server.Advance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

public class BurntSentryBlock extends Block {
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	public static final IntegerProperty WARM = IntegerProperty.create("warm", 0, 11);
	private static final VoxelShape SHAPE = Block.box(2.0, 0.0, 2.0, 14.0, 14.0, 14.0);
	private static final int STEP = 300;
	private static final int BLAZING = 4;
	private static final double NEAR = 12.0;

	public BurntSentryBlock(final Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(WARM, 0));
	}

	@Override
	protected void createBlockStateDefinition(final Builder<Block, BlockState> builder) {
		builder.add(FACING, WARM);
	}

	@Override
	public BlockState getStateForPlacement(final BlockPlaceContext context) {
		return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	@Override
	protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return SHAPE;
	}

	public static int light(final BlockState state) {
		int warm = state.getValue(WARM);
		return warm == 0 ? 0 : (warm < 4 ? 2 : (warm < 8 ? 4 : 7));
	}

	private static int under(final Level level, final BlockPos pos) {
		BlockState below = level.getBlockState(pos.below());
		if (!(below.getBlock() instanceof LatticeBlock)) {
			return 0;
		} else {
			return below.getValue(LatticeBlock.CHARGED) ? 2 : (below.getValue(LatticeBlock.POWER) > 0 ? 1 : 0);
		}
	}

	@Override
	protected void onPlace(final BlockState state, final Level level, final BlockPos pos, final BlockState old, final boolean moved) {
		if (!old.is(this)) {
			level.scheduleTick(pos, this, 20);
		}
	}

	@Override
	protected void neighborChanged(final BlockState state, final Level level, final BlockPos pos, final Block block, @Nullable final Orientation orientation, final boolean moved) {
		if (!level.isClientSide() && !level.getBlockTicks().hasScheduledTick(pos, this)) {
			level.scheduleTick(pos, this, 20);
		}
	}

	@Override
	protected void tick(final BlockState state, final ServerLevel level, final BlockPos pos, final RandomSource random) {
		int warm = state.getValue(WARM);
		int on = under(level, pos);
		if (on > 0 && warm == 11) {
			if (level.getNearestPlayer(
				pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 12.0, entity -> entity instanceof Player player && player.isAlive() && !player.isSpectator()
			) instanceof ServerPlayer who) {
				wake(level, pos, state, who);
			} else {
				if (random.nextInt(4) == 0) {
					level.playSound(null, pos, NanoSounds.SENTRY_HUM, SoundSource.BLOCKS, 0.7F, 1.5F);
				}

				level.scheduleTick(pos, this, 20);
			}
		} else {
			int next = on == 2 ? Math.min(11, warm + 4) : (on == 1 ? warm + 1 : Math.max(0, warm - 1));
			int to = level.getGameTime() % 2L != 0L && warm <= 0 && on <= 0 ? warm : next;
			if (to != warm) {
				level.setBlock(pos, state.setValue(WARM, to), 3);
				if (to > warm) {
					level.playSound(null, pos, NanoSounds.SENTRY_HUM, SoundSource.BLOCKS, 0.35F + to * 0.04F, 0.7F + to * 0.07F);
					level.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 1 + to / 3, 0.25, 0.25, 0.25, 0.01);
				}
			}

			if (on > 0 || to > 0) {
				level.scheduleTick(pos, this, to == 11 ? 20 : 300);
			}
		}
	}

	/** (1.33.3) Touched with an empty hand: what it needs to wake up. */
	@Override
	protected net.minecraft.world.InteractionResult useWithoutItem(final BlockState state, final Level level, final BlockPos pos, final Player player, final net.minecraft.world.phys.BlockHitResult hit) {
		if (!player.getMainHandItem().isEmpty()) {
			return net.minecraft.world.InteractionResult.PASS;
		}

		if (!level.isClientSide()) {
			final int warm = state.getValue(WARM);
			if (under(level, pos) > 0) {
				player.sendOverlayMessage(Txt.t("burnt_sentry.says.warming", "It's warming up: %s", Math.round(warm * 100.0F / 11.0F) + "%").withStyle(net.minecraft.ChatFormatting.AQUA));
			} else if (level.getBlockState(pos.below()).getBlock() instanceof LatticeBlock) {
				player.sendOverlayMessage(Txt.t("burnt_sentry.says.signal", "Its Lattice needs a redstone signal").withStyle(net.minecraft.ChatFormatting.AQUA));
			} else {
				player.sendOverlayMessage(Txt.t("burnt_sentry.says.out", "Burnt out. On Lattice with a redstone signal it wakes up, and it's yours").withStyle(net.minecraft.ChatFormatting.AQUA));
			}
		}

		return net.minecraft.world.InteractionResult.SUCCESS;
	}

	static TameSentry wake(final ServerLevel level, final BlockPos pos, final BlockState state, final ServerPlayer who) {
		TameSentry sentry = BloomMobs.TAME_SENTRY.create(level, EntitySpawnReason.CONVERSION);
		if (sentry == null) {
			return null;
		}

		level.removeBlock(pos, false);
		float yaw = state.getValue(FACING).toYRot();
		sentry.snapTo(pos.getX() + 0.5, pos.getY() + 0.1, pos.getZ() + 0.5, yaw, 0.0F);
		sentry.setYHeadRot(yaw);
		sentry.setYBodyRot(yaw);
		sentry.belongsTo(who, pos.below(), yaw);
		level.addFreshEntity(sentry);
		level.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 24, 0.3, 0.4, 0.3, 0.06);
		level.playSound(null, pos, NanoSounds.LATTICE_CHARGE, SoundSource.NEUTRAL, 0.9F, 1.5F);
		level.playSound(null, pos, NanoSounds.SENTRY_HUM, SoundSource.NEUTRAL, 1.2F, 1.3F);
		Advance.award(who, "lights_back_on");
		who.sendOverlayMessage(Txt.t("tame_sentry.yours", "It's yours. Right-click it, walk its way, and right-click it again", new Object[0]));
		return sentry;
	}
}
