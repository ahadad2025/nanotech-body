package nanotechbody.mixin;

import nanotechbody.base.DomeGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.DropperBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * (26.3 only: here a dropper has its own dispenseFrom; in 26.4 it shares the dispenser's, see DomeDispenserMixin.)
 * A dropper outside a dome switched on, facing into it, only clicks.
 */
@Mixin(DropperBlock.class)
public abstract class DomeDropperMixin {
	@Inject(method = "dispenseFrom", at = @At("HEAD"), cancellable = true)
	private void nanotech$dome(final ServerLevel level, final BlockState state, final BlockPos pos, final CallbackInfo ci) {
		if (DomeGuard.crossesIn(level, pos, pos.relative(state.getValue(DispenserBlock.FACING)))) {
			level.levelEvent(1001, pos, 0);
			ci.cancel();
		}
	}
}
