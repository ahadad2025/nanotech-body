package nanotechbody.bloom;

import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import org.jspecify.annotations.Nullable;

/** The Bloom's flower: a little cluster of glowing cubes on a stem (in a stew: night vision). (1.32.0) It remembers whether someone planted it (see Placed). */
public class CubeBloomBlock extends FlowerBlock {
	public CubeBloomBlock(final Properties properties) {
		super(net.minecraft.world.effect.MobEffects.NIGHT_VISION, 5.0F, properties);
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
