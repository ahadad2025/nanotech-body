package nanotechbody.mixin;

import nanotechbody.base.Dome;
import nanotechbody.base.Domes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Where an item would put something (a bucket's water, a spawn egg's mob...): not inside a dome you're not let into. */
@Mixin(Player.class)
public abstract class DomeMayUseMixin {
	@Inject(method = "mayUseItemAt", at = @At("RETURN"), cancellable = true)
	private void nanotech$dome(final BlockPos pos, final Direction direction, final ItemStack itemStack, final CallbackInfoReturnable<Boolean> cir) {
		final Player player = (Player) (Object) this;
		if (cir.getReturnValueZ() && !player.isSpectator()) {
			final Dome dome = Domes.guardAt(player.level(), pos);
			if (dome != null && !Domes.trusted(player, dome)) {
				cir.setReturnValue(false);
			}
		}
	}
}
