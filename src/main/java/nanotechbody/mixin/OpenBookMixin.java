package nanotechbody.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Opening a written book in hand (1.14.0): the researcher's Field notes, read (see FieldNotes). */
@Mixin(ServerPlayer.class)
public abstract class OpenBookMixin {
	@Inject(method = "openItemGui", at = @At("HEAD"))
	private void nanotech$fieldNotes(final ItemStack stack, final InteractionHand hand, final CallbackInfo ci) {
		nanotechbody.world.FieldNotes.opened((ServerPlayer) (Object) this, stack);
	}
}
