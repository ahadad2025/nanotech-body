package nanotechbody.mixin;

import nanotechbody.item.NanoItems;
import nanotechbody.server.HandUseServer;
import nanotechbody.server.TridentRecall;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The trident inside your nanites, thrown by an empty hand (a hand's copy of it, see NanoUse and HandUseServer): it
 * always comes back (Loyalty built in, as fast as Loyalty III), and back at its owner it goes into them, not into the
 * inventory. Nobody else can pick it up, and it never drops as an item (lost, it's simply gone: the real one is still
 * inside).
 */
@Mixin(ThrownTrident.class)
public abstract class ThrownTridentCopyMixin extends AbstractArrow implements TridentRecall {
	@Shadow
	@Final
	private static EntityDataAccessor<Byte> ID_LOYALTY;

	@Shadow
	private boolean dealtDamage;

	private ThrownTridentCopyMixin() {
		super(null, null);
	}

	@Inject(method = "<init>(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;)V", at = @At("RETURN"))
	private void nanotech$copyThrown(final Level level, final LivingEntity owner, final ItemStack stack, final CallbackInfo ci) {
		if (!stack.has(NanoItems.IN_USE)) {
			return;
		}
		this.entityData.set(ID_LOYALTY, (byte) Math.max(3, this.entityData.get(ID_LOYALTY)));
		this.pickup = AbstractArrow.Pickup.DISALLOWED;
		if (owner instanceof ServerPlayer player) {
			HandUseServer.thrown(player, (ThrownTrident) (Object) this);
		}
	}

	@Inject(method = "tryPickup", at = @At("HEAD"), cancellable = true)
	private void nanotech$copyBack(final Player player, final CallbackInfoReturnable<Boolean> cir) {
		if (!this.getPickupItemStackOrigin().has(NanoItems.IN_USE)) {
			return;
		}
		if (player instanceof ServerPlayer owner && this.ownedBy(player)) {
			HandUseServer.cameBack(owner, (ThrownTrident) (Object) this);
			cir.setReturnValue(true);
		} else {
			cir.setReturnValue(false);
		}
	}

	@Override
	public void nanotech$recall() {
		this.dealtDamage = true;
	}
}
