package nanotechbody.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import nanotechbody.base.DomeGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** An enderman can't take a block from inside a dome switched on. */
@Mixin(targets = "net.minecraft.world.entity.monster.Enderman$EndermanTakeBlockGoal")
public abstract class DomeEndermanTakeMixin {
	@Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;removeBlock(Lnet/minecraft/core/BlockPos;Z)Z"),
		cancellable = true)
	private void nanotech$dome(final CallbackInfo ci, @Local final Level level, @Local final BlockPos pos) {
		if (DomeGuard.shields(level, pos)) {
			ci.cancel();
		}
	}
}
