package nanotechbody.mixin;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * (1.31.0) A Nanite Tag goes on before a creature's own use of your click, the way a Name Tag does. Before, a tamed dog
 * took the click itself and sat down (a cat, a parrot, a horse or a villager the same), so the tag never got to it: only
 * creatures that do nothing with a click (a zombie, say) could be tagged.
 */
@Mixin(Mob.class)
public abstract class NaniteTagFirstMixin {
	@Inject(method = "checkAndHandleImportantInteractions", at = @At("HEAD"), cancellable = true)
	private void nanotech$tagFirst(final Player player, final InteractionHand hand, final CallbackInfoReturnable<InteractionResult> cir) {
		final ItemStack stack = player.getItemInHand(hand);
		if (stack.getItem() instanceof nanotechbody.gadget.NaniteTagItem tag) {
			final InteractionResult result = tag.interactLivingEntity(stack, player, (Mob) (Object) this, hand);
			if (result != InteractionResult.PASS) {
				cir.setReturnValue(result); // (its "already tagged" too: the creature doesn't sit down instead)
			}
		}
	}
}
