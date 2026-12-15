package nanotechbody.mixin;

import net.minecraft.world.entity.Display;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** What a block display shows (1.14.0: the cubes drifting in a nanite camp's growth tank, see NaniteCampPiece). */
@Mixin(Display.BlockDisplay.class)
public interface BlockDisplayAccess {
	@Invoker("setBlockState")
	void nanotech$setBlockState(BlockState state);
}
