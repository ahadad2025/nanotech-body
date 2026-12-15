package nanotechbody.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/**
 * A Nanite Cocoon (1.13.0, see server CocoonServer): where you died with nanites in you, your nanites gathered everything
 * you'd have dropped into a lump of cubes. Nothing breaks it (lava, fire, explosions, withers) and it never goes away; only
 * you (or a teammate) can open it, with a right-click, and everything jumps into your inventory.
 */
public class NaniteCocoonBlock extends BaseEntityBlock {
	/** Around its lump of cubes (not a whole block: you can see past it, and aim at what's behind it). */
	private static final net.minecraft.world.phys.shapes.VoxelShape SHAPE = net.minecraft.world.level.block.Block.box(2.0, 0.0, 2.0, 14.0, 13.0, 14.0);

	public NaniteCocoonBlock(final Properties properties) {
		super(properties);
	}

	@Override
	protected net.minecraft.world.phys.shapes.VoxelShape getShape(final BlockState state, final net.minecraft.world.level.BlockGetter level,
		final BlockPos pos, final net.minecraft.world.phys.shapes.CollisionContext context) {
		return SHAPE;
	}

	@Override
	public @Nullable BlockEntity newBlockEntity(final BlockPos pos, final BlockState state) {
		return new NaniteCocoonBlockEntity(pos, state);
	}

	/** Opening it (any hand: it's your own things). */
	@Override
	protected InteractionResult useWithoutItem(final BlockState state, final Level level, final BlockPos pos, final Player player, final BlockHitResult hit) {
		if (level instanceof ServerLevel server && player instanceof ServerPlayer opener) {
			nanotechbody.server.CocoonServer.open(server, pos, opener);
		}
		return InteractionResult.SUCCESS;
	}
}
