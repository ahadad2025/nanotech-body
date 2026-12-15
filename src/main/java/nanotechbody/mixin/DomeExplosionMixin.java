package nanotechbody.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import nanotechbody.base.DomeGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Explosions: no block inside a dome switched on breaks (or catches fire), and nothing inside a dome is hurt or thrown
 * by a blast outside it.
 */
@Mixin(ServerExplosion.class)
public abstract class DomeExplosionMixin {
	@Shadow
	@Final
	private ServerLevel level;
	@Shadow
	@Final
	private Vec3 center;

	@Inject(method = "calculateExplodedPositions", at = @At("RETURN"))
	private void nanotech$dome(final CallbackInfoReturnable<List<BlockPos>> cir) {
		final List<BlockPos> blown = cir.getReturnValue();
		if (!blown.isEmpty()) {
			blown.removeIf(pos -> DomeGuard.shields(level, pos));
		}
	}

	// (NeoForge's explosion hurts entities in an overload that's given the blown-up spots: both are caught)
	@WrapOperation(method = {"hurtEntities()V", "hurtEntities(Ljava/util/List;)V"}, at = @At(value = "INVOKE",
		target = "Lnet/minecraft/server/level/ServerLevel;getEntities(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"))
	private List<Entity> nanotech$domeEntities(final ServerLevel world, final Entity except, final AABB area, final Operation<List<Entity>> original) {
		final List<Entity> hit = original.call(world, except, area);
		if (hit.isEmpty()) {
			return hit;
		}
		final List<Entity> kept = new java.util.ArrayList<>(hit);
		kept.removeIf(entity -> DomeGuard.shieldsFrom(entity, center));
		return kept;
	}
}
