package nanotechbody.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import nanotechbody.base.DomeGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.material.LavaFluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lava doesn't set anything inside a dome switched on alight. (NeoForge's lava asks with a side too: both are caught.) */
@Mixin(LavaFluid.class)
public abstract class DomeLavaMixin {
	@Inject(method = {"isFlammable(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)Z",
		"isFlammable(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)Z"},
		at = @At("HEAD"), cancellable = true)
	private void nanotech$dome(final CallbackInfoReturnable<Boolean> cir, @Local(argsOnly = true) final LevelReader level,
		@Local(argsOnly = true) final BlockPos pos) {
		if (level instanceof Level world && DomeGuard.shields(world, pos)) {
			cir.setReturnValue(false);
		}
	}
}
