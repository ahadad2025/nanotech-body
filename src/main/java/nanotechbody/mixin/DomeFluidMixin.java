package nanotechbody.mixin;

import nanotechbody.base.DomeGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Water and lava from outside don't flow into a dome switched on (what's poured inside flows as usual). */
@Mixin(FlowingFluid.class)
public abstract class DomeFluidMixin {
	@Inject(method = "canMaybePassThrough", at = @At("HEAD"), cancellable = true)
	private void nanotech$dome(final BlockGetter level, final BlockPos sourcePos, final BlockState sourceState, final Direction direction,
		final BlockPos testPos, final BlockState testState, final FluidState testFluidState, final CallbackInfoReturnable<Boolean> cir) {
		if (level instanceof Level world && DomeGuard.crossesIn(world, sourcePos, testPos)) {
			cir.setReturnValue(false);
		}
	}
}
