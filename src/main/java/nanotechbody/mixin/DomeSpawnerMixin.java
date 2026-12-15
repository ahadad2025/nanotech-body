package nanotechbody.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import nanotechbody.base.DomeGuard;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BaseSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Mobs from a spawner are marked, so a dome leaves a mob farm inside a base alone. */
@Mixin(BaseSpawner.class)
public abstract class DomeSpawnerMixin {
	@WrapOperation(method = "serverTick", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/server/level/ServerLevel;tryAddFreshEntityWithPassengers(Lnet/minecraft/world/entity/Entity;)Z"))
	private boolean nanotech$mark(final ServerLevel level, final Entity entity, final Operation<Boolean> original) {
		entity.addTag(DomeGuard.FROM_SPAWNER);
		return original.call(level, entity);
	}
}
