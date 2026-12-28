package nanotechbody.client.mixin;

import nanotechbody.client.seed.LatticeTakeIn;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** (1.33.0) A block the world has just changed: a part on its way into lattice isn't shown until it's there (see LatticeTakeIn). */
@Mixin(ClientLevel.class)
public abstract class TakenInMixin {
	@Inject(method = "setServerVerifiedBlockState", at = @At("TAIL"))
	private void nanotech$takenIn(final BlockPos pos, final BlockState state, final int flags, final CallbackInfo ci) {
		LatticeTakeIn.arrived((ClientLevel) (Object) this, pos, state);
	}
}
