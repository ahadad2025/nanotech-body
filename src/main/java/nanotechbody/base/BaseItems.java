package nanotechbody.base;

import java.util.UUID;
import nanotechbody.NanotechBody;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import org.jspecify.annotations.Nullable;

/** Nanite Base Protection (1.10.0): the item of 4 rods, a single rod, and the rod block. */
public final class BaseItems {
	private BaseItems() {
	}

	private static Identifier id(final String path) {
		return Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, path);
	}

	/** How many rods the item still holds (4 when crafted; a broken rod drops as 1). */
	public static final DataComponentType<Integer> RODS = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, id("rods"),
		DataComponentType.<Integer>builder().persistent(com.mojang.serialization.Codec.intRange(1, 4))
			.networkSynchronized(ByteBufCodecs.VAR_INT).build());
	/** Which set its rods belong to (given when the first one goes down): a rod only joins its own set. */
	public static final DataComponentType<UUID> ROD_SET = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, id("rod_set"),
		DataComponentType.<UUID>builder().persistent(UUIDUtil.CODEC).networkSynchronized(UUIDUtil.STREAM_CODEC).build());

	public static final ResourceKey<Block> ROD_KEY = ResourceKey.create(Registries.BLOCK, id("nanite_rod"));
	public static final NaniteRodBlock ROD = Registry.register(BuiltInRegistries.BLOCK, ROD_KEY, new NaniteRodBlock(
		BlockBehaviour.Properties.of()
			.setId(ROD_KEY)
			.mapColor(MapColor.DIAMOND)
			.strength(3.0F, 3600000.0F)
			.lightLevel(state -> state.getValue(NaniteRodBlock.LIT) ? 12 : 5)
			.sound(BlockSoundSets.COPPER_BULB)
			.noOcclusion()
			.noLootTable()
			.pushReaction(PushReaction.IMMOVEABLE)));

	public static final ResourceKey<Item> ITEM_KEY = ResourceKey.create(Registries.ITEM, id("nanite_base_protection"));
	public static final NaniteRodsItem ITEM = Registry.register(BuiltInRegistries.ITEM, ITEM_KEY, new NaniteRodsItem(ROD,
		new Item.Properties().setId(ITEM_KEY).stacksTo(1).rarity(Rarity.EPIC).fireResistant()
			.component(RODS, 4)));

	public static int rods(final ItemStack stack) {
		return stack.getOrDefault(RODS, 4);
	}

	public static @Nullable UUID set(final ItemStack stack) {
		return stack.get(ROD_SET);
	}

	/** A single rod of this set (what a broken rod drops). */
	public static ItemStack single(final UUID set) {
		final ItemStack stack = new ItemStack(ITEM);
		stack.set(RODS, 1);
		stack.set(ROD_SET, set);
		return stack;
	}

	public static void init() {
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(output -> output.accept(ITEM));
	}
}
