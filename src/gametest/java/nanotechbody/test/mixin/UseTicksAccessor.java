package nanotechbody.test.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** How long an entity has left of the item it's using (for tests: a stand-in player that's held its shield up a while). */
@Mixin(LivingEntity.class)
public interface UseTicksAccessor {
	@Accessor("useItemRemaining")
	void nanotech$setUseItemRemaining(int ticks);
}
