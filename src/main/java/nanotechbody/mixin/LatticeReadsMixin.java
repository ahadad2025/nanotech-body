package nanotechbody.mixin;

import nanotechbody.Versions;
import nanotechbody.bloom.LatticePart;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Level.class)
public abstract class LatticeReadsMixin {
	@Inject(method = "updateNeighbourForOutputSignal", at = @At("TAIL"))
	private void nanotech$comparatorInLattice(final BlockPos pos, final Block block, final CallbackInfo ci) {
		if (((Object) this) instanceof ServerLevel level) {
			for (Direction side : Direction.values()) {
				BlockPos at = pos.relative(side);
				if (level.isLoaded(at)) {
					BlockState state = level.getBlockState(at);
					if (!(state.getBlock() instanceof LatticePart) && state.isRedstoneConductor(level, at)) {
						at = at.relative(side);
						state = level.isLoaded(at) ? level.getBlockState(at) : state;
					}

					if (state.getBlock() instanceof LatticePart.Comparator) {
						Versions.tell(level, at, block, pos);
					}
				}
			}
		}
	}
}
