package nanotechbody.mixin;

import nanotechbody.block.NanoBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.PathBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** (1.33.8) A path and farmland turn to dirt under a solid block. Not under your own nanites (a shield wall, a building platform): they're gone again in a moment. */
@Mixin({PathBlock.class, FarmlandBlock.class})
public abstract class FloorMixin {
	@Inject(method = "canSurvive", at = @At("RETURN"), cancellable = true)
	private void nanotech$stays(final BlockState state, final LevelReader level, final BlockPos pos, final CallbackInfoReturnable<Boolean> cir) {
		if (!cir.getReturnValue() && level.getBlockState(pos.above()).is(NanoBlocks.NANITE)) {
			cir.setReturnValue(true);
		}
	}
}
