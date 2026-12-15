package nanotechbody.mixin;

import nanotechbody.base.Domes;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.village.VillageSiege;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A zombie siege on a village finds no place to start inside a dome switched on. */
@Mixin(VillageSiege.class)
public abstract class DomeSiegeMixin {
	@Inject(method = "findRandomSpawnPos", at = @At("RETURN"), cancellable = true)
	private void nanotech$dome(final ServerLevel level, final BlockPos pos, final CallbackInfoReturnable<Vec3> cir) {
		final Vec3 spot = cir.getReturnValue();
		if (spot != null && Domes.guardAt(level, spot) != null) {
			cir.setReturnValue(null);
		}
	}
}
