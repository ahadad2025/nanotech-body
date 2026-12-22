package nanotechbody.bloom;

import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HangingRootsBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import org.jspecify.annotations.Nullable;

/**
 * Glimroot (1.28.0): roots of the Bloom's lattice hanging from the ceilings of the Deep Bloom, glowing at their tips
 * (light 10). They hang from anything solid above; shears (or silk touch) take them, as hanging roots. (1.32.0) They
 * remember whether someone hung them there (see Placed).
 */
public class GlimrootBlock extends HangingRootsBlock {
	public GlimrootBlock(final Properties properties) {
		super(properties);
		this.registerDefaultState(this.defaultBlockState().setValue(Placed.PLACED, false));
	}

	@Override
	protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(Placed.PLACED);
	}

	@Override
	public @Nullable BlockState getStateForPlacement(final BlockPlaceContext context) {
		return Placed.by(super.getStateForPlacement(context), context);
	}
}
