package nanotechbody.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import nanotechbody.form.InsideKind;
import nanotechbody.form.NanoUse;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.PiercingWeapon;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The world's side of a jab with the spear inside (see JabMixin, NanoUse): an empty hand's jab counts as made with a
 * copy of the spear (the nanites' better enchantments on top), the game's own jab runs with the main hand holding it,
 * and the wear (Lunge's too) goes back to the real one inside.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class JabServerMixin {
	@WrapOperation(method = "handlePlayerAction",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;getItemInHand(Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/item/ItemStack;"))
	private ItemStack nanotech$jabWith(final ServerPlayer player, final InteractionHand hand, final Operation<ItemStack> original,
		@Local(argsOnly = true) final ServerboundPlayerActionPacket packet, @Share("jab") final LocalRef<ItemStack> jab) {
		final ItemStack held = original.call(player, hand);
		if (packet.getAction() != ServerboundPlayerActionPacket.Action.STAB || hand != InteractionHand.MAIN_HAND || !held.isEmpty()) {
			return held;
		}
		final ItemStack spear = NanoUse.jabSpear(player);
		if (spear.isEmpty()) {
			return held;
		}
		final ItemStack copy = NanoUse.copyFor(player, InsideKind.SPEAR, spear);
		jab.set(copy);
		return copy;
	}

	@WrapOperation(method = "handlePlayerAction",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/component/PiercingWeapon;attack(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;)V"))
	private void nanotech$jab(final PiercingWeapon weapon, final LivingEntity attacker, final EquipmentSlot slot, final Operation<Void> original,
		@Share("jab") final LocalRef<ItemStack> jab) {
		final ItemStack copy = jab.get();
		if (copy == null || copy.isEmpty() || !(attacker instanceof ServerPlayer player)) {
			original.call(weapon, attacker, slot);
			return;
		}
		final NanoUse.Mark mark = copy.get(nanotechbody.item.NanoItems.IN_USE); // (read now: worn out by the jab, the copy's gone, mark and all)
		NanoUse.with(player, copy, () -> {
			original.call(weapon, attacker, slot);
			return null;
		});
		if (mark != null) {
			nanotechbody.server.HandUseServer.wearBack(player, copy, mark);
		}
	}
}
