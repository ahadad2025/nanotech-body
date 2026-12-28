package nanotechbody.lost;

import java.util.Set;
import java.util.function.Function;
import nanotechbody.Versions;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.EntityType.Builder;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

public final class Lost {
	public static final Block PALE_PLATING = block("pale_plating", Block::new, pale());
	public static final Block LIT_PALE_PLATING = block("lit_pale_plating", Block::new, pale().lightLevel(state -> 10));
	public static final Block PALE_CUBE = block(
		"pale_cube",
		Block::new,
		Properties.of()
			.mapColor(MapColor.CLAY)
			.instabreak()
			.sound(BlockSoundSets.AMETHYST_CLUSTER)
			.lightLevel(state -> 2)
			.noLootTable()
			.isValidSpawn((state, level, pos, type) -> false)
			.pushReaction(PushReaction.POPPED)
	);
	public static final Block SIGNAL_CORE = block(
		"signal_core",
		SignalCoreBlock::new,
		Properties.of()
			.mapColor(MapColor.DIAMOND)
			.strength(-1.0F, 3600000.0F)
			.sound(BlockSoundSets.CALCITE)
			.lightLevel(state -> 13)
			.noLootTable()
			.isValidSpawn((state, level, pos, type) -> false)
			.pushReaction(PushReaction.IMMOVEABLE)
	);
	public static final BlockEntityType<SignalCoreBlockEntity> SIGNAL_CORE_ENTITY = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE, id("signal_core"), new BlockEntityType<>(SignalCoreBlockEntity::new, Set.of(SIGNAL_CORE))
	);
	public static final Item PALE_PLATING_ITEM = item(PALE_PLATING, Rarity.COMMON);
	public static final Item LIT_PALE_PLATING_ITEM = item(LIT_PALE_PLATING, Rarity.COMMON);
	public static final Item SIGNAL_CORE_ITEM = item(SIGNAL_CORE, Rarity.EPIC);
	public static final Item STRAY_MEMORY = thing(
		"stray_memory", StrayMemoryItem::new, new net.minecraft.world.item.Item.Properties().stacksTo(1).rarity(Rarity.RARE).fireResistant()
	);
	public static final EntityType<Echo> ECHO = creature(
		"echo",
		net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityType.Builder.<Echo>createMob(
				Echo::new, MobCategory.MISC, mob -> mob.defaultAttributes(Echo::createAttributes)
			)
			.sized(0.6F, 1.8F)
			.eyeHeight(1.62F)
			.fireImmune()
			.clientTrackingRange(10)
			.updateInterval(1)
			.noSave()
			.notInPeaceful()
	);
	public static final Item ECHO_SPAWN_EGG = thing("echo_spawn_egg", SpawnEggItem::new, Versions.spawnEgg(new net.minecraft.world.item.Item.Properties(), ECHO));

	private Lost() {
	}

	private static Identifier id(final String name) {
		return Identifier.fromNamespaceAndPath("nanotechbody", name);
	}

	private static Block block(final String name, final Function<Properties, Block> make, final Properties properties) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, id(name));
		return Registry.register(BuiltInRegistries.BLOCK, key, make.apply(properties.setId(key)));
	}

	private static Item item(final Block block, final Rarity rarity) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, BuiltInRegistries.BLOCK.getKey(block));
		return Registry.register(
			BuiltInRegistries.ITEM,
			key,
			new BlockItem(block, new net.minecraft.world.item.Item.Properties().setId(key).useBlockDescriptionPrefix().rarity(rarity))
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

	private static Properties pale() {
		return Properties.of().mapColor(MapColor.CLAY).requiresCorrectToolForDrops().strength(1.5F, 9.0F).sound(BlockSoundSets.CALCITE);
	}

	public static void init() {
		LostSignal.init();
		ServerTickEvents.END_SERVER_TICK.register(Steps::tick);
		ServerEntityEvents.ENTITY_LOAD
			.register(
				(entity, level) -> {
					if (entity.tickCount == 0
						&& entity instanceof Projectile shot
						&& shot.getDeltaMovement().lengthSqr() > 0.01
						&& shot.getOwner() instanceof ServerPlayer by) {
						Steps.shot(by.getUUID());
					}
				}
			);
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.NATURAL_BLOCKS).register(output -> {
			output.accept(PALE_PLATING_ITEM);
			output.accept(LIT_PALE_PLATING_ITEM);
			output.accept(SIGNAL_CORE_ITEM);
		});
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(output -> output.accept(STRAY_MEMORY));
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS).register(output -> output.accept(ECHO_SPAWN_EGG));
	}
}
