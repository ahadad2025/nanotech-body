package nanotechbody.mixin;

import nanotechbody.base.Dome;
import nanotechbody.base.Domes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Boats and minecarts inside a dome switched on can only be broken by players let in. */
@Mixin(VehicleEntity.class)
public abstract class DomeVehicleMixin {
	@Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
	private void nanotech$dome(final ServerLevel level, final DamageSource source, final float damage, final CallbackInfoReturnable<Boolean> cir) {
		if (source.getEntity() instanceof Player player) {
			final VehicleEntity self = (VehicleEntity) (Object) this;
			final Dome dome = Domes.guardAt(level, self.getBoundingBox().getCenter());
			if (dome != null && !Domes.trusted(player, dome)) {
				cir.setReturnValue(false);
			}
		}
	}
}
