package nanotechbody.mixin;

import nanotechbody.base.DomeGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The last word on a player breaking a block: not inside a dome they're not let into. */
@Mixin(ServerPlayerGameMode.class)
public abstract class DomeDestroyMixin {
	@Shadow
	@Final
	protected ServerPlayer player;
	@Shadow
	protected ServerLevel level;

	@Inject(method = "destroyBlock", at = @At("HEAD"), cancellable = true)
	private void nanotech$dome(final BlockPos pos, final CallbackInfoReturnable<Boolean> cir) {
		if (!player.isSpectator() && !DomeGuard.mayChange(player, level, pos)) {
			cir.setReturnValue(false);
		}
	}
}
