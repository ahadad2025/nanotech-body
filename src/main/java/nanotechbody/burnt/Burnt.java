package nanotechbody.burnt;

import java.util.function.Function;
import nanotechbody.Versions;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.EntityType.Builder;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

public final class Burnt {
	public static final Block SLAGCRUST = block("slagcrust", Block::new, crust());
	public static final Block GLOWING_SLAGCRUST = block("glowing_slagcrust", HotCrustBlock::new, crust().lightLevel(state -> 9));
	public static final Block SLAG_LUMP = block("slag_lump", SlagLumpBlock::new, crust().strength(1.0F, 3.0F).lightLevel(state -> 3).noOcclusion());
	public static final Block SLAG_SPLAT = block(
		"slag_splat",
		SlagSplatBlock::new,
		Properties.of()
			.mapColor(MapColor.COLOR_ORANGE)
			.replaceable()
			.noCollision()
			.instabreak()
			.sound(BlockSoundSets.SLIME_BLOCK)
			.lightLevel(state -> 10)
			.pushReaction(PushReaction.POPPED)
			.noLootTable()
	);
	public static final Item SLAGCRUST_ITEM = item(SLAGCRUST);
	public static final Item GLOWING_SLAGCRUST_ITEM = item(GLOWING_SLAGCRUST);
	public static final Item SLAG_LUMP_ITEM = item(SLAG_LUMP);
	public static final Item HOT_SLAG = thing(
		"hot_slag", HotSlagItem::new, Versions.asFuel(new net.minecraft.world.item.Item.Properties().fireResistant(), 1600)
	);
	public static final Item HEAT_COIL = thing(
		"heat_coil", HeatCoilItem::new, new net.minecraft.world.item.Item.Properties().stacksTo(1).rarity(Rarity.RARE).fireResistant()
	);
	public static final EntityType<Cinder> CINDER = creature(
		"cinder",
		net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityType.Builder.<Cinder>createMob(
				Cinder::new,
				MobCategory.MONSTER,
				mob -> mob.spawnPlacement(SpawnPlacementTypes.ON_GROUND, Types.MOTION_BLOCKING_NO_LEAVES, Cinder::canSpawn)
					.defaultAttributes(Cinder::createAttributes)
			)
			.sized(0.875F, 0.95F)
			.eyeHeight(0.75F)
			.fireImmune()
			.clientTrackingRange(10)
			.notInPeaceful()
	);
	public static final EntityType<Slag> SLAG = creature(
		"slag", Builder.of(Slag::new, MobCategory.MISC).sized(0.3F, 0.3F).clientTrackingRange(6).updateInterval(5).fireImmune().noLootTable()
	);
	public static final Item CINDER_SPAWN_EGG = thing(
		"cinder_spawn_egg", SpawnEggItem::new, Versions.spawnEgg(new net.minecraft.world.item.Item.Properties(), CINDER)
	);

	private Burnt() {
	}

	private static Identifier id(final String name) {
		return Identifier.fromNamespaceAndPath("nanotechbody", name);
	}

	private static Block block(final String name, final Function<Properties, Block> make, final Properties properties) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, id(name));
		return Registry.register(BuiltInRegistries.BLOCK, key, make.apply(properties.setId(key)));
	}

	private static Item item(final Block block) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, BuiltInRegistries.BLOCK.getKey(block));
		return Registry.register(
			BuiltInRegistries.ITEM, key, new BlockItem(block, new net.minecraft.world.item.Item.Properties().setId(key).useBlockDescriptionPrefix())
		);
	}

	private static Item thing(final String name, final Function<net.minecraft.world.item.Item.Properties, Item> make, final net.minecraft.world.item.Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, make.apply(properties.setId(key)));
	}

	private static <T extends Entity> EntityType<T> creature(final String name, final Builder<T> builder) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
	}

	private static Properties crust() {
		return Properties.of()
			.mapColor(MapColor.COLOR_BLACK)
			.instrument(NoteBlockInstrument.BASEDRUM)
			.requiresCorrectToolForDrops()
			.strength(1.2F, 4.2F)
			.sound(BlockSoundSets.BASALT);
	}

	public static void init() {
		Versions.burns(HOT_SLAG, 1600);
		BurntFeature.init();
		BrokenSmelter.init();
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.NATURAL_BLOCKS).register(output -> {
			output.accept(SLAGCRUST_ITEM);
			output.accept(GLOWING_SLAGCRUST_ITEM);
			output.accept(SLAG_LUMP_ITEM);
		});
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(output -> {
			output.accept(HOT_SLAG);
			output.accept(HEAT_COIL);
		});
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS).register(output -> output.accept(CINDER_SPAWN_EGG));
	}
}
