package nanotechbody.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.datafixers.util.Pair;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import nanotechbody.bloom.BloomKeys;
import nanotechbody.burnt.BurntKeys;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.Climate.ParameterList;
import net.minecraft.world.level.biome.Climate.ParameterPoint;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterList$Preset$1", priority = 500)
public abstract class BurntBiomeMixin {
	@ModifyReturnValue(method = "apply", at = @At("RETURN"))
	private <T> ParameterList<T> nanotech$burntBloom(final ParameterList<T> list, final Function<ResourceKey<Biome>, T> lookup) {
		if (BloomKeys.VANILLA_ONLY.get() != null) {
			return list;
		}

		List<Pair<ParameterPoint, T>> all = new ArrayList<>(list.values());
		all.add(Pair.of(Climate.parameters(BurntKeys.temperature, BurntKeys.humidity, 0.0F, 0.0F, 0.0F, 0.0F, BurntKeys.offset), lookup.apply(BurntKeys.BIOME)));
		return new ParameterList<>(all);
	}
}
