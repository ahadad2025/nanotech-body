package nanotechbody.mixin;

import java.util.UUID;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * What a swarm shot needs to know about something lying on the ground before it brings it back: whether only one player
 * may pick it up (and who), and whether it can be picked up at all (a map maker's display never can).
 */
@Mixin(ItemEntity.class)
public interface ItemEntityAccess {
	@Accessor("target")
	UUID nanotech$target();

	@Accessor("pickupDelay")
	int nanotech$pickupDelay();
}
