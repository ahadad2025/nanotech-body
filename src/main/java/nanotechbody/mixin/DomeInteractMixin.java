package nanotechbody.mixin;

import nanotechbody.base.DomeGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The game's own "may this player change this block" (breaking, using, buckets, and the mod's powers): not inside a
 * dome they're not let into (see base.DomeGuard).
 */
@Mixin(ServerLevel.class)
public abstract class DomeInteractMixin {
	@Inject(method = "mayInteract", at = @At("RETURN"), cancellable = true)
	private void nanotech$dome(final Entity entity, final BlockPos pos, final CallbackInfoReturnable<Boolean> cir) {
		if (cir.getReturnValueZ() && entity instanceof Player player && !player.isSpectator()
			&& !DomeGuard.mayChange(player, (ServerLevel) (Object) this, pos)) {
			cir.setReturnValue(false);
		}
	}
}
