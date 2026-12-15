package nanotechbody.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(PistonStructureResolver.class)
public interface PistonResolverAccessor {
	@Accessor("level")
	Level nanotech$level();

	@Accessor("pistonPos")
	BlockPos nanotech$pistonPos();

	@Accessor("pushDirection")
	Direction nanotech$pushDirection();
}
