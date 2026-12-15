package nanotechbody.mixin;

import java.util.List;
import nanotechbody.base.DomeGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.Hopper;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A hopper outside a dome switched on can't take from, or put into, anything inside it. */
@Mixin(HopperBlockEntity.class)
public abstract class DomeHopperMixin {
	@Shadow
	private Direction facing;

	@Inject(method = "getAttachedContainer", at = @At("RETURN"), cancellable = true)
	private static void nanotech$domeInto(final Level level, final BlockPos blockPos, final HopperBlockEntity self,
		final CallbackInfoReturnable<Container> cir) {
		if (cir.getReturnValue() != null && DomeGuard.crossesIn(level, blockPos, blockPos.relative(((DomeHopperMixin) (Object) self).facing))) {
			cir.setReturnValue(null);
		}
	}

	@Inject(method = "getSourceContainer", at = @At("RETURN"), cancellable = true)
	private static void nanotech$domeFrom(final Level level, final Hopper hopper, final BlockPos pos, final BlockState state,
		final CallbackInfoReturnable<Container> cir) {
		if (cir.getReturnValue() != null
			&& DomeGuard.crossesIn(level, BlockPos.containing(hopper.getLevelX(), hopper.getLevelY(), hopper.getLevelZ()), pos)) {
			cir.setReturnValue(null);
		}
	}

	@Inject(method = "getItemsAtAndAbove", at = @At("RETURN"), cancellable = true)
	private static void nanotech$domeItems(final Level level, final Hopper hopper, final CallbackInfoReturnable<List<ItemEntity>> cir) {
		if (!cir.getReturnValue().isEmpty()) {
			final BlockPos at = BlockPos.containing(hopper.getLevelX(), hopper.getLevelY(), hopper.getLevelZ());
			if (DomeGuard.crossesIn(level, at, at.above())) {
				cir.setReturnValue(List.of());
			}
		}
	}
}
