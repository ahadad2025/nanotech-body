package nanotechbody.mixin;

import nanotechbody.base.VillageDefence;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A village that remembers you (you defended it: see base.VillageDefence) trades 10% cheaper with you for three days. */
@Mixin(Villager.class)
public abstract class VillageDiscountMixin {
	@Inject(method = "updateSpecialPrices", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/entity/npc/villager/Villager;getTradingPlayer()Lnet/minecraft/world/entity/player/Player;"))
	private void nanotech$remembered(final Player player, final CallbackInfo ci) {
		VillageDefence.discount((Villager) (Object) this, player);
	}
}
