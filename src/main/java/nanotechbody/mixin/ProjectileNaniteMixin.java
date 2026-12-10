package nanotechbody.mixin;

import nanotechbody.form.ArrowRules;
import nanotechbody.server.ChillServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Something cold thrown or shot hitting a player (a snowball, an ice ball, a Stray's arrow): it chills a nanite body (see ChillRules). */
@Mixin(Projectile.class)
public abstract class ProjectileNaniteMixin {
	@Inject(method = "hitTargetOrDeflectSelf", at = @At("HEAD"), cancellable = true)
	private void nanotech$nanites(final HitResult hit, final CallbackInfoReturnable<ProjectileDeflection> cir) {
		if (!(hit instanceof EntityHitResult entityHit) || !(entityHit.getEntity() instanceof Player player)) {
			return;
		}
		final Projectile self = (Projectile) (Object) this;
		if (player instanceof ServerPlayer serverPlayer && ArrowRules.cold(self) && !ArrowRules.blocked(serverPlayer, self)) {
			ChillServer.chill(serverPlayer, ArrowRules.coldName(self));
		}
	}
}
