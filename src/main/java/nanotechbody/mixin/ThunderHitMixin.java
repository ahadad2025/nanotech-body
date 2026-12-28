package nanotechbody.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LightningBolt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Struck by lightning with a lightning rod inside you (1.14.0): the rod grounds it through your cubes, so it doesn't hurt or
 * set you alight; it overcharges you instead (see LightningRodServer).
 */
@Mixin(Entity.class)
public abstract class ThunderHitMixin {
	@Inject(method = "thunderHit", at = @At("HEAD"), cancellable = true)
	private void nanotech$grounded(final ServerLevel level, final LightningBolt bolt, final CallbackInfo ci) {
		if ((Object) ((Object) this) instanceof ServerPlayer player && nanotechbody.server.LightningRodServer.grounds(player)) {
			nanotechbody.server.LightningRodServer.grounded(player);
			// a bolt hits whatever's near it every tick of its flash: only the first one overcharges you
			if (bolt.getHitEntities().noneMatch(hit -> hit == player)) {
				nanotechbody.server.LightningRodServer.struck(player, bolt);
			}
			ci.cancel();
		}
	}
}
