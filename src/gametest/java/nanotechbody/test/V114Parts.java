package nanotechbody.test;

import com.mojang.serialization.JsonOps;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import nanotechbody.form.EnergyRules;
import nanotechbody.form.Inside;
import nanotechbody.form.InsideKind;
import nanotechbody.form.KineticRules;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.form.NanoForm;
import nanotechbody.form.NanoState;
import nanotechbody.form.SuitColors;
import nanotechbody.form.SuitEnchants;
import nanotechbody.form.Upgrades;
import nanotechbody.item.NanoItems;
import nanotechbody.net.NanoPayloads;
import nanotechbody.server.Advance;
import nanotechbody.server.LightningRodServer;
import nanotechbody.server.NanoServer;
import nanotechbody.world.FieldNotes;
import nanotechbody.world.NaniteCampPiece;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * 1.14.0 (NANOTECH_ONLY=v114): the switch older saves come up with; feeding your nanites upgrades (crouch + the suit key
 * with the food in hand, picking a track on the Inside you page, too few, as good as it gets, what each one does, in
 * creative and where powers are free, through a death, and taken out and in again); the sun's extra refill; the lightning
 * rod (taken in, drawing the storm's lightning, struck: overcharged and not burnt, the drain, the Struck challenge and its
 * electric lights, Channeling calling down all its bolts, and struck with no rod); and the abandoned nanite camp (placed the
 * way the world places it, its notes and the advancement for reading them, the chest, the tank; and the bunker).
 */
final class V114Parts {
	private V114Parts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -45200;

	private static void log(final String text) {
		System.out.println("[nanotech-test] v114: " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static void stand(final ClientGameTestContext context, final TestServerContext server, final double x, final double y, final double z,
		final float yaw, final float pitch) {
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f %.1f %.1f", x, y, z, yaw, pitch));
		context.waitTicks(10);
	}

	private static void toggle(final ClientGameTestContext context, final long feature, final boolean on) {
		context.runOnClient(client -> ClientPlayNetworking.send(new NanoPayloads.Toggle(feature, on)));
		context.waitTicks(5);
	}

	private static void action(final ClientGameTestContext context, final int action) {
		context.runOnClient(client -> ClientPlayNetworking.send(new NanoPayloads.Action(action)));
		context.waitTicks(6);
	}

	/** Crouch + the suit key, the real keys (what you hold decides: food is fed, a rod goes in, nothing opens the page). */
	private static void crouchSuitKey(final ClientGameTestContext context) {
		context.getInput().holdKey(options -> options.keyShift);
		context.waitTicks(3);
		context.getInput().pressKey(nanotechbody.client.NanoInput.SUIT_KEY);
		context.waitTicks(4);
		context.getInput().releaseKey(options -> options.keyShift);
		context.waitTicks(6);
	}

	private static String levels(final ServerPlayer p) {
		final int packed = Upgrades.of(p);
		final StringBuilder text = new StringBuilder();
		for (Upgrades.Track track : Upgrades.Track.values()) {
			text.append(text.isEmpty() ? "" : " ").append(track.name().toLowerCase(Locale.ROOT)).append(' ').append(Upgrades.level(packed, track));
		}
		return text.toString();
	}

	private static int count(final ServerPlayer p, final net.minecraft.world.item.Item item) {
		return p.getInventory().countItem(item);
	}

	static void v114(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 0", X + 0.5, GROUND, 0.5));
		context.waitTicks(40);
		server.runCommand("fill " + (X - 28) + " " + GROUND + " -28 " + (X + 28) + " " + (GROUND + 12) + " 28 minecraft:air");
		server.runCommand("fill " + (X - 28) + " " + (GROUND - 3) + " -28 " + (X + 28) + " " + (GROUND - 1) + " 28 minecraft:grass_block");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("clear @a");
		server.runCommand("gamemode survival @a");
		server.runCommand("nanoworld costs on");
		server.runCommand("time set 18000"); // (night: no sun to top the refill up, till the sun's own step)
		server.runCommand("weather clear");
		server.runCommand("effect clear @a");
		server.runCommand("effect give @a minecraft:saturation 900 1 true");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven().withFeatures(NanoFeatures.ALL));
			p.removeAttached(NanoAttachments.UPGRADES);
			p.removeAttached(NanoAttachments.OVERCHARGED);
			NanoAttachments.setEnergy(p, 100.0F);
			p.setHealth(p.getMaxHealth());
			Inside.set(p, Inside.of(p).emptied());
			SuitEnchants.setOff(p, List.of());
			SuitEnchants.set(p, ItemEnchantments.EMPTY);
		});
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, true);
			client.options.setCameraType(CameraType.FIRST_PERSON);
			// (the first-steps checklist done with: it would only cover the pictures)
			nanotechbody.client.NanoSettings.firstSteps |= nanotechbody.client.look.FirstSteps.FINISHED;
		});
		context.waitTicks(10);

		switches();
		upgrades(context, server);
		sun(context, server);
		lightning(context, server);
		camp(context, server);

		// back to how it was
		server.runCommand("time set 6000");
		server.runCommand("weather clear");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("clear @a");
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			p.removeAttached(NanoAttachments.UPGRADES);
			p.removeAttached(NanoAttachments.OVERCHARGED);
			Inside.set(p, Inside.of(p).emptied());
			SuitEnchants.set(p, ItemEnchantments.EMPTY);
			p.setHealth(p.getMaxHealth());
			p.clearFire();
		});
		server.runCommand("effect give @a minecraft:resistance 900 4 true");
		context.runOnClient(client -> {
			client.options.setCameraType(CameraType.FIRST_PERSON);
			client.gui.setScreen(null);
		});
		log("done");
	}

	/** Saves from 1.13.0 and before come up with Draw lightning on; a 1.14 save keeps it as it was. */
	private static void switches() {
		log(String.format(Locale.ROOT, "switches: lightning in all %b, known %b (expect true true)", (NanoFeatures.ALL & NanoFeatures.LIGHTNING) != 0,
			(NanoFeatures.KNOWN & NanoFeatures.LIGHTNING) != 0));
		final long known113 = NanoFeatures.KNOWN & ~NanoFeatures.LIGHTNING;
		final NanoState from113 = NanoState.DEFAULT.withAbsorbed(true).withFeatures(NanoFeatures.ALL & ~NanoFeatures.WATER & known113);
		final var saved113 = NanoState.CODEC.encodeStart(JsonOps.INSTANCE, from113).getOrThrow();
		saved113.getAsJsonObject().addProperty("features_seen", known113);
		final NanoState loaded113 = NanoState.CODEC.parse(JsonOps.INSTANCE, saved113).getOrThrow();
		log(String.format(Locale.ROOT, "switches: a 1.13 save: water %b lightning %b lava shell %b (expect false true true)",
			NanoFeatures.has(loaded113.features(), NanoFeatures.WATER), NanoFeatures.has(loaded113.features(), NanoFeatures.LIGHTNING),
			NanoFeatures.has(loaded113.features(), NanoFeatures.LAVA_SHELL)));
		final NanoState from114 = from113.withFeatures(NanoFeatures.ALL & ~NanoFeatures.LIGHTNING);
		final var saved114 = NanoState.CODEC.encodeStart(JsonOps.INSTANCE, from114).getOrThrow();
		final NanoState loaded114 = NanoState.CODEC.parse(JsonOps.INSTANCE, saved114).getOrThrow();
		log(String.format(Locale.ROOT, "switches: a 1.14 save with lightning off: lightning %b same %b (expect false true)",
			NanoFeatures.has(loaded114.features(), NanoFeatures.LIGHTNING), loaded114.features() == from114.features()));
	}

	// ------------------------------------------------------------------ upgrades

	private static void upgrades(final ClientGameTestContext context, final TestServerContext server) {
		stand(context, server, X + 0.5, GROUND, 0.5, 0.0F, 10.0F);
		server.runOnServer(s -> log(String.format(Locale.ROOT, "upgrades: none yet: [%s]; ceiling %.0f, refill %.1f a second (%.2f gliding), boost %.2f a second,"
			+ " %.2f a point of damage (expect 100, 20.0 (5.00), 2.50, 0.50)", levels(player(s)), EnergyRules.ceiling(player(s)),
			EnergyRules.refill(player(s), false) * 20.0F, EnergyRules.refill(player(s), true) * 20.0F, EnergyRules.thrustBoost(player(s)) * 20.0F,
			EnergyRules.perDamage(player(s)))));

		// 1. one diamond in hand, crouch + the suit key: Capacity I needs two at once
		server.runCommand("item replace entity @a weapon.mainhand with minecraft:diamond 1");
		context.waitTicks(5);
		ActionScreenshots.snap(context, "v114-1-feed-hint");
		crouchSuitKey(context);
		log("upgrades: one diamond: \"" + ActionScreenshots.overlayNow(context) + "\"");
		server.runOnServer(s -> log("upgrades: after one diamond: [" + levels(player(s)) + "], diamonds " + count(player(s), Items.DIAMOND)
			+ " (expect capacity 0, 1)"));

		// 2. two: Capacity I (125), and the advancement Feeding time
		server.runCommand("item replace entity @a weapon.mainhand with minecraft:diamond 2");
		context.waitTicks(5);
		crouchSuitKey(context);
		log("upgrades: two diamonds: \"" + ActionScreenshots.overlayNow(context) + "\"");
		server.runOnServer(s -> log(String.format(Locale.ROOT, "upgrades: fed two: [%s], diamonds %d, ceiling %.0f, most %.0f, energy %.0f, Feeding time %b"
			+ " (expect capacity 1, 0, 125, 125, 100 or a little more: standing, it refills, true)", levels(player(s)), count(player(s), Items.DIAMOND), EnergyRules.ceiling(player(s)),
			EnergyRules.max(player(s)), NanoAttachments.energy(player(s)), Advance.done(player(s), "fed"))));
		context.waitTicks(40); // (standing: it fills up to the new most)
		server.runOnServer(s -> log(String.format(Locale.ROOT, "upgrades: two seconds later: energy %.0f (expect 125)", NanoAttachments.energy(player(s)))));

		// 3. the Inside you page (crouch + the suit key, hands empty): a slot for each track
		server.runCommand("clear @a");
		server.runCommand("give @a minecraft:diamond 7");
		server.runCommand("give @a minecraft:gold_block 1");
		context.waitTicks(5);
		crouchSuitKey(context);
		context.runOnClient(client -> {
			if (client.gui.screen() instanceof nanotechbody.client.PowerWheel wheel) {
				// (1.18.0: it opens on what's inside you; the upgrades have a page of their own)
				log("upgrades: opened on " + wheel.tabName() + " (expect Inside you); the Upgrades page there " + wheel.showTab("Upgrades"));
				log("upgrades: the page: " + wheel.names());
				log("upgrades: Capacity I says: " + wheel.describe("Capacity I"));
				log("upgrades: Refill says: " + wheel.describe("Refill"));
				log("upgrades: Scan says: " + wheel.describe("Scan"));
				final List<String> here = wheel.names();
				log("upgrades: greyed: " + wheel.greyed().stream().filter(one -> here.stream().anyMatch(name -> one.startsWith(name + " ("))).toList());
			} else {
				log("upgrades: the page didn't open (wheel " + (client.gui.screen() == null ? "none" : client.gui.screen().getClass().getSimpleName()) + ")");
			}
		});
		ActionScreenshots.pointAt(context, "Capacity I");
		context.waitTicks(3);
		ActionScreenshots.snap(context, "v114-2-page");
		// picking Capacity I feeds it four from the inventory (1.18.0: and the page stays open, for the next one)
		context.runOnClient(client -> {
			if (client.gui.screen() instanceof nanotechbody.client.PowerWheel wheel) {
				log("upgrades: picked Capacity I: " + wheel.click("Capacity I"));
			}
		});
		context.waitTicks(8);
		context.runOnClient(client -> log("upgrades: after the pick, the page still open: " + (client.gui.screen() instanceof nanotechbody.client.PowerWheel wheel
			? wheel.tabName() + " " + wheel.names() : "no") + " (expect Upgrades [Capacity II, Refill, Scan, Thrust, Toughness])"));
		server.runOnServer(s -> log(String.format(Locale.ROOT, "upgrades: picked on the page: [%s], diamonds %d, ceiling %.0f (expect capacity 2, 3, 150)",
			levels(player(s)), count(player(s), Items.DIAMOND), EnergyRules.ceiling(player(s)))));
		// Capacity II now needs 8, there are 3: greyed, and picking it anyway feeds nothing
		context.runOnClient(client -> client.gui.setScreen(null));
		context.waitTicks(3);
		crouchSuitKey(context);
		context.runOnClient(client -> {
			if (client.gui.screen() instanceof nanotechbody.client.PowerWheel wheel) {
				log("upgrades: now Capacity II says: " + wheel.describe("Capacity II"));
				wheel.click("Capacity II");
			} else {
				log("upgrades: the page didn't open again");
			}
		});
		context.waitTicks(8);
		server.runOnServer(s -> log("upgrades: picked Capacity II with three: [" + levels(player(s)) + "], diamonds " + count(player(s), Items.DIAMOND)
			+ " (expect capacity 2, 3)"));
		// straight from the server, the same way (the message when there aren't enough)
		server.runOnServer(s -> nanotechbody.server.UpgradeServer.feedFromInventory(player(s), Upgrades.Track.CAPACITY));
		context.waitTicks(3);
		log("upgrades: Capacity III from the inventory with three: \"" + ActionScreenshots.overlayNow(context) + "\"");
		context.runOnClient(client -> client.gui.setScreen(null));
		context.waitTicks(3);
		crouchSuitKey(context);
		context.runOnClient(client -> {
			if (client.gui.screen() instanceof nanotechbody.client.PowerWheel wheel) {
				wheel.click("Refill");
			}
		});
		context.waitTicks(8);
		server.runOnServer(s -> log("upgrades: Refill I from the page (one gold block): [" + levels(player(s)) + "], gold blocks " + count(player(s), Items.GOLD_BLOCK)
			+ " (expect refill 1, 0)"));
		context.runOnClient(client -> client.gui.setScreen(null));
		context.waitTicks(5);

		// 4. as good as it gets
		server.runOnServer(s -> player(s).setAttached(NanoAttachments.UPGRADES, Upgrades.with(Upgrades.of(player(s)), Upgrades.Track.CAPACITY, Upgrades.MOST)));
		server.runCommand("clear @a");
		server.runCommand("item replace entity @a weapon.mainhand with minecraft:diamond 16");
		context.waitTicks(5);
		crouchSuitKey(context);
		log("upgrades: Capacity III, sixteen diamonds: \"" + ActionScreenshots.overlayNow(context) + "\"");
		server.runOnServer(s -> log("upgrades: diamonds " + count(player(s), Items.DIAMOND) + " (expect 16)"));
		server.runCommand("clear @a");

		// 5. everything at its best: what each does
		server.runOnServer(s -> {
			int packed = 0;
			for (Upgrades.Track track : Upgrades.Track.values()) {
				packed = Upgrades.with(packed, track, Upgrades.MOST);
			}
			player(s).setAttached(NanoAttachments.UPGRADES, packed);
			NanoAttachments.setEnergy(player(s), EnergyRules.max(player(s)));
		});
		context.waitTicks(10);
		server.runOnServer(s -> log(String.format(Locale.ROOT, "upgrades: all at III: [%s]; ceiling %.0f, refill %.1f a second (%.2f gliding), boost %.2f a second,"
			+ " %.2f a point of damage, energy %.0f (expect 175, 32.0 (8.00), 1.60, 0.25, 175)", levels(player(s)), EnergyRules.ceiling(player(s)),
			EnergyRules.refill(player(s), false) * 20.0F, EnergyRules.refill(player(s), true) * 20.0F, EnergyRules.thrustBoost(player(s)) * 20.0F,
			EnergyRules.perDamage(player(s)), NanoAttachments.energy(player(s)))));
		context.runOnClient(client -> log(String.format(Locale.ROOT, "upgrades: the client sees: scan %d, ceiling %.0f (expect 3, 175)",
			Upgrades.level(client.player, Upgrades.Track.SCAN), EnergyRules.ceiling(client.player))));
		for (Upgrades.Track track : Upgrades.Track.values()) {
			server.runOnServer(s -> log("upgrades: " + nanotechbody.server.UpgradeServer.name(track).getString() + " III: "
				+ nanotechbody.server.UpgradeServer.effect(track, Upgrades.MOST).getString()));
		}
		// a scan reaches farther (the client works out the ranges)
		context.runOnClient(client -> {
			final boolean scanned = nanotechbody.client.look.ScanPulse.start(client);
			log("upgrades: scanned " + scanned + "; the pulse reaches " + nanotechbody.client.look.ScanPulse.reach() + " (expect true 36.0)");
		});
		context.waitTicks(20);
		ActionScreenshots.snap(context, "v114-3-capacity"); // (the energy bar, longer)
		// a soft landing from 21 blocks: 18 points of fall damage soaked at 0.25 each (0.5 without Toughness); the lowest the
		// energy goes (it refills fast after)
		server.runOnServer(s -> NanoAttachments.setEnergy(player(s), 100.0F));
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 0", X + 0.5, GROUND + 21, 0.5));
		// (the biggest drop from one tick to the next: the landing; it may have refilled a little first, as the teleport left you
		// standing for a tick or two)
		float before = 100.0F;
		float drop = 0.0F;
		for (int t = 0; t < 80; t++) {
			context.waitTick();
			final float now = server.computeOnServer(s -> NanoAttachments.energy(player(s)));
			drop = Math.max(drop, before - now);
			before = now;
		}
		final float landing = drop;
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			log(String.format(Locale.ROOT, "upgrades: a soft landing from 21 blocks with Toughness III: health %.1f, the landing took %.1f energy (expect 20.0, 4.5:"
				+ " 18 points at 0.25)", p.getHealth(), landing));
			p.setHealth(p.getMaxHealth());
		});
		context.waitTicks(30);

		// 6. where powers are free (creative, or costs off): no upgrades count, and feeding takes nothing
		server.runCommand("gamemode creative @a");
		context.waitTicks(5);
		server.runOnServer(s -> log(String.format(Locale.ROOT, "upgrades: in creative: capacity counts %d, ceiling %.0f (expect 0, 100); still stored [%s]",
			Upgrades.level(player(s), Upgrades.Track.CAPACITY), EnergyRules.ceiling(player(s)), levels(player(s)))));
		server.runOnServer(s -> player(s).setAttached(NanoAttachments.UPGRADES, Upgrades.with(Upgrades.of(player(s)), Upgrades.Track.TOUGHNESS, 0)));
		server.runCommand("item replace entity @a weapon.mainhand with minecraft:netherite_scrap 1");
		context.waitTicks(5);
		crouchSuitKey(context);
		server.runOnServer(s -> log("upgrades: fed netherite scrap in creative: toughness " + Upgrades.level(Upgrades.of(player(s)), Upgrades.Track.TOUGHNESS)
			+ ", scrap " + count(player(s), Items.NETHERITE_SCRAP) + " (expect 1, 1)"));
		server.runCommand("gamemode survival @a");
		server.runCommand("clear @a");
		server.runCommand("nanoworld costs off");
		context.waitTicks(5);
		server.runOnServer(s -> log(String.format(Locale.ROOT, "upgrades: costs off: ceiling %.0f (expect 100)", EnergyRules.ceiling(player(s)))));
		server.runCommand("nanoworld costs on");
		context.waitTicks(5);
		server.runOnServer(s -> log(String.format(Locale.ROOT, "upgrades: costs on again: ceiling %.0f (expect 175)", EnergyRules.ceiling(player(s)))));

		// 7. through a death
		server.runOnServer(s -> player(s).setAttached(NanoAttachments.UPGRADES, Upgrades.with(Upgrades.with(0, Upgrades.Track.CAPACITY, 2),
			Upgrades.Track.SCAN, 1)));
		server.runCommand("kill @a");
		context.waitTicks(20);
		context.runOnClient(client -> {
			if (client.player != null && client.player.isDeadOrDying()) {
				client.player.respawn();
			}
			client.gui.setScreen(null);
		});
		context.waitTicks(30);
		stand(context, server, X + 0.5, GROUND, 0.5, 0.0F, 10.0F);
		server.runOnServer(s -> log("upgrades: after dying: [" + levels(player(s)) + "], absorbed " + NanoAttachments.get(player(s)).absorbed()
			+ " (expect capacity 2 scan 1, true)"));

		// 8. taken out (the upgrades go with the item) and in again (they come back)
		server.runCommand("clear @a");
		action(context, NanoPayloads.Action.EXPEL_KEEP);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			ItemStack nanites = ItemStack.EMPTY;
			for (int slot = 0; slot < p.getInventory().getContainerSize(); slot++) {
				if (p.getInventory().getItem(slot).is(NanoItems.NANITES)) {
					nanites = p.getInventory().getItem(slot);
				}
			}
			log(String.format(Locale.ROOT, "upgrades: taken out: absorbed %b, on you [%s], on the item %s (expect false, capacity 0 scan 0, %d)",
				NanoAttachments.get(p).absorbed(), levels(p), nanites.get(NanoItems.UPGRADES), Upgrades.with(Upgrades.with(0, Upgrades.Track.CAPACITY, 2),
					Upgrades.Track.SCAN, 1)));
		});
		context.runOnClient(client -> {
			for (int slot = 0; slot < client.player.getInventory().getContainerSize(); slot++) {
				final ItemStack stack = client.player.getInventory().getItem(slot);
				if (stack.is(NanoItems.NANITES)) {
					for (Component line : stack.getTooltipLines(net.minecraft.world.item.Item.TooltipContext.of(client.level), client.player,
						net.minecraft.world.item.TooltipFlag.NORMAL)) {
						log("upgrades: tooltip: " + line.getString());
					}
					break;
				}
			}
		});
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			for (int slot = 0; slot < p.getInventory().getContainerSize(); slot++) {
				if (p.getInventory().getItem(slot).is(NanoItems.NANITES)) {
					final ItemStack nanites = p.getInventory().getItem(slot).copy();
					p.getInventory().setItem(slot, ItemStack.EMPTY);
					p.setItemInHand(InteractionHand.MAIN_HAND, nanites);
					p.getMainHandItem().use(p.level(), p, InteractionHand.MAIN_HAND);
					break;
				}
			}
		});
		context.waitTicks(10);
		server.runOnServer(s -> log("upgrades: taken in again: absorbed " + NanoAttachments.get(player(s)).absorbed() + ", [" + levels(player(s))
			+ "] (expect true, capacity 2 scan 1)"));
		server.runCommand("clear @a");
		server.runOnServer(s -> {
			player(s).removeAttached(NanoAttachments.UPGRADES);
			NanoAttachments.setEnergy(player(s), 100.0F);
		});
		context.waitTicks(5);
	}

	// ------------------------------------------------------------------ the sun

	private static void sun(final ClientGameTestContext context, final TestServerContext server) {
		server.runCommand("time set 6000");
		server.runCommand("weather clear");
		stand(context, server, X + 0.5, GROUND, 0.5, 0.0F, 10.0F);
		server.runOnServer(s -> log(String.format(Locale.ROOT, "sun: noon, out in the open: sunny %b, refill %.1f a second (%.2f gliding) (expect true 22.0 (6.00))",
			EnergyRules.sunny(player(s)), EnergyRules.refill(player(s), false) * 20.0F, EnergyRules.refill(player(s), true) * 20.0F)));
		// under a roof
		server.runCommand("setblock " + X + " " + (GROUND + 3) + " 0 minecraft:stone");
		context.waitTicks(3);
		server.runOnServer(s -> log(String.format(Locale.ROOT, "sun: under a roof: sunny %b, refill %.1f (expect false 20.0)", EnergyRules.sunny(player(s)),
			EnergyRules.refill(player(s), false) * 20.0F)));
		server.runCommand("setblock " + X + " " + (GROUND + 3) + " 0 minecraft:air");
		// rain
		server.runCommand("weather rain");
		server.runOnServer(s -> player(s).level().setRainLevel(1.0F));
		context.waitTicks(3);
		server.runOnServer(s -> log(String.format(Locale.ROOT, "sun: in the rain: sunny %b (expect false)", EnergyRules.sunny(player(s)))));
		server.runCommand("weather clear");
		server.runOnServer(s -> player(s).level().setRainLevel(0.0F));
		// night
		server.runCommand("time set 18000");
		context.waitTicks(3);
		server.runOnServer(s -> log(String.format(Locale.ROOT, "sun: at night: sunny %b (expect false)", EnergyRules.sunny(player(s)))));
		server.runCommand("time set 6000");
		// filling up for 2 s from 50: in the sun 22 a second, under a roof 20
		server.runOnServer(s -> NanoAttachments.setEnergy(player(s), 50.0F));
		context.waitTicks(40);
		server.runOnServer(s -> log(String.format(Locale.ROOT, "sun: 2 s standing in the sun from 50: %.1f (expect about 94)", NanoAttachments.energy(player(s)))));
		server.runCommand("setblock " + X + " " + (GROUND + 3) + " 0 minecraft:stone");
		server.runOnServer(s -> NanoAttachments.setEnergy(player(s), 50.0F));
		context.waitTicks(40);
		server.runOnServer(s -> log(String.format(Locale.ROOT, "sun: 2 s under a roof from 50: %.1f (expect about 90)", NanoAttachments.energy(player(s)))));
		server.runCommand("setblock " + X + " " + (GROUND + 3) + " 0 minecraft:air");
	}

	// ------------------------------------------------------------------ the lightning rod

	private static int bolts(final MinecraftServer s) {
		return s.overworld().getEntitiesOfClass(LightningBolt.class, new AABB(X - 40, GROUND - 8, -40, X + 40, GROUND + 40, 40)).size();
	}

	private static void lightning(final ClientGameTestContext context, final TestServerContext server) {
		stand(context, server, X + 0.5, GROUND, 0.5, 0.0F, 10.0F);
		// 1. a lightning rod in hand, crouch + the suit key: it goes in
		server.runCommand("item replace entity @a weapon.mainhand with minecraft:lightning_rod 1");
		context.waitTicks(5);
		crouchSuitKey(context);
		server.runOnServer(s -> log("lightning: took a rod in: inside " + !Inside.of(player(s)).get(InsideKind.LIGHTNING_ROD).isEmpty() + ", in hand "
			+ player(s).getMainHandItem().getCount() + ", has a rod " + LightningRodServer.hasRod(player(s)) + " (expect true 0 true)"));
		crouchSuitKey(context); // (hands empty: the page)
		context.runOnClient(client -> {
			if (client.gui.screen() instanceof nanotechbody.client.PowerWheel wheel) {
				log("lightning: the page: " + wheel.names());
				log("lightning: Draw lightning says: " + wheel.describe("Draw lightning"));
			}
		});
		ActionScreenshots.pointAt(context, "Draw lightning");
		context.waitTicks(3);
		ActionScreenshots.snap(context, "v114-4-page-lightning");
		context.runOnClient(client -> client.gui.setScreen(null));
		context.waitTicks(5);

		// 2. where the storm's lightning goes
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final ServerPlayer p = player(s);
			log("lightning: a bolt aimed 20 blocks off goes to " + LightningRodServer.redirect(level, new BlockPos(X + 20, GROUND, 0)).toShortString()
				+ " (expect you: " + p.blockPosition().toShortString() + ")");
			log("lightning: one 60 blocks off goes to " + LightningRodServer.redirect(level, new BlockPos(X + 60, GROUND, 0)).toShortString()
				+ " (expect where it was going)");
		});
		toggle(context, NanoFeatures.LIGHTNING, false);
		server.runOnServer(s -> log("lightning: switched off, a bolt 20 off goes to " + LightningRodServer.redirect(s.overworld(), new BlockPos(X + 20, GROUND, 0))
			.toShortString() + " (expect where it was going)"));
		toggle(context, NanoFeatures.LIGHTNING, true);
		server.runCommand("setblock " + X + " " + (GROUND + 3) + " 0 minecraft:stone");
		context.waitTicks(3);
		server.runOnServer(s -> log("lightning: under a roof, a bolt 20 off goes to " + LightningRodServer.redirect(s.overworld(), new BlockPos(X + 20, GROUND, 0))
			.toShortString() + " (expect where it was going)"));
		server.runCommand("setblock " + X + " " + (GROUND + 3) + " 0 minecraft:air");

		// 3. struck, with the rod: not hurt, not burning, overcharged
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			NanoAttachments.setEnergy(p, 60.0F);
			NanoAttachments.setCharge(p, 0);
			p.setHealth(p.getMaxHealth());
		});
		server.runCommand(String.format(Locale.ROOT, "summon minecraft:lightning_bolt %.1f %d %.1f", X + 0.5, GROUND, 0.5));
		context.waitTicks(6);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			log(String.format(Locale.ROOT, "lightning: struck with the rod: health %.1f, on fire %b, fire where you stand %b, energy %.1f, charge %d,"
				+ " overcharged %b, Struck %b (expect 20.0 false false 150.0 %d true true)", p.getHealth(), p.isOnFire(),
				p.level().getBlockState(p.blockPosition()).is(net.minecraft.tags.BlockTags.FIRE), NanoAttachments.energy(p), NanoAttachments.charge(p),
				NanoAttachments.overcharged(p), Advance.done(p, "struck"), KineticRules.MAX));
		});
		context.runOnClient(client -> {
			log("lightning: the client sees overcharged " + NanoAttachments.overcharged(client.player) + " (expect true)");
			client.gui.hud.getChat().clearMessages(false);
		});
		ActionScreenshots.snap(context, "v114-5-overcharged");
		// draining: 50 over the most in 30 seconds (about 5 in 3)
		context.waitTicks(60);
		server.runOnServer(s -> log(String.format(Locale.ROOT, "lightning: three seconds on: energy %.1f (expect about 145)", NanoAttachments.energy(player(s)))));
		server.runOnServer(s -> NanoAttachments.setEnergy(player(s), 100.6F));
		context.waitTicks(15);
		server.runOnServer(s -> log(String.format(Locale.ROOT, "lightning: drained to the most: overcharged %b, energy %.1f (expect false 100.0)",
			NanoAttachments.overcharged(player(s)), NanoAttachments.energy(player(s)))));

		// 4. the Struck challenge's electric lights
		context.runOnClient(client -> ClientPlayNetworking.send(new NanoPayloads.SuitColorPick(SuitColors.pack(0, SuitColors.ELECTRIC))));
		context.waitTicks(5);
		server.runOnServer(s -> log("lightning: electric lights asked for (Struck done): lights " + SuitColors.lights(SuitColors.of(player(s))) + " (expect "
			+ SuitColors.ELECTRIC + ")"));
		server.runOnServer(s -> NanoServer.setForm(player(s), NanoAttachments.get(player(s)).withSuited(true)));
		server.runCommand("fill " + (X - 8) + " " + GROUND + " -8 " + (X + 8) + " " + (GROUND + 4) + " 8 minecraft:air replace minecraft:fire");
		context.runOnClient(client -> {
			client.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
			ActionScreenshots.setHud(client, false);
		});
		context.waitTicks(40);
		ActionScreenshots.snap(context, "v114-6-electric");
		context.runOnClient(client -> {
			client.options.setCameraType(CameraType.FIRST_PERSON);
			ActionScreenshots.setHud(client, true);
		});
		server.runOnServer(s -> NanoServer.setForm(player(s), NanoAttachments.get(player(s)).withSuited(false)));
		context.runOnClient(client -> ClientPlayNetworking.send(new NanoPayloads.SuitColorPick(0)));
		context.waitTicks(5);

		// 5. the kinetic blast with Channeling: nothing in clear weather; overcharged, all 8 of its bolts
		server.runOnServer(s -> {
			final ItemEnchantments.Mutable all = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
			all.set(s.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.CHANNELING), 1);
			SuitEnchants.set(player(s), all.toImmutable());
		});
		for (boolean over : new boolean[] {false, true}) {
			server.runCommand("kill @e[type=lightning_bolt]");
			server.runCommand("kill @e[type=zombie]");
			// (something to blast: with nothing close enough, a blast keeps its charge)
			server.runCommand(String.format(Locale.ROOT, "summon minecraft:zombie %.1f %d %.1f", X + 0.5, GROUND, 4.5));
			server.runCommand(String.format(Locale.ROOT, "summon minecraft:zombie %.1f %d %.1f", X + 1.0, GROUND, 7.5));
			context.waitTicks(10);
			server.runOnServer(s -> {
				final ServerPlayer p = player(s);
				if (over) {
					p.setAttached(NanoAttachments.OVERCHARGED, true);
					NanoAttachments.setEnergy(p, EnergyRules.top(p));
				}
				NanoAttachments.setCharge(p, KineticRules.MAX);
				p.setHealth(p.getMaxHealth());
			});
			context.waitTicks(2);
			context.runOnClient(client -> ClientPlayNetworking.send(new NanoPayloads.Action(NanoPayloads.Action.KINETIC_KEY)));
			context.waitTicks(2); // (counted at once: each bolt only lasts a few ticks)
			server.runOnServer(s -> log(String.format(Locale.ROOT, "lightning: a blast with Channeling, clear weather, overcharged %b: %d bolts, health %.1f"
				+ " (expect %d, 20.0)", over, bolts(s), player(s).getHealth(), over ? KineticRules.MAX_BOLTS : 0)));
			if (over) {
				ActionScreenshots.snap(context, "v114-7-channeling");
			}
			context.waitTicks(30);
		}
		server.runOnServer(s -> {
			SuitEnchants.set(player(s), ItemEnchantments.EMPTY);
			player(s).removeAttached(NanoAttachments.OVERCHARGED);
			NanoAttachments.setEnergy(player(s), 100.0F);
		});
		server.runCommand("fill " + (X - 28) + " " + GROUND + " -28 " + (X + 28) + " " + (GROUND + 4) + " 28 minecraft:air replace minecraft:fire");
		server.runCommand("kill @e[type=zombie]");

		// 6. no rod: lightning is lightning
		server.runOnServer(s -> Inside.set(player(s), Inside.of(player(s)).with(InsideKind.LIGHTNING_ROD, ItemStack.EMPTY)));
		server.runOnServer(s -> player(s).setHealth(player(s).getMaxHealth()));
		server.runCommand(String.format(Locale.ROOT, "summon minecraft:lightning_bolt %.1f %d %.1f", X + 0.5, GROUND, 0.5));
		context.waitTicks(6);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			log(String.format(Locale.ROOT, "lightning: struck with no rod: health %.1f, on fire %b (as the game has it), overcharged %b (expect less than 20, -, false)",
				p.getHealth(), p.isOnFire(), NanoAttachments.overcharged(p)));
			p.clearFire();
			p.setHealth(p.getMaxHealth());
		});
		server.runCommand("fill " + (X - 28) + " " + GROUND + " -28 " + (X + 28) + " " + (GROUND + 4) + " 28 minecraft:air replace minecraft:fire");
		server.runCommand("kill @e[type=lightning_bolt]");
		context.waitTicks(5);
	}

	// ------------------------------------------------------------------ the camp

	private static String blocks(final ServerLevel level, final BlockPos from, final BlockPos to, final Block... kinds) {
		final StringBuilder text = new StringBuilder();
		for (Block kind : kinds) {
			int n = 0;
			for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
				if (level.getBlockState(pos).is(kind)) {
					n++;
				}
			}
			text.append(text.isEmpty() ? "" : ", ").append(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(kind).getPath()).append(' ').append(n);
		}
		return text.toString();
	}

	private static BlockPos find(final ServerLevel level, final BlockPos from, final BlockPos to, final Block kind) {
		for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
			if (level.getBlockState(pos).is(kind)) {
				return pos.immutable();
			}
		}
		return null;
	}

	private static String loot(final ServerLevel level, final BlockPos chest, final ServerPlayer opener) {
		if (chest == null || !(level.getBlockEntity(chest) instanceof RandomizableContainerBlockEntity box)) {
			return "no chest";
		}
		final String table = box.getLootTable() == null ? "none" : box.getLootTable().identifier().toString();
		box.unpackLootTable(opener);
		final List<String> items = new ArrayList<>();
		for (int slot = 0; slot < ((Container) box).getContainerSize(); slot++) {
			final ItemStack stack = ((Container) box).getItem(slot);
			if (!stack.isEmpty()) {
				items.add(stack.getCount() + " " + stack.getHoverName().getString());
			}
		}
		return table + ": " + items;
	}

	private static void camp(final ClientGameTestContext context, final TestServerContext server) {
		// the structure and where it goes are registered
		server.runOnServer(s -> {
			final var structures = s.registryAccess().lookupOrThrow(Registries.STRUCTURE);
			final var sets = s.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET);
			final Identifier id = Identifier.fromNamespaceAndPath("nanotechbody", "nanite_camp");
			log("camp: the structure " + structures.get(ResourceKey.create(Registries.STRUCTURE, id)).isPresent() + ", the bunker "
				+ structures.get(ResourceKey.create(Registries.STRUCTURE, Identifier.fromNamespaceAndPath("nanotechbody", "nanite_bunker"))).isPresent()
				+ ", their set " + sets.get(ResourceKey.create(Registries.STRUCTURE_SET, id)).map(set -> set.value().structures().size()).orElse(0)
				+ " (expect true true 2)");
		});
		// 1. placed the way the world places one (in a flat world, always the camp: no rock deep enough for the bunker)
		final int cx = X + 64; // (a chunk's corner: the camp sits 4 in from it)
		server.runCommand("fill " + (cx - 8) + " " + GROUND + " -8 " + (cx + 24) + " " + (GROUND + 12) + " 24 minecraft:air");
		server.runCommand("fill " + (cx - 8) + " " + (GROUND - 3) + " -8 " + (cx + 24) + " " + (GROUND - 1) + " 24 minecraft:grass_block");
		stand(context, server, cx + 8.5, GROUND, -6.5, 0.0F, 20.0F);
		server.runCommand("place structure nanotechbody:nanite_camp " + cx + " " + GROUND + " 0");
		context.waitTicks(10);
		final BlockPos from = new BlockPos(cx, GROUND - 3, 0);
		final BlockPos to = new BlockPos(cx + 15, GROUND + 8, 15);
		final BlockPos[] lectern = new BlockPos[1];
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			log("camp: blocks: " + blocks(level, from, to, Blocks.LECTERN, Blocks.CHEST, Blocks.CRAFTING_TABLE, Blocks.CAMPFIRE, Blocks.OAK_FENCE, Blocks.WATER,
				Blocks.GLASS, Blocks.CUT_COPPER.weathering().pick(net.minecraft.world.level.block.WeatheringCopper.WeatherState.WEATHERED))
				+ " (expect 1 lectern, 1 chest, 1 crafting table, 1 campfire, 4 fences, 1 water, glass, weathered cut copper)");
			lectern[0] = find(level, from, to, Blocks.LECTERN);
			final ItemStack book = lectern[0] != null && level.getBlockEntity(lectern[0]) instanceof LecternBlockEntity desk ? desk.getBook() : ItemStack.EMPTY;
			log("camp: the lectern's book: the notes " + FieldNotes.is(book) + ", pages " + (book.has(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT)
				? book.get(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT).pages().size() : 0) + " (expect true " + FieldNotes.PAGES + ")");
			log("camp: the cubes in the tank: " + level.getEntitiesOfClass(Display.BlockDisplay.class, new AABB(Vec3.atCenterOf(from), Vec3.atCenterOf(to)).inflate(2)).size()
				+ " (expect 3)");
			log("camp: the chest: " + loot(level, find(level, from, to, Blocks.CHEST), player(s)));
		});
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		stand(context, server, cx + 8.5, GROUND, -1.5, 15.0F, 15.0F);
		context.waitTicks(10);
		ActionScreenshots.snap(context, "v114-8-camp");

		// 2. the notes, on the lectern: reading them is Someone else's notes
		if (lectern[0] != null) {
			final BlockPos desk = lectern[0];
			server.runCommand("advancement revoke @a only nanotechbody:nanotech/someone_elses_notes");
			stand(context, server, desk.getX() + 0.5, GROUND, desk.getZ() - 1.5, 0.0F, 30.0F);
			server.runOnServer(s -> log("camp: before reading: Someone else's notes " + Advance.done(player(s), "someone_elses_notes") + " (expect false)"));
			context.runOnClient(client -> client.gameMode.useItemOn(client.player, InteractionHand.MAIN_HAND,
				new BlockHitResult(Vec3.atCenterOf(desk), Direction.UP, desk, false)));
			context.waitTicks(15);
			context.runOnClient(client -> log("camp: the screen: " + (client.gui.screen() == null ? "none" : client.gui.screen().getClass().getSimpleName())
				+ " (expect LecternScreen)"));
			server.runOnServer(s -> log("camp: after opening it: Someone else's notes " + Advance.done(player(s), "someone_elses_notes") + " (expect true)"));
			ActionScreenshots.snap(context, "v114-9-notes");
			context.runOnClient(client -> {
				if (client.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.BookViewScreen book) {
					book.setPage(3);
				}
			});
			context.waitTicks(5);
			ActionScreenshots.snap(context, "v114-10-notes-recipe");
			context.runOnClient(client -> {
				if (client.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.BookViewScreen book) {
					book.setPage(4);
				}
			});
			context.waitTicks(5);
			ActionScreenshots.snap(context, "v114-11-notes-last");
			context.runOnClient(client -> client.gui.setScreen(null));
			context.waitTicks(5);
		} else {
			log("camp: no lectern found");
		}
		// read in the hand (away from the lectern, looking up), a copy counts too
		stand(context, server, cx + 8.5, GROUND, -6.5, 180.0F, -70.0F);
		server.runCommand("advancement revoke @a only nanotechbody:nanotech/someone_elses_notes");
		server.runOnServer(s -> player(s).setItemInHand(InteractionHand.MAIN_HAND, FieldNotes.book()));
		context.waitTicks(5);
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(10);
		context.runOnClient(client -> log("camp: the notes in hand: screen " + (client.gui.screen() == null ? "none" : client.gui.screen().getClass().getSimpleName())
			+ " (expect BookViewScreen)"));
		server.runOnServer(s -> log("camp: read in the hand: Someone else's notes " + Advance.done(player(s), "someone_elses_notes") + " (expect true)"));
		context.runOnClient(client -> client.gui.setScreen(null));
		// an ordinary written book doesn't count
		server.runCommand("advancement revoke @a only nanotechbody:nanotech/someone_elses_notes");
		server.runOnServer(s -> {
			final ItemStack other = FieldNotes.book();
			other.remove(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
			player(s).setItemInHand(InteractionHand.MAIN_HAND, other);
		});
		context.waitTicks(5);
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(10);
		server.runOnServer(s -> log("camp: another book read: Someone else's notes " + Advance.done(player(s), "someone_elses_notes") + " (expect false)"));
		context.runOnClient(client -> client.gui.setScreen(null));
		server.runCommand("clear @a");

		// 3. the bunker (built straight here: a flat world has no rock to put it in)
		final int bx = X + 112;
		server.runCommand("fill " + (bx - 4) + " " + GROUND + " -4 " + (bx + 12) + " " + (GROUND + 12) + " 12 minecraft:air");
		server.runCommand("fill " + (bx - 4) + " " + (GROUND - 3) + " -4 " + (bx + 12) + " " + (GROUND - 1) + " 12 minecraft:grass_block");
		stand(context, server, bx + 4.5, GROUND + 1, 4.5, 0.0F, 10.0F); // (loads it)
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final NaniteCampPiece piece = new NaniteCampPiece(RandomSource.create(14), bx, GROUND, 0, true);
			piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(14),
				new BoundingBox(bx - 2, GROUND - 2, -2, bx + 10, GROUND + 8, 10), ChunkPos.containing(new BlockPos(bx, GROUND, 0)), new BlockPos(bx, GROUND, 0));
			final BlockPos bfrom = new BlockPos(bx, GROUND, 0);
			final BlockPos bto = new BlockPos(bx + 8, GROUND + 5, 8);
			log("bunker: blocks: " + blocks(level, bfrom, bto, Blocks.DEEPSLATE_BRICKS, Blocks.CRACKED_DEEPSLATE_BRICKS, Blocks.LECTERN, Blocks.CHEST,
				Blocks.CRAFTING_TABLE, Blocks.COBWEB, Blocks.LANTERN, Blocks.WATER) + " (expect bricks, cracked ones, 1 lectern, 1 chest, 1 crafting table,"
				+ " cobwebs, 1 lantern, 1 water)");
			final List<Zombie> zombies = level.getEntitiesOfClass(Zombie.class, new AABB(Vec3.atCenterOf(bfrom), Vec3.atCenterOf(bto)).inflate(2));
			log("bunker: zombies " + zombies.size() + ", nanite ones " + zombies.stream().filter(nanotechbody.mob.NaniteMobs::is).count() + ", staying "
				+ zombies.stream().filter(z -> z.isPersistenceRequired()).count() + " (expect 2 2 2)");
			log("bunker: the cubes in the tank: " + level.getEntitiesOfClass(Display.BlockDisplay.class, new AABB(Vec3.atCenterOf(bfrom), Vec3.atCenterOf(bto)).inflate(1))
				.size() + " (expect 3)");
			log("bunker: the chest: " + loot(level, find(level, bfrom, bto, Blocks.CHEST), player(s)));
			final BlockPos desk = find(level, bfrom, bto, Blocks.LECTERN);
			log("bunker: the notes on its lectern: " + (desk != null && level.getBlockEntity(desk) instanceof LecternBlockEntity d && FieldNotes.is(d.getBook()))
				+ " (expect true)");
			zombies.forEach(z -> z.setNoAi(true));
		});
		stand(context, server, bx + 1.5, GROUND + 1, 1.5, -45.0F, 12.0F); // (a corner, looking across the room)
		context.waitTicks(10);
		ActionScreenshots.snap(context, "v114-12-bunker");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("fill " + (bx - 4) + " " + GROUND + " -4 " + (bx + 12) + " " + (GROUND + 12) + " 12 minecraft:air");
		stand(context, server, X + 0.5, GROUND, 0.5, 0.0F, 10.0F);
	}
}
