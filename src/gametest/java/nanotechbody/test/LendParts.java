package nanotechbody.test;

import java.util.List;
import java.util.Locale;
import nanotechbody.form.Inside;
import nanotechbody.form.InsideKind;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.form.SuitEnchants;
import nanotechbody.form.UpgradeRules;
import nanotechbody.item.NanoItems;
import nanotechbody.server.InsideServer;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.Blocks;

/**
 * Enchantments both ways (NANOTECH_ONLY=lend, 1.8.0): what's inside lends the nanites its enchantments (a bow's Power for
 * the blast, a pickaxe's Efficiency for every tool the hand makes), with the clash rules and the wheel's "lent" slots;
 * Infinity (soaked from a book, or lent by a bow) making the nanites' own shots free; Unbreaking never counted twice
 * for the tool lending it; real armor worn with nanites in you getting the suit's armor enchantments (the protections,
 * and what works through the body's numbers: Respiration, Aqua Affinity, Depth Strider, Fire Protection's burning), only
 * what the suit adds; and the slow upgrades: once a minute of play, up to the suit's own level and the game's most, the
 * chance cloud's numbers worked out over a long run.
 */
final class LendParts {
	private LendParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -24000;
	private static final double CX = X + 0.5;

	private static void log(final String text) {
		System.out.println("[nanotech-test] lend: " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static Holder<Enchantment> holder(final MinecraftServer server, final ResourceKey<Enchantment> key) {
		return server.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
	}

	/** Enchantments from pairs (key, level). */
	private static ItemEnchantments enchantments(final MinecraftServer server, final Object... pairs) {
		final ItemEnchantments.Mutable all = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
		for (int i = 0; i < pairs.length; i += 2) {
			@SuppressWarnings("unchecked")
			final ResourceKey<Enchantment> key = (ResourceKey<Enchantment>) pairs[i];
			all.set(holder(server, key), (Integer) pairs[i + 1]);
		}
		return all.toImmutable();
	}

	private static ItemStack enchanted(final MinecraftServer server, final net.minecraft.world.item.Item item, final Object... pairs) {
		final ItemStack stack = new ItemStack(item);
		stack.set(net.minecraft.core.component.DataComponents.ENCHANTMENTS, enchantments(server, pairs));
		return stack;
	}

	private static String names(final ItemEnchantments enchantments) {
		final StringBuilder text = new StringBuilder();
		for (var entry : enchantments.entrySet()) {
			text.append(text.isEmpty() ? "" : ", ").append(Enchantment.getFullname(entry.getKey(), entry.getIntValue()).getString());
		}
		return text.isEmpty() ? "none" : text.toString();
	}

	private static void putInside(final ServerPlayer player, final ItemStack... stacks) {
		Inside inside = Inside.EMPTY;
		for (ItemStack stack : stacks) {
			inside = inside.with(InsideKind.of(stack), stack);
		}
		Inside.set(player, inside);
	}

	private static String levels(final ServerPlayer p, final SuitEnchants.Part part, final List<ResourceKey<Enchantment>> keys) {
		final StringBuilder text = new StringBuilder();
		for (ResourceKey<Enchantment> key : keys) {
			text.append(text.isEmpty() ? "" : ", ").append(key.identifier().getPath()).append(' ').append(SuitEnchants.level(p, part, key));
		}
		return text.toString();
	}

	static void lend(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand("tp @a " + CX + " " + GROUND + " 0.5 0 0");
		context.waitTicks(40);
		server.runCommand("fill " + (X - 8) + " " + (GROUND - 3) + " -8 " + (X + 8) + " " + (GROUND - 1) + " 8 minecraft:grass_block");
		server.runCommand("fill " + (X - 8) + " " + GROUND + " -8 " + (X + 8) + " " + (GROUND + 8) + " 8 minecraft:air");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("clear @a");
		server.runCommand("gamemode survival @a");
		server.runCommand("nanoworld costs on"); // (energy is spent, tools are earned and wear)
		server.runCommand("time set 6000");
		server.runCommand("effect give @a minecraft:resistance 600 4 true");
		server.runCommand("effect give @a minecraft:saturation 600 1 true");
		context.runOnClient(client -> {
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			client.gui.hud.getChat().clearMessages(false);
		});
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			if (!NanoAttachments.get(p).absorbed()) {
				NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven());
			}
			if (NanoAttachments.get(p).suited()) {
				NanoServer.setForm(p, NanoAttachments.get(p).withSuited(false));
			}
			Inside.set(p, Inside.EMPTY);
			SuitEnchants.setOff(p, List.of());
			SuitEnchants.set(p, ItemEnchantments.EMPTY);
		});
		context.waitTicks(5);

		blast(context, server);
		infinity(context, server);
		hand(context, server);
		armor(context, server);
		upgrades(context, server);
		cloud();

		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			Inside.set(p, Inside.EMPTY);
			SuitEnchants.setOff(p, List.of());
			SuitEnchants.set(p, ItemEnchantments.EMPTY);
			for (EquipmentSlot slot : Inside.ARMOR) {
				p.setItemSlot(slot, ItemStack.EMPTY);
			}
		});
		server.runCommand("nanoworld costs off");
		server.runCommand("effect clear @a");
		context.waitTicks(5);
	}

	/** 1. a bow and a crossbow inside lend the blast their enchantments; the wheel shows them as lent. */
	private static void blast(final ClientGameTestContext context, final TestServerContext server) {
		final List<ResourceKey<Enchantment>> keys = List.of(Enchantments.POWER, Enchantments.PUNCH, Enchantments.FLAME, Enchantments.INFINITY,
			Enchantments.QUICK_CHARGE, Enchantments.MULTISHOT, Enchantments.PIERCING);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			SuitEnchants.set(p, enchantments(s, Enchantments.POWER, 2, Enchantments.MULTISHOT, 1));
			log("the suit's own: " + names(SuitEnchants.of(p)) + "; nothing inside: " + levels(p, SuitEnchants.Part.BLAST, keys)
				+ " (expect power 2, multishot 1, the rest 0)");
			putInside(p, enchanted(s, Items.BOW, Enchantments.POWER, 5, Enchantments.PUNCH, 2, Enchantments.FLAME, 1, Enchantments.INFINITY, 1),
				enchanted(s, Items.CROSSBOW, Enchantments.PIERCING, 4, Enchantments.QUICK_CHARGE, 3));
			log("with a bow (Power V, Punch II, Flame, Infinity) and a crossbow (Piercing IV, Quick Charge III) inside: "
				+ levels(p, SuitEnchants.Part.BLAST, keys) + " (expect power 5, punch 2, flame 1, infinity 1, quick_charge 3, multishot 1,"
				+ " piercing 0: it clashes with the suit's Multishot, which is on)");
			log("lent to the blast: " + names(SuitEnchants.lent(p, SuitEnchants.Part.BLAST)) + "; at work: "
				+ names(SuitEnchants.active(p, SuitEnchants.Part.BLAST)));
			log("lent to the hands, the landing, the armor: " + names(SuitEnchants.lent(p, SuitEnchants.Part.HANDS)) + " / "
				+ names(SuitEnchants.lent(p, SuitEnchants.Part.LANDING)) + " / " + names(SuitEnchants.lent(p, SuitEnchants.Part.ARMOR))
				+ " (expect none / none / none)");
		});
		context.waitTicks(4);
		// the wheel: the Blast page has the suit's own (switchable) and the lent ones (not)
		final String blastTitle = context.computeOnClient(client -> SuitEnchants.Part.BLAST.title());
		context.getInput().holdKey(nanotechbody.client.NanoInput.WHEEL_KEY);
		context.waitTicks(4);
		context.runOnClient(client -> {
			if (client.gui.screen() instanceof nanotechbody.client.PowerWheel wheel) {
				log("the wheel's pages: " + wheel.tabNames());
				log("showing " + blastTitle + ": " + wheel.showTab(blastTitle) + "; its slots: " + wheel.names());
				log("  Power V says: " + wheel.describe("Power V"));
				log("  Power II says: " + wheel.describe("Power II"));
				log("  Multishot says: " + wheel.describe("Multishot"));
				log("  Infinity says: " + wheel.describe("Infinity"));
			} else {
				log("the wheel didn't open");
			}
		});
		context.waitTicks(2);
		log("pointing at Power V: " + ActionScreenshots.pointAt(context, "Power V"));
		context.waitTicks(3);
		ActionScreenshots.snap(context, "lend-wheel-blast");
		context.runOnClient(client -> {
			if (client.gui.screen() instanceof nanotechbody.client.PowerWheel wheel) {
				log("  picking Power V: " + wheel.click("Power V"));
			}
		});
		context.waitTicks(3);
		context.runOnClient(client -> {
			final net.minecraft.network.chat.Component shown = ((nanotechbody.client.mixin.HudAccessor) client.gui.hud).nanotech$getOverlayMessage();
			log("  on screen after picking it: " + (shown == null ? "-" : shown.getString()));
		});
		context.getInput().releaseKey(nanotechbody.client.NanoInput.WHEEL_KEY);
		context.waitTicks(4);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			log("after picking the lent Power V: the suit's own still " + names(SuitEnchants.of(p)) + ", off " + SuitEnchants.off(p).size());
			SuitEnchants.setOff(p, List.of(holder(s, Enchantments.MULTISHOT)));
			log("the suit's Multishot switched off: " + levels(p, SuitEnchants.Part.BLAST, keys) + " (expect multishot 0, piercing 4: lent now)");
			SuitEnchants.setOff(p, List.of(holder(s, Enchantments.POWER)));
			log("the suit's Power switched off instead: " + levels(p, SuitEnchants.Part.BLAST, keys)
				+ " (expect power 0: one switched off stays off, lent or not; multishot 1, piercing 0)");
			SuitEnchants.setOff(p, List.of());
			putInside(p, enchanted(s, Items.CROSSBOW, Enchantments.PIERCING, 4, Enchantments.QUICK_CHARGE, 3));
			log("the bow taken out: " + levels(p, SuitEnchants.Part.BLAST, keys) + " (expect power 2 again, punch 0, flame 0, infinity 0)");
		});
	}

	/** 2. Infinity: soaked from a book the real way, or lent by a bow; the nanites' own shots cost no energy (but need some). */
	private static void infinity(final ClientGameTestContext context, final TestServerContext server) {
		log("the screen before soaking: " + context.computeOnClient(client -> client.gui.screen() == null ? "none" : client.gui.screen().getClass().getSimpleName()));
		context.runOnClient(client -> client.gui.setScreen(null));
		context.waitTicks(2);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			Inside.set(p, Inside.EMPTY);
			SuitEnchants.set(p, ItemEnchantments.EMPTY);
			NanoAttachments.setEnergy(p, 10.0F);
			log("no Infinity: a swarm shot " + shot(p, nanotechbody.form.EnergyRules.SWARM_SHOT) + " (expect allowed, energy 10.0 -> 6.0)");
			p.getInventory().setSelectedSlot(0);
			p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, EnchantParts.book(s, Enchantments.INFINITY, 1));
		});
		context.waitTicks(3);
		context.runOnClient(client -> client.player.getInventory().setSelectedSlot(0));
		context.waitTicks(2);
		context.getInput().pressKey(nanotechbody.client.NanoInput.SUIT_KEY);
		context.waitTicks(5);
		context.runOnClient(client -> {
			final net.minecraft.network.chat.Component shown = ((nanotechbody.client.mixin.HudAccessor) client.gui.hud).nanotech$getOverlayMessage();
			log("soaking an Infinity book with the suit key: on screen: " + (shown == null ? "-" : shown.getString()));
		});
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			log("the book " + (p.getMainHandItem().isEmpty() ? "is used up" : "is still held") + "; the suit has " + names(SuitEnchants.of(p))
				+ "; Infinity on the blast: " + SuitEnchants.level(p, SuitEnchants.Part.BLAST, Enchantments.INFINITY) + " (expect 1)");
			log("  what it does: " + SuitEnchants.does(holder(s, Enchantments.INFINITY)));
			NanoAttachments.setEnergy(p, 10.0F);
			log("with Infinity: a swarm shot " + shot(p, nanotechbody.form.EnergyRules.SWARM_SHOT) + " (expect allowed, energy 10.0 -> 10.0)");
			log("  throwing a lifted block: " + shot(p, nanotechbody.form.EnergyRules.SEED_THROW) + " (expect allowed, 10.0 -> 10.0)");
			NanoAttachments.setEnergy(p, 2.0F);
			log("  with only 2 energy: a swarm shot " + shot(p, nanotechbody.form.EnergyRules.SWARM_SHOT)
				+ " (expect refused, 2.0 -> 2.0: it still needs the energy in the bar)");
			SuitEnchants.set(p, ItemEnchantments.EMPTY);
			putInside(p, enchanted(s, Items.BOW, Enchantments.INFINITY, 1));
			NanoAttachments.setEnergy(p, 10.0F);
			log("the suit without it, a bow with Infinity inside: a swarm shot " + shot(p, nanotechbody.form.EnergyRules.SWARM_SHOT)
				+ " (expect allowed, 10.0 -> 10.0)");
			Inside.set(p, Inside.EMPTY);
			NanoAttachments.setEnergy(p, 20.0F);
		});
	}

	private static String shot(final ServerPlayer p, final float cost) {
		final float before = NanoAttachments.energy(p);
		final boolean allowed = NanoServer.spendShot(p, cost);
		return String.format(Locale.ROOT, "%s, energy %.1f -> %.1f", allowed ? "allowed" : "refused", before, NanoAttachments.energy(p));
	}

	/** 3. the hand: a pickaxe's Efficiency for every tool the hand makes; clashes; Unbreaking not counted twice. */
	private static void hand(final ClientGameTestContext context, final TestServerContext server) {
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			SuitEnchants.set(p, enchantments(s, Enchantments.SMITE, 5));
			final ItemStack pick = enchanted(s, Items.IRON_PICKAXE, Enchantments.EFFICIENCY, 5, Enchantments.UNBREAKING, 3);
			final ItemStack shovel = new ItemStack(Items.IRON_SHOVEL);
			final ItemStack sword = enchanted(s, Items.IRON_SWORD, Enchantments.SHARPNESS, 3);
			putInside(p, pick, shovel, sword);
			log("the suit's own: Smite V (on); inside: a pickaxe (Efficiency V, Unbreaking III), a plain shovel, a sword (Sharpness III)");
			log("lent to the hands: " + names(SuitEnchants.lent(p, SuitEnchants.Part.HANDS))
				+ " (expect Efficiency V, Unbreaking III: the sword's Sharpness clashes with the suit's Smite)");
			final Inside inside = Inside.of(p);
			log("the shovel as the hand uses it: " + names(SuitEnchants.of(SuitEnchants.onHand(p, inside.get(InsideKind.SHOVEL))))
				+ " (expect Efficiency V, Unbreaking III, Smite V)");
			final ItemStack blade = SuitEnchants.hand(p);
			log("the blade (the sword inside): " + (blade == null ? "none" : blade.getHoverName().getString() + " with " + names(SuitEnchants.of(blade)))
				+ " (expect Iron Sword with Smite V and the lent ones, not Sharpness)");
			log(String.format(Locale.ROOT, "the hand's Efficiency: %.1f (expect 26.0, Efficiency V); digging dirt: speed %.1f with the %s",
				SuitEnchants.handEfficiency(p), nanotechbody.form.NanoTools.digSpeed(p, Blocks.DIRT.defaultBlockState()),
				nanotechbody.form.NanoTools.carriedTool(p, Blocks.DIRT.defaultBlockState()).getHoverName().getString()));
			final RandomSource random = RandomSource.create(7);
			int pickSpared = 0;
			int shovelSpared = 0;
			for (int i = 0; i < 400; i++) {
				pickSpared += SuitEnchants.spares(p, random, inside.get(InsideKind.PICKAXE)) ? 1 : 0;
				shovelSpared += SuitEnchants.spares(p, random, inside.get(InsideKind.SHOVEL)) ? 1 : 0;
			}
			log("Unbreaking's extra roll, 400 uses each: the pickaxe (lending it) spared " + pickSpared + " (expect 0: its own Unbreaking is the"
				+ " game's to count), the shovel spared " + shovelSpared + " (expect about 300: the pickaxe's Unbreaking III lent)");
			Inside.set(p, Inside.EMPTY);
			SuitEnchants.set(p, ItemEnchantments.EMPTY);
		});
	}

	private static String body(final ServerPlayer p) {
		final net.minecraft.server.level.ServerLevel level = p.level();
		return String.format(Locale.ROOT, "air bonus %.1f, digging underwater %.2f, moving in water %.2f, burning %.2f; protection from a hit %.0f,"
			+ " from fire %.0f", p.getAttributeValue(Attributes.OXYGEN_BONUS), p.getAttributeValue(Attributes.SUBMERGED_MINING_SPEED),
			p.getAttributeValue(Attributes.WATER_MOVEMENT_EFFICIENCY), p.getAttributeValue(Attributes.BURNING_TIME),
			EnchantmentHelper.getDamageProtection(level, p, level.damageSources().generic()),
			EnchantmentHelper.getDamageProtection(level, p, level.damageSources().inFire()));
	}

	/** 4. real armor worn with nanites in you: the suit's armor enchantments on it too (only what the suit adds). */
	private static void armor(final ClientGameTestContext context, final TestServerContext server) {
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			p.setItemSlot(EquipmentSlot.HEAD, enchanted(s, Items.IRON_HELMET, Enchantments.RESPIRATION, 1));
			p.setItemSlot(EquipmentSlot.CHEST, enchanted(s, Items.IRON_CHESTPLATE, Enchantments.FIRE_PROTECTION, 4));
			p.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
		});
		context.waitTicks(3);
		server.runOnServer(s -> log("wearing a helmet (Respiration I), a chestplate (Fire Protection IV) and plain boots; the suit has nothing: "
			+ body(player(s)) + " (expect air 1.0, digging 0.20, water 0.00, burning 0.40, hit 0, fire 8)"));
		server.runOnServer(s -> SuitEnchants.set(player(s), enchantments(s, Enchantments.PROTECTION, 4, Enchantments.RESPIRATION, 3,
			Enchantments.AQUA_AFFINITY, 1, Enchantments.DEPTH_STRIDER, 3)));
		context.waitTicks(3);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			log("the suit (off) has Protection IV, Respiration III, Aqua Affinity, Depth Strider III: " + body(p)
				+ " (expect air 3.0, digging 1.00, water 1.00, burning 1.00: the suit's Protection wins over the chestplate's Fire"
				+ " Protection; hit 12, fire 12)");
			log("  the suit is " + (SuitEnchants.on(p) ? "on" : "off") + "; built pieces " + nanotechbody.form.SuitRules.built(p));
		});
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			p.setItemSlot(EquipmentSlot.HEAD, enchanted(s, Items.IRON_HELMET, Enchantments.RESPIRATION, 3, Enchantments.AQUA_AFFINITY, 1));
		});
		context.waitTicks(3);
		server.runOnServer(s -> log("a helmet with Respiration III and Aqua Affinity of its own instead: " + body(player(s))
			+ " (expect air 3.0, digging 1.00: nothing counted twice)"));
		server.runOnServer(s -> SuitEnchants.setOff(player(s), List.of(holder(s, Enchantments.PROTECTION))));
		context.waitTicks(3);
		server.runOnServer(s -> log("the suit's Protection switched off: " + body(player(s)) + " (expect burning 0.40, hit 0, fire 8: the"
			+ " chestplate's own Fire Protection back)"));
		server.runOnServer(s -> {
			SuitEnchants.setOff(player(s), List.of());
			SuitEnchants.set(player(s), ItemEnchantments.EMPTY);
		});
		context.waitTicks(3);
		server.runOnServer(s -> log("the suit with nothing again: " + body(player(s)) + " (expect air 3.0, digging 1.00, water 0.00, burning 0.40,"
			+ " hit 0, fire 8: just the armor's own)"));
		// the cyan mark and the Inside you page with what's worn, in a picture
		context.runOnClient(client -> client.gui.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(client.player)));
		context.waitTicks(4);
		ActionScreenshots.snap(context, "lend-armor-inventory");
		context.runOnClient(client -> client.gui.setScreen(null));
		context.waitTicks(2);
	}

	/** 5. the slow upgrades: a minute at a time, up to the suit's own level and the game's most. */
	private static void upgrades(final ClientGameTestContext context, final TestServerContext server) {
		context.runOnClient(client -> client.gui.hud.getChat().clearMessages(false));
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			SuitEnchants.set(p, enchantments(s, Enchantments.EFFICIENCY, 5, Enchantments.UNBREAKING, 3, Enchantments.PROTECTION, 4,
				Enchantments.SHARPNESS, 10));
			p.setItemSlot(EquipmentSlot.HEAD, enchanted(s, Items.IRON_HELMET, Enchantments.PROTECTION, 1));
			p.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
			p.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
			putInside(p, enchanted(s, Items.IRON_PICKAXE, Enchantments.EFFICIENCY, 1, Enchantments.UNBREAKING, 1, Enchantments.SILK_TOUCH, 1),
				enchanted(s, Items.IRON_SWORD, Enchantments.SHARPNESS, 5));
			final Inside inside = Inside.of(p);
			log("the suit's own: Efficiency V, Unbreaking III, Protection IV, Sharpness X; can grow: the pickaxe "
				+ InsideServer.growable(p, inside.get(InsideKind.PICKAXE)).stream().map(h -> h.value().description().getString()).toList()
				+ " (expect Efficiency, Unbreaking: not Silk Touch, the suit hasn't got it), the sword "
				+ InsideServer.growable(p, inside.get(InsideKind.SWORD)).stream().map(h -> h.value().description().getString()).toList()
				+ " (expect none: Sharpness V is the game's most), the helmet worn "
				+ InsideServer.growable(p, p.getItemBySlot(EquipmentSlot.HEAD)).stream().map(h -> h.value().description().getString()).toList()
				+ " (expect Protection)");
			// a minute of play: counted tick by tick
			InsideServer.forget(p);
			for (int i = 0; i < UpgradeRules.MINUTE - 1; i++) {
				InsideServer.tick(p);
			}
			log("after " + (UpgradeRules.MINUTE - 1) + " ticks: the pickaxe's luck " + Inside.of(p).get(InsideKind.PICKAXE).get(NanoItems.UPGRADE_LUCK)
				+ " (expect null: not a minute yet)");
			InsideServer.tick(p);
			final Float luck = Inside.of(p).get(InsideKind.PICKAXE).get(NanoItems.UPGRADE_LUCK);
			log(String.format(Locale.ROOT, "after a minute: the pickaxe's luck %s (one in %s a minute; between %.2f and %.2f), the sword's %s"
				+ " (expect null: nothing to grow), the helmet's %s", luck, luck == null ? "-" : String.format(Locale.ROOT, "%.0f", 1.0 / UpgradeRules.chance(luck)),
				UpgradeRules.HOTTEST, UpgradeRules.COLDEST, Inside.of(p).get(InsideKind.SWORD).get(NanoItems.UPGRADE_LUCK),
				p.getItemBySlot(EquipmentSlot.HEAD).get(NanoItems.UPGRADE_LUCK)));
			// a hundred hot minutes (1 in 5 each): everything grows to the suit's level, and no further
			int minutes = 0;
			for (; minutes < 100; minutes++) {
				for (ItemStack stack : Inside.of(p).nonEmpty()) {
					stack.set(NanoItems.UPGRADE_LUCK, UpgradeRules.HOTTEST);
				}
				p.getItemBySlot(EquipmentSlot.HEAD).set(NanoItems.UPGRADE_LUCK, UpgradeRules.HOTTEST);
				InsideServer.minute(p);
			}
			log("after " + minutes + " hot minutes: the pickaxe " + names(SuitEnchants.of(Inside.of(p).get(InsideKind.PICKAXE)))
				+ " (expect Efficiency V, Unbreaking III, Silk Touch I), the sword " + names(SuitEnchants.of(Inside.of(p).get(InsideKind.SWORD)))
				+ " (expect Sharpness V), the helmet " + names(SuitEnchants.of(p.getItemBySlot(EquipmentSlot.HEAD))) + " (expect Protection IV)");
		});
		context.waitTicks(10);
		context.runOnClient(client -> {
			int grew = 0;
			String last = "-";
			for (var line : ((nanotechbody.test.mixin.ChatAccessor) client.gui.hud.getChat()).nanotech$getAllMessages()) {
				final String text = line.content().getString();
				if (text.contains("grew")) {
					grew++;
					if (last.equals("-")) {
						last = text;
					}
				}
			}
			log("messages about growing: " + grew + " (expect 9, or 10 if the first counted minute was lucky); the newest: " + last);
			final Inside inside = Inside.of(client.player);
			log("the client sees the pickaxe with " + names(SuitEnchants.of(inside.get(InsideKind.PICKAXE))));
		});
		ActionScreenshots.snap(context, "lend-grew-chat");
		server.runOnServer(s -> player(s).setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY));
		learning(context, server);
	}

	/** 5b. the other way: the nanites grow their own toward what's inside them (and worn), with a luck of their own. */
	private static void learning(final ClientGameTestContext context, final TestServerContext server) {
		context.runOnClient(client -> client.gui.hud.getChat().clearMessages(false));
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			p.removeAttached(NanoAttachments.SUIT_LUCK);
			SuitEnchants.set(p, enchantments(s, Enchantments.EFFICIENCY, 3, Enchantments.PROTECTION, 1, Enchantments.SHARPNESS, 2, Enchantments.LOOTING, 1));
			p.setItemSlot(EquipmentSlot.HEAD, enchanted(s, Items.IRON_HELMET, Enchantments.PROTECTION, 4));
			putInside(p, enchanted(s, Items.IRON_PICKAXE, Enchantments.EFFICIENCY, 1), enchanted(s, Items.IRON_AXE, Enchantments.EFFICIENCY, 5),
				enchanted(s, Items.IRON_SWORD, Enchantments.SHARPNESS, 2, Enchantments.LOOTING, 9));
			log("the other way: the nanites have Efficiency III, Protection I, Sharpness II, Looting I; inside a pickaxe (Efficiency I), an axe"
				+ " (Efficiency V), a sword (Sharpness II, Looting IX); worn a helmet (Protection IV). The nanites can grow: "
				+ InsideServer.learnable(p).stream().map(h -> h.value().description().getString()).toList()
				+ " (expect Efficiency, Protection, Looting: Sharpness is level with the sword)");
			InsideServer.minute(p);
			log("after a minute: the nanites' luck " + p.getAttached(NanoAttachments.SUIT_LUCK) + " (a number)");
			for (int minute = 0; minute < 200; minute++) {
				for (ItemStack stack : Inside.of(p).nonEmpty()) {
					stack.set(NanoItems.UPGRADE_LUCK, UpgradeRules.HOTTEST);
				}
				p.getItemBySlot(EquipmentSlot.HEAD).set(NanoItems.UPGRADE_LUCK, UpgradeRules.HOTTEST);
				p.setAttached(NanoAttachments.SUIT_LUCK, UpgradeRules.HOTTEST);
				InsideServer.minute(p);
			}
			final Inside inside = Inside.of(p);
			log("after 200 hot minutes: the nanites " + names(SuitEnchants.of(p)) + " (expect Efficiency V, Protection IV, Sharpness II, Looting III:"
				+ " the axe's and the helmet's levels, and the game's most for Looting); the pickaxe " + names(SuitEnchants.of(inside.get(InsideKind.PICKAXE)))
				+ " (expect Efficiency V: it grew after them), the axe " + names(SuitEnchants.of(inside.get(InsideKind.AXE))) + " (expect Efficiency V), the sword "
				+ names(SuitEnchants.of(inside.get(InsideKind.SWORD))) + " (expect Sharpness II, Looting IX: nothing to grow toward), the helmet "
				+ names(SuitEnchants.of(p.getItemBySlot(EquipmentSlot.HEAD))) + " (expect Protection IV)");
			// their luck goes out with them on their Nanites item, and comes back in
			final Float luck = p.getAttached(NanoAttachments.SUIT_LUCK);
			final ItemStack nanites = new ItemStack(NanoItems.NANITES);
			nanotechbody.server.SuitEnchanting.expelled(p, nanites);
			log("taken out: the Nanites item's luck " + nanites.get(NanoItems.UPGRADE_LUCK) + " (expect " + luck + "), the player's "
				+ p.getAttached(NanoAttachments.SUIT_LUCK) + " (expect null)");
			nanotechbody.server.SuitEnchanting.absorbed(p, nanites);
			log("taken in again: the luck " + p.getAttached(NanoAttachments.SUIT_LUCK) + " (expect " + luck + "), the nanites " + names(SuitEnchants.of(p)));
		});
		context.waitTicks(10);
		context.runOnClient(client -> {
			int learned = 0;
			int grew = 0;
			for (var line : ((nanotechbody.test.mixin.ChatAccessor) client.gui.hud.getChat()).nanotech$getAllMessages()) {
				final String text = line.content().getString();
				learned += text.startsWith("Your nanites grew") ? 1 : 0;
				grew += text.contains("your Iron Pickaxe grew") ? 1 : 0;
			}
			log("messages: the nanites grew " + learned + " times (expect 7: Efficiency twice, Protection three times, Looting twice),"
				+ " the pickaxe " + grew + " times (expect 4)");
		});
		ActionScreenshots.snap(context, "lend-learned-chat");
		server.runOnServer(s -> {
			player(s).setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
			Inside.set(player(s), Inside.EMPTY);
		});
	}

	/** 6. the chance cloud over a long run (just the numbers): how long a level takes, and the hot streaks. */
	private static void cloud() {
		final RandomSource random = RandomSource.create(1234);
		float luck = UpgradeRules.start(random);
		final List<Integer> gaps = new java.util.ArrayList<>();
		int since = 0;
		double sumChance = 0.0;
		final int total = 4_000_000;
		for (int minute = 0; minute < total; minute++) {
			since++;
			final float chance = UpgradeRules.chance(luck);
			sumChance += chance;
			if (random.nextFloat() < chance) {
				gaps.add(since);
				since = 0;
			}
			luck = UpgradeRules.next(luck, random);
		}
		final int n = gaps.size();
		final List<Integer> sorted = new java.util.ArrayList<>(gaps);
		java.util.Collections.sort(sorted);
		final long under10 = gaps.stream().filter(g -> g < 10).count();
		final long over8h = gaps.stream().filter(g -> g > 480).count();
		int pairs = 0;
		int quick = 0;
		for (int i = 1; i < n; i++) {
			pairs++;
			quick += gaps.get(i) <= 15 ? 1 : 0;
		}
		log(String.format(Locale.ROOT, "the cloud over %d minutes: %d levels, %.0f minutes a level on average (expect about 90), half under %d"
			+ " (expect about 40), under 10 minutes %.0f%% (expect about 20), over 8 hours %.1f%% (expect about 2.5), the next within 15 minutes"
			+ " %.0f%% (expect about 28); the average chance a minute 1 in %.0f (expect about 88)", total, n, (double) total / n,
			sorted.get(n / 2), 100.0 * under10 / n, 100.0 * over8h / n, 100.0 * quick / pairs, total / sumChance));
	}
}
