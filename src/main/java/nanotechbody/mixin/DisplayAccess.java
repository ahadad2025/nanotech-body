package nanotechbody.mixin;

import com.mojang.math.Transformation;
import net.minecraft.world.entity.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** A display's size and turn (1.14.0: the cubes drifting in a nanite camp's growth tank, see NaniteCampPiece). */
@Mixin(Display.class)
public interface DisplayAccess {
	@Invoker("setTransformation")
	void nanotech$setTransformation(Transformation transformation);
}
