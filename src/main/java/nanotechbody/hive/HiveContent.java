package nanotechbody.hive;

import nanotechbody.NanotechBody;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** The Hive's things (1.29.0): the Hive Vault, the Hive's swarm and its cubes, their sounds. */
public final class HiveContent {
	private HiveContent() {
	}

	private static Identifier id(final String name) {
		return Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, name);
	}

	// ---------------------------------------------------------------- sounds

	public static final SoundEvent SWARM_AMBIENT = sound("hive_swarm.ambient");
	public static final SoundEvent SWARM_HURT = sound("hive_swarm.hurt");
	public static final SoundEvent SWARM_DEATH = sound("hive_swarm.death");
	public static final SoundEvent SWARM_RISE = sound("hive_swarm.rise");
	public static final SoundEvent SWARM_ROAR = sound("hive_swarm.roar");
	public static final SoundEvent SWARM_STREAM = sound("hive_swarm.stream");
	public static final SoundEvent SWARM_DIVE = sound("hive_swarm.dive");
	public static final SoundEvent SWARM_POUR = sound("hive_swarm.pour");
	public static final SoundEvent SWARM_SPLIT = sound("hive_swarm.split");
	public static final SoundEvent SWARM_JOIN = sound("hive_swarm.join");
	/** (1.30.1) The Unbound's spear: drawing it in and aiming, and letting it go; and nanites shaken loose by it. */
	public static final SoundEvent SWARM_LANCE_CHARGE = sound("hive_swarm.lance_charge");
	public static final SoundEvent SWARM_LANCE = sound("hive_swarm.lance");
	public static final SoundEvent SHAKEN_LOOSE = sound("shaken_loose");
	public static final SoundEvent POOL_FREEZE = sound("nanite_pool.freeze");

	private static SoundEvent sound(final String name) {
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id(name), SoundEvent.createVariableRangeEvent(id(name)));
	}

	// ---------------------------------------------------------------- the vault

	public static final Block HIVE_VAULT = block("hive_vault", BlockBehaviour.Properties.of().mapColor(MapColor.DEEPSLATE).strength(-1.0F, 3600000.0F)
		.sound(BlockSoundSets.VAULT).lightLevel(state -> 6).noLootTable().pushReaction(PushReaction.IMMOVEABLE).isValidSpawn((state, level, pos, type) -> false));
	public static final BlockEntityType<HiveVaultBlockEntity> HIVE_VAULT_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id("hive_vault"),
		new BlockEntityType<>(HiveVaultBlockEntity::new, java.util.Set.of(HIVE_VAULT)));
	public static final Item HIVE_VAULT_ITEM = blockItem(HIVE_VAULT, Rarity.EPIC);

	/**
	 * (1.30.0) The Hive Armor Trim's smithing template, found in the Hive Vault (and rarely its chests): a honeycomb of
	 * cells with the Unbound's lit core on the chest (trim_pattern nanotechbody:hive; its pictures are in the game's trim
	 * grays, so every trim material colours it). Copied as the game's own are: 7 diamonds and a Bloomstone.
	 */
	public static final Item HIVE_ARMOR_TRIM = trimTemplate("hive_armor_trim_smithing_template");

	private static Item trimTemplate(final String name) {
		final ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id(name));
		return Registry.register(BuiltInRegistries.ITEM, key,
			net.minecraft.world.item.SmithingTemplateItem.createArmorTrimTemplate(new Item.Properties().setId(key).rarity(Rarity.UNCOMMON)));
	}

	private static Block block(final String name, final BlockBehaviour.Properties properties) {
		final ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, id(name));
		return Registry.register(BuiltInRegistries.BLOCK, key, new HiveVaultBlock(properties.setId(key)));
	}

	private static Item blockItem(final Block block, final Rarity rarity) {
		final ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, BuiltInRegistries.BLOCK.getKey(block));
		return Registry.register(BuiltInRegistries.ITEM, key, new BlockItem(block, new Item.Properties().setId(key).useBlockDescriptionPrefix().rarity(rarity)));
	}

	// ---------------------------------------------------------------- the swarm

	public static final EntityType<HiveSwarm> HIVE_SWARM = register("hive_swarm",
		FabricEntityType.Builder.createMob(HiveSwarm::new, MobCategory.MONSTER, mob -> mob.defaultAttributes(HiveSwarm::createAttributes))
			.sized(2.6F, 2.6F).eyeHeight(1.3F).clientTrackingRange(10).notInPeaceful());
	public static final EntityType<HiveCube> HIVE_CUBE = register("hive_cube",
		EntityType.Builder.<HiveCube>of(HiveCube::new, MobCategory.MISC).sized(0.3F, 0.3F).clientTrackingRange(8).updateInterval(2).noLootTable());
	public static final Item HIVE_SWARM_SPAWN_EGG = egg("hive_swarm_spawn_egg", HIVE_SWARM);

	private static <T extends Entity> EntityType<T> register(final String name, final EntityType.Builder<T> builder) {
		final ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
	}

	private static Item egg(final String name, final EntityType<?> type) {
		final ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, new SpawnEggItem(nanotechbody.Versions.spawnEgg(new Item.Properties(), type).setId(key)));
	}

	static void init() {
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS).register(output -> {
			output.accept(HIVE_SWARM_SPAWN_EGG);
			output.accept(HIVE_VAULT_ITEM);
		});
		// (the game keeps its trim templates with the ingredients)
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(output -> output.accept(HIVE_ARMOR_TRIM));
		HiveRules.init();
	}
}
