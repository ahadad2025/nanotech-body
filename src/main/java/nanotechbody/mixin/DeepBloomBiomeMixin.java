package nanotechbody.mixin;

import com.mojang.datafixers.util.Pair;
import java.util.function.Consumer;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.OverworldBiomeBuilder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The Deep Bloom in the Overworld's list of biomes (1.28.0), so the world knows it (its features, /locate). Its place is
 * decided by DeepBloomPlaceMixin (see bloom.BloomPlace.deep): here it has the largest offset there is, so the list's own
 * "nearest wins" never picks it by itself (a cave at any depth has a biome within 0.5 of it, and this is never under 1).
 */
@Mixin(OverworldBiomeBuilder.class)
public abstract class DeepBloomBiomeMixin {
	@Inject(method = "addUndergroundBiomes", at = @At("TAIL"))
	private void nanotech$deepBloom(final Consumer<Pair<Climate.ParameterPoint, ResourceKey<Biome>>> consumer, final CallbackInfo ci) {
		if (nanotechbody.bloom.BloomKeys.VANILLA_ONLY.get() != null) {
			return;
		}
		for (Climate.Parameter weirdness : new Climate.Parameter[] {Climate.Parameter.span(-0.4F, -0.26666668F), Climate.Parameter.span(0.26666668F, 0.4F)}) {
			consumer.accept(Pair.of(Climate.parameters(Climate.Parameter.span(-0.45F, 0.55F), Climate.Parameter.span(-0.35F, 0.1F),
				Climate.Parameter.span(-0.11F, 0.8F), Climate.Parameter.span(-0.375F, 1.0F), Climate.Parameter.span(0.2F, 0.9F), weirdness, 1.0F),
				nanotechbody.bloom.BloomKeys.DEEP));
		}
	}
}
