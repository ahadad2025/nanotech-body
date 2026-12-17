package nanotechbody.mixin;

import net.minecraft.core.HolderLookup;
import net.minecraft.data.registries.VanillaRegistries;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * (1.19.5) The game's own registries, built from its code alone (a check in a development setup, and making data): they
 * don't have the Nanite Bloom, which comes from the mod's data, so the overworld's biome map is built without it there
 * (see BloomBiomeMixin). Worlds you play load the data, and have it.
 */
@Mixin(VanillaRegistries.class)
public abstract class VanillaRegistriesMixin {
	@Inject(method = "createWorldLookup", at = @At("HEAD"))
	private static void nanotech$vanillaOnly(final CallbackInfoReturnable<HolderLookup.Provider> cir) {
		nanotechbody.bloom.BloomKeys.VANILLA_ONLY.set(Boolean.TRUE);
	}

	@Inject(method = "createWorldLookup", at = @At("RETURN"))
	private static void nanotech$vanillaOnlyDone(final CallbackInfoReturnable<HolderLookup.Provider> cir) {
		nanotechbody.bloom.BloomKeys.VANILLA_ONLY.remove();
	}
}
