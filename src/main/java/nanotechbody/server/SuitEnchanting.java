package nanotechbody.server;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import nanotechbody.NanoSounds;
import nanotechbody.NanotechBody;
import nanotechbody.Txt;
import nanotechbody.form.EnergyRules;
import nanotechbody.form.Inside;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.form.NanoState;
import nanotechbody.form.SuitEnchants;
import nanotechbody.form.SuitEnchants.Merge;
import nanotechbody.form.SuitEnchants.Part;
import nanotechbody.form.SuitEnchants.Soaked;
import nanotechbody.form.SuitRules;
import nanotechbody.item.NanoItems;
import nanotechbody.net.NanoPayloads;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.jspecify.annotations.Nullable;

/**
 * The world's side of suit enchantments (see SuitEnchants): soaking an enchanted book into the suit, carrying the
 * enchantments in and out with the Nanites item, and the enchantments that work through the body's own numbers
 * (Respiration's air, Swift Sneak's speed, Depth Strider in water, Aqua Affinity's digging, Fire and Blast Protection's
 * extras), which the game only gives worn items, so the suit's pieces get them here.
 *
 * Everything else (the protections, Feather Falling, Thorns, Frost Walker, Soul Speed) the game works out itself: it
 * finds the suit's pieces where it looks for armor (see SuitEnchantMixin).
 *
 * Real armor worn with nanites in you counts as taken in, and has the suit's armor enchantments too (see
 * SuitEnchants.wornWithSuit): what those add to the body's numbers is given here the same way (only what the suit adds:
 * the game gives the armor's own).
 */
public final class SuitEnchanting {
	private SuitEnchanting() {
	}

	/** What's been given to a player for their suit's pieces: so it's only worked out again when something changes. */
	private static final class Given {
		@Nullable ItemEnchantments enchantments;
		int pieces;
		/** The body-number changes given (each id with what it changes). */
		final Map<Identifier, Holder<Attribute>> modifiers = new HashMap<>();
		/** The pieces as they were, to take back anything that started where they walked (Soul Speed's speed, say). */
		final ItemStack[] worn = new ItemStack[4];
		/** The real armor worn with the suit as it was (copies): so a change to it is noticed. */
		final ItemStack[] armor = {ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY};
	}

	private static final Map<UUID, Given> GIVEN = new HashMap<>();

	/** Every tick: keeps what the suit's pieces give in step with the suit (on or off, which pieces, what's on them). */
	public static void tick(final ServerPlayer player) {
		final ItemEnchantments enchantments = SuitEnchants.active(player, SuitEnchants.Part.ARMOR);
		final int pieces = !enchantments.isEmpty() && SuitEnchants.on(player) ? SuitRules.built(player) : 0;
		final boolean withSuit = !enchantments.isEmpty() && NanoAttachments.get(player).absorbed() && !player.isSpectator();
		Given given = GIVEN.get(player.getUUID());
		if (given == null) {
			if (pieces == 0 && !withSuit) {
				return;
			}
			given = new Given();
			GIVEN.put(player.getUUID(), given);
		}
		final ItemStack[] armor = new ItemStack[SuitEnchants.PIECES.length];
		boolean same = given.pieces == pieces && Objects.equals(given.enchantments, enchantments);
		for (int i = 0; i < armor.length; i++) {
			armor[i] = withSuit ? player.getItemBySlot(SuitEnchants.PIECES[i]) : ItemStack.EMPTY;
			same &= ItemStack.isSameItemSameComponents(given.armor[i], armor[i]);
		}
		if (same) {
			return;
		}
		given.enchantments = enchantments;
		given.pieces = pieces;
		for (int i = 0; i < armor.length; i++) {
			given.armor[i] = armor[i].copy();
		}
		// what each piece does for the body's own numbers (under our own names, so a real piece put on later never clashes)
		final Map<Identifier, AttributeModifier> wanted = new HashMap<>();
		final Map<Identifier, Holder<Attribute>> wantedOn = new HashMap<>();
		for (int i = 0; i < SuitEnchants.PIECES.length; i++) {
			final EquipmentSlot slot = SuitEnchants.PIECES[i];
			final ItemStack built = (pieces & SuitRules.bit(slot)) != 0 ? SuitEnchants.piece(player, slot) : null;
			// (or the real armor worn there, with the suit's enchantments too)
			final ItemStack withArmor = built == null && !armor[i].isEmpty() ? SuitEnchants.wornWithSuit(player, slot, armor[i]) : null;
			final ItemStack piece = built != null ? built : withArmor;
			final ItemStack was = given.worn[i];
			if (was != null && (piece == null || !ItemStack.isSameItemSameComponents(was, piece))) {
				EnchantmentHelper.stopLocationBasedEffects(was, player, slot);
				if (piece == null && !player.getItemBySlot(slot).isEmpty()) {
					// (that stopped what the real armor there starts on its own: start it again)
					EnchantmentHelper.runLocationChangedEffects(player.level(), player.getItemBySlot(slot), player, slot);
				}
			}
			if (piece != null && (was == null || !ItemStack.isSameItemSameComponents(was, piece))) {
				EnchantmentHelper.runLocationChangedEffects(player.level(), piece, player, slot);
			}
			given.worn[i] = piece;
			if (piece != null) {
				// the real armor's own the game gives already: only what the suit adds (or takes away, where one of its
				// own the suit has switched on wins over one of the armor's)
				final Map<Identifier, AttributeModifier> own = new HashMap<>();
				if (withArmor != null) {
					EnchantmentHelper.forEachModifier(armor[i], slot, (attribute, modifier) -> own.merge(modifier.id(), modifier,
						(a, b) -> new AttributeModifier(a.id(), a.amount() + b.amount(), a.operation())));
				}
				final java.util.Set<Identifier> seen = new java.util.HashSet<>();
				EnchantmentHelper.forEachModifier(piece, slot, (attribute, modifier) -> {
					final AttributeModifier theirs = own.get(modifier.id());
					seen.add(modifier.id());
					add(wanted, wantedOn, attribute, modifier, modifier.amount() - (theirs != null ? theirs.amount() : 0.0));
				});
				if (withArmor != null) {
					EnchantmentHelper.forEachModifier(armor[i], slot, (attribute, modifier) -> {
						if (seen.add(modifier.id())) {
							add(wanted, wantedOn, attribute, modifier, -own.get(modifier.id()).amount());
						}
					});
				}
			}
		}
		for (Map.Entry<Identifier, Holder<Attribute>> old : given.modifiers.entrySet()) {
			if (!wanted.containsKey(old.getKey()) || !wantedOn.get(old.getKey()).equals(old.getValue())) {
				final AttributeInstance instance = player.getAttribute(old.getValue());
				if (instance != null) {
					instance.removeModifier(old.getKey());
				}
			}
		}
		given.modifiers.clear();
		for (Map.Entry<Identifier, AttributeModifier> want : wanted.entrySet()) {
			final Holder<Attribute> attribute = wantedOn.get(want.getKey());
			final AttributeInstance instance = player.getAttribute(attribute);
			if (instance != null) {
				instance.addOrUpdateTransientModifier(want.getValue());
				given.modifiers.put(want.getKey(), attribute);
			}
		}
		if (pieces == 0 && !withSuit && given.modifiers.isEmpty()) {
			GIVEN.remove(player.getUUID());
		}
	}

	/** One body-number change wanted (under our own name, added to any already wanted under it). */
	private static void add(final Map<Identifier, AttributeModifier> wanted, final Map<Identifier, Holder<Attribute>> wantedOn,
		final Holder<Attribute> attribute, final AttributeModifier modifier, final double amount) {
		if (Math.abs(amount) < 1.0E-6) {
			return;
		}
		final Identifier id = Identifier.fromNamespaceAndPath(nanotechbody.NanotechBody.MOD_ID,
			"suit/" + modifier.id().getNamespace() + "/" + modifier.id().getPath());
		final AttributeModifier already = wanted.get(id);
		wanted.put(id, new AttributeModifier(id, (already != null ? already.amount() : 0.0) + amount, modifier.operation()));
		wantedOn.put(id, attribute);
	}

	/** A new body (respawned) or gone: start over. */
	public static void forget(final ServerPlayer player) {
		GIVEN.remove(player.getUUID());
	}

	// ------------------------------------------------------------------ soaking in a book

	/** Is this an enchanted book with something on it? */
	public static boolean isBook(final ItemStack stack) {
		return stack.is(Items.ENCHANTED_BOOK) && !stack.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY).isEmpty();
	}

	/**
	 * The suit key with an enchanted book in hand: the suit soaks up what it can of the book's enchantments (the anvil's
	 * way, see SuitEnchants.merge). The book is used up, or keeps whatever the suit couldn't take.
	 */
	public static void soak(final ServerPlayer player) {
		final NanoState state = NanoAttachments.get(player);
		final InteractionHand hand = isBook(player.getMainHandItem()) ? InteractionHand.MAIN_HAND
			: isBook(player.getOffhandItem()) ? InteractionHand.OFF_HAND : null;
		if (hand == null || player.isSpectator()) {
			return;
		}
		if (!state.absorbed()) {
			player.sendOverlayMessage(Txt.t("suit.absorb_first", "Absorb nanites first: the suit is made of them"));
			return;
		}
		final ItemStack book = player.getItemInHand(hand);
		final SuitEnchants.Soaked soaked = SuitEnchants.soak(player, book.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY),
			java.util.List.of());
		final SuitEnchants.Merge merge = soaked.merge();
		if (!merge.any()) {
			player.sendOverlayMessage(merge.why() != null ? merge.why() : Txt.t("suit.nothing_from_book", "Your suit can't take anything from this book"));
			player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.25F, 0.5F);
			return;
		}
		if (merge.left().isEmpty()) {
			book.shrink(1);
		} else {
			book.set(DataComponents.STORED_ENCHANTMENTS, merge.left());
		}
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.9F, 1.15F);
		player.level()
						.playSound(
							null,
							player.getX(),
							player.getY(),
							player.getZ(),
							NanoSounds.ABSORB_SMALL,
							SoundSource.PLAYERS,
							0.45F,
							0.9F + player.getRandom().nextFloat() * 0.2F
						);
		// (each message is made fresh: one already sent mustn't change while it's on its way)
		final net.minecraft.network.chat.MutableComponent took = Txt.t("suit.soaked_up", "Your suit soaked up %s", SuitEnchants.list(merge.taken()));
		final Component off = SuitEnchants.leftOffNote(player, soaked.leftOff());
		if (off != null) {
			// the one it clashes with stays on: say so in chat too (the line over the hotbar is gone in a few seconds)
			player.sendSystemMessage(Txt.t("suit.soaked_up_off", "Your suit soaked up %s. %s", SuitEnchants.list(merge.taken()), off)
				.withStyle(ChatFormatting.GRAY));
			took.append(Txt.t("suit.left_off_see_chat", " (left off: see chat)").withStyle(ChatFormatting.GRAY));
		} else if (!state.suited() && armorOnly(soaked)) {
			took.append(Txt.t("suit.works_while_on", " (it works while the suit is on)").withStyle(ChatFormatting.GRAY));
		}
		player.sendOverlayMessage(took);
		riptideNote(player, merge);
		// everyone nearby sees the book's light pour into you
		final NanoPayloads.Soak soak = new NanoPayloads.Soak(player.getId(), hand == InteractionHand.MAIN_HAND);
		final Set<ServerPlayer> watchers = new HashSet<>(PlayerLookup.tracking(player));
		watchers.add(player);
		for (ServerPlayer watcher : watchers) {
			if (ServerPlayNetworking.canSend(watcher, NanoPayloads.Soak.TYPE)) {
				ServerPlayNetworking.send(watcher, soak);
			}
		}
		nanotechbody.NanotechBody.event("[nanotech] {} soaked {} into their suit: it has {}{}", player.getName().getString(), merge.taken().stream()
			.map(Component::getString).toList(), merge.result().keySet().size(), off != null ? " (" + off.getString() + ")" : "");
	}

	/** Was everything just soaked in armor (so it only works with the suit on)? */
	private static boolean armorOnly(final SuitEnchants.Soaked soaked) {
		for (Holder<net.minecraft.world.item.enchantment.Enchantment> one : soaked.merge().took()) {
			if (SuitEnchants.part(one) != SuitEnchants.Part.ARMOR) {
				return false;
			}
		}
		return true;
	}

	// ------------------------------------------------------------------ switching them on and off (the power wheel)

	/** (1.33.4) The same for an enchantment one of your tools brings to your hand (see SuitEnchants.toolOff). */
	private static void switchTool(final ServerPlayer player, final net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment> enchantment, final boolean on) {
		final net.minecraft.world.item.ItemStack tool = SuitEnchants.from(player, enchantment);
		if (!SuitEnchants.switchTool(player, enchantment, on)) {
			return; // (an old wheel, or someone else's message)
		}
		final int level = Math.max(1, SuitEnchants.of(tool).getLevel(enchantment));
		final net.minecraft.network.chat.MutableComponent text = net.minecraft.world.item.enchantment.Enchantment.getFullname(enchantment, level).copy()
			.withStyle(on ? net.minecraft.ChatFormatting.LIGHT_PURPLE : net.minecraft.ChatFormatting.GRAY)
			.append((on ? Txt.t("suit.switched_on", " on") : Txt.t("suit.switched_off", " off")).withStyle(net.minecraft.ChatFormatting.WHITE));
		player.sendOverlayMessage(text);
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), NanoSounds.ABSORB_SMALL, SoundSource.PLAYERS, 0.3F,
			(on ? 1.0F : 0.85F) + player.getRandom().nextFloat() * 0.1F);
		nanotechbody.NanotechBody.event("[nanotech] {} switched their tools' {} {}", player.getName().getString(),
			net.minecraft.world.item.enchantment.Enchantment.getFullname(enchantment, level).getString(), on ? "on" : "off");
	}

	/** "Switch this one on (or off)", from the power wheel. */
	public static void toggle(final ServerPlayer player, final Holder<net.minecraft.world.item.enchantment.Enchantment> enchantment, final boolean on) {
		if (!NanoAttachments.get(player).absorbed() || player.isSpectator()) {
			return;
		}
		final java.util.List<Holder<net.minecraft.world.item.enchantment.Enchantment>> made = SuitEnchants.toggle(player, enchantment, on);
		if (made == null) {
			switchTool(player, enchantment, on); // (not in the suit: one of your tools' perhaps)
			return; // (not in the suit: an old wheel, or someone else's message)
		}
		final ItemEnchantments all = SuitEnchants.of(player);
		final net.minecraft.network.chat.MutableComponent text = net.minecraft.world.item.enchantment.Enchantment.getFullname(enchantment,
			all.getLevel(enchantment)).copy().withStyle(on ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GRAY).append((on ? Txt.t("suit.switched_on", " on") : Txt.t("suit.switched_off", " off"))
			.withStyle(ChatFormatting.WHITE));
		for (int i = 0; i < made.size(); i++) {
			text.append(Component.literal(i == 0 ? " (" : ", ").withStyle(ChatFormatting.GRAY))
				.append(net.minecraft.world.item.enchantment.Enchantment.getFullname(made.get(i), all.getLevel(made.get(i))).copy().withStyle(ChatFormatting.GRAY));
		}
		if (!made.isEmpty()) {
			text.append(Txt.t("suit.others_off_end", " off)").withStyle(ChatFormatting.GRAY));
		}
		player.sendOverlayMessage(text);
		player.level()
					.playSound(
						null,
						player.getX(),
						player.getY(),
						player.getZ(),
						NanoSounds.ABSORB_SMALL,
						SoundSource.PLAYERS,
						0.3F,
						(on ? 1.0F : 0.85F) + player.getRandom().nextFloat() * 0.1F
					);
		nanotechbody.NanotechBody.event("[nanotech] {} switched {} {}{}", player.getName().getString(),
			net.minecraft.world.item.enchantment.Enchantment.getFullname(enchantment, all.getLevel(enchantment)).getString(), on ? "on" : "off",
			made.isEmpty() ? "" : " (" + made.stream().map(one -> one.value().description().getString()).toList() + " off)");
	}

	// ------------------------------------------------------------------ Mending on the hands

	/**
	 * Experience picked up, with Mending switched on on the suit's hands (where tools have to be earned, so the hand copies
	 * the tools and swords you carry): it mends one of those that's worn, two points of wear for each point of experience,
	 * the way Mending does. Returns the experience left over.
	 */
	public static int mend(final ServerPlayer player, final int amount) {
		if (amount <= 0 || !nanotechbody.form.EnergyRules.fair(player) || !NanoAttachments.get(player).absorbed()
			|| !NanoAttachments.get(player).feature(NanoFeatures.TOOLS)
			|| SuitEnchants.level(player, SuitEnchants.Part.HANDS, net.minecraft.world.item.enchantment.Enchantments.MENDING) <= 0) {
			return amount;
		}
		final java.util.List<ItemStack> worn = new java.util.ArrayList<>();
		// what's inside your nanites (all of it: it's the nanites' own Mending) and the tools and swords you carry
		for (ItemStack stack : nanotechbody.form.Inside.of(player).nonEmpty()) {
			if (stack.isDamaged()) {
				worn.add(stack);
			}
		}
		for (int slot = 0; slot < net.minecraft.world.entity.player.Inventory.INVENTORY_SIZE; slot++) {
			final ItemStack stack = player.getInventory().getItem(slot);
			if (stack.isDamaged() && (stack.is(net.minecraft.tags.ItemTags.PICKAXES) || stack.is(net.minecraft.tags.ItemTags.AXES)
				|| stack.is(net.minecraft.tags.ItemTags.SHOVELS) || stack.is(net.minecraft.tags.ItemTags.HOES) || stack.is(net.minecraft.tags.ItemTags.SWORDS)
				|| stack.is(Items.SHEARS))) {
				worn.add(stack);
			}
		}
		if (worn.isEmpty()) {
			return amount;
		}
		final ItemStack tool = worn.get(player.getRandom().nextInt(worn.size()));
		final boolean inside = nanotechbody.form.Inside.of(player).holds(tool);
		final int repair = amount * 2;
		final int mended = Math.min(repair, tool.getDamageValue());
		tool.setDamageValue(tool.getDamageValue() - mended);
		if (inside) {
			InsideServer.touched(player);
		}
		return amount - mended * amount / repair;
	}

	/** (1.31.0) Energy for each point of experience Mending turns into energy. */
	public static final float ENERGY_PER_POINT = 2.0F;
	/** For the tests: energy Mending has given back. */
	public static float mendedEnergy;

	/**
	 * (1.31.0) Experience picked up with Mending on the suit's hands, after it's mended what it can: while your energy
	 * isn't full, half of what's left tops it up, 2 for each point. Returns the experience left over (it goes
	 * on to Mending on what you hold and wear, then to you, as usual).
	 */
	public static int mendEnergy(final ServerPlayer player, final int amount) {
		if (amount <= 0 || !nanotechbody.form.EnergyRules.fair(player) || !NanoAttachments.get(player).absorbed()
			|| SuitEnchants.level(player, SuitEnchants.Part.HANDS, net.minecraft.world.item.enchantment.Enchantments.MENDING) <= 0) {
			return amount;
		}
		final float energy = NanoAttachments.energy(player);
		final float top = nanotechbody.form.EnergyRules.max(player);
		if (energy >= top) {
			return amount;
		}
		// (half of it: an odd point goes one way or the other, so small orbs don't all go to energy)
		final int half = amount / 2 + (amount % 2 == 1 && player.getRandom().nextBoolean() ? 1 : 0);
		final int used = Math.min(half, (int) Math.ceil((top - energy) / ENERGY_PER_POINT));
		NanoAttachments.setEnergy(player, Math.min(top, energy + used * ENERGY_PER_POINT));
		mendedEnergy += Math.min(top, energy + used * ENERGY_PER_POINT) - energy;
		return amount - used;
	}

	// ------------------------------------------------------------------ in and out with the Nanites item

	/** Absorbing Nanites: what's on them goes into the suit (what was switched off when they came out stays off). */
	public static void absorbed(final ServerPlayer player, final ItemStack nanites) {
		// (their luck for growing their enchantments comes back in with them)
		final Float luck = nanites.get(NanoItems.UPGRADE_LUCK);
		if (luck != null && player.getAttached(NanoAttachments.SUIT_LUCK) == null) {
			player.setAttached(NanoAttachments.SUIT_LUCK, luck);
		}
		final ItemEnchantments on = SuitEnchants.of(nanites);
		if (!on.isEmpty()) {
			final SuitEnchants.Soaked soaked = SuitEnchants.soak(player, on, SuitEnchants.offOn(nanites));
			final net.minecraft.network.chat.MutableComponent text = Txt.t("suit.has", "Your suit has %s", SuitEnchants.list(soaked.merge().taken()));
			final Component off = SuitEnchants.leftOffNote(player, soaked.leftOff());
			if (off != null) {
				text.append(Component.literal(". ").withStyle(ChatFormatting.GRAY)).append(off.copy().withStyle(ChatFormatting.GRAY));
			}
			player.sendSystemMessage(text.append(Txt.t("suit.key_puts_it_on", " (%s puts the suit on)", Component.keybind("key.nanotechbody.suit"))
				.withStyle(ChatFormatting.GRAY)));
			riptideNote(player, soaked.merge());
		}
	}

	/**
	 * Riptide just went into the suit (1.16.1): what it does and its keys, in chat, where it stays (its powers were hard to
	 * find: nothing said how to use them until rain fell on you).
	 */
	private static void riptideNote(final ServerPlayer player, final SuitEnchants.Merge merge) {
		for (net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment> one : merge.took()) {
			if (one.is(net.minecraft.world.item.enchantment.Enchantments.RIPTIDE)) {
				player.sendSystemMessage(Txt.t("suit.riptide_note", "Riptide is in your suit. Out in the rain, press %s + %s and the rain holds"
					+ " you like water: %s swims, %s rises, %s dives; land or leave the rain to let go. %s gathers the rain, or the sea,"
					+ " into water you can shape, set and throw. Underwater you swim fast and leap out like a dolphin.",
					Component.keybind("key.sprint"), Component.keybind("key.jump"), Component.keybind("key.forward"), Component.keybind("key.jump"),
					Component.keybind("key.sneak"), Component.keybind("key.nanotechbody.water")).withStyle(ChatFormatting.AQUA));
				return;
			}
		}
	}

	/** Taking your nanites out: onto their Nanites item go the suit's enchantments, which ones are off too (the suit has none left). */
	public static void expelled(final ServerPlayer player, final ItemStack nanites) {
		nanites.remove(DataComponents.ENCHANTMENTS);
		nanites.remove(NanoItems.SUIT_OFF);
		nanites.remove(NanoItems.UPGRADE_LUCK);
		final ItemEnchantments enchantments = SuitEnchants.of(player);
		final Float luck = player.getAttached(NanoAttachments.SUIT_LUCK);
		if (luck != null) {
			player.removeAttached(NanoAttachments.SUIT_LUCK);
		}
		if (!enchantments.isEmpty()) {
			nanites.set(DataComponents.ENCHANTMENTS, enchantments);
			if (luck != null) {
				nanites.set(NanoItems.UPGRADE_LUCK, luck); // (their luck for growing them goes with them)
			}
			final java.util.List<Holder<net.minecraft.world.item.enchantment.Enchantment>> off = SuitEnchants.off(player);
			if (!off.isEmpty()) {
				nanites.set(NanoItems.SUIT_OFF, java.util.List.copyOf(off));
			}
			SuitEnchants.set(player, ItemEnchantments.EMPTY);
			SuitEnchants.setOff(player, java.util.List.of());
		}
	}
}
