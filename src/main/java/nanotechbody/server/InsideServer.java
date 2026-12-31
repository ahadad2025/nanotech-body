package nanotechbody.server;

import it.unimi.dsi.fastutil.objects.Object2IntMap.Entry;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import nanotechbody.NanotechBody;
import nanotechbody.Txt;
import nanotechbody.bloom.Bloom;
import nanotechbody.form.Inside;
import nanotechbody.form.InsideKind;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoState;
import nanotechbody.form.SuitEnchants;
import nanotechbody.form.UpgradeRules;
import nanotechbody.form.Upgrades;
import nanotechbody.form.Upgrades.Track;
import nanotechbody.item.NanoItems;
import nanotechbody.net.NanoPayloads;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlot.Type;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments.Mutable;
import net.minecraft.world.item.equipment.Equippable;
import org.jspecify.annotations.Nullable;

/**
 * The world's side of taking things in (see Inside): in and out, swapping, the switches, what happens to it all when
 * the nanites come out or you die, and mending it.
 */
public final class InsideServer {
	private InsideServer() {
	}

	public static void register() {
		ServerPlayNetworking.registerGlobalReceiver(NanoPayloads.InsideAct.TYPE, (payload, context) -> {
			final ServerPlayer player = context.player();
			switch (payload.act()) {
				case NanoPayloads.InsideAct.TAKE_OUT -> takeOut(player, InsideKind.byOrdinal(payload.value()));
				case NanoPayloads.InsideAct.KEEP -> keep(player, payload.value() != 0);
				case NanoPayloads.InsideAct.RIGHT_CLICK -> {
					if (NanoAttachments.get(player).absorbed()) {
						Inside.set(player, Inside.of(player).withRightClick(Math.max(0, payload.value())));
					}
				}
				case NanoPayloads.InsideAct.USE -> HandUseServer.use(player, payload.value() & 15, payload.value() >>> 4);
				case NanoPayloads.InsideAct.POCKET -> PocketServer.open(player);
				case NanoPayloads.InsideAct.FEED -> {
					if (payload.value() >= 0 && payload.value() < nanotechbody.form.Upgrades.Track.values().length) {
						UpgradeServer.feedFromInventory(player, nanotechbody.form.Upgrades.Track.values()[payload.value()]);
					}
				}
				case NanoPayloads.InsideAct.LEFT_CLICK -> {
					if (NanoAttachments.get(player).absorbed()) {
						Inside.set(player, Inside.of(player).withLeftClick(payload.value() == nanotechbody.form.NanoUse.LEFT_BLADE
							? nanotechbody.form.NanoUse.LEFT_BLADE : nanotechbody.form.NanoUse.LEFT_SPEAR));
					}
				}
				default -> {
				}
			}
		});
	}

	// ------------------------------------------------------------------ in

	/**
	 * The crouch key and the suit key with something in hand (the main hand, or with that empty, the other): the nanites
	 * take it in, or, with one of its kind inside already, swap the two (the one inside comes out into that hand).
	 */
	public static void takeIn(final ServerPlayer player) {
		final NanoState state = NanoAttachments.get(player);
		if (player.isSpectator()) {
			return;
		}
		final InteractionHand hand = !player.getMainHandItem().isEmpty() ? InteractionHand.MAIN_HAND
			: !player.getOffhandItem().isEmpty() ? InteractionHand.OFF_HAND : null;
		if (hand == null) {
			return; // (an empty hand opens the Inside you page, on the player's own screen)
		}
		final ItemStack held = player.getItemInHand(hand);
		if (SuitEnchanting.isBook(held)) {
			SuitEnchanting.soak(player); // a book soaks in, the same as the suit key on its own
			return;
		}
		if (!state.absorbed()) {
			player.sendOverlayMessage(Txt.t("inside.absorb_first", "Absorb nanites first: it's your nanites that take things in"));
			return;
		}
		// 1.29.0: a Swarm Heart takes an upgrade from III to IV
		if (held.is(nanotechbody.bloom.Bloom.SWARM_HEART)) {
			UpgradeServer.feedHeart(player, hand);
			return;
		}
		// 1.14.0: an upgrade's food (diamonds, gold blocks, amethyst shards, blaze rods, netherite scrap) is fed to the nanites
		final nanotechbody.form.Upgrades.Track track = nanotechbody.form.Upgrades.feeds(held);
		if (track != null) {
			UpgradeServer.feedFromHand(player, hand, track);
			return;
		}
		final InsideKind kind = InsideKind.of(held);
		if (kind == null) {
			final net.minecraft.world.item.equipment.Equippable equippable = held.get(net.minecraft.core.component.DataComponents.EQUIPPABLE);
			player.sendOverlayMessage(equippable != null && equippable.slot().getType() == net.minecraft.world.entity.EquipmentSlot.Type.HUMANOID_ARMOR
				? Txt.t("inside.wear_armor", "Put armor on to take it in: what you wear is part of your nanites")
				: Txt.t("inside.cant_take", "Your nanites can't take that in"));
			return;
		}
		if (player.isUsingItem() && player.getUsedItemHand() == hand) {
			player.stopUsingItem();
		}
		if (kind == InsideKind.SHULKER_BOX) {
			PocketServer.closeIfOpen(player);
		}
		final Inside inside = Inside.of(player);
		final ItemStack coming = held.split(1);
		final ItemStack going = inside.get(kind);
		Inside.set(player, inside.with(kind, coming));
		if (!going.isEmpty()) {
			if (held.isEmpty()) {
				player.setItemInHand(hand, going);
			} else {
				give(player, going);
			}
			player.sendOverlayMessage(Txt.t("inside.swapped", "Your nanites took in %s and gave back %s", coming.getHoverName(), going.getHoverName()));
		} else {
			player.sendOverlayMessage(Txt.t("inside.took_in", "Your nanites took in %s", coming.getHoverName()));
			InsideHow.tell(player, kind, coming);
		}
		// (what everyone sees and hears: it lifting off the palm and spiralling up the arm into you, and what you get
		// back printing in your hand: TakeLook)
		fx(player, coming, going, hand == InteractionHand.OFF_HAND, held.isEmpty() && !going.isEmpty());
							if (kind == InsideKind.HEAT) {
								Advance.award(player, "warm_hands");
							}

							if (kind == InsideKind.ECHO) {
								player.sendSystemMessage(
									Txt.t(
										"step_back.learned",
										"Your nanites have the Echo's trick now: they can put you back where you were four seconds ago (%s, or the power wheel).",
										new Object[]{Component.keybind("key.nanotechbody.step_back")}
									)
								);
							}
		nanotechbody.NanotechBody.event("[nanotech] {} took in {}{}", player.getName().getString(), coming.getHoverName().getString(),
			going.isEmpty() ? "" : " (gave back " + going.getHoverName().getString() + ")");
	}

	// ------------------------------------------------------------------ out, one at a time

	/** Is it a tool or a sword, which the nanite hand copies from your bag as well? */
	private static boolean isDug(final InsideKind kind) {
		return kind == InsideKind.PICKAXE || kind == InsideKind.AXE || kind == InsideKind.SHOVEL || kind == InsideKind.HOE || kind == InsideKind.SWORD;
	}

	/** From the Inside you page: this one out, into your hand if it's empty, or your inventory. */
	public static void takeOut(final ServerPlayer player, final InsideKind kind) {
		if (player.isSpectator() || !NanoAttachments.get(player).absorbed()) {
			return;
		}
		if (kind == InsideKind.SHULKER_BOX) {
			PocketServer.closeIfOpen(player);
		}
		final Inside inside = Inside.of(player);
		final ItemStack stack = inside.get(kind);
		if (stack.isEmpty()) {
			return;
		}
		final ItemStack out = stack.copy();
		final boolean toHand = player.getMainHandItem().isEmpty();
		if (toHand) {
			player.setItemInHand(InteractionHand.MAIN_HAND, out);
		} else if (!player.getInventory().add(out) || !out.isEmpty()) {
			player.sendOverlayMessage(Txt.t("inside.no_room", "No room in your inventory for %s", stack.getHoverName()));
			return;
		}
		Inside.set(player, inside.with(kind, ItemStack.EMPTY));
		player.sendOverlayMessage((nanotechbody.form.EnergyRules.fair(player) && isDug(kind) && !SuitEnchants.of(stack).isEmpty()
			? Txt.t("inside.took_out_copied", "Took out %s (your hand still copies it while you carry it)", stack.getHoverName())
			: Txt.t("inside.took_out", "Took out %s", stack.getHoverName())));
		fx(player, ItemStack.EMPTY, stack, false, toHand);
	}

	/** The "Keep items with nanites" switch. */
	public static void keep(final ServerPlayer player, final boolean on) {
		if (!NanoAttachments.get(player).absorbed()) {
			return;
		}
		Inside.set(player, Inside.of(player).withKeep(on));
		player.sendOverlayMessage(on
			? Txt.t("inside.keep_on", "Taking your nanites out, what's inside them now stays with them")
			: Txt.t("inside.keep_off", "Taking your nanites out, what's inside them now comes out into your inventory"));
	}

	// ------------------------------------------------------------------ the nanites come out (or go back in)

	/** How the nanites come out when what's inside doesn't all fit in your inventory. */
	public enum Leftovers {
		/** (you weren't asked: it didn't fit after all) they stay with the nanites, nothing is lost */
		KEEP_UNASKED,
		/** "Yes, drop the extras" */
		DROP,
		/** "Keep the extras with my nanites" */
		KEEP
	}

	/**
	 * The nanites have just come out as this item: what was inside comes out too, into the inventory, or (the keep switch
	 * on, or no room) stays with them on the item; with "drop the extras", what doesn't fit drops at your feet.
	 * Returns a line about it for the message (null: nothing was inside).
	 */
	public static @Nullable Component out(final ServerPlayer player, final ItemStack nanites, final Leftovers leftovers) {
		PocketServer.closeIfOpen(player);
		final Inside inside = Inside.of(player);
		Inside.set(player, inside.emptied());
		if (inside.isEmpty()) {
			return null;
		}
		final List<ItemStack> kept = new ArrayList<>();
		int given = 0;
		int dropped = 0;
		// (one empty slot is left for the Nanites item itself, which goes in after: see NanoServer.expel)
		int room = Math.max(0, Inside.freeSlots(player) - 1);
		for (ItemStack stack : inside.nonEmpty()) {
			final ItemStack out = stack.copy();
			if (inside.keep()) {
				kept.add(out);
				continue;
			}
			if (room > 0 && player.getInventory().add(out) && out.isEmpty()) {
				given++;
				room--;
				continue;
			}
			if (leftovers == Leftovers.DROP) {
				player.drop(out, false, Prediction.SERVER_ONLY);
				dropped++;
			} else {
				kept.add(out);
			}
		}
		carry(nanites, kept);
		if (inside.keep()) {
			return Txt.t("inside.out_kept", "what was inside them stays with them");
		}
		if (dropped > 0) {
			return Txt.t("inside.out_dropped", "what was inside them came out too (%s didn't fit and dropped at your feet)", dropped);
		}
		if (!kept.isEmpty()) {
			return Txt.t("inside.out_some_kept", "what was inside them came out too (%s didn't fit and stayed with them)", kept.size());
		}
		return given > 0 ? Txt.t("inside.out_given", "what was inside them came out too") : null;
	}

	/**
	 * What a Nanites item carries (taken out with the keep switch on, or with no room): none for an empty list. One that
	 * carries things never stacks (two the same in one stack would hand out what they carry twice).
	 */
	public static void carry(final ItemStack nanites, final List<ItemStack> items) {
		if (items.isEmpty()) {
			nanites.remove(NanoItems.CARRIED);
			// (back to how many stack as the item has it: set to its own value, the item's override goes)
			nanites.set(net.minecraft.core.component.DataComponents.MAX_STACK_SIZE,
				nanites.getItem().components().getOrDefault(net.minecraft.core.component.DataComponents.MAX_STACK_SIZE, 1));
		} else {
			nanites.set(NanoItems.CARRIED, ItemContainerContents.fromItems(items));
			nanites.set(net.minecraft.core.component.DataComponents.MAX_STACK_SIZE, 1);
		}
	}

	/** Is this a Nanites item carrying things? */
	public static boolean carries(final ItemStack stack) {
		final ItemContainerContents contents = stack.get(NanoItems.CARRIED);
		return contents != null && contents.nonEmptyItemCopyStream().findAny().isPresent();
	}

	/** What a Nanites item carries (copies). */
	public static List<ItemStack> carried(final ItemStack nanites) {
		final ItemContainerContents contents = nanites.get(NanoItems.CARRIED);
		return contents == null ? List.of() : contents.nonEmptyItemCopyStream().toList();
	}

	/**
	 * Absorbing a Nanites item that carries things: they go back inside, each as its kind (one that's somehow two of a
	 * kind goes into the inventory). The item is kept without them (see NanitesItem).
	 */
	public static void absorbed(final ServerPlayer player, final ItemStack nanites) {
		final List<ItemStack> items = carried(nanites);
		if (items.isEmpty()) {
			return;
		}
		Inside inside = Inside.of(player);
		final List<Component> names = new ArrayList<>();
		for (ItemStack stack : items) {
			final InsideKind kind = InsideKind.of(stack);
			if (kind == null || inside.has(kind)) {
				give(player, stack);
				continue;
			}
			inside = inside.with(kind, stack);
			names.add(stack.getHoverName());
		}
		Inside.set(player, inside);
		if (!names.isEmpty()) {
			player.sendSystemMessage(Txt.t("inside.back_in", "Back inside your nanites: %s", list(names)).withStyle(ChatFormatting.AQUA));
		}
	}

	// ------------------------------------------------------------------ dying

	/**
	 * Dying where inventories drop (Player.dropEquipment). From 1.13.0 the tools inside stay inside and come back with
	 * you, each worn by a tenth of its full durability as the nanites rebuild you (never past its last use); anything with
	 * Curse of Vanishing is gone; the shulker box goes into your Nanite Cocoon (see CocoonServer), or drops where you died
	 * when there's no cocoon this time. Where inventories are kept, everything stays inside as it was.
	 */
	public static void died(final ServerPlayer player) {
		PocketServer.closeIfOpen(player);
		final Inside inside = Inside.of(player);
		if (inside.isEmpty()) {
			return;
		}
		Inside kept = inside;
		for (InsideKind kind : InsideKind.values()) {
			final ItemStack stack = inside.get(kind);
			if (stack.isEmpty()) {
				continue;
			}
			if (EnchantmentHelper.has(stack, EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP)) {
				kept = kept.with(kind, ItemStack.EMPTY); // (Curse of Vanishing: gone)
				continue;
			}
			if (kind == InsideKind.SHULKER_BOX) {
				kept = kept.with(kind, ItemStack.EMPTY);
				if (!CocoonServer.add(player, stack.copy())) {
					// thrown about the way the inventory is (not tossed: that's a player throwing something away)
					final net.minecraft.world.entity.item.ItemEntity item = player.createItemStackToDrop(stack.copy(), true, false);
					if (item != null) {
						player.level().addFreshEntity(item); // (with the inventory's drops)
					}
				}
				continue;
			}
			if (stack.isDamageableItem()) {
				final ItemStack worn = stack.copy();
				final int most = worn.getMaxDamage();
				worn.setDamageValue(Math.min(most - 1, Math.max(worn.getDamageValue(), worn.getDamageValue() + Math.max(1, most / 10))));
				kept = kept.with(kind, worn);
			}
		}
		Inside.set(player, kept);
	}

	// ------------------------------------------------------------------ wear

	/**
	 * Something inside was just worn (or mended) where it lies (the hand dug with it, the blade hit with it): saved and
	 * sent like any other change.
	 */
	public static void touched(final Player player) {
		if (!player.level().isClientSide()) {
			Inside.set(player, Inside.of(player).refreshed());
		}
	}

	/** Is this very stack one of the things inside this player? */
	public static boolean isInside(final Player player, final ItemStack stack) {
		return Inside.of(player).holds(stack);
	}

	/**
	 * Mends what's inside and what you wear, {@code points} points of durability in all, a point at a time to whichever
	 * is most worn for its size (so they all come back at the same pace; none past new). Returns the points used.
	 */
	public static int mendAll(final Player player, final int points) {
		final Inside inside = Inside.of(player);
		final List<ItemStack> all = new ArrayList<>(inside.nonEmpty());
		all.addAll(Inside.worn(player));
		int used = 0;
		boolean insideChanged = false;
		for (int point = 0; point < points; point++) {
			ItemStack most = null;
			float worst = 2.0F;
			for (ItemStack stack : all) {
				if (stack.isDamageableItem() && stack.isDamaged()) {
					final float left = (float) (stack.getMaxDamage() - stack.getDamageValue()) / stack.getMaxDamage();
					if (left < worst) {
						worst = left;
						most = stack;
					}
				}
			}
			if (most == null) {
				break;
			}
			most.setDamageValue(most.getDamageValue() - 1);
			used++;
			insideChanged |= inside.holds(most);
		}
		if (insideChanged) {
			touched(player);
		}
		return used;
	}

	/** Is anything inside (or worn) worn out at all? */
	public static boolean anythingToMend(final Player player) {
		final List<ItemStack> all = new ArrayList<>(Inside.of(player).nonEmpty());
		all.addAll(Inside.worn(player));
		for (ItemStack stack : all) {
			if (stack.isDamageableItem() && stack.isDamaged()) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Experience picked up: Mending on something inside mends it, the way Mending on something you wear does (a random
	 * one of those that need it). Returns the experience left over.
	 */
	public static int mendWithExperience(final ServerPlayer player, final int amount) {
		if (amount <= 0 || !NanoAttachments.get(player).absorbed()) {
			return amount;
		}
		final List<ItemStack> worn = new ArrayList<>();
		for (ItemStack stack : Inside.of(player).nonEmpty()) {
			if (stack.isDamaged() && EnchantmentHelper.has(stack, EnchantmentEffectComponents.REPAIR_WITH_XP)) {
				worn.add(stack);
			}
		}
		if (worn.isEmpty() || !(player.level() instanceof ServerLevel level)) {
			return amount;
		}
		final ItemStack stack = worn.get(player.getRandom().nextInt(worn.size()));
		final int repair = EnchantmentHelper.modifyDurabilityToRepairFromXp(level, stack, amount);
		final int mended = Math.min(repair, stack.getDamageValue());
		stack.setDamageValue(stack.getDamageValue() - mended);
		touched(player);
		if (mended <= 0 || repair <= 0) {
			return amount;
		}
		final int spent = Math.max(1, mended * amount / repair);
		return Math.max(0, amount - spent);
	}

	// ------------------------------------------------------------------ slow upgrades (see UpgradeRules)

	/** Ticks each player has played with nanites in them since their last minute counted (not saved: a partial minute is lost). */
	private static final java.util.Map<java.util.UUID, Integer> PLAYED = new java.util.HashMap<>();

	/** Every tick: a minute of play with nanites in you, and what's inside them (and what you wear) might grow. */
	public static void tick(final ServerPlayer player) {
		if (!NanoAttachments.get(player).absorbed() || player.isSpectator() || !player.isAlive()) {
			return;
		}
		final int played = PLAYED.merge(player.getUUID(), 1, Integer::sum);
		if (played >= nanotechbody.form.UpgradeRules.MINUTE) {
			PLAYED.put(player.getUUID(), 0);
			minute(player);
		}
	}

	/** Gone (logged out): start the count again next time. */
	public static void forget(final ServerPlayer player) {
		PLAYED.remove(player.getUUID());
	}

	/**
	 * A minute: each thing inside, and each piece of armor worn, has its own chance (its luck wanders on) to grow toward
	 * the nanites' own levels; and the nanites have theirs to grow toward the best of those things (see learn).
	 */
	public static void minute(final ServerPlayer player) {
		final net.minecraft.util.RandomSource random = player.getRandom();
		final Inside inside = Inside.of(player);
		boolean changed = false;
		for (ItemStack stack : inside.nonEmpty()) {
			changed |= step(player, stack, random);
		}
		if (changed) {
			Inside.set(player, inside.refreshed());
		}
		for (net.minecraft.world.entity.EquipmentSlot slot : Inside.ARMOR) {
			final ItemStack worn = player.getItemBySlot(slot);
			final net.minecraft.world.item.equipment.Equippable equippable = worn.get(net.minecraft.core.component.DataComponents.EQUIPPABLE);
			if (equippable != null && equippable.slot() == slot) {
				step(player, worn, random);
			}
		}
		learn(player, random);
	}

	/** What the nanites learn from: what's inside them, and the armor worn (it counts as taken in). */
	private static List<ItemStack> teachers(final Player player) {
		final List<ItemStack> teachers = new ArrayList<>(Inside.of(player).nonEmpty());
		for (net.minecraft.world.entity.EquipmentSlot slot : Inside.ARMOR) {
			final ItemStack worn = player.getItemBySlot(slot);
			final net.minecraft.world.item.equipment.Equippable equippable = worn.get(net.minecraft.core.component.DataComponents.EQUIPPABLE);
			if (equippable != null && equippable.slot() == slot) {
				teachers.add(worn);
			}
		}
		return teachers;
	}

	/**
	 * The other way: a minute for the nanites themselves. If one of their own enchantments (from books) is lower than on
	 * something inside them (or worn), their own luck wanders on and they may grow it a level, never past that thing's
	 * own level, nor the game's most.
	 */
	private static void learn(final ServerPlayer player, final net.minecraft.util.RandomSource random) {
		final List<net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment>> can = learnable(player);
		if (can.isEmpty()) {
			return;
		}
		final Float had = player.getAttached(NanoAttachments.SUIT_LUCK);
		final float luck = had != null ? had : nanotechbody.form.UpgradeRules.start(random);
		if (random.nextFloat() < nanotechbody.form.UpgradeRules.chance(luck)) {
			learned(player, can.get(random.nextInt(can.size())));
		}
		player.setAttached(NanoAttachments.SUIT_LUCK, nanotechbody.form.UpgradeRules.next(luck, random));
	}

	/** The nanites' own enchantments that can still grow: something inside (or worn) has more of it, and it's under the game's most. */
	public static List<net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment>> learnable(final Player player) {
		final net.minecraft.world.item.enchantment.ItemEnchantments suit = nanotechbody.form.SuitEnchants.of(player);
		if (suit.isEmpty() || !NanoAttachments.get(player).absorbed()) {
			return List.of();
		}
		final List<ItemStack> teachers = teachers(player);
		final List<net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment>> can = new ArrayList<>();
		for (it.unimi.dsi.fastutil.objects.Object2IntMap.Entry<net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment>> entry
			: suit.entrySet()) {
			final net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment> enchantment = entry.getKey();
			int best = 0;
			for (ItemStack teacher : teachers) {
				best = Math.max(best, nanotechbody.form.SuitEnchants.of(teacher).getLevel(enchantment));
			}
			if (entry.getIntValue() < Math.min(best, enchantment.value().getMaxLevel())) {
				can.add(enchantment);
			}
		}
		return can;
	}

	/** The nanites grow a level of one of their own, learned from the thing inside (or worn) with the most of it. */
	public static void learned(final ServerPlayer player, final net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment> enchantment) {
		final net.minecraft.world.item.enchantment.ItemEnchantments.Mutable suit = new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(
			nanotechbody.form.SuitEnchants.of(player));
		final int level = suit.getLevel(enchantment) + 1;
		suit.set(enchantment, level);
		nanotechbody.form.SuitEnchants.set(player, suit.toImmutable());
		ItemStack from = ItemStack.EMPTY;
		for (ItemStack teacher : teachers(player)) {
			if (nanotechbody.form.SuitEnchants.of(teacher).getLevel(enchantment) > nanotechbody.form.SuitEnchants.of(from).getLevel(enchantment)) {
				from = teacher;
			}
		}
		final Component now = net.minecraft.world.item.enchantment.Enchantment.getFullname(enchantment, level);
		player.sendSystemMessage(Txt.t("inside.learned", "Your nanites grew: %s (learned from your %s)", now, from.getHoverName())
			.withStyle(ChatFormatting.LIGHT_PURPLE));
		player.sendOverlayMessage(Txt.t("inside.learned_short", "Your nanites: %s", now).withStyle(ChatFormatting.LIGHT_PURPLE));
		upgraded(player, new ItemStack(NanoItems.NANITES), level);
		nanotechbody.NanotechBody.event("[nanotech] {}'s nanites grew {}, learned from their {}", player.getName().getString(), now.getString(),
			from.getHoverName().getString());
	}

	/**
	 * The moment of growing a level (a thing inside or worn, or the nanites themselves), for everyone who can see you:
	 * it lifts out above you, a ring of light, its cubes reshuffle, a chime, the new level floats up (UpgradeLook; each
	 * game plays the chime in time with it). A little enchanting sparkle for anyone without the mod's look.
	 */
	private static void upgraded(final ServerPlayer player, final ItemStack thing, final int newLevel) {
		final ServerLevel level = player.level();
		level.sendParticles(net.minecraft.core.particles.ParticleTypes.ENCHANT, player.getX(), player.getY() + 1.0, player.getZ(), 16, 0.5, 0.7, 0.5, 0.6);
		final NanoPayloads.UpgradeFx fx = new NanoPayloads.UpgradeFx(player.getId(), Inside.lookOf(thing), newLevel);
		final java.util.Set<ServerPlayer> watchers = new java.util.HashSet<>(net.fabricmc.fabric.api.networking.v1.PlayerLookup.tracking(player));
		watchers.add(player);
		for (ServerPlayer watcher : watchers) {
			if (ServerPlayNetworking.canSend(watcher, NanoPayloads.UpgradeFx.TYPE)) {
				ServerPlayNetworking.send(watcher, fx);
			} else {
				watcher.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
					net.minecraft.core.Holder.direct(net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME), SoundSource.PLAYERS,
					player.getX(), player.getY(), player.getZ(), 1.0F, 1.2F, level.getRandom().nextLong()));
			}
		}
	}

	/**
	 * One minute for one thing: if it has an enchantment that could still grow (one the suit has at a higher level), its
	 * luck wanders and it may grow; otherwise it's left alone. Returns whether anything about it changed.
	 */
	private static boolean step(final ServerPlayer player, final ItemStack stack, final net.minecraft.util.RandomSource random) {
		final List<net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment>> can = growable(player, stack);
		if (can.isEmpty()) {
			return false;
		}
		final Float had = stack.get(NanoItems.UPGRADE_LUCK);
		final float luck = had != null ? had : nanotechbody.form.UpgradeRules.start(random);
		if (random.nextFloat() < nanotechbody.form.UpgradeRules.chance(luck)) {
			grow(player, stack, can.get(random.nextInt(can.size())));
		}
		stack.set(NanoItems.UPGRADE_LUCK, nanotechbody.form.UpgradeRules.next(luck, random));
		return true;
	}

	/** Its own enchantments that can still grow: below both the suit's own level of it and the game's most. */
	public static List<net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment>> growable(final Player player, final ItemStack stack) {
		final List<net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment>> can = new ArrayList<>();
		for (it.unimi.dsi.fastutil.objects.Object2IntMap.Entry<net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment>> entry
			: nanotechbody.form.SuitEnchants.of(stack).entrySet()) {
			final net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment> enchantment = entry.getKey();
			final int most = Math.min(enchantment.value().getMaxLevel(), nanotechbody.form.SuitEnchants.ownLevel(player, enchantment));
			if (entry.getIntValue() < most) {
				can.add(enchantment);
			}
		}
		return can;
	}

	/** It grows a level of this one: a chime, enchanting sparkles round you, and the news. */
	public static void grow(final ServerPlayer player, final ItemStack stack, final net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment> enchantment) {
		final int level = nanotechbody.form.SuitEnchants.of(stack).getLevel(enchantment) + 1;
		stack.enchant(enchantment, level);
		final Component now = net.minecraft.world.item.enchantment.Enchantment.getFullname(enchantment, level);
		player.sendSystemMessage(Txt.t("inside.grew", "Inside your nanites, your %s grew: %s", stack.getHoverName(), now).withStyle(ChatFormatting.LIGHT_PURPLE));
		player.sendOverlayMessage(Txt.t("inside.grew_short", "%s: %s", stack.getHoverName(), now).withStyle(ChatFormatting.LIGHT_PURPLE));
		upgraded(player, stack, level);
		nanotechbody.NanotechBody.event("[nanotech] {}'s {} grew inside their nanites: {}", player.getName().getString(), stack.getHoverName().getString(),
			now.getString());
	}

	// ------------------------------------------------------------------ helpers

	/** Tells this player's game and everyone's who can see them: a thing going in, coming out, or both (TakeLook). */
	private static void fx(final ServerPlayer player, final ItemStack in, final ItemStack out, final boolean offHand, final boolean toHand) {
		final NanoPayloads.InsideFx fx = new NanoPayloads.InsideFx(player.getId(), in.copyWithCount(1), out.copyWithCount(1), offHand, toHand);
		final java.util.Set<ServerPlayer> watchers = new java.util.HashSet<>(net.fabricmc.fabric.api.networking.v1.PlayerLookup.tracking(player));
		watchers.add(player);
		for (ServerPlayer watcher : watchers) {
			if (ServerPlayNetworking.canSend(watcher, NanoPayloads.InsideFx.TYPE)) {
				ServerPlayNetworking.send(watcher, fx);
			}
		}
	}

	private static void give(final ServerPlayer player, final ItemStack stack) {
		if (!player.getInventory().add(stack) && !stack.isEmpty()) {
			player.drop(stack, false, Prediction.SERVER_ONLY);
		}
	}

	private static MutableComponent list(final List<Component> names) {
		final MutableComponent text = Component.empty();
		for (int i = 0; i < names.size(); i++) {
			if (i > 0) {
				text.append(i == names.size() - 1 ? Txt.t("list.and", " and ") : Component.literal(", "));
			}
			text.append(names.get(i));
		}
		return text;
	}
}
