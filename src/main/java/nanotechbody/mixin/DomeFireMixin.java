package nanotechbody.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import nanotechbody.base.DomeGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.FireBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Fire never burns a block inside a dome switched on, and never spreads into one (it can still sit on netherrack).
 * (The level and the spot are picked out by type: NeoForge's checkBurnOut has a side too.)
 */
@Mixin(FireBlock.class)
public abstract class DomeFireMixin {
	@Inject(method = "checkBurnOut", at = @At("HEAD"), cancellable = true)
	private void nanotech$domeBurn(final CallbackInfo ci, @Local(argsOnly = true) final Level level, @Local(argsOnly = true) final BlockPos pos) {
		if (DomeGuard.shields(level, pos)) {
			ci.cancel();
		}
	}

	@Inject(method = "getIgniteOdds(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)I", at = @At("HEAD"), cancellable = true)
	private void nanotech$domeSpread(final LevelReader level, final BlockPos pos, final CallbackInfoReturnable<Integer> cir) {
		if (level instanceof Level world && DomeGuard.shields(world, pos)) {
			cir.setReturnValue(0);
		}
	}
}
