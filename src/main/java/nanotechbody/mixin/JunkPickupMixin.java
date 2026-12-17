package nanotechbody.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Junk picked up with a full stack of it already carried is eaten instead (1.12.0, see server JunkServer). (1.19.5) And,
 * with nanites in you and "walking over it leaves it" switched on in the pickup screen, what you've told your nanites to
 * leave alone stays on the ground as you walk over it.
 */
@Mixin(ItemEntity.class)
public abstract class JunkPickupMixin {
	@Inject(method = "playerTouch", at = @At("HEAD"), cancellable = true)
	private void nanotech$eatJunk(final Player player, final CallbackInfo ci) {
		if (!(player instanceof ServerPlayer serverPlayer)) {
			return;
		}
		final ItemEntity self = (ItemEntity) (Object) this;
		final nanotechbody.pickup.PickupFilter filter = nanotechbody.pickup.PickupFilter.of(serverPlayer);
		if (filter.walkLeaves() && nanotechbody.form.NanoAttachments.get(serverPlayer).feature(nanotechbody.form.NanoFeatures.MASTER)
			&& filter.leaves(self.getItem().getItem())) {
			ci.cancel();
			return;
		}
		if (nanotechbody.server.JunkServer.eat(self, serverPlayer)) {
			ci.cancel();
		}
	}
}
