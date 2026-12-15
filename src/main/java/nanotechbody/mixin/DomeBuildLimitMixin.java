package nanotechbody.mixin;

import nanotechbody.base.DomeGuard;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** When a dome refused a click, the game would say "height limit for building": the dome has already said why. */
@Mixin(ServerPlayer.class)
public abstract class DomeBuildLimitMixin {
	@Inject(method = "sendBuildLimitMessage", at = @At("HEAD"), cancellable = true)
	private void nanotech$dome(final boolean above, final int limit, final CallbackInfo ci) {
		if (DomeGuard.refusedJustNow((ServerPlayer) (Object) this)) {
			ci.cancel();
		}
	}
}
