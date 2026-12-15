package nanotechbody.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import nanotechbody.base.DomeGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A piston outside a dome switched on can't push or pull blocks inside it (worked out the same on the server and each game). */
@Mixin(PistonBaseBlock.class)
public abstract class DomePistonMixin {
	@WrapOperation(method = {"moveBlocks", "checkIfExtend"}, at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/level/block/piston/PistonStructureResolver;resolve()Z"))
	private boolean nanotech$dome(final PistonStructureResolver resolver, final Operation<Boolean> original) {
		if (!original.call(resolver)) {
			return false;
		}
		final PistonResolverAccessor at = (PistonResolverAccessor) resolver;
		final Level level = at.nanotech$level();
		final BlockPos piston = at.nanotech$pistonPos();
		for (BlockPos pos : resolver.getToPush()) {
			if (DomeGuard.crossesIn(level, piston, pos) || DomeGuard.crossesIn(level, piston, pos.relative(at.nanotech$pushDirection()))) {
				return false;
			}
		}
		for (BlockPos pos : resolver.getToDestroy()) {
			if (DomeGuard.crossesIn(level, piston, pos)) {
				return false;
			}
		}
		return true;
	}
}
