package nanotechbody.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import nanotechbody.server.NanoServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Seeing someone's shield wall is seeing them: they're in it (1.8.0), so a mob that can see the wall goes for them, and
 * its hits land on the wall (costing energy, not health). Without this, the wall's blocks hide you from every mob.
 */
@Mixin(LivingEntity.class)
public abstract class WallSightMixin {
	@WrapOperation(method = "hasLineOfSight(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/level/ClipContext$Block;Lnet/minecraft/world/level/ClipContext$Fluid;D)Z",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;clip(Lnet/minecraft/world/level/ClipContext;)Lnet/minecraft/world/phys/BlockHitResult;"))
	private BlockHitResult nanotech$seeTheWall(final Level level, final ClipContext context, final Operation<BlockHitResult> original,
		@Local(argsOnly = true) final Entity target) {
		final BlockHitResult hit = original.call(level, context);
		if (hit.getType() == HitResult.Type.BLOCK && NanoServer.partOfWall(target, hit.getBlockPos())) {
			return BlockHitResult.miss(hit.getLocation(), hit.getDirection(), hit.getBlockPos());
		}
		return hit;
	}
}
