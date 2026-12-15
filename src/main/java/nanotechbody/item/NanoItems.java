package nanotechbody.item;

import nanotechbody.NanotechBody;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

/** The mod's items. */
public final class NanoItems {
	private NanoItems() {
	}

	public static final ResourceKey<Item> NANITES_KEY = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "nanites"));
	public static final Item NANITES = Registry.register(
		BuiltInRegistries.ITEM, NANITES_KEY,
		// (enchantable like armor: what's on it goes into the suit when you absorb it, see SuitEnchants; its own tooltip lists
		// the enchantments by the pieces they work on, so the game's plain list, and its "When on Feet" numbers, are hidden)
		new NanitesItem(new Item.Properties().setId(NANITES_KEY).stacksTo(16).rarity(Rarity.RARE).enchantable(15)
			.component(net.minecraft.core.component.DataComponents.TOOLTIP_DISPLAY, new net.minecraft.world.item.component.TooltipDisplay(net.minecraft.world.item.component.TooltipDisplay.DEFAULT.splitLines(), false,
				new java.util.LinkedHashSet<>(java.util.List.of(net.minecraft.core.component.DataComponents.ENCHANTMENTS,
					net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS)))))
	);

	/**
	 * On a Nanites item: which of its enchantments were switched off in the suit it came out of (see SuitEnchants), so they
	 * come back switched off when it's absorbed again.
	 */
	public static final net.minecraft.core.component.DataComponentType<java.util.List<net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment>>>
		SUIT_OFF = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "suit_enchantments_off"),
		net.minecraft.core.component.DataComponentType.<java.util.List<net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment>>>builder()
			.persistent(net.minecraft.world.item.enchantment.Enchantment.CODEC.listOf())
			.networkSynchronized(net.minecraft.world.item.enchantment.Enchantment.STREAM_CODEC.apply(net.minecraft.network.codec.ByteBufCodecs.list()))
			.build());

	/**
	 * On a Nanites item: the kinetic charge (KineticRules, half hearts) its nanites were holding when they came out of you,
	 * back in you when it's absorbed again.
	 */
	/** Nanites taken out while chilled: how long they still take to thaw (see NaniteChill). */
	public static final net.minecraft.core.component.DataComponentType<NaniteChill.Chill> CHILL = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "chill"),
		net.minecraft.core.component.DataComponentType.<NaniteChill.Chill>builder()
			.persistent(NaniteChill.Chill.CODEC)
			.networkSynchronized(NaniteChill.Chill.STREAM_CODEC)
			.build());

	/** The upgrades fed to these nanites (1.14.0, packed: see Upgrades), carried while they're out of you. */
	public static final net.minecraft.core.component.DataComponentType<Integer> UPGRADES = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "upgrades"),
		net.minecraft.core.component.DataComponentType.<Integer>builder()
			.persistent(com.mojang.serialization.Codec.INT)
			.networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT)
			.build());

	public static final net.minecraft.core.component.DataComponentType<Integer> KINETIC_CHARGE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "kinetic_charge"),
		net.minecraft.core.component.DataComponentType.<Integer>builder()
			.persistent(com.mojang.serialization.Codec.INT)
			.networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT)
			.build());

	/**
	 * On a Nanites item: the things they carry, taken out of you with "Keep items with nanites" on, or with no room for
	 * them in the inventory (see InsideServer.out). Back inside you when it's absorbed again; spilled if it's destroyed.
	 */
	public static final net.minecraft.core.component.DataComponentType<net.minecraft.world.item.component.ItemContainerContents> CARRIED =
		Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "carried"),
			net.minecraft.core.component.DataComponentType.<net.minecraft.world.item.component.ItemContainerContents>builder()
				.persistent(net.minecraft.world.item.component.ItemContainerContents.CODEC)
				.networkSynchronized(net.minecraft.world.item.component.ItemContainerContents.STREAM_CODEC)
				.cacheEncoding()
				.build());

	/**
	 * On something that's been inside your nanites (or worn with them): its luck for growing its enchantments (see
	 * UpgradeRules: log10 of "one in" how many minutes), kept on it so taking it out and in again changes nothing.
	 */
	public static final net.minecraft.core.component.DataComponentType<Float> UPGRADE_LUCK = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "upgrade_luck"),
		net.minecraft.core.component.DataComponentType.<Float>builder()
			.persistent(com.mojang.serialization.Codec.FLOAT)
			.networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.FLOAT)
			.build());

	/**
	 * On the copy an empty hand uses of something inside (see NanoUse): which kind, and its wear when the use began.
	 * Never saved: the copy only lives while it's in use.
	 */
	public static final net.minecraft.core.component.DataComponentType<nanotechbody.form.NanoUse.Mark> IN_USE = Registry.register(
		BuiltInRegistries.DATA_COMPONENT_TYPE, Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "in_use"),
		net.minecraft.core.component.DataComponentType.<nanotechbody.form.NanoUse.Mark>builder()
			.networkSynchronized(nanotechbody.form.NanoUse.Mark.STREAM_CODEC)
			.build());

	/** Seed Nanites: a pinch of nanites to put into a block or a pond (see nanotechbody.seed.SeedRules). */
	public static final ResourceKey<Item> SEED_NANITES_KEY = ResourceKey.create(Registries.ITEM,
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "seed_nanites"));
	public static final Item SEED_NANITES = Registry.register(
		BuiltInRegistries.ITEM, SEED_NANITES_KEY,
		new nanotechbody.seed.SeedNanitesItem(new Item.Properties().setId(SEED_NANITES_KEY).stacksTo(64).rarity(Rarity.UNCOMMON))
	);

	/** The Nanite Magnet: pulls Seed Nanites back out of a block or a pond (see nanotechbody.seed.SeedMagnet). */
	public static final ResourceKey<Item> NANITE_MAGNET_KEY = ResourceKey.create(Registries.ITEM,
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "nanite_magnet"));
	public static final Item NANITE_MAGNET = Registry.register(
		BuiltInRegistries.ITEM, NANITE_MAGNET_KEY,
		new nanotechbody.seed.NaniteMagnetItem(new Item.Properties().setId(NANITE_MAGNET_KEY).durability(250)
			.repairable(net.minecraft.world.item.Items.IRON_INGOT).rarity(Rarity.UNCOMMON))
	);

	/** A can of Nanite Foam: thrown, it swells into a lump of hard foam where it lands (see nanotechbody.gadget.NaniteFoam). */
	public static final ResourceKey<Item> NANITE_FOAM_KEY = ResourceKey.create(Registries.ITEM,
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "nanite_foam"));
	public static final Item NANITE_FOAM = Registry.register(
		BuiltInRegistries.ITEM, NANITE_FOAM_KEY,
		new nanotechbody.gadget.NaniteFoamItem(new Item.Properties().setId(NANITE_FOAM_KEY).stacksTo(16).rarity(Rarity.UNCOMMON)
			// dispensers fire Nanite Foam the way they fire snowballs
			.dispensed(net.minecraft.core.dispenser.DispenseBehaviorIds.DEFAULT_PROJECTILE))
	);

	/** A vial of Mending Nanites: they knit a worn tool, weapon or piece of armor in your other hand back together. */
	public static final ResourceKey<Item> MENDING_NANITES_KEY = ResourceKey.create(Registries.ITEM,
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "mending_nanites"));
	public static final Item MENDING_NANITES = Registry.register(
		BuiltInRegistries.ITEM, MENDING_NANITES_KEY,
		new nanotechbody.gadget.MendingNanitesItem(new Item.Properties().setId(MENDING_NANITES_KEY)
			.durability(nanotechbody.gadget.MendingNanitesItem.USES).rarity(Rarity.UNCOMMON))
	);

	/** Medical Nanites: capsules that clear harmful effects and heal you from the inside. */
	public static final ResourceKey<Item> MEDICAL_NANITES_KEY = ResourceKey.create(Registries.ITEM,
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "medical_nanites"));
	public static final Item MEDICAL_NANITES = Registry.register(
		BuiltInRegistries.ITEM, MEDICAL_NANITES_KEY,
		new nanotechbody.gadget.MedicalNanitesItem(new Item.Properties().setId(MEDICAL_NANITES_KEY).stacksTo(16).rarity(Rarity.UNCOMMON)
			.component(net.minecraft.core.component.DataComponents.CONSUMABLE, net.minecraft.world.item.component.Consumable.builder()
				.consumeSeconds(0.8F).animation(net.minecraft.world.item.ItemUseAnimation.EAT).build()))
	);

	/** Enchanted books and Nanites on a crafting table: the books' enchantments go onto the nanites (see NaniteEnchanting). */
	public static final net.minecraft.world.item.crafting.RecipeSerializer<NaniteEnchanting> NANITE_ENCHANTING = Registry.register(
		BuiltInRegistries.RECIPE_SERIALIZER, Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "nanite_enchanting"), NaniteEnchanting.SERIALIZER);

	public static void init() {
		// in the creative menu with the tools and utilities
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(output -> {
			output.accept(NANITES);
			output.accept(SEED_NANITES);
			output.accept(NANITE_MAGNET);
			output.accept(NANITE_FOAM);
			output.accept(MENDING_NANITES);
			output.accept(MEDICAL_NANITES);
		});
	}
}
