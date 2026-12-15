package nanotechbody.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A friend riding in your boat form (1.15.0, see BoatRide): the game lets nothing ride a player (a player isn't saved with
 * the world the way a boat is), so this lets someone into a player's boat form. (Where they sit: BoatSeatPositionMixin.)
 */
@Mixin(Entity.class)
public abstract class BoatSeatMixin {
	@WrapOperation(method = "startRiding(Lnet/minecraft/world/entity/Entity;ZZ)Z",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/EntityType;canSerialize()Z"))
	private boolean nanotech$intoTheBoat(final EntityType<?> type, final Operation<Boolean> original, @Local(argsOnly = true) final Entity vehicle) {
		return original.call(type) || nanotechbody.server.BoatRide.boat(vehicle);
	}
}
