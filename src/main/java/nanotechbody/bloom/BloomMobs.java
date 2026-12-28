package nanotechbody.bloom;

import nanotechbody.NanotechBody;
import nanotechbody.Versions;
import nanotechbody.burnt.Cinder;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityType.Builder;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.Heightmap.Types;

/**
 * The Nanite Bloom's life (1.19.5): the Glimmer (its fireflies), the Tumbler (a gentle frame of cubes you can tame), the
 * Shardling (a crystal star that fires its shards at you) and its Shard, and the Sentry (a floating searchlight that
 * calls the Shardlings). Their kinds, their spawn eggs, and their rules for coming into the world (where: the biome's
 * own spawn lists).
 */
public final class BloomMobs {
	private BloomMobs() {
	}

	public static final EntityType<Glimmer> GLIMMER = register("glimmer",
		FabricEntityType.Builder.createMob(Glimmer::new, MobCategory.AMBIENT, mob -> mob
				.spawnPlacement(SpawnPlacementTypes.NO_RESTRICTIONS, Heightmap.Types.MOTION_BLOCKING, Glimmer::canSpawn)
				.defaultAttributes(Glimmer::createAttributes))
			.sized(0.3F, 0.3F).eyeHeight(0.15F).clientTrackingRange(8));

	public static final EntityType<Tumbler> TUMBLER = register("tumbler",
		FabricEntityType.Builder.createMob(Tumbler::new, MobCategory.CREATURE, mob -> mob
				.spawnPlacement(SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Tumbler::canSpawn)
				.defaultAttributes(Tumbler::createAttributes))
			.sized(0.8F, 0.8F).eyeHeight(0.5F).clientTrackingRange(10));

	public static final EntityType<Shardling> SHARDLING = register("shardling",
		FabricEntityType.Builder.createMob(Shardling::new, MobCategory.MONSTER, mob -> mob
				.spawnPlacement(SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules)
				.defaultAttributes(Shardling::createAttributes))
			.sized(0.8F, 0.8F).eyeHeight(0.4F).clientTrackingRange(8).notInPeaceful());

	public static final EntityType<Sentry> SENTRY = register("sentry",
		FabricEntityType.Builder.createMob(Sentry::new, MobCategory.MONSTER, mob -> mob
				.spawnPlacement(SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Sentry::canSpawn)
				.defaultAttributes(Sentry::createAttributes))
			.sized(0.9F, 1.1F).eyeHeight(0.55F).clientTrackingRange(10).notInPeaceful());
	public static final EntityType<TameSentry> TAME_SENTRY = register(
		"tame_sentry",
		net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityType.Builder.<TameSentry>createMob(
				TameSentry::new, MobCategory.MISC, mob -> mob.defaultAttributes(TameSentry::createAttributes)
			)
			.sized(0.9F, 1.1F)
			.eyeHeight(0.55F)
			.clientTrackingRange(16)
			.fireImmune()
	);

	/** (1.24.0) The Bloom's grazer. */
	public static final EntityType<Bloomback> BLOOMBACK = register("bloomback",
		FabricEntityType.Builder.createMob(Bloomback::new, MobCategory.CREATURE, mob -> mob
				.spawnPlacement(SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Bloomback::canSpawn)
				.defaultAttributes(Bloomback::createAttributes))
			.sized(0.95F, 1.3F).eyeHeight(1.0F).clientTrackingRange(10));

	/** (1.24.0) The Bloom's ambush hunter, shut as a block of moss. */
	public static final EntityType<Lurker> LURKER = register("lurker",
		FabricEntityType.Builder.createMob(Lurker::new, MobCategory.MONSTER, mob -> mob
				.spawnPlacement(SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Lurker::canSpawn)
				.defaultAttributes(Lurker::createAttributes))
			.sized(0.98F, 0.98F).eyeHeight(0.6F).clientTrackingRange(10).notInPeaceful());

	public static final EntityType<Shard> SHARD = register("shard",
		EntityType.Builder.<Shard>of(Shard::new, MobCategory.MISC).sized(0.2F, 0.2F).clientTrackingRange(6).updateInterval(5).noLootTable());

	public static final Item GLIMMER_SPAWN_EGG = egg("glimmer_spawn_egg", GLIMMER);
	public static final Item TUMBLER_SPAWN_EGG = egg("tumbler_spawn_egg", TUMBLER);
	public static final Item SHARDLING_SPAWN_EGG = egg("shardling_spawn_egg", SHARDLING);
	public static final Item SENTRY_SPAWN_EGG = egg("sentry_spawn_egg", SENTRY);
	public static final Item TAME_SENTRY_SPAWN_EGG = egg("tame_sentry_spawn_egg", TAME_SENTRY);
	public static final Item BLOOMBACK_SPAWN_EGG = egg("bloomback_spawn_egg", BLOOMBACK);
	public static final Item LURKER_SPAWN_EGG = egg("lurker_spawn_egg", LURKER);

	/** (1.28.0) One of the Bloom's own creatures (they mend in a Nanite Pool)? */
	public static boolean bloomCreature(final Entity entity) {
		return entity instanceof Glimmer
			|| entity instanceof Tumbler
			|| entity instanceof Shardling
			|| entity instanceof Sentry
			|| entity instanceof TameSentry
			|| entity instanceof Bloomback
			|| entity instanceof Lurker
			|| entity instanceof Cinder;
	}

	private static <T extends Entity> EntityType<T> register(final String name, final EntityType.Builder<T> builder) {
		final ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
	}

	private static Item egg(final String name, final EntityType<?> type) {
		final ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, name));
		return Registry.register(BuiltInRegistries.ITEM, key, new SpawnEggItem(nanotechbody.Versions.spawnEgg(new Item.Properties(), type).setId(key)));
	}

	static void init() {
		BloomNights.init();
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS).register(output -> {
			output.accept(GLIMMER_SPAWN_EGG);
			output.accept(TUMBLER_SPAWN_EGG);
			output.accept(SHARDLING_SPAWN_EGG);
			output.accept(SENTRY_SPAWN_EGG);
			output.accept(TAME_SENTRY_SPAWN_EGG);
			output.accept(BLOOMBACK_SPAWN_EGG);
			output.accept(LURKER_SPAWN_EGG);
		});
	}
}
