package nanotechbody.test;

import com.mojang.serialization.JsonOps;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import nanotechbody.block.NaniteCocoonBlockEntity;
import nanotechbody.block.NanoBlocks;
import nanotechbody.client.NanoInput;
import nanotechbody.form.EnergyRules;
import nanotechbody.form.Inside;
import nanotechbody.form.InsideKind;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.form.NanoForm;
import nanotechbody.form.NanoState;
import nanotechbody.net.NanoPayloads;
import nanotechbody.server.CocoonServer;
import nanotechbody.server.HomeServer;
import nanotechbody.server.LavaShellServer;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;

/**
 * 1.13.0, hard times (NANOTECH_ONLY=v113): the switches older saves come up with; the lava shell (up at the lava's first
 * touch, pushing you out, the wait, switched off, too little energy, cracking, the 2 s limit, and how it looks from
 * outside); and the nanite cocoon (dying with things and what's inside you, the energy it holds, its beam, the scan and
 * home, someone else's, opening yours, in lava, out of the world, a third death, taken away, and switched off).
 */
final class V113Parts {
	private V113Parts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -44400;

	private static void log(final String text) {
		System.out.println("[nanotech-test] v113: " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static ItemStack named(final net.minecraft.world.item.Item item, final String name) {
		final ItemStack stack = new ItemStack(item);
		stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
		return stack;
	}

	/** Standing somewhere for a moment (on the ground: the shell and the cocoon both note where you last stood). */
	private static void stand(final ClientGameTestContext context, final TestServerContext server, final double x, final double y, final double z,
		final float yaw, final float pitch) {
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f %.1f %.1f", x, y, z, yaw, pitch));
		context.waitTicks(10);
	}

	/** Out of the lava, the fire out, healed, the shell's wait forgotten. */
	private static void out(final ClientGameTestContext context, final TestServerContext server, final double x) {
		stand(context, server, x, GROUND, 0.5, -90.0F, 20.0F);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			p.clearFire();
			p.setHealth(p.getMaxHealth());
			NanoAttachments.setEnergy(p, 100.0F);
			LavaShellServer.forgetWait(p);
		});
		context.waitTicks(5);
	}

	private static void toggle(final ClientGameTestContext context, final long feature, final boolean on) {
		context.runOnClient(client -> ClientPlayNetworking.send(new NanoPayloads.Toggle(feature, on)));
		context.waitTicks(5);
	}

	/** After dying: the respawn button, and back on your feet. */
	private static void respawn(final ClientGameTestContext context) {
		context.waitTicks(20);
		context.runOnClient(client -> {
			if (client.player != null && client.player.isDeadOrDying()) {
				client.player.respawn();
			}
			client.gui.setScreen(null);
		});
		context.waitTicks(30);
	}

	private static List<GlobalPos> cocoons(final MinecraftServer s) {
		return CocoonServer.of(s, player(s).getUUID());
	}

	private static String where(final List<GlobalPos> cocoons) {
		return cocoons.stream().map(c -> c.pos().toShortString()).toList().toString();
	}

	private static int lying(final MinecraftServer s, final double x, final double z) {
		return s.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(x - 8, GROUND - 4, z - 8, x + 8, GROUND + 8, z + 8)).size();
	}

	static void v113(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand("nanoworld cocoon on");
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 0", X + 0.5, GROUND, 0.5));
		context.waitTicks(40);
		server.runCommand("fill " + (X - 28) + " " + GROUND + " -28 " + (X + 28) + " " + (GROUND + 8) + " 28 minecraft:air");
		server.runCommand("fill " + (X - 28) + " " + (GROUND - 3) + " -28 " + (X + 28) + " " + (GROUND - 1) + " 28 minecraft:grass_block");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("clear @a");
		server.runCommand("gamemode survival @a");
		server.runCommand("nanoworld costs on");
		server.runCommand("time set 6000");
		server.runCommand("effect clear @a");
		server.runCommand("effect give @a minecraft:saturation 900 1 true");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven().withFeatures(NanoFeatures.ALL));
			NanoAttachments.setEnergy(p, 100.0F);
			p.setHealth(p.getMaxHealth());
			Inside.set(p, Inside.of(p).emptied());
		});
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, true);
			client.options.setCameraType(CameraType.FIRST_PERSON);
		});
		context.waitTicks(10);

		switches();
		shell(context, server);
		cocoon(context, server);
		guardian(context, server);

		// back to how it was
		server.runCommand("nanoworld cocoon off");
		server.runCommand("kill @e[type=item]");
		server.runCommand("clear @a");
		server.runOnServer(s -> Inside.set(player(s), Inside.of(player(s)).emptied()));
		server.runCommand("effect give @a minecraft:resistance 900 4 true");
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		log("done");
	}

	/** Saves from 1.12.0 and before come up with the lava shell and the cocoon on; a 1.13 save keeps them as they were. */
	private static void switches() {
		log(String.format(Locale.ROOT, "switches: lava shell in all %b, cocoon in all %b (expect true true)",
			(NanoFeatures.ALL & NanoFeatures.LAVA_SHELL) != 0, (NanoFeatures.ALL & NanoFeatures.COCOON) != 0));
		// a 1.12.0 save: the switches it knew (not these two), with water off and junk on
		final long known112 = NanoFeatures.KNOWN & ~NanoFeatures.LAVA_SHELL & ~NanoFeatures.COCOON;
		final NanoState from112 = NanoState.DEFAULT.withAbsorbed(true).withFeatures((NanoFeatures.ALL | NanoFeatures.JUNK) & ~NanoFeatures.WATER & known112);
		final var saved112 = NanoState.CODEC.encodeStart(JsonOps.INSTANCE, from112).getOrThrow();
		saved112.getAsJsonObject().addProperty("features_seen", known112);
		final NanoState loaded112 = NanoState.CODEC.parse(JsonOps.INSTANCE, saved112).getOrThrow();
		log(String.format(Locale.ROOT, "switches: a 1.12 save: water %b junk %b lava shell %b cocoon %b (expect false true true true)",
			NanoFeatures.has(loaded112.features(), NanoFeatures.WATER), NanoFeatures.has(loaded112.features(), NanoFeatures.JUNK),
			NanoFeatures.has(loaded112.features(), NanoFeatures.LAVA_SHELL), NanoFeatures.has(loaded112.features(), NanoFeatures.COCOON)));
		// a 1.13.0 save with the lava shell switched off: it stays off
		final NanoState from113 = from112.withFeatures(NanoFeatures.ALL & ~NanoFeatures.LAVA_SHELL);
		final var saved113 = NanoState.CODEC.encodeStart(JsonOps.INSTANCE, from113).getOrThrow();
		final NanoState loaded113 = NanoState.CODEC.parse(JsonOps.INSTANCE, saved113).getOrThrow();
		log(String.format(Locale.ROOT, "switches: a 1.13 save with the lava shell off: lava shell %b cocoon %b same %b (expect false true true) [seen %s]",
			NanoFeatures.has(loaded113.features(), NanoFeatures.LAVA_SHELL), NanoFeatures.has(loaded113.features(), NanoFeatures.COCOON),
			loaded113.features() == from113.features(), saved113.getAsJsonObject().get("features_seen")));
		// a 1.11 save (no high half at all), water off
		final var saved111 = NanoState.CODEC.encodeStart(JsonOps.INSTANCE, from112).getOrThrow();
		saved111.getAsJsonObject().remove("features2");
		saved111.getAsJsonObject().remove("features_seen");
		saved111.getAsJsonObject().addProperty("features", (int) (NanoFeatures.ALL & 0xFFFFFFFFL & ~NanoFeatures.WATER));
		final NanoState loaded111 = NanoState.CODEC.parse(JsonOps.INSTANCE, saved111).getOrThrow();
		log(String.format(Locale.ROOT, "switches: a 1.11 save: water %b lava shell %b cocoon %b pull %b junk %b (expect false true true true false)",
			NanoFeatures.has(loaded111.features(), NanoFeatures.WATER), NanoFeatures.has(loaded111.features(), NanoFeatures.LAVA_SHELL),
			NanoFeatures.has(loaded111.features(), NanoFeatures.COCOON), NanoFeatures.has(loaded111.features(), NanoFeatures.PULL),
			NanoFeatures.has(loaded111.features(), NanoFeatures.JUNK)));
	}

	/** Into a lava pool, over and over: when the shell comes up, and when it doesn't. */
	private static void shell(final ClientGameTestContext context, final TestServerContext server) {
		// a pool two deep beside the grass (from X+2 on), and you at its edge
		server.runCommand("fill " + (X + 2) + " " + (GROUND - 2) + " -2 " + (X + 5) + " " + (GROUND - 1) + " 2 minecraft:lava");
		out(context, server, X + 0.5);
		final String in = String.format(Locale.ROOT, "tp @a %.2f %d %.2f -90 20", X + 3.5, GROUND - 2, 0.5);

		// 1. in: the shell's up at once, nothing burns, and you're out on the grass
		server.runCommand(in);
		context.waitTicks(2);
		server.runOnServer(s -> log(String.format(Locale.ROOT, "shell: in the lava: up %b (expect true), health %.1f (expect 20.0)",
			LavaShellServer.up(player(s)), player(s).getHealth())));
		context.runOnClient(client -> log("shell: drawn " + nanotechbody.client.look.LavaShellLook.up(client.player.getId()) + " (expect true); note: "
			+ nanotechbody.client.look.Notices.describe(client)));
		ActionScreenshots.snap(context, "v113-1-shell");
		context.waitTicks(40);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			log(String.format(Locale.ROOT, "shell: 2 s later: in lava %b, on fire %b, up %b (expect false false false), health %.1f (expect 20.0),"
				+ " energy %.1f (expect 100: filled again on the grass), out at x %.2f (expect under %d: on the grass)", p.isInLava(), p.isOnFire(), LavaShellServer.up(p),
				p.getHealth(), NanoAttachments.energy(p), p.getX() - X, 2));
		});
		ActionScreenshots.snap(context, "v113-2-shell-out");

		// 2. straight back in: it's still waiting, so the lava burns
		server.runCommand(in);
		context.waitTicks(25);
		server.runOnServer(s -> log(String.format(Locale.ROOT, "shell: straight back in: up %b (expect false), health %.1f (expect under 20)",
			LavaShellServer.up(player(s)), player(s).getHealth())));
		out(context, server, X + 0.5);

		// 3. switched off: it burns
		toggle(context, NanoFeatures.LAVA_SHELL, false);
		server.runCommand(in);
		context.waitTicks(25);
		server.runOnServer(s -> log(String.format(Locale.ROOT, "shell: switched off: up %b (expect false), health %.1f (expect under 20)",
			LavaShellServer.up(player(s)), player(s).getHealth())));
		out(context, server, X + 0.5);
		toggle(context, NanoFeatures.LAVA_SHELL, true);

		// 4. too little energy (10, under 15): it burns
		server.runOnServer(s -> NanoAttachments.setEnergy(player(s), 10.0F));
		server.runCommand(in);
		context.waitTicks(25);
		server.runOnServer(s -> log(String.format(Locale.ROOT, "shell: with 10 energy: up %b (expect false), health %.1f (expect under 20)",
			LavaShellServer.up(player(s)), player(s).getHealth())));
		out(context, server, X + 0.5);

		// 5. its energy runs out while it's up: it cracks
		server.runCommand(in);
		context.waitTicks(2);
		server.runOnServer(s -> {
			log("shell: up again " + LavaShellServer.up(player(s)) + " (expect true)");
			NanoAttachments.setEnergy(player(s), 0.2F);
		});
		context.waitTicks(2);
		server.runOnServer(s -> log("shell: out of energy: up " + LavaShellServer.up(player(s)) + " (expect false: cracked)"));
		ActionScreenshots.snap(context, "v113-3-shell-cracked");
		out(context, server, X + 0.5);

		// 6. deep, under a glass lid: no way out, so it lasts its 2 seconds and no longer
		server.runCommand("fill " + (X + 10) + " " + GROUND + " -2 " + (X + 14) + " " + (GROUND + 6) + " 2 minecraft:glass");
		server.runCommand("fill " + (X + 11) + " " + GROUND + " -1 " + (X + 13) + " " + (GROUND + 4) + " 1 minecraft:lava");
		out(context, server, X + 8.5);
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %d %.2f -90 0", X + 12.5, GROUND + 1, 0.5));
		context.waitTicks(3);
		server.runOnServer(s -> log("shell: in the lidded tank: up " + LavaShellServer.up(player(s)) + " (expect true)"));
		context.waitTicks(45);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			log(String.format(Locale.ROOT, "shell: 2.4 s in the tank: up %b (expect false), in lava %b (expect true), energy %.1f (expect about 70)",
				LavaShellServer.up(p), p.isInLava(), NanoAttachments.energy(p)));
		});
		out(context, server, X + 0.5);
		server.runCommand("fill " + (X + 10) + " " + GROUND + " -2 " + (X + 14) + " " + (GROUND + 6) + " 2 minecraft:air");

		// 7. how it looks from outside (third person)
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		context.waitTicks(3);
		server.runCommand(in);
		context.waitTicks(2);
		ActionScreenshots.snap(context, "v113-4-shell-outside");
		context.waitTicks(40);
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		out(context, server, X + 0.5);
		server.runCommand("fill " + (X + 2) + " " + (GROUND - 2) + " -2 " + (X + 5) + " " + (GROUND - 1) + " 2 minecraft:grass_block");
	}

	/**
	 * A nanite guardian's beam pulls you in while it charges (its ability from 1.7.0, which never reached a player's own
	 * game until 1.13.0): you, floating still in the water, end up nearer to it.
	 */
	private static void guardian(final ClientGameTestContext context, final TestServerContext server) {
		final int gx = X - 20;
		server.runCommand("fill " + (gx - 6) + " " + (GROUND - 3) + " -4 " + (gx + 6) + " " + (GROUND + 4) + " 4 minecraft:glass");
		server.runCommand("fill " + (gx - 5) + " " + (GROUND - 2) + " -3 " + (gx + 5) + " " + (GROUND + 4) + " 3 minecraft:water");
		server.runCommand("effect give @a minecraft:resistance 60 4 true");
		server.runCommand("effect give @a minecraft:water_breathing 60 0 true");
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %d %.2f -90 0", gx - 3.5, GROUND + 1, 0.5));
		context.waitTicks(10);
		server.runCommand(String.format(Locale.ROOT, "summon minecraft:guardian %.1f %d %.1f {PersistenceRequired:1b,Tags:[\"v113guardian\"]}",
			gx + 3.5, GROUND + 1, 0.5));
		server.runCommand("nanoworld nanite @e[tag=v113guardian] on");
		final double[] before = new double[1];
		context.runOnClient(client -> before[0] = client.player.getX());
		final boolean[] targeted = {false};
		for (int tick = 0; tick < 100; tick++) {
			server.runOnServer(s -> {
				for (net.minecraft.world.entity.monster.Guardian guardian : s.overworld().getEntitiesOfClass(net.minecraft.world.entity.monster.Guardian.class,
					new AABB(gx - 8, GROUND - 4, -8, gx + 8, GROUND + 8, 8))) {
					targeted[0] |= guardian.getTarget() instanceof ServerPlayer;
				}
			});
			context.waitTicks(1);
		}
		context.runOnClient(client -> log(String.format(Locale.ROOT, "guardian: you drifted %.2f blocks toward it while its beam charged (expect more"
			+ " than 0.5)", client.player.getX() - before[0])));
		server.runOnServer(s -> {
			final var guardians = s.overworld().getEntitiesOfClass(net.minecraft.world.entity.monster.Guardian.class,
				new AABB(gx - 8, GROUND - 4, -8, gx + 8, GROUND + 8, 8));
			log("guardian: there " + guardians.size() + " (expect 1), a nanite one " + (!guardians.isEmpty()
				&& nanotechbody.mob.NaniteMobs.is(guardians.getFirst())) + " (expect true), had you as its target " + targeted[0] + " (expect true)");
		});
		ActionScreenshots.snap(context, "v113-9-guardian");
		server.runCommand("kill @e[tag=v113guardian]");
		server.runCommand("fill " + (gx - 6) + " " + (GROUND - 3) + " -4 " + (gx + 6) + " " + (GROUND + 4) + " 4 minecraft:air");
		server.runCommand("fill " + (gx - 6) + " " + (GROUND - 3) + " -4 " + (gx + 6) + " " + (GROUND - 1) + " 4 minecraft:grass_block");
		server.runCommand("effect clear @a");
	}

	/** Dying with nanites in you: your things in a cocoon, what's inside you staying, and the cocoon found and opened. */
	private static void cocoon(final ClientGameTestContext context, final TestServerContext server) {
		final int cx = X + 20;
		stand(context, server, cx + 0.5, GROUND, 0.5, 0.0F, 30.0F);

		// 1. die with a sword, stone, a book, a chestplate on and torches in the other hand; inside, a pickaxe, a cursed sword and a box
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			p.getInventory().clearContent();
			p.getInventory().setItem(0, new ItemStack(Items.DIAMOND_SWORD));
			p.getInventory().setItem(1, new ItemStack(Items.COBBLESTONE, 32));
			p.getInventory().setItem(9, named(Items.BOOK, "Test book"));
			p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
			p.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TORCH, 5));
			final ItemStack cursed = new ItemStack(Items.IRON_SWORD);
			cursed.enchant(s.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
				.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.VANISHING_CURSE), 1);
			Inside.set(p, Inside.of(p).emptied().with(InsideKind.PICKAXE, new ItemStack(Items.IRON_PICKAXE)).with(InsideKind.SWORD, cursed)
				.with(InsideKind.SHULKER_BOX, named(Items.SHULKER_BOX, "Test box")));
			NanoAttachments.setEnergy(p, 100.0F);
		});
		context.waitTicks(5);
		server.runCommand("kill @a");
		context.waitTicks(10);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final List<GlobalPos> cocoons = cocoons(s);
			final BlockPos at = cocoons.isEmpty() ? null : cocoons.getFirst().pos();
			final int stacks = at != null && s.overworld().getBlockEntity(at) instanceof NaniteCocoonBlockEntity cocoon ? cocoon.stacks() : -1;
			log(String.format(Locale.ROOT, "cocoon: after dying: %d (expect 1) at %s (expect %d, %d, 0), stacks in it %d (expect 6: sword, cobblestone,"
				+ " book, chestplate, torches, box), lying about %d (expect 0)", cocoons.size(), where(cocoons), cx, GROUND, stacks, lying(s, cx, 0)));
			final Inside inside = Inside.of(p);
			final ItemStack pick = inside.get(InsideKind.PICKAXE);
			log(String.format(Locale.ROOT, "cocoon: inside after dying: pickaxe worn %d of %d (expect 25 of 250), sword %s (expect empty: cursed),"
				+ " box %s (expect empty: in the cocoon)", pick.getDamageValue(), pick.getMaxDamage(), inside.get(InsideKind.SWORD).isEmpty() ? "empty"
				: "there", inside.get(InsideKind.SHULKER_BOX).isEmpty() ? "empty" : "there"));
		});
		respawn(context);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final List<GlobalPos> seen = p.getAttached(NanoAttachments.COCOONS);
			log(String.format(Locale.ROOT, "cocoon: respawned: absorbed %b (expect true), energy ceiling %.0f (expect 70), cocoons you know of %d"
				+ " (expect 1), inventory empty %b (expect true)", NanoAttachments.get(p).absorbed(), EnergyRules.max(p), seen == null ? 0 : seen.size(),
				p.getInventory().isEmpty()));
		});

		// 2. by it: its beam and its cubes
		stand(context, server, cx + 0.5, GROUND, -3.5, 0.0F, 10.0F);
		context.waitTicks(30);
		ActionScreenshots.snap(context, "v113-5-cocoon");

		// 3. far away: a scan shows it, and home points to it
		stand(context, server, cx + 0.5, GROUND, -150.5, 0.0F, 0.0F);
		context.waitTicks(30);
		server.runOnServer(s -> NanoAttachments.setEnergy(player(s), 60.0F));
		context.getInput().pressKey(NanoInput.SCAN_KEY);
		context.waitTicks(20);
		server.runOnServer(s -> {
			final NanoPayloads.Home home = HomeServer.home(player(s));
			log("cocoon: home kind " + (home == null ? -1 : home.kind()) + " (expect " + HomeServer.COCOON + ") at " + (home == null ? "-"
				: home.pos().toShortString()));
		});
		context.runOnClient(client -> log("cocoon: the scan shows cocoons " + nanotechbody.client.look.HorizonMarks.showing("cocoons").size()
			+ " (expect 1), home " + nanotechbody.client.look.HorizonMarks.showing("home").size() + " (expect 1)"));
		ActionScreenshots.snap(context, "v113-6-cocoon-scan");

		// 4. someone else's cocoon: it won't open for you
		final BlockPos theirs = new BlockPos(cx + 4, GROUND, 0);
		server.runOnServer(s -> {
			s.overworld().setBlockAndUpdate(theirs, NanoBlocks.NANITE_COCOON.defaultBlockState());
			if (s.overworld().getBlockEntity(theirs) instanceof NaniteCocoonBlockEntity cocoon) {
				cocoon.fill(UUID.randomUUID(), "Someone", List.of(new ItemStack(Items.GOLD_INGOT, 3)));
			}
		});
		stand(context, server, cx + 4.5, GROUND, -1.3, 0.0F, 34.0F);
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(5);
		server.runOnServer(s -> log(String.format(Locale.ROOT, "cocoon: someone else's: still there %b (expect true), gold taken %d (expect 0)",
			s.overworld().getBlockState(theirs).is(NanoBlocks.NANITE_COCOON), player(s).getInventory().countItem(Items.GOLD_INGOT))));
		ActionScreenshots.snap(context, "v113-7-cocoon-not-yours");

		// 5. yours: everything comes back, and the energy it held
		stand(context, server, cx + 0.5, GROUND, -1.3, 0.0F, 34.0F);
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(5);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			log(String.format(Locale.ROOT, "cocoon: opened: gone %b (expect true), cocoons %d (expect 0), sword %d cobblestone %d book %d chestplate %d"
				+ " torches %d box %d (expect 1 32 1 1 5 1), energy ceiling %.0f (expect 100)", s.overworld().getBlockState(new BlockPos(cx, GROUND, 0)).isAir(),
				cocoons(s).size(), p.getInventory().countItem(Items.DIAMOND_SWORD), p.getInventory().countItem(Items.COBBLESTONE),
				p.getInventory().countItem(Items.BOOK), p.getInventory().countItem(Items.IRON_CHESTPLATE), p.getInventory().countItem(Items.TORCH),
				p.getInventory().countItem(Items.SHULKER_BOX), EnergyRules.max(p)));
		});
		ActionScreenshots.snap(context, "v113-8-cocoon-opened");
		server.runOnServer(s -> player(s).getInventory().clearContent());

		// 6. dying in lava (the shell switched off): the cocoon's on the bank
		server.runCommand("fill " + (cx + 8) + " " + (GROUND - 2) + " -2 " + (cx + 11) + " " + (GROUND - 1) + " 2 minecraft:lava");
		toggle(context, NanoFeatures.LAVA_SHELL, false);
		stand(context, server, cx + 6.5, GROUND, 0.5, -90.0F, 20.0F);
		server.runOnServer(s -> player(s).getInventory().setItem(0, new ItemStack(Items.DIRT, 10)));
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %d %.2f -90 20", cx + 9.5, GROUND - 2, 0.5));
		context.waitTicks(2);
		server.runCommand("kill @a");
		context.waitTicks(10);
		server.runOnServer(s -> log(String.format(Locale.ROOT, "cocoon: died in lava: cocoons %s (expect one at %d, %d, 0: the bank)", where(cocoons(s)),
			cx + 7, GROUND)));
		respawn(context);
		toggle(context, NanoFeatures.LAVA_SHELL, true);

		// 7. out of the world: where you last stood
		stand(context, server, cx + 0.5, GROUND, 6.5, 0.0F, 20.0F);
		server.runOnServer(s -> player(s).getInventory().setItem(0, new ItemStack(Items.STONE, 5)));
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %d %.2f", cx + 0.5, -90, 6.5));
		server.runCommand("kill @a");
		context.waitTicks(10);
		server.runOnServer(s -> log(String.format(Locale.ROOT, "cocoon: died out of the world: cocoons %s (expect a second at %d, %d, 6)",
			where(cocoons(s)), cx, GROUND)));
		respawn(context);

		// 8. a third death with two out: it all spills the old way
		stand(context, server, cx + 0.5, GROUND, 12.5, 0.0F, 20.0F);
		server.runCommand("kill @e[type=item]");
		server.runOnServer(s -> player(s).getInventory().setItem(0, new ItemStack(Items.APPLE, 3)));
		server.runCommand("kill @a");
		context.waitTicks(10);
		server.runOnServer(s -> log(String.format(Locale.ROOT, "cocoon: a third death: cocoons %d (expect 2), lying about %d (expect 1: the apples)",
			cocoons(s).size(), lying(s, cx, 12))));
		respawn(context);
		server.runCommand("kill @e[type=item]");

		// 9. one taken away some other way (a command): off your list, and its things drop
		stand(context, server, cx + 0.5, GROUND, -3.5, 0.0F, 10.0F); // (back by them: their ground loaded, for the drops to show)
		context.waitTicks(20);
		server.runOnServer(s -> {
			final List<GlobalPos> before = cocoons(s);
			for (GlobalPos cocoon : before) {
				s.overworld().removeBlock(cocoon.pos(), false);
			}
			log(String.format(Locale.ROOT, "cocoon: both taken away: cocoons %d (expect 0), their things lying about %d (expect 2 or more)", cocoons(s).size(),
				s.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(cx - 8, GROUND - 4, -8, cx + 16, GROUND + 8, 16)).size()));
		});
		server.runCommand("kill @e[type=item]");

		// 10. switched off: it all spills the old way
		toggle(context, NanoFeatures.COCOON, false);
		stand(context, server, cx + 0.5, GROUND, 18.5, 0.0F, 20.0F);
		server.runOnServer(s -> player(s).getInventory().setItem(0, new ItemStack(Items.BREAD, 2)));
		server.runCommand("kill @a");
		context.waitTicks(10);
		server.runOnServer(s -> log(String.format(Locale.ROOT, "cocoon: switched off: cocoons %d (expect 0), lying about %d (expect 1: the bread)",
			cocoons(s).size(), lying(s, cx, 18))));
		respawn(context);
		toggle(context, NanoFeatures.COCOON, true);

		// tidy up
		server.runOnServer(s -> s.overworld().removeBlock(theirs, false));
		server.runCommand("fill " + (cx + 8) + " " + (GROUND - 2) + " -2 " + (cx + 11) + " " + (GROUND - 1) + " 2 minecraft:grass_block");
		server.runCommand("kill @e[type=item]");
		stand(context, server, X + 0.5, GROUND, 0.5, 0.0F, 0.0F);
	}
}
