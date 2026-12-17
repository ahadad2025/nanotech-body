package nanotechbody.beacon;

import nanotechbody.base.NaniteBeacons;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.BeaconBeamBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/**
 * A Nanite Beacon (1.19.5): a beacon remade by nanites. Its glass holds a floating core of nanite cubes, its beam is
 * the nanites' cyan (stained glass above still tints it), and what it gives goes out as a signal to the nanites of the
 * players it's for, wherever they are. Right-click: its screen.
 */
public class NaniteBeaconBlock extends BaseEntityBlock implements BeaconBeamBlock {
	/** The beam's own color, before any glass: nanite cyan. */
	public static final int COLOR = 0xFF5CF2E8;
	/**
	 * Which model shows while it comes together: 0 the Nanite Beacon, 1 the beacon it was (as the nanites spread over
	 * it), 2 none (it's a whirl of cubes, drawn by its renderer).
	 */
	public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 2);
	public static final int FORMED = 0;
	public static final int OLD = 1;
	public static final int CUBES = 2;

	public NaniteBeaconBlock(final Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(STAGE, FORMED));
	}

	@Override
	protected void createBlockStateDefinition(final StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> builder) {
		builder.add(STAGE);
	}

	/** Set down from its item, it starts as a whirl of cubes and clicks together. */
	@Override
	public @Nullable BlockState getStateForPlacement(final BlockPlaceContext context) {
		return this.defaultBlockState().setValue(STAGE, CUBES);
	}

	@Override
	public net.minecraft.world.item.DyeColor getColor() {
		// (26.3: a beam block's color is a dye; the Nanite Beacon's own beam is drawn in COLOR)
		return net.minecraft.world.item.DyeColor.CYAN;
	}

	@Override
	public BlockEntity newBlockEntity(final BlockPos pos, final BlockState state) {
		return new NaniteBeaconBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(final Level level, final BlockState state, final BlockEntityType<T> type) {
		return createTickerHelper(type, NanoBeacon.ENTITY, NaniteBeaconBlockEntity::tick);
	}

	@Override
	protected InteractionResult useWithoutItem(final BlockState state, final Level level, final BlockPos pos, final Player player,
		final BlockHitResult hit) {
		if (level instanceof ServerLevel server && player instanceof ServerPlayer serverPlayer) {
			NaniteBeacons.openMenu(serverPlayer, server, pos);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public void setPlacedBy(final Level level, final BlockPos pos, final BlockState state, final @Nullable LivingEntity by, final ItemStack stack) {
		super.setPlacedBy(level, pos, state, by, stack);
		if (level instanceof ServerLevel server) {
			NaniteBeacons.placed(server, pos, by, stack);
		}
	}
}
