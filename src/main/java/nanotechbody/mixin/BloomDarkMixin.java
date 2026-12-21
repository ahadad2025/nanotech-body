package nanotechbody.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.ServerLevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * (1.24.0) The Nanite Bloom's soft glow doesn't keep its monsters away: in the Bloom, a spot dim enough for a monster at
 * night is one with a block light up to 7 (its cube blooms, glimleaf and lattice glow 3 to 7), not 0 as elsewhere. Before,
 * that glow lit nearly all of the Bloom, so no monster (its own Shardlings and Sentries included) ever came there at night.
 */
@Mixin(Monster.class)
public abstract class BloomDarkMixin {
	@Inject(method = "isDarkEnoughToSpawn", at = @At("HEAD"), cancellable = true)
	private static void nanotechbody$bloomGlow(final ServerLevelAccessor level, final BlockPos pos, final RandomSource random,
		final CallbackInfoReturnable<Boolean> cir) {
		// (1.28.0: and the Deep Bloom's, lit by its glimroots and pools)
		final net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> biome = level.getBiome(pos);
		if (!biome.is(nanotechbody.bloom.Bloom.BIOME) && !biome.is(nanotechbody.bloom.BloomKeys.DEEP)) {
			return;
		}
		if (level.getBrightness(LightLayer.SKY, pos) > random.nextInt(32) || level.getBrightness(LightLayer.BLOCK, pos) > 7) {
			cir.setReturnValue(false);
			return;
		}
		cir.setReturnValue(level.getMaxLocalRawBrightness(pos) <= random.nextInt(8));
	}
}
