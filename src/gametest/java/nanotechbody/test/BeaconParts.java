package nanotechbody.test;

import java.util.Locale;
import nanotechbody.base.BaseData;
import nanotechbody.base.BaseItems;
import nanotechbody.base.Bases;
import nanotechbody.base.Dome;
import nanotechbody.base.NaniteBeacons;
import nanotechbody.base.Rods;
import nanotechbody.beacon.BeaconPowers;
import nanotechbody.beacon.NanoBeacon;
import nanotechbody.beacon.NaniteBeaconBlock;
import nanotechbody.beacon.NaniteBeaconMenu;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.item.NanoItems;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;

/**
 * The Nanite Beacon (NANOTECH_ONLY=beacon), 1.19.5: Seed Nanites used on a beacon by hand (it becomes a Nanite Beacon
 * block and comes together: pictures along the way), its screen (a container: an ingot in the slot pays for a power;
 * one that needs a bigger pyramid refused), a custom effect from a potion on a full pyramid (harmful and instant ones
 * refused; a new one replaces it), the signal reaching you 2000 blocks away and in the Nether with nanites in you (and
 * not without them), a dome nearby rising by 25, breaking it (its item keeps its powers) and setting it down again,
 * and an old (1.10-1.19) Nanite Beacon turned into the block.
 */
final class BeaconParts {
	private BeaconParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -40800;

	private static void log(final String text) {
		System.out.println("[nanotech-test] beacon: " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static BaseData.Beacon at(final MinecraftServer server, final BlockPos pos) {
		return NaniteBeacons.at(server.overworld(), pos);
	}

	/** The beacon's screen as the player has it open (null if it isn't). */
	private static NaniteBeaconMenu menu(final ServerPlayer player) {
		return player.containerMenu instanceof NaniteBeaconMenu menu ? menu : null;
	}

	/** Puts the player at x y z looking at (fx, fy, fz). */
	private static void look(final TestServerContext server, final double x, final double y, final double z, final double fx, final double fy,
		final double fz) {
		server.runCommand(String.format(Locale.ROOT, "execute anchored eyes run tp @a %.2f %.2f %.2f facing %.2f %.2f %.2f", x, y, z, fx, fy, fz));
	}

	/** A picture from a free camera (spectator: no hand, no falling), then back in survival. */
	private static void view(final ClientGameTestContext context, final TestServerContext server, final String name, final double x, final double y,
		final double z, final double fx, final double fy, final double fz, final int wait) {
		server.runCommand("gamemode spectator @a");
		look(server, x, y, z, fx, fy, fz);
		context.waitTicks(wait);
		ActionScreenshots.snap(context, name);
		server.runCommand("gamemode survival @a");
	}

	private static ItemStack potion(final net.minecraft.core.Holder<net.minecraft.world.item.alchemy.Potion> potion) {
		return PotionContents.createItemStack(Items.POTION, potion);
	}

	static void beacon(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %d %.2f 0 0", X + 0.5, GROUND, 4.5));
		context.waitTicks(40);
		server.runCommand("fill " + (X - 30) + " " + GROUND + " -30 " + (X + 30) + " " + (GROUND + 30) + " 30 minecraft:air");
		server.runCommand("fill " + (X - 30) + " " + (GROUND - 5) + " -30 " + (X + 30) + " " + (GROUND - 1) + " 30 minecraft:grass_block");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("gamemode survival @a");
		server.runCommand("time set 18000");
		server.runCommand("weather clear");
		// a 1-level pyramid, its beacon on top
		server.runCommand("fill " + (X - 1) + " " + GROUND + " -1 " + (X + 1) + " " + GROUND + " 1 minecraft:iron_block");
		server.runCommand("setblock " + X + " " + (GROUND + 1) + " 0 minecraft:beacon");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			if (!NanoAttachments.get(p).absorbed()) {
				NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven());
			}
			p.getInventory().clearContent();
			p.removeAllEffects();
			p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(NanoItems.SEED_NANITES, 4));
		});
		context.waitTicks(80); // (the beacon sees its pyramid: its beam shows)
		final BlockPos pos = new BlockPos(X, GROUND + 1, 0);

		// 1. Seed Nanites on the beacon, by hand: it's a Nanite Beacon block, showing as the old beacon while the nanites spread
		look(server, X + 0.5, GROUND, 4.2, X + 0.5, GROUND + 1.5, 0.5);
		context.waitTicks(10);
		context.runOnClient(client -> log("aiming at " + (client.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit
			? client.level.getBlockState(hit.getBlockPos()).getBlock().getDescriptionId() + " at " + hit.getBlockPos().toShortString() : String.valueOf(client.hitResult))
			+ ", holding " + client.player.getMainHandItem()));
		ActionScreenshots.snap(context, "beacon-before");
		context.getInput().pressKey(options -> options.keyUse);
		final long start = context.computeOnClient(client -> client.level.getGameTime());
		context.waitTicks(2);
		look(server, X + 0.9, GROUND, 4.9, X + 0.5, GROUND + 2.4, 0.5);
		server.runOnServer(s -> log("Seed Nanites used on it: the block " + s.overworld().getBlockState(pos).getBlock().getDescriptionId()
			+ " (expect block.nanotechbody.nanite_beacon), saved " + (at(s, pos) != null) + " (expect true), seeds left "
			+ player(s).getMainHandItem().getCount() + " (expect 3)"));
		// pictures of it coming together (ticks after the click)
		final int[] moments = {6, 16, 30, 42, 54, 62, 67, 72, 90};
		for (int moment : moments) {
			final long now = context.computeOnClient(client -> client.level.getGameTime());
			if (start + moment > now) {
				context.waitTicks((int) (start + moment - now));
			}
			ActionScreenshots.snap(context, "beacon-form-" + moment);
		}
		server.runOnServer(s -> log("formed: stage " + s.overworld().getBlockState(pos).getValue(NaniteBeaconBlock.STAGE) + " (expect 0)"));
		context.waitTicks(100);
		ActionScreenshots.snap(context, "beacon-working-night");
		view(context, server, "beacon-working-wide", X + 5.5, GROUND + 2.0, 7.5, X + 0.5, GROUND + 4.0, 0.5, 20);

		// 2. its screen: Speed paid with an iron ingot in the slot; Strength (needs 3 levels) refused
		look(server, X + 0.5, GROUND, 3.2, X + 0.5, GROUND + 1.5, 0.5);
		context.waitTicks(5);
		server.runOnServer(s -> player(s).setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY));
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(8);
		context.runOnClient(client -> log("its screen: " + (client.gui.screen() == null ? "none" : client.gui.screen().getClass().getSimpleName())
			+ " (expect NaniteBeaconScreen)"));
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final NaniteBeaconMenu menu = menu(p);
			if (menu == null) {
				log("no menu open on the server");
				return;
			}
			menu.getSlot(NaniteBeaconMenu.PAY_SLOT).set(new ItemStack(Items.IRON_INGOT));
			final boolean speed = menu.clickMenuButton(p, 0);
			menu.getSlot(NaniteBeaconMenu.PAY_SLOT).set(new ItemStack(Items.IRON_INGOT));
			final boolean strength = menu.clickMenuButton(p, 4);
			log("paid for Speed " + speed + " (expect true), Strength " + strength + " (expect false: needs 3 levels); powers bits "
				+ at(s, pos).powers() + " (expect 1); the second ingot still in the slot " + menu.getSlot(NaniteBeaconMenu.PAY_SLOT).getItem().is(Items.IRON_INGOT)
				+ " (expect true)");
		});
		context.waitTicks(10);
		ActionScreenshots.snap(context, "beacon-screen-1-level");
		context.runOnClient(client -> client.player.closeContainer());
		context.waitTicks(5);
		server.runOnServer(s -> log("closing gave the ingot back: iron " + player(s).getInventory().countItem(Items.IRON_INGOT) + " (expect 1)"));

		// 3. a full pyramid: a custom effect from a potion (a harmful one and an instant one refused), Regeneration paid
		for (int layer = 1; layer <= 4; layer++) {
			server.runCommand("fill " + (X - layer) + " " + (GROUND + 1 - layer) + " " + (-layer) + " " + (X + layer) + " " + (GROUND + 1 - layer) + " "
				+ layer + " minecraft:iron_block");
		}
		context.waitTicks(100);
		look(server, X + 0.5, GROUND, 3.2, X + 0.5, GROUND + 1.5, 0.5);
		context.waitTicks(5);
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(8);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final NaniteBeaconMenu menu = menu(p);
			if (menu == null) {
				log("no menu open the second time");
				return;
			}
			log("pyramid now " + menu.levels() + " (expect 4)");
			menu.getSlot(NaniteBeaconMenu.PAY_SLOT).set(new ItemStack(Items.IRON_INGOT));
			menu.getSlot(NaniteBeaconMenu.POTION_SLOT).set(potion(Potions.POISON));
			final boolean poison = menu.clickMenuButton(p, NaniteBeaconMenu.BUTTON_CUSTOM);
			menu.getSlot(NaniteBeaconMenu.POTION_SLOT).set(potion(Potions.HEALING));
			final boolean healing = menu.clickMenuButton(p, NaniteBeaconMenu.BUTTON_CUSTOM);
			menu.getSlot(NaniteBeaconMenu.POTION_SLOT).set(potion(Potions.NIGHT_VISION));
			final boolean night = menu.clickMenuButton(p, NaniteBeaconMenu.BUTTON_CUSTOM);
			log("custom effect: poison " + poison + ", healing " + healing + " (expect both false), night vision " + night + " (expect true); now "
				+ at(s, pos).custom().size() + " effect (expect 1), the potion slot holds a glass bottle "
				+ menu.getSlot(NaniteBeaconMenu.POTION_SLOT).getItem().is(Items.GLASS_BOTTLE) + " (expect true), the ingot spent "
				+ menu.getSlot(NaniteBeaconMenu.PAY_SLOT).getItem().isEmpty() + " (expect true)");
			menu.getSlot(NaniteBeaconMenu.PAY_SLOT).set(new ItemStack(Items.GOLD_INGOT));
			final boolean regen = menu.clickMenuButton(p, 5);
			menu.getSlot(NaniteBeaconMenu.PAY_SLOT).set(new ItemStack(Items.EMERALD));
			menu.getSlot(NaniteBeaconMenu.POTION_SLOT).set(PotionContents.createItemStack(Items.SPLASH_POTION, Potions.STRONG_LEAPING));
			menu.clickMenuButton(p, NaniteBeaconMenu.BUTTON_CUSTOM);
			log("Regeneration paid " + regen + " (expect true); a new custom effect replaced the old: " + at(s, pos).custom().get(0).effect().value().getDescriptionId()
				+ " level " + (at(s, pos).custom().get(0).amplifier() + 1) + " (expect effect.minecraft.jump_boost level 2), the splash potion's gone "
				+ menu.getSlot(NaniteBeaconMenu.POTION_SLOT).getItem().isEmpty() + " (expect true)");
			// (its last custom effect: Fire Resistance, so the pictures aren't brightened by Night Vision)
			menu.getSlot(NaniteBeaconMenu.POTION_SLOT).set(potion(Potions.FIRE_RESISTANCE));
			menu.getSlot(NaniteBeaconMenu.PAY_SLOT).set(new ItemStack(Items.DIAMOND));
		});
		context.waitTicks(10);
		ActionScreenshots.snap(context, "beacon-screen-full");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final NaniteBeaconMenu menu = menu(p);
			if (menu != null) {
				menu.clickMenuButton(p, NaniteBeaconMenu.BUTTON_CUSTOM);
			}
		});
		context.runOnClient(client -> client.player.closeContainer());
		context.waitTicks(100);
		view(context, server, "beacon-full-pyramid-night", X + 7.5, GROUND + 2.5, 10.5, X + 0.5, GROUND + 4.5, 0.5, 10);
		view(context, server, "beacon-full-pyramid-up", X + 2.5, GROUND + 1.0, 3.5, X + 0.5, GROUND + 14.0, 0.5, 10);
		server.runOnServer(s -> log("near it: Speed " + player(s).hasEffect(MobEffects.SPEED) + ", Regeneration " + player(s).hasEffect(MobEffects.REGENERATION)
			+ ", Fire Resistance " + player(s).hasEffect(MobEffects.FIRE_RESISTANCE) + " (expect all true)"));

		// 4. the signal: 2000 blocks away, and in the Nether, with nanites in you; without them, nothing new (in creative, so a
		// long fall or a wall of netherrack where it lands can't end the test: the signal reaches you in any game mode)
		server.runOnServer(s -> player(s).removeAllEffects());
		server.runCommand("gamemode creative @a");
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %d %.2f 0 0", X + 2000.5, GROUND, 0.5));
		context.waitTicks(90);
		server.runOnServer(s -> log("2000 blocks away, nanites in: Speed " + player(s).hasEffect(MobEffects.SPEED) + ", Fire Resistance "
			+ player(s).hasEffect(MobEffects.FIRE_RESISTANCE) + " (expect both true)"));
		context.runOnClient(client -> log("  the signal icon showing " + nanotechbody.client.beacon.SignalHud.showing() + " (expect true)"));
		server.runCommand("execute in minecraft:the_nether run tp @a 0.5 120 0.5");
		server.runOnServer(s -> player(s).removeAllEffects());
		context.waitTicks(100);
		server.runOnServer(s -> log("in the Nether: Speed " + player(s).hasEffect(MobEffects.SPEED) + " (expect true)"));
		server.runCommand(String.format(Locale.ROOT, "execute in minecraft:overworld run tp @a %.2f %d %.2f 0 0", X + 2000.5, GROUND, 0.5));
		context.waitTicks(20);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			p.removeAllEffects();
			NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(false));
		});
		context.waitTicks(90);
		server.runOnServer(s -> log("2000 blocks away, nanites out: Speed " + player(s).hasEffect(MobEffects.SPEED) + " (expect false)"));
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true));
		});
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %d %.2f 0 0", X + 0.5, GROUND, 8.5));
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> log("back near it: alive " + player(s).isAlive() + " (expect true)"));

		// 5. a dome next to it is 25 higher, and the beam meets its roof (pictures, by night)
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %d %.2f 0 0", X + 0.5, GROUND, 8.5));
		context.waitTicks(30);
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final ServerPlayer p = player(s);
			ItemStack item = new ItemStack(BaseItems.ITEM);
			final int[][] spots = {{-20, -20}, {20, -20}, {20, 20}, {-20, 20}};
			for (int[] spot : spots) {
				final BlockPos rod = new BlockPos(X + spot[0], GROUND, spot[1]);
				level.setBlockAndUpdate(rod, BaseItems.ROD.defaultBlockState());
				final java.util.UUID id = Rods.placed(level, p, rod, item);
				item = item.copy();
				item.set(BaseItems.ROD_SET, id);
			}
			final Dome dome = Bases.get(level).domes().stream().filter(d -> d.box.contains(X, GROUND + 2, 0)).findFirst().orElse(null);
			log(dome == null ? "no dome" : String.format(Locale.ROOT, "a dome around it: %d Nanite Beacon near, top at %.0f (expect %d)", dome.beacons, dome.top,
				GROUND + 101 + 25));
		});
		context.waitTicks(100);
		final double roof = server.computeOnServer(s -> Bases.get(s.overworld()).domes().stream().filter(d -> d.box.contains(X, GROUND + 2, 0))
			.findFirst().map(d -> d.roofY(X + 0.5, 0.5)).orElse((double) GROUND + 100.0));
		view(context, server, "beacon-dome-night-a", X + 8.5, GROUND + 3.0, 12.5, X + 0.5, GROUND + 16.0, 0.5, 30);
		view(context, server, "beacon-dome-night-roof", X + 9.5, roof - 34.0, 9.5, X + 0.5, roof, 0.5, 20);
		// (a moment after a signal: the pulse spreading over the roof)
		final long pulseAt = context.computeOnClient(client -> client.level.getGameTime());
		context.waitTicks((int) (80 - pulseAt % 80 + 12));
		ActionScreenshots.snap(context, "beacon-dome-night-roof-pulse");
		view(context, server, "beacon-dome-outside", X + 40.5, GROUND + 8.0, 38.5, X + 0.5, GROUND + 40.0, 0.5, 40);
		server.runCommand("time set 6000");
		view(context, server, "beacon-dome-day", X + 8.5, GROUND + 3.0, 12.5, X + 0.5, GROUND + 16.0, 0.5, 40);
		view(context, server, "beacon-dome-day-roof", X + 9.5, roof - 34.0, 9.5, X + 0.5, roof, 0.5, 20);
		server.runCommand("fill " + (X - 21) + " " + GROUND + " -21 " + (X + 21) + " " + (GROUND + 2) + " 21 minecraft:air replace nanotechbody:nanite_rod");

		// 6. broken: its item keeps its powers; set down again, it clicks together and keeps them
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final ServerPlayer p = player(s);
			p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
			p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
			p.gameMode.destroyBlock(pos);
		});
		context.waitTicks(10);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			ItemStack dropped = ItemStack.EMPTY;
			for (net.minecraft.world.entity.item.ItemEntity item : s.overworld().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
				new net.minecraft.world.phys.AABB(pos).inflate(6.0))) {
				if (item.getItem().is(NanoBeacon.ITEM)) {
					dropped = item.getItem();
				}
			}
			if (dropped.isEmpty()) {
				for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
					if (p.getInventory().getItem(i).is(NanoBeacon.ITEM)) {
						dropped = p.getInventory().getItem(i);
					}
				}
			}
			final BeaconPowers kept = dropped.getOrDefault(NanoBeacon.POWERS, BeaconPowers.NONE);
			log("broken: dropped a Nanite Beacon " + !dropped.isEmpty() + " (expect true), keeping powers bits " + kept.powers() + " (expect 33), custom "
				+ kept.custom().size() + " (expect 1); forgotten where it stood " + (at(s, pos) == null) + " (expect true)");
		});
		server.runCommand("kill @e[type=item]");
		final BlockPos again = new BlockPos(X + 6, GROUND, 0);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final ItemStack item = new ItemStack(NanoBeacon.ITEM);
			item.set(NanoBeacon.POWERS, new BeaconPowers(0b100001, java.util.List.of(new BeaconPowers.Custom(MobEffects.NIGHT_VISION, 0))));
			p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, item);
		});
		look(server, X + 8.5, GROUND, 0.5, X + 7.5, GROUND - 0.1, 0.5);
		context.waitTicks(10);
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(6);
		ActionScreenshots.snap(context, "beacon-placed-6");
		context.waitTicks(30);
		server.runOnServer(s -> {
			final BlockPos placed = new BlockPos(X + 7, GROUND, 0);
			final BaseData.Beacon b = at(s, placed);
			final net.minecraft.world.level.block.state.BlockState state = s.overworld().getBlockState(placed);
			log("set down again: saved " + (b != null) + " (expect true), powers bits " + (b == null ? -1 : b.powers()) + " (expect 33), stage "
				+ (state.hasProperty(NaniteBeaconBlock.STAGE) ? state.getValue(NaniteBeaconBlock.STAGE) : "(not a Nanite Beacon: " + state + ")")
				+ " (expect 0)");
		});

		// 7. an old Nanite Beacon (a beacon block with its data, from 1.10-1.19): the block becomes a Nanite Beacon, keeping it
		final BlockPos old = new BlockPos(X - 6, GROUND, 0);
		server.runCommand("setblock " + old.getX() + " " + old.getY() + " " + old.getZ() + " minecraft:beacon");
		server.runOnServer(s -> NaniteBeacons.oldForTest(s.overworld(), old, player(s), 0b11));
		context.waitTicks(90);
		server.runOnServer(s -> {
			final BaseData.Beacon b = at(s, old);
			log("an old one: the block now " + s.overworld().getBlockState(old).getBlock().getDescriptionId()
				+ " (expect block.nanotechbody.nanite_beacon), powers bits " + (b == null ? -1 : b.powers()) + " (expect 3), for "
				+ (b == null ? -1 : b.audience()) + " (expect 1: away from a dome, it was everyone's)");
		});
		server.runCommand("kill @e[type=item]");
		context.runOnClient(client -> client.gui.setScreen(null));
		server.runOnServer(s -> player(s).removeAllEffects());
		context.waitTicks(2);
	}
}
