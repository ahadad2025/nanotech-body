package nanotechbody.mixin;

import nanotechbody.base.Domes;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** An enderman can't teleport into a dome switched on. */
@Mixin(Enderman.class)
public abstract class DomeEndermanMixin {
	@Inject(method = "teleport(DDD)Z", at = @At("HEAD"), cancellable = true)
	private void nanotech$dome(final double x, final double y, final double z, final CallbackInfoReturnable<Boolean> cir) {
		final Enderman self = (Enderman) (Object) this;
		if (!self.level().isClientSide() && Domes.keepsOut(self, new Vec3(x, y + 1.0, z)) != null) {
			cir.setReturnValue(false);
		}
	}
}
