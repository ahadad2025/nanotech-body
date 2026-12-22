package nanotechbody.bloom;

import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import org.jspecify.annotations.Nullable;

/** Bloomstone (1.28.0): stone of the Deep Bloom, shot through with tiny glowing cubes. (1.32.0) It remembers whether someone placed it (see Placed). */
public class BloomstoneBlock extends Block {
	public BloomstoneBlock(final Properties properties) {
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
