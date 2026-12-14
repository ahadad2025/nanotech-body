package nanotechbody.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import nanotechbody.form.NanoUse;
import net.minecraft.client.player.FirstPersonHandsAndItems;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Your own view of your hand using what's inside (see NanoUse): in first person the bow (the crossbow, the shield) is
 * in your hand while you use it, drawn the way one in hand is. (Others see it the same way: the world shows them the
 * hand's copy while it's in use.)
 */
@Mixin(FirstPersonHandsAndItems.class)
public abstract class HandUseLookMixin {
	@WrapOperation(method = {"tick", "evaluateWhichHandsToRender"},
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getMainHandItem()Lnet/minecraft/world/item/ItemStack;"))
	private static ItemStack nanotech$handUseInHand(final LocalPlayer player, final Operation<ItemStack> original) {
		return NanoUse.shownInHand(player, original.call(player));
	}
}
