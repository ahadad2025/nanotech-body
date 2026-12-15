package nanotechbody.test;

import java.util.Locale;
import nanotechbody.form.Inside;
import nanotechbody.form.InsideKind;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.form.NanoTools;
import nanotechbody.item.NanoItems;
import nanotechbody.server.InsideServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/**
 * Taking things in (NANOTECH_ONLY=inside, 1.8.0): crouch + the suit key with a tool in hand takes it in, a second of a
 * kind swaps, what can't go in says so, a book still soaks; the hand digs and hits with what's inside (and it wears
 * there, and its owner's game sees the wear); the Inside you page (crouch + the key with empty hands) and taking one
 * out; the keep switch and the Nanites item carrying things (its tooltip, its bar, never stacking, back in when
 * absorbed, spilled when destroyed, kept out of shulker boxes and bundles); no room (the warning screen and its
 * choices); dying with and without kept inventories; mending everything at once with a vial; experience and Mending.
 */
final class InsideParts {
	private InsideParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -21600;
	private static final double CX = X + 0.5;

	private static void log(final String text) {
		System.out.println("[nanotech-test] inside: " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static ItemStack named(final net.minecraft.world.item.Item item, final String name) {
		final ItemStack stack = new ItemStack(item);
		stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
		return stack;
	}

	/** What's inside (each with its wear), what's in each hand, and the switch. */
	private static void logInside(final TestServerContext server, final String when) {
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final Inside inside = Inside.of(p);
			final StringBuilder text = new StringBuilder();
			for (InsideKind kind : InsideKind.values()) {
				final ItemStack stack = inside.get(kind);
				if (!stack.isEmpty()) {
					text.append(text.isEmpty() ? "" : ", ").append(kind.id).append('=').append(stack.getHoverName().getString());
					if (stack.isDamageableItem()) {
						text.append(" (worn ").append(stack.getDamageValue()).append(')');
					}
				}
			}
			log(String.format(Locale.ROOT, "%s: inside [%s]; main hand %s; other hand %s; keep %s; absorbed %s", when,
				text.isEmpty() ? "nothing" : text, describe(p.getMainHandItem()), describe(p.getOffhandItem()), inside.keep(),
				NanoAttachments.get(p).absorbed()));
		});
	}

	private static String describe(final ItemStack stack) {
		return stack.isEmpty() ? "empty" : stack.getCount() + " " + stack.getHoverName().getString();
	}

	/** Holds the crouch key and presses the suit key, the way a player would. */
	private static void crouchSuitKey(final ClientGameTestContext context) {
		context.getInput().holdKey(options -> options.keyShift);
		context.waitTicks(3);
		context.getInput().pressKey(nanotechbody.client.NanoInput.SUIT_KEY);
		context.waitTicks(4);
		context.getInput().releaseKey(options -> options.keyShift);
		context.waitTicks(6);
	}

	private static void hold(final ClientGameTestContext context, final TestServerContext server, final ItemStack stack) {
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			p.getInventory().setSelectedSlot(0);
			p.setItemInHand(InteractionHand.MAIN_HAND, stack);
		});
		context.waitTicks(3);
		context.runOnClient(client -> client.player.getInventory().setSelectedSlot(0));
		context.waitTicks(2);
	}

	private static void absorbFresh(final TestServerContext server) {
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			if (!NanoAttachments.get(p).absorbed()) {
				nanotechbody.server.NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven());
			}
			Inside.set(p, Inside.EMPTY);
		});
	}

	static void inside(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand("tp @a " + CX + " " + GROUND + " 0.5 0 0");
		context.waitTicks(40);
		server.runCommand("fill " + (X - 12) + " " + (GROUND - 3) + " -12 " + (X + 12) + " " + (GROUND - 1) + " 12 minecraft:grass_block");
		server.runCommand("fill " + (X - 12) + " " + GROUND + " -12 " + (X + 12) + " " + (GROUND + 12) + " 12 minecraft:air");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("clear @a");
		server.runCommand("gamemode survival @a");
		server.runCommand("gamerule keep_inventory false");
		server.runCommand("nanoworld costs on"); // (tools are earned, and wear, where powers cost energy)
		server.runCommand("time set 6000");
		server.runCommand("effect give @a minecraft:resistance 600 4 true");
		server.runCommand("effect give @a minecraft:saturation 600 1 true");
		context.runOnClient(client -> {
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			client.gui.hud.getChat().clearMessages(false);
		});
		absorbFresh(server);
		context.waitTicks(5);

		// 1. crouch + the suit key with a pickaxe in hand: it goes in, the hand is empty (first, the hint for it)
		context.runOnClient(client -> nanotechbody.client.NanoSettings.tookIn = false);
		hold(context, server, named(Items.DIAMOND_PICKAXE, "Test pick"));
		context.runOnClient(client -> log("holding a pickaxe, nothing taken in yet: the hint says "
			+ nanotechbody.client.look.ControlHints.describe(client.player) + " (Left Shift + N take it in)"));
		crouchSuitKey(context);
		context.runOnClient(client -> log("after taking something in, the hint's job is done: " + nanotechbody.client.NanoSettings.tookIn + " (true)"));
		log("took in a pickaxe: the line over the hotbar says \"" + ActionScreenshots.overlayNow(context) + "\"");
		logInside(server, "after taking in the pickaxe (pickaxe=Test pick, main hand empty)");

		// 2. another pickaxe: they swap (the one inside comes out into that hand)
		hold(context, server, new ItemStack(Items.IRON_PICKAXE));
		crouchSuitKey(context);
		log("swapped: \"" + ActionScreenshots.overlayNow(context) + "\"");
		logInside(server, "after the swap (pickaxe=Iron Pickaxe, main hand Test pick)");

		// 3. things that can't go in: dirt, a chestplate (put it on instead)
		hold(context, server, new ItemStack(Items.DIRT));
		crouchSuitKey(context);
		log("dirt: \"" + ActionScreenshots.overlayNow(context) + "\" (Your nanites can't take that in)");
		hold(context, server, new ItemStack(Items.IRON_CHESTPLATE));
		crouchSuitKey(context);
		log("a chestplate: \"" + ActionScreenshots.overlayNow(context) + "\" (Put armor on to take it in...)");
		logInside(server, "after dirt and a chestplate (still in hand, nothing new inside)");

		// 4. a book with crouch held still soaks into the suit
		server.runOnServer(s -> {
			player(s).getInventory().setSelectedSlot(0);
			player(s).setItemInHand(InteractionHand.MAIN_HAND, EnchantParts.book(s, net.minecraft.world.item.enchantment.Enchantments.UNBREAKING, 1));
		});
		context.waitTicks(5);
		crouchSuitKey(context);
		server.runOnServer(s -> log("a book with crouch held: the suit has " + nanotechbody.form.SuitEnchants.of(player(s)).keySet().stream()
			.map(h -> h.value().description().getString()).toList() + " (Unbreaking); main hand " + describe(player(s).getMainHandItem()) + " (empty)"));

		// 5. the empty hand digs stone with the iron pickaxe inside: it wears there, and the owner's game sees it
		server.runCommand("setblock " + (X + 2) + " " + GROUND + " 0 minecraft:stone");
		server.runCommand("setblock " + (X + 2) + " " + (GROUND + 1) + " 0 minecraft:stone");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			p.getInventory().clearContent();
			nanotechbody.form.SuitEnchants.set(p, net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY); // (no Unbreaking to spare it)
			final ItemStack tool = NanoTools.carriedTool(p, Blocks.STONE.defaultBlockState());
			final int before = Inside.of(p).get(InsideKind.PICKAXE).getDamageValue();
			final boolean broke = p.gameMode.destroyBlock(new BlockPos(X + 2, GROUND, 0));
			final boolean broke2 = p.gameMode.destroyBlock(new BlockPos(X + 2, GROUND + 1, 0));
			final int after = Inside.of(p).get(InsideKind.PICKAXE).getDamageValue();
			log(String.format(Locale.ROOT, "dug two stone with an empty hand: the hand copied %s (Iron Pickaxe), from inside: %s (true); broke %s %s"
				+ " (true true); the pickaxe inside worn %d -> %d (+2); cobblestone now in the inventory: %d (2)", describe(tool),
				Inside.of(p).holds(tool) || tool.is(Items.IRON_PICKAXE), broke, broke2, before, after,
				p.getInventory().countItem(Items.COBBLESTONE)));
		});
		context.waitTicks(5);
		context.runOnClient(client -> log("on the player's own screen the pickaxe inside is worn "
			+ Inside.of(client.player).get(InsideKind.PICKAXE).getDamageValue() + " (2)"));

		// 6. a sword: the blade hits like it, and the hit wears it inside you
		hold(context, server, named(Items.DIAMOND_SWORD, "Test blade"));
		crouchSuitKey(context);
		context.waitTicks(5);
		server.runCommand("summon minecraft:zombie " + (X + 1.5) + " " + GROUND + " 0.5 {NoAI:1b,Tags:[\"dummy\"],Health:200f,Attributes:[{id:\"minecraft:max_health\",base:200}]}");
		context.waitTicks(40); // (a full-strength hit: the swing charges back up)
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final net.minecraft.world.entity.Entity zombie = s.overworld().getEntities((net.minecraft.world.entity.Entity) null,
				new AABB(X - 4, GROUND - 2, -4, X + 6, GROUND + 4, 4), e -> e.entityTags().contains("dummy")).stream().findFirst().orElse(null);
			final ItemStack sword = NanoTools.carriedSword(p);
			final int before = Inside.of(p).get(InsideKind.SWORD).getDamageValue();
			final float health = zombie instanceof net.minecraft.world.entity.LivingEntity living ? living.getHealth() : -1;
			if (zombie != null) {
				p.attack(zombie);
			}
			final float after = zombie instanceof net.minecraft.world.entity.LivingEntity living ? living.getHealth() : -1;
			log(String.format(Locale.ROOT, "the blade copies %s (Test blade); attack damage %.1f (7.0); hit the zombie for %.1f; the sword inside worn %d -> %d (+1)",
				describe(sword), p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE), health - after, before,
				Inside.of(p).get(InsideKind.SWORD).getDamageValue()));
		});
		server.runCommand("kill @e[tag=dummy]");
		context.waitTicks(2);
		server.runCommand("kill @e[type=item]");

		// 7. crouch + the suit key with empty hands: the Inside you page; taking the pickaxe out from it
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
			p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
		});
		context.waitTicks(3);
		crouchSuitKey(context);
		log("crouch + the suit key with empty hands: the wheel is " + ActionScreenshots.wheelNow(context));
		context.runOnClient(client -> {
			if (client.gui.screen() instanceof nanotechbody.client.PowerWheel wheel) {
				log("its pages: " + wheel.tabNames() + "; the pickaxe says: " + wheel.describe("Iron Pickaxe") + "; the helmet says: "
					+ wheel.describe("Iron Helmet"));
			}
		});
		ActionScreenshots.snap(context, "inside-wheel");
		ActionScreenshots.pointAt(context, "Iron Pickaxe");
		ActionScreenshots.snap(context, "inside-wheel-pickaxe");
		context.runOnClient(client -> {
			if (client.gui.screen() instanceof nanotechbody.client.PowerWheel wheel) {
				wheel.click("Iron Pickaxe");
			}
		});
		context.waitTicks(6);
		logInside(server, "took the pickaxe out from the page (no pickaxe inside, main hand Iron Pickaxe)");
		context.runOnClient(client -> client.gui.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(client.player)));
		context.waitTicks(5);
		ActionScreenshots.snap(context, "inside-inventory-mark"); // (the worn helmet's slot has the small cyan mark)
		context.runOnClient(client -> client.gui.setScreen(null));

		// 8. the keep switch on, then the nanites out: what's inside stays with them, on the Nanites item
		server.runOnServer(s -> {
			player(s).getInventory().clearContent();
			InsideServer.keep(player(s), true);
		});
		context.waitTicks(3);
		context.runOnClient(client -> nanotechbody.client.TakeOutWarning.takeOut(client));
		context.waitTicks(8);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final ItemStack nanites = find(p, NanoItems.NANITES);
			log("nanites out with the switch on: absorbed " + NanoAttachments.get(p).absorbed() + " (false); the Nanites item carries "
				+ InsideServer.carried(nanites).stream().map(InsideParts::describe).toList() + " (Test blade); it stacks to " + nanites.getMaxStackSize()
				+ " (1); bar shown " + nanites.isBarVisible() + " (true); inside now " + Inside.of(p).count() + " (0); keep stays "
				+ Inside.of(p).keep() + " (true)");
			log("a shulker box slot takes it: " + new net.minecraft.world.inventory.ShulkerBoxSlot(new net.minecraft.world.SimpleContainer(27), 0, 0, 0)
				.mayPlace(nanites) + " (false); a bundle: " + net.minecraft.world.item.component.BundleContents.canItemBeInBundle(nanites)
				+ " (false); plain Nanites in a bundle: " + net.minecraft.world.item.component.BundleContents.canItemBeInBundle(new ItemStack(NanoItems.NANITES))
				+ " (true)");
		});
		context.runOnClient(client -> {
			final ItemStack nanites = find(client.player, NanoItems.NANITES);
			for (Component line : nanites.getTooltipLines(net.minecraft.world.item.Item.TooltipContext.of(client.level), client.player,
				net.minecraft.world.item.TooltipFlag.NORMAL)) {
				log("tooltip: " + line.getString());
			}
		});

		// 9. absorbing them again: back inside
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final ItemStack nanites = find(p, NanoItems.NANITES).copy();
			p.getInventory().clearContent();
			p.getInventory().setSelectedSlot(0);
			p.setItemInHand(InteractionHand.MAIN_HAND, nanites);
		});
		context.waitTicks(3);
		context.runOnClient(client -> client.player.getInventory().setSelectedSlot(0));
		context.waitTicks(2);
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(8);
		logInside(server, "absorbed them again (sword=Test blade inside, absorbed true)");

		// 10. no room: three things inside, one empty slot: the warning screen, and "Keep the extras with my nanites"
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			InsideServer.keep(p, false);
			Inside.set(p, Inside.of(p).with(InsideKind.AXE, new ItemStack(Items.STONE_AXE)).with(InsideKind.SHOVEL, new ItemStack(Items.STONE_SHOVEL)));
			for (int slot = 1; slot < Inventory.INVENTORY_SIZE; slot++) {
				p.getInventory().setItem(slot, new ItemStack(Items.DIRT, 64));
			}
			p.getInventory().setItem(0, ItemStack.EMPTY);
		});
		context.waitTicks(5);
		context.runOnClient(client -> nanotechbody.client.TakeOutWarning.takeOut(client));
		context.waitTicks(5);
		log("no room: the screen is " + context.computeOnClient(client -> client.gui.screen() == null ? "none" : client.gui.screen().getClass().getSimpleName())
			+ " (TakeOutWarning)");
		ActionScreenshots.snap(context, "inside-warning");
		ActionScreenshots.clickWidget(context, "Keep the extras");
		context.waitTicks(8);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final ItemStack nanites = find(p, NanoItems.NANITES);
			log("kept the extras: absorbed " + NanoAttachments.get(p).absorbed() + " (false); the Nanites item (in the one empty slot) carries "
				+ InsideServer.carried(nanites).size() + " (3); dropped nearby " + dropped(s).size() + " (0)");
		});

		// 11. again, with "Yes, drop the extras": the three drop at your feet
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final ItemStack nanites = find(p, NanoItems.NANITES).copy();
			for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
				if (p.getInventory().getItem(slot).is(NanoItems.NANITES)) {
					p.getInventory().setItem(slot, ItemStack.EMPTY);
				}
			}
			p.getInventory().setSelectedSlot(0);
			p.setItemInHand(InteractionHand.MAIN_HAND, nanites);
		});
		context.waitTicks(3);
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(8);
		logInside(server, "absorbed the carrying nanites (sword, axe, shovel back inside)");
		context.runOnClient(client -> nanotechbody.client.TakeOutWarning.takeOut(client));
		context.waitTicks(5);
		ActionScreenshots.clickWidget(context, "Yes, drop the extras");
		context.waitTicks(10);
		server.runOnServer(s -> log("dropped the extras: on the ground nearby " + dropped(s).stream().map(e -> describe(e.getItem())).toList()
			+ " (the sword, axe and shovel); the Nanites item carries " + InsideServer.carried(find(player(s), NanoItems.NANITES)).size() + " (0)"));
		server.runCommand("kill @e[type=item]");

		// 12. dying (1.13.0): what's inside stays inside, a tenth worn; with kept inventories, it stays inside as it was
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			p.getInventory().clearContent();
			nanotechbody.server.NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true));
			Inside.set(p, Inside.of(p).emptied().with(InsideKind.SWORD, named(Items.IRON_SWORD, "Dropped sword")).withKeep(true));
		});
		server.runCommand("effect clear @a");
		server.runCommand("kill @a");
		context.waitTicks(10);
		server.runOnServer(s -> log("died: on the ground " + dropped(s).stream().map(e -> describe(e.getItem())).toList() + " ([])"));
		respawn(context);
		logInside(server, "respawned (inside the sword, 25 of 250 worn; keep true, absorbed true)");
		server.runCommand("kill @e[type=item]");
		server.runCommand("gamerule keep_inventory true");
		server.runOnServer(s -> Inside.set(player(s), Inside.of(player(s)).with(InsideKind.SWORD, named(Items.IRON_SWORD, "Kept sword"))));
		server.runCommand("kill @a");
		context.waitTicks(10);
		respawn(context);
		server.runOnServer(s -> log("died with kept inventories: on the ground " + dropped(s).size() + " (0)"));
		logInside(server, "respawned with kept inventories (sword=Kept sword)");
		server.runCommand("gamerule keep_inventory false");
		server.runCommand("tp @a " + CX + " " + GROUND + " 0.5 0 0");
		server.runCommand("effect give @a minecraft:resistance 600 4 true");
		context.waitTicks(10);
		server.runCommand("kill @e[type=item]");

		// 13. a carrying Nanites item burns up: what it carries spills out
		server.runOnServer(s -> {
			final ItemStack nanites = new ItemStack(NanoItems.NANITES);
			InsideServer.carry(nanites, java.util.List.of(new ItemStack(Items.SHEARS), new ItemStack(Items.BOW)));
			final ItemEntity entity = new ItemEntity(s.overworld(), CX + 3, GROUND + 0.2, 0.5, nanites);
			s.overworld().addFreshEntity(entity);
			entity.hurtServer(s.overworld(), s.overworld().damageSources().lava(), 100.0F);
		});
		context.waitTicks(3);
		server.runOnServer(s -> log("burnt up carrying nanites: spilled " + dropped(s).stream().map(e -> describe(e.getItem())).toList() + " (Shears, Bow)"));
		server.runCommand("kill @e[type=item]");

		// 14. a vial, the other hand empty: everything inside and worn mends at once, the most worn first
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			p.getInventory().clearContent();
			final ItemStack pick = new ItemStack(Items.DIAMOND_PICKAXE);
			pick.setDamageValue(1000);
			final ItemStack sword = new ItemStack(Items.IRON_SWORD);
			sword.setDamageValue(100);
			Inside.set(p, Inside.of(p).emptied().with(InsideKind.PICKAXE, pick).with(InsideKind.SWORD, sword));
			final ItemStack boots = new ItemStack(Items.IRON_BOOTS);
			boots.setDamageValue(150);
			p.setItemSlot(EquipmentSlot.FEET, boots);
			p.getInventory().setSelectedSlot(0);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(NanoItems.MENDING_NANITES));
		});
		context.waitTicks(3);
		context.runOnClient(client -> client.player.getInventory().setSelectedSlot(0));
		context.waitTicks(2);
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(60);
		context.getInput().releaseKey(options -> options.keyUse);
		context.waitTicks(5);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final ItemStack pick = Inside.of(p).get(InsideKind.PICKAXE);
			final ItemStack sword = Inside.of(p).get(InsideKind.SWORD);
			final ItemStack boots = p.getItemBySlot(EquipmentSlot.FEET);
			log(String.format(Locale.ROOT, "a vial with the other hand empty for 3 s: pickaxe worn %d of %d (%.0f%% left), sword %d of %d (%.0f%%), boots %d of %d"
				+ " (%.0f%%): the most worn come up first (boots and pickaxe level, about 51%%; the sword waits at 60%%); %d points in all (300)", pick.getDamageValue(), pick.getMaxDamage(),
				left(pick), sword.getDamageValue(), sword.getMaxDamage(), left(sword), boots.getDamageValue(), boots.getMaxDamage(), left(boots),
				1000 + 100 + 150 - pick.getDamageValue() - sword.getDamageValue() - boots.getDamageValue()));
		});

		// 15. experience mends what's inside that has Mending
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			p.getInventory().clearContent();
			p.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
			final ItemStack axe = new ItemStack(Items.IRON_AXE);
			axe.setDamageValue(200);
			axe.enchant(s.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
				.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.MENDING), 1);
			Inside.set(p, Inside.of(p).emptied().with(InsideKind.AXE, axe));
		});
		server.runCommand("summon minecraft:experience_orb " + CX + " " + (GROUND + 0.5) + " 0.5 {Value:20}");
		context.waitTicks(30);
		server.runOnServer(s -> log("an experience orb of 20: the axe with Mending inside is worn " + Inside.of(player(s)).get(InsideKind.AXE).getDamageValue()
			+ " (160: 40 mended)"));

		// done: back to how it was
		server.runOnServer(s -> {
			Inside.set(player(s), Inside.EMPTY);
			player(s).getInventory().clearContent();
		});
		server.runCommand("effect clear @a");
		server.runCommand("nanoworld costs off");
	}

	private static float left(final ItemStack stack) {
		return 100.0F * (stack.getMaxDamage() - stack.getDamageValue()) / stack.getMaxDamage();
	}

	private static java.util.List<ItemEntity> dropped(final MinecraftServer s) {
		return s.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(X - 12, GROUND - 4, -12, X + 12, GROUND + 8, 12));
	}

	private static ItemStack find(final net.minecraft.world.entity.player.Player p, final net.minecraft.world.item.Item item) {
		for (int slot = 0; slot < p.getInventory().getContainerSize(); slot++) {
			if (p.getInventory().getItem(slot).is(item)) {
				return p.getInventory().getItem(slot);
			}
		}
		return ItemStack.EMPTY;
	}

	/** After dying: the respawn button, and back on your feet. */
	private static void respawn(final ClientGameTestContext context) {
		context.waitTicks(20);
		context.runOnClient(client -> {
			if (client.player != null) {
				client.player.respawn();
			}
			client.gui.setScreen(null);
		});
		context.waitTicks(30);
	}
}
