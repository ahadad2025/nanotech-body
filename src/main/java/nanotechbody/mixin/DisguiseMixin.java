package nanotechbody.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import nanotechbody.form.Disguise;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** (1.33.3) A disguised player and a sleeping Lurker don't show in other mods' boxes and maps (Jade, Xaero's radar), which would say who they are. The game itself only asks this about name tags and see-through bodies. */
@Mixin(Entity.class)
public abstract class DisguiseMixin {
	@ModifyReturnValue(method = "isInvisibleTo", at = @At("RETURN"))
	private boolean nanotech$notGivenAway(final boolean invisible, final Player viewer) {
		return invisible || Disguise.fools((Entity) (Object) this, viewer);
	}
}
