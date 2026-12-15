package nanotechbody.mixin;

import nanotechbody.base.DomeGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** An enderman can't put a block down inside a dome switched on. */
@Mixin(targets = "net.minecraft.world.entity.monster.Enderman$EndermanLeaveBlockGoal")
public abstract class DomeEndermanLeaveMixin {
	@Inject(method = "canPlaceBlock", at = @At("HEAD"), cancellable = true)
	private void nanotech$dome(final Level level, final BlockPos pos, final BlockState carried, final BlockState targetState,
		final BlockState belowState, final BlockPos below, final CallbackInfoReturnable<Boolean> cir) {
		if (DomeGuard.shields(level, pos)) {
			cir.setReturnValue(false);
		}
	}
}
