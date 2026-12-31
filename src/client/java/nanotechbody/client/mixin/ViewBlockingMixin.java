package nanotechbody.client.mixin;

import nanotechbody.form.SlipRules;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Streaming through something with a gap, your eyes can be in the solid part of it for a moment (stairs, going past them
 * sideways). The game then fills the whole screen with that block, dark. Your view stays clear instead.
 */
@Mixin(LevelExtractor.class)
public abstract class ViewBlockingMixin {
	@Inject(method = "getViewBlockingState", at = @At("RETURN"), cancellable = true)
	private static void nanotech$clearView(final LocalPlayer player, final Frustum frustum, final CallbackInfoReturnable<BlockState> cir) {
		final BlockState state = cir.getReturnValue();
		if (state != null && SlipRules.slips(state) && (SlipRules.clientThrough() || SlipRules.canSlip(player))) {
			cir.setReturnValue(null);
		}
	}
}
