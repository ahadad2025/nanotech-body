package nanotechbody.server;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import nanotechbody.NanotechBody;
import nanotechbody.Txt;
import nanotechbody.burnt.Burnt;
import nanotechbody.form.KineticRules;
import nanotechbody.form.SuitEnchants;
import nanotechbody.form.Upgrades;
import nanotechbody.form.Upgrades.Track;
import nanotechbody.item.NanoItems;
import nanotechbody.lost.Lost;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.HolderLookup.RegistryLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments.Mutable;

/**
 * /nanoworld max (1.20.0, for operators; /nano max on your own screen asks for it): a maxed-out Nanites item, like the command-block /give from 1.19.5. It carries every
 * enchantment the suit can hold at its highest level (of two that can't both be on, the second comes in switched off: swap
 * them on the power wheel), every upgrade at its top level, a full kinetic charge, and inside it one maxed item of each kind
 * the nanites carry: tools, weapons, a shield, an elytra, a lightning rod, and a shulker box with maxed netherite armor and
 * the mod's own items. Right-click it with no nanites in you to take it in. Built from the game's own lists each time, so
 * it keeps up with new enchantments.
 */
public final class MaxNanites {
	private MaxNanites() {
	}

	/**
	 * Which of two clashing enchantments wins (the earlier one in this list): the suit's picks, and the carried trident's
	 * and bow's (loyalty and channeling, infinity).
	 */
	private static final List<ResourceKey<Enchantment>> SUIT_FIRST = List.of(Enchantments.FORTUNE, Enchantments.SHARPNESS, Enchantments.DENSITY,
		Enchantments.RIPTIDE, Enchantments.MULTISHOT, Enchantments.PROTECTION, Enchantments.DEPTH_STRIDER);
	private static final List<ResourceKey<Enchantment>> TOOLS_FIRST = List.of(Enchantments.FORTUNE, Enchantments.SHARPNESS, Enchantments.DENSITY,
		Enchantments.LOYALTY, Enchantments.CHANNELING, Enchantments.MULTISHOT, Enchantments.INFINITY, Enchantments.PROTECTION,
		Enchantments.DEPTH_STRIDER);

	/** The mod's own items in the shulker box (after the 4 armor pieces), as many as stack (all that fit in 23 slots). */
	private static final String[] MOD_ITEMS = {"seed_nanites", "glow_nanites", "medical_nanites", "mending_nanites", "nanite_foam", "naniteball",
		"nanite_arrow", "tracker_arrow", "tracker_dart", "nanite_tag", "nanite_magnet", "nanite_brush", "nanite_digger", "recall_tonic",
		"recall_vial_and_hub", "handbook", "nanite_base_protection", "nanite_beacon", "glimmer_jar", "bloom_core", "lattice_seedling",
		"cube_bloom", "tumbler_spawn_egg"};

	public static void init() {
		// (under the operators' /nanoworld; /nano max on a player's own screen asks for this)
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(Commands.literal("nanoworld")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
			.then(Commands.literal("max")
				.executes(context -> give(context.getSource(), List.of(context.getSource().getPlayerOrException())))
				.then(Commands.argument("targets", EntityArgument.players())
					.executes(context -> give(context.getSource(), EntityArgument.getPlayers(context, "targets")))))));
	}

	private static int give(final CommandSourceStack source, final Collection<ServerPlayer> players) {
		for (ServerPlayer player : players) {
			final ItemStack stack = make(player.level().registryAccess());
			if (!player.getInventory().add(stack)) {
				player.drop(stack, false, Prediction.SERVER_ONLY);
			}
		}
		final int count = players.size();
		source.sendSuccess(() -> Txt.t("max.given", "Gave maxed-out nanites to %s player(s). Right-click them with no nanites in you to take them in.", count)
			.withStyle(ChatFormatting.AQUA), true);
		return count;
	}

	/** The maxed-out Nanites item. */
	public static ItemStack make(final HolderLookup.Provider registries) {
		final HolderLookup.RegistryLookup<Enchantment> enchantments = registries.lookupOrThrow(Registries.ENCHANTMENT);
		final ItemStack nanites = new ItemStack(NanoItems.NANITES);
		nanites.set(DataComponents.CUSTOM_NAME, Component.literal("Nanites (maxed out)").withStyle(style -> style.withColor(ChatFormatting.AQUA).withItalic(false)));

		// every enchantment the suit takes, at its highest level; of two that clash, the one picked first is on
		final ItemEnchantments.Mutable all = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
		final List<Holder<Enchantment>> on = new ArrayList<>();
		final List<Holder<Enchantment>> off = new ArrayList<>();
		for (Holder<Enchantment> enchantment : ordered(enchantments, SUIT_FIRST)) {
			if (SuitEnchants.part(enchantment) == null || enchantment.is(EnchantmentTags.CURSE)) {
				continue;
			}
			all.set(enchantment, enchantment.value().getMaxLevel());
			if (on.stream().anyMatch(one -> SuitEnchants.clash(one, enchantment))) {
				off.add(enchantment);
			} else {
				on.add(enchantment);
			}
		}
		nanites.set(DataComponents.ENCHANTMENTS, all.toImmutable());
		nanites.set(NanoItems.SUIT_OFF, List.copyOf(off));

		int upgrades = 0;
		for (Upgrades.Track track : Upgrades.Track.values()) {
			upgrades = Upgrades.with(upgrades, track, Upgrades.TOP);
		}
		nanites.set(NanoItems.UPGRADES, upgrades);
		nanites.set(NanoItems.KINETIC_CHARGE, KineticRules.MAX);

		// inside: one maxed item of each kind
		final List<ItemStack> inside = new ArrayList<>();
		for (Item item : List.of(Items.NETHERITE_PICKAXE, Items.NETHERITE_AXE, Items.NETHERITE_SHOVEL, Items.NETHERITE_HOE, Items.SHEARS,
			Items.NETHERITE_SWORD, Items.MACE, Items.NETHERITE_SPEAR, Items.TRIDENT, Items.BOW, Items.CROSSBOW, Items.SHIELD)) {
			inside.add(maxed(item, enchantments));
		}
		final List<ItemStack> box = new ArrayList<>();
		for (Item item : List.of(Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS)) {
			box.add(maxed(item, enchantments));
		}
		for (String id : MOD_ITEMS) {
			final var item = BuiltInRegistries.ITEM.getOptional(Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, id));
			if (item.isPresent() && box.size() < 27) {
				final ItemStack stack = new ItemStack(item.get());
				stack.setCount(Math.min(64, stack.getMaxStackSize()));
				box.add(stack);
			}
		}
		final ItemStack shulker = new ItemStack(vanilla("cyan_shulker_box"));
		shulker.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(box));
		inside.add(shulker);
		inside.add(maxed(Items.ELYTRA, enchantments));
		inside.add(new ItemStack(vanilla("lightning_rod")));
		inside.add(new ItemStack(Burnt.HEAT_COIL));
		inside.add(new ItemStack(Lost.STRAY_MEMORY));
		nanites.set(NanoItems.CARRIED, ItemContainerContents.fromItems(inside));
		return nanites;
	}

	/** A vanilla item by its name (the same in every version: some kinds are grouped by color or weathering in code). */
	private static Item vanilla(final String id) {
		return BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(id));
	}

	/** An item with every enchantment it can take, at the highest level (of two that clash, the one picked first; no curses). */
	private static ItemStack maxed(final Item item, final HolderLookup.RegistryLookup<Enchantment> enchantments) {
		final ItemStack stack = new ItemStack(item);
		final ItemEnchantments.Mutable on = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
		for (Holder<Enchantment> enchantment : ordered(enchantments, TOOLS_FIRST)) {
			if (enchantment.is(EnchantmentTags.CURSE) || !enchantment.value().canEnchant(stack)) {
				continue;
			}
			if (on.keySet().stream().allMatch(one -> Enchantment.areCompatible(one, enchantment))) {
				on.set(enchantment, enchantment.value().getMaxLevel());
			}
		}
		stack.set(DataComponents.ENCHANTMENTS, on.toImmutable());
		return stack;
	}

	/** Every enchantment: the picked ones first (in their order), then the rest by name. */
	private static List<Holder<Enchantment>> ordered(final HolderLookup.RegistryLookup<Enchantment> enchantments, final List<ResourceKey<Enchantment>> first) {
		final List<Holder<Enchantment>> list = new ArrayList<>(enchantments.listElements().toList());
		list.sort(Comparator.<Holder<Enchantment>>comparingInt(holder -> {
			final int at = holder.unwrapKey().map(first::indexOf).orElse(-1);
			return at < 0 ? first.size() : at;
		}).thenComparing(holder -> holder.unwrapKey().map(key -> key.identifier().toString()).orElse("")));
		return list;
	}
}
