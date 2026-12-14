package nanotechbody.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import nanotechbody.client.NanoInput;
import nanotechbody.form.InsideKind;
import nanotechbody.form.NanoUse;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A spear inside, and the left-click set to it (see NanoUse): an empty hand's click at a mob or at the air is a jab with
 * the spear, the game's own (its reach, through everything in a line, its Lunge): the click counts as made with a copy
 * of it, and the world does the same with its copy (see JabServerMixin). A click at a block still digs it.
 */
@Mixin(Minecraft.class)
public abstract class JabMixin {
	@Shadow
	public @Nullable HitResult hitResult;

	@WrapOperation(method = "startAttack",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getItemInHand(Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/item/ItemStack;"))
	private ItemStack nanotech$jab(final LocalPlayer player, final InteractionHand hand, final Operation<ItemStack> original) {
		final ItemStack held = original.call(player, hand);
		if (!held.isEmpty() || hand != InteractionHand.MAIN_HAND || this.hitResult != null && this.hitResult.getType() == HitResult.Type.BLOCK
			|| !NanoInput.worldHasMod()) {
			return held;
		}
		final ItemStack spear = NanoUse.jabSpear(player);
		return spear.isEmpty() ? held : NanoUse.copyFor(player, InsideKind.SPEAR, spear);
	}
}
