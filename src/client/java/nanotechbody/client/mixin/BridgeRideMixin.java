package nanotechbody.client.mixin;

import nanotechbody.client.look.BridgeRide;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Riding your bridge's wave: your own game moves you along it instead of walking (see BridgeRide). */
@Mixin(Player.class)
public abstract class BridgeRideMixin {
	@Inject(method = "travel", at = @At("HEAD"), cancellable = true)
	private void nanotech$rideTheWave(final Vec3 input, final CallbackInfo ci) {
		if ((Object) ((Object) this) instanceof LocalPlayer player && BridgeRide.riding(player) && BridgeRide.travel(player)) {
			ci.cancel();
		}
	}
}
