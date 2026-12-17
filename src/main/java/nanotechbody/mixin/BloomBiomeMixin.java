package nanotechbody.mixin;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.OverworldBiomeBuilder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Where the Nanite Bloom goes (1.19.5, see bloom.Bloom): in place of some of the Overworld's plains and forests, where it's
 * cool, temperate or warm, not too wet, in two bands of the "weirdness" noise (0.27 to 0.4, and -0.4 to -0.27). The rules
 * are in BloomPlace. It shows in worlds made before it, in new land.
 */
@Mixin(OverworldBiomeBuilder.class)
public abstract class BloomBiomeMixin {
	@Inject(method = "pickMiddleBiome", at = @At("HEAD"), cancellable = true)
	private void nanotech$bloom(final int temperatureIndex, final int humidityIndex, final Climate.Parameter weirdness,
		final CallbackInfoReturnable<ResourceKey<Biome>> cir) {
		if (nanotechbody.bloom.BloomKeys.VANILLA_ONLY.get() == null && nanotechbody.bloom.BloomPlace.takes(temperatureIndex, humidityIndex, weirdness)) {
			cir.setReturnValue(nanotechbody.bloom.BloomKeys.BIOME);
		}
	}
}
