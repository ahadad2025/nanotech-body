package nanotechbody.mixin;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.PortalShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lattice with a signal on it holds a Nether portal like obsidian does (1.33.0; see Gateways). */
@Mixin(PortalShape.class)
public abstract class PortalFrameMixin {
	@Inject(method = "lambda$static$0", at = @At("HEAD"), cancellable = true)
	private static void nanotech$lattice(final BlockState state, final CallbackInfoReturnable<Boolean> cir) {
		if (nanotechbody.world.Gateways.holds(state)) {
			cir.setReturnValue(true);
		}
	}
}
