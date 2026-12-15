package nanotechbody.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import nanotechbody.base.DomeGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The wither doesn't break blocks inside a dome switched on. */
@Mixin(WitherBoss.class)
public abstract class DomeWitherMixin {
	@WrapOperation(method = "customServerAiStep", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/server/level/ServerLevel;destroyBlock(Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/entity/Entity;)Z"))
	private boolean nanotech$dome(final ServerLevel level, final BlockPos pos, final boolean drop, final Entity breaker,
		final Operation<Boolean> original) {
		return !DomeGuard.shields(level, pos) && original.call(level, pos, drop, breaker);
	}
}
