package nanotechbody.mixin;

import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Where the Deep Bloom goes (1.28.0): every biome the world looks up passes here, and under the Bloom's own climate at
 * cave depths (bloom.BloomPlace.deep) it's the Deep Bloom, unless the game picked lush caves, dripstone caves or the deep
 * dark there. Only in a biome source whose list has the Deep Bloom in it (the Overworld's: see DeepBloomBiomeMixin). In
 * new land.
 */
@Mixin(MultiNoiseBiomeSource.class)
public abstract class DeepBloomPlaceMixin {
	/** The Deep Bloom in this source's list (null: not in it), once looked for. */
	@Unique
	private Holder<Biome> nanotech$deep;
	@Unique
	private volatile boolean nanotech$looked;

	@Shadow
	private Climate.ParameterList<Holder<Biome>> parameters() {
		throw new AssertionError();
	}

	@Inject(method = "getNoiseBiome(Lnet/minecraft/world/level/biome/Climate$TargetPoint;)Lnet/minecraft/core/Holder;", at = @At("RETURN"),
		cancellable = true)
	private void nanotech$deepBloom(final Climate.TargetPoint at, final CallbackInfoReturnable<Holder<Biome>> cir) {
		if (!nanotechbody.bloom.BloomPlace.deep(at)) {
			return;
		}
		if (!this.nanotech$looked) {
			for (com.mojang.datafixers.util.Pair<Climate.ParameterPoint, Holder<Biome>> entry : this.parameters().values()) {
				if (entry.getSecond().is(nanotechbody.bloom.BloomKeys.DEEP)) {
					this.nanotech$deep = entry.getSecond();
					break;
				}
			}
			this.nanotech$looked = true;
		}
		final Holder<Biome> deep = this.nanotech$deep;
		if (deep == null) {
			return;
		}
		final Holder<Biome> was = cir.getReturnValue();
		if (!was.is(Biomes.LUSH_CAVES) && !was.is(Biomes.DRIPSTONE_CAVES) && !was.is(Biomes.DEEP_DARK)) {
			cir.setReturnValue(deep);
		}
	}
}
