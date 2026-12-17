package nanotechbody.beacon;

import nanotechbody.NanotechBody;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/**
 * The Nanite Beacon (1.19.5) as a block of its own: the block, its item, its block entity, its screen (a container, like
 * a beacon's: you put the ingot in) and what its item keeps (the powers paid for, the custom effect).
 */
public final class NanoBeacon {
	private NanoBeacon() {
	}

	private static Identifier id(final String path) {
		return Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, path);
	}

	/** What a Nanite Beacon item keeps from the beacon it was (the powers paid for and its custom effect). */
	public static final DataComponentType<BeaconPowers> POWERS = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, id("beacon_powers"),
		DataComponentType.<BeaconPowers>builder().persistent(BeaconPowers.CODEC).networkSynchronized(BeaconPowers.STREAM_CODEC).build());

	public static final ResourceKey<Block> BLOCK_KEY = ResourceKey.create(Registries.BLOCK, id("nanite_beacon"));
	public static final NaniteBeaconBlock BLOCK = Registry.register(BuiltInRegistries.BLOCK, BLOCK_KEY, new NaniteBeaconBlock(
		BlockBehaviour.Properties.of()
			.setId(BLOCK_KEY)
			.mapColor(MapColor.DIAMOND)
			.strength(3.0F)
			.lightLevel(state -> 15)
			.noOcclusion()
			.isRedstoneConductor((state, level, pos) -> false)
			.sound(BlockSoundSets.GLASS)));

	public static final ResourceKey<Item> ITEM_KEY = ResourceKey.create(Registries.ITEM, id("nanite_beacon"));
	public static final BlockItem ITEM = Registry.register(BuiltInRegistries.ITEM, ITEM_KEY, new BlockItem(BLOCK,
		new Item.Properties().setId(ITEM_KEY).rarity(Rarity.EPIC).useBlockDescriptionPrefix()));

	public static final BlockEntityType<NaniteBeaconBlockEntity> ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id("nanite_beacon"),
		new BlockEntityType<>(NaniteBeaconBlockEntity::new, java.util.Set.of(BLOCK)));

	public static final MenuType<NaniteBeaconMenu> MENU = Registry.register(BuiltInRegistries.MENU, id("nanite_beacon"),
		new MenuType<>(NaniteBeaconMenu::new, FeatureFlags.VANILLA_SET));

	public static void init() {
		// (the fields above register themselves when this class loads) in the creative menu with the functional blocks
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(output -> output.accept(ITEM));
	}
}
