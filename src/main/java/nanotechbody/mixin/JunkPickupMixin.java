package nanotechbody.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Junk picked up with a full stack of it already carried is eaten instead (1.12.0, see server JunkServer). */
@Mixin(ItemEntity.class)
public abstract class JunkPickupMixin {
	@Inject(method = "playerTouch", at = @At("HEAD"), cancellable = true)
	private void nanotech$eatJunk(final Player player, final CallbackInfo ci) {
		if (player instanceof ServerPlayer serverPlayer && nanotechbody.server.JunkServer.eat((ItemEntity) (Object) this, serverPlayer)) {
			ci.cancel();
		}
	}
}
