package nanotechbody.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import nanotechbody.form.NanoUse;
import nanotechbody.item.NanoItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * An empty hand using what's inside your nanites (see NanoUse): while a use starts, the main hand counts as holding the
 * hand's copy; while it goes on, the game keeps using the copy although the hand is empty (and stops if the copy's no
 * longer good: the thing taken out, something put in the hand); when it ends, what it did goes back to the real one
 * (see HandUseServer). (Letting go, the copy is what's let go of: the bow shoots.)
 */
@Mixin(LivingEntity.class)
public abstract class HandUseMixin {
	@Shadow
	protected ItemStack useItem;

	@Shadow
	public abstract boolean isUsingItem();

	@Shadow
	public abstract void stopUsingItem();

	@Inject(method = "getItemInHand", at = @At("HEAD"), cancellable = true)
	private void nanotech$standIn(final InteractionHand hand, final CallbackInfoReturnable<ItemStack> cir) {
		final ItemStack stand = NanoUse.stand((LivingEntity) (Object) this, hand);
		if (stand != null) {
			cir.setReturnValue(stand);
		}
	}

	/** (The same for the game's look at the main hand's slot: a jab's hits, Lunge, a spear charge's hits all look there.) */
	@Inject(method = "getItemBySlot", at = @At("HEAD"), cancellable = true)
	private void nanotech$standInSlot(final EquipmentSlot slot, final CallbackInfoReturnable<ItemStack> cir) {
		if (slot == EquipmentSlot.MAINHAND) {
			final ItemStack stand = NanoUse.stand((LivingEntity) (Object) this, InteractionHand.MAIN_HAND);
			if (stand != null) {
				cir.setReturnValue(stand);
			}
		}
	}

	/** Each tick of a use of a hand's copy (a spear charge's hits), the main hand counts as holding it. */
	@WrapOperation(method = "updateUsingItem",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;onUseTick(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;I)V"))
	private void nanotech$handUseTick(final ItemStack stack, final Level level, final LivingEntity entity, final int ticks, final Operation<Void> original) {
		if (NanoUse.isHands(stack) && entity.getMainHandItem().isEmpty()) {
			NanoUse.with(entity, stack, () -> {
				original.call(stack, level, entity, ticks);
				return null;
			});
		} else {
			original.call(stack, level, entity, ticks);
		}
	}

	@Inject(method = "updatingUsingItem", at = @At("HEAD"), cancellable = true)
	private void nanotech$handUseStillGood(final CallbackInfo ci) {
		if (this.isUsingItem() && (this.useItem.has(NanoItems.IN_USE) && !NanoUse.stillGood((LivingEntity) (Object) this, this.useItem)
			|| this.useItem.isEmpty() && (Object) ((Object) this) instanceof ServerPlayer player && nanotechbody.server.HandUseServer.using(player))) {
			this.stopUsingItem(); // (gone: worn out in use, say)
			ci.cancel();
		}
	}

	@WrapOperation(method = {"updatingUsingItem", "releaseUsingItem"},
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getItemInHand(Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/item/ItemStack;"))
	private ItemStack nanotech$handUseGoesOn(final LivingEntity entity, final InteractionHand hand, final Operation<ItemStack> original) {
		final ItemStack held = original.call(entity, hand);
		return held.isEmpty() && this.useItem.has(NanoItems.IN_USE) ? this.useItem : held;
	}

	@Inject(method = "stopUsingItem", at = @At("HEAD"))
	private void nanotech$handUseEnds(final CallbackInfo ci) {
		if ((Object) ((Object) this) instanceof ServerPlayer player
			&& (this.useItem.has(NanoItems.IN_USE) || this.useItem.isEmpty() && nanotechbody.server.HandUseServer.using(player))) {
			nanotechbody.server.HandUseServer.finished(player, this.useItem);
		}
	}
}
