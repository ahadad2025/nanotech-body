package nanotechbody.bloom;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;

/** The Nanite Bloom's name (on its own, so where the world picks biomes needn't load the Bloom's blocks). */
public final class BloomKeys {
	private BloomKeys() {
	}

	public static final ResourceKey<Biome> BIOME = ResourceKey.create(Registries.BIOME,
		Identifier.fromNamespaceAndPath(nanotechbody.NanotechBody.MOD_ID, "nanite_bloom"));

	/** (1.28.0) The Deep Bloom: the Bloom's caves, under it. */
	public static final ResourceKey<Biome> DEEP = ResourceKey.create(Registries.BIOME,
		Identifier.fromNamespaceAndPath(nanotechbody.NanotechBody.MOD_ID, "deep_bloom"));

	/** Set while the game builds its own registries from its code alone, without the mod's data (see VanillaRegistriesMixin). */
	public static final ThreadLocal<Boolean> VANILLA_ONLY = new ThreadLocal<>();
}
