package nanotechbody.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import java.util.Map;
import nanotechbody.base.DomeGuard;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Explosions: no block inside a dome switched on breaks (or catches fire), and nothing inside a dome is hurt or thrown
 * by a blast outside it. And your shield wall stands: it takes the blast (and pays for it), so you aren't thrown out of it.
 */
@Mixin(ServerExplosion.class)
public abstract class DomeExplosionMixin {
	@Shadow
	@Final
	private ServerLevel level;
	@Shadow
	@Final
	private Vec3 center;

	@Shadow
	@Final
	private Map<Player, Vec3> hitPlayers;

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

	/** (1.33.8) Thrown by the blast, you'd be out of your shield wall, and it would fall: no throw while it stands. */
	@Inject(method = {"hurtEntities()V", "hurtEntities(Ljava/util/List;)V"}, at = @At("RETURN"))
	private void nanotech$wallStands(final CallbackInfo ci) {
		hitPlayers.keySet().removeIf(player -> {
			if (NanoAttachments.get(player).form() != NanoForm.WALL) {
				return false;
			}
			player.setDeltaMovement(Vec3.ZERO);
			return true;
		});
	}
}
