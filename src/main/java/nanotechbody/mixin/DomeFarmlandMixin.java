package nanotechbody.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import nanotechbody.base.Dome;
import nanotechbody.base.Domes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Farmland inside a dome switched on is only trampled by players let in. */
@Mixin(FarmlandBlock.class)
public abstract class DomeFarmlandMixin {
	@WrapOperation(method = "fallOn", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/level/block/FarmlandBlock;turnToBaseBlock(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)V"))
	private void nanotech$dome(final FarmlandBlock self, final Entity entity, final BlockState state, final Level level, final BlockPos pos,
		final Operation<Void> original) {
		final Dome dome = Domes.guardAt(level, pos);
		if (dome == null || entity instanceof Player player && Domes.trusted(player, dome)) {
			original.call(self, entity, state, level, pos);
		}
	}
}
