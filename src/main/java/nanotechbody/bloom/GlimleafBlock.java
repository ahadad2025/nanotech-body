package nanotechbody.bloom;

import java.util.Optional;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.UntintedParticleLeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import org.jspecify.annotations.Nullable;

/** The Bloom's leaves: clusters of little glowing cubes, a mote now and then drifting down from them. (1.32.0) They remember whether someone placed them (see Placed). */
public class GlimleafBlock extends UntintedParticleLeavesBlock {
	public GlimleafBlock(final Properties properties) {
		super(0.03F, new DustParticleOptions(Bloom.CYAN, 0.7F),
			new net.minecraft.world.level.block.sounds.AmbientLeavesBlockSoundPlayer(Optional.empty(), 0, Optional.empty(), 0, 0), properties);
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
