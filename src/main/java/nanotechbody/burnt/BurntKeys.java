package nanotechbody.burnt;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;

public final class BurntKeys {
	public static final ResourceKey<Biome> BIOME = ResourceKey.create(Registries.BIOME, Identifier.fromNamespaceAndPath("nanotechbody", "burnt_bloom"));
	public static volatile float temperature = 0.3F;
	public static volatile float humidity = -0.3F;
	public static volatile float offset = 0.0F;

	private BurntKeys() {
	}
}
