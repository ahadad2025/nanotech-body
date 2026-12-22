package nanotechbody.mixin;

import nanotechbody.bloom.BloomLight;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.ServerLevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * (1.24.0) The Nanite Bloom's soft glow doesn't keep its monsters away. (1.32.0) At all: till then a spot lit by it up to 7
 * could have one, only less often the brighter it was (one lit 7, one time in eight), and one lit more never; now its own
 * light doesn't count for anything there, and any other light counts as it does everywhere (see BloomLight).
 */
@Mixin(Monster.class)
public abstract class BloomDarkMixin {
	@Inject(method = "isDarkEnoughToSpawn", at = @At("HEAD"), cancellable = true)
	private static void nanotechbody$bloomGlow(final ServerLevelAccessor level, final BlockPos pos, final RandomSource random,
		final CallbackInfoReturnable<Boolean> cir) {
		if (level instanceof ServerLevel server && BloomLight.uncounted(server, pos)) {
			cir.setReturnValue(BloomLight.dark(server, pos, random));
		}
	}
}
