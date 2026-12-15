package nanotechbody.mixin;

import nanotechbody.base.Domes;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.PatrolSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** No pillager patrol member appears inside a dome switched on. */
@Mixin(PatrolSpawner.class)
public abstract class DomePatrolMixin {
	@Inject(method = "spawnPatrolMember", at = @At("HEAD"), cancellable = true)
	private void nanotech$dome(final ServerLevel level, final BlockPos pos, final RandomSource random, final boolean isLeader,
		final CallbackInfoReturnable<Boolean> cir) {
		if (Domes.guardAt(level, pos) != null) {
			cir.setReturnValue(false);
		}
	}
}
