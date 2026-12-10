package nanotechbody.mob;

import nanotechbody.NanotechBody;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * The Nanite Swarm (see NaniteSwarm): its kind, its spawn egg, and where it turns up: deep in the caves of any
 * Overworld biome now and then, and more often in the deep dark (where nothing else comes on its own).
 */
public final class Swarms {
	private Swarms() {
	}

	/** How often it's picked when a monster comes into the world: among a cave's usual ~500, and alone in the deep dark. */
	public static final int CAVE_WEIGHT = 10;
	public static final int DEEP_DARK_WEIGHT = 20;

	public static final EntityType<NaniteSwarm> NANITE_SWARM = register("nanite_swarm",
		FabricEntityType.Builder.createMob(NaniteSwarm::new, MobCategory.MONSTER, mob -> mob
				.spawnPlacement(SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, NaniteSwarm::canSpawn)
				.defaultAttributes(NaniteSwarm::createAttributes))
			.sized(0.9F, 0.9F).eyeHeight(0.45F).clientTrackingRange(8).noLootTable().notInPeaceful()); // (Peaceful sweeps it away, as any monster)

	public static final Item NANITE_SWARM_SPAWN_EGG = item("nanite_swarm_spawn_egg", nanotechbody.Versions.spawnEgg(new Item.Properties(), NANITE_SWARM));

	private static <T extends net.minecraft.world.entity.Entity> EntityType<T> register(final String name, final EntityType.Builder<T> builder) {
		final ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
	}

	private static Item item(final String name, final Item.Properties properties) {
		final ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, name));
		return Registry.register(BuiltInRegistries.ITEM, key, new SpawnEggItem(properties.setId(key)));
	}

	public static void init() {
		BiomeModifications.addSpawn(BiomeSelectors.foundInOverworld().and(BiomeSelectors.excludeByKey(Biomes.DEEP_DARK)), MobCategory.MONSTER,
			NANITE_SWARM, CAVE_WEIGHT, 1, 2);
		BiomeModifications.addSpawn(BiomeSelectors.includeByKey(Biomes.DEEP_DARK), MobCategory.MONSTER, NANITE_SWARM, DEEP_DARK_WEIGHT, 1, 2);
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS).register(output -> output.accept(NANITE_SWARM_SPAWN_EGG));
	}
}
