package nanotechbody.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import nanotechbody.base.DomeGuard;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.trialspawner.TrialSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Trial spawner mobs are marked too (a trial chamber inside a dome still works). */
@Mixin(TrialSpawner.class)
public abstract class DomeTrialSpawnerMixin {
	@WrapOperation(method = "spawnMob", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/server/level/ServerLevel;tryAddFreshEntityWithPassengers(Lnet/minecraft/world/entity/Entity;)Z"))
	private boolean nanotech$mark(final ServerLevel level, final Entity entity, final Operation<Boolean> original) {
		entity.addTag(DomeGuard.FROM_SPAWNER);
		return original.call(level, entity);
	}
}
