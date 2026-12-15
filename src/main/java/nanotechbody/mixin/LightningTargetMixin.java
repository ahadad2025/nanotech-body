package nanotechbody.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A lightning rod inside you (1.14.0): a storm's lightning that would strike near you strikes you (see LightningRodServer). */
@Mixin(ServerLevel.class)
public abstract class LightningTargetMixin {
	@ModifyReturnValue(method = "findLightningTargetAround", at = @At("RETURN"))
	private BlockPos nanotech$drawLightning(final BlockPos target) {
		return nanotechbody.server.LightningRodServer.redirect((ServerLevel) (Object) this, target);
	}
}
