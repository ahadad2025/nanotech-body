package nanotechbody.test;

import java.util.List;
import java.util.Locale;
import nanotechbody.client.NanoInput;
import nanotechbody.form.Markers;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.form.NanoForm;
import nanotechbody.form.NanoState;
import nanotechbody.net.NanoPayloads;
import nanotechbody.server.JunkServer;
import nanotechbody.server.ListenServer;
import nanotechbody.server.MarkerServer;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;

/**
 * 1.12.0, caves and getting around (NANOTECH_ONLY=v112): drops drawn in (and the ones that aren't), a whole vein and a
 * whole tree (and a log wall left standing), the lava warning, the scan's lava, cave sketch and home, listening for
 * villages, markers (placing, the energy they hold, showing, the block going), eating junk, and older saved switches.
 */
final class V112Parts {
	private V112Parts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -43200;

	private static void log(final String text) {
		System.out.println("[nanotech-test] v112: " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static int count(final TestServerContext server, final net.minecraft.world.item.Item item) {
		final int[] count = {0};
		server.runOnServer(s -> count[0] = player(s).getInventory().countItem(item));
		return count[0];
	}

	private static int drop(final TestServerContext server, final ItemStack stack, final double x, final double y, final double z, final boolean thrown) {
		final int[] id = {0};
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final ItemEntity item = new ItemEntity(level, x, y, z, stack);
			item.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
			item.setNoPickUpDelay();
			if (thrown) {
				item.setThrower(player(s));
			}
			level.addFreshEntity(item);
			id[0] = item.getId();
		});
		return id[0];
	}

	private static boolean exists(final TestServerContext server, final int id) {
		final boolean[] there = {false};
		server.runOnServer(s -> there[0] = s.overworld().getEntity(id) != null);
		return there[0];
	}

	private static void reset(final ClientGameTestContext context, final TestServerContext server, final double x, final double z, final float yaw,
		final float pitch) {
		server.runCommand("kill @e[type=item]");
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %d %.2f %.1f %.1f", x, GROUND, z, yaw, pitch));
		context.waitTicks(10);
	}

	static void v112(final ClientGameTestContext context, final TestServerContext server) {
		context.runOnClient(client -> client.gui.setScreen(null)); // (a screen left open by an earlier part takes the keys)
		context.waitTicks(2);
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 0", X + 0.5, GROUND, 0.5));
		context.waitTicks(40);
		server.runCommand("fill " + (X - 24) + " " + GROUND + " -24 " + (X + 24) + " " + (GROUND + 30) + " 24 minecraft:air");
		server.runCommand("fill " + (X - 24) + " " + (GROUND - 3) + " -24 " + (X + 24) + " " + (GROUND - 1) + " 24 minecraft:grass_block");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("clear @a");
		server.runCommand("gamemode survival @a");
		server.runCommand("nanoworld costs on");
		server.runCommand("time set 6000");
		server.runCommand("effect give @a minecraft:resistance 900 4 true");
		server.runCommand("effect give @a minecraft:saturation 900 1 true");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven().withFeatures(NanoFeatures.ALL));
			NanoAttachments.setEnergy(p, 100.0F);
			p.setAttached(NanoAttachments.MARKERS, List.of());
		});
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, true);
			client.options.setCameraType(CameraType.FIRST_PERSON);
			NanoInput.LISTEN_KEY.setKey(com.mojang.blaze3d.platform.InputConstants.Type.KEYBOARD.getOrCreate(com.mojang.blaze3d.platform.InputConstants.KEY_NUMPAD1));
			NanoInput.MARKER_KEY.setKey(com.mojang.blaze3d.platform.InputConstants.Type.KEYBOARD.getOrCreate(com.mojang.blaze3d.platform.InputConstants.KEY_NUMPAD2));
			KeyMapping.resetMapping();
		});
		context.waitTicks(10);

		switches(server);
		pull(context, server);
		vein(context, server);
		lava(context, server);
		scan(context, server);
		listen(context, server);
		markers(context, server);
		junk(context, server);
		context.runOnClient(client -> client.gui.setScreen(null));
		log("done");
	}

	/** Saved switches from before 1.12.0 come up with the new powers on (Eat junk off), and the long ones save and load whole. */
	private static void switches(final TestServerContext server) {
		final long oldAll = NanoFeatures.ALL & 0xFFFFFFFFL;
		log(String.format(Locale.ROOT, "switches: old all-on -> all-on %b (expect true); junk in all %b (expect false)",
			NanoFeatures.upgrade(oldAll) == NanoFeatures.ALL, (NanoFeatures.ALL & NanoFeatures.JUNK) != 0));
		final long someOff = oldAll & ~NanoFeatures.WATER & ~NanoFeatures.SCAN;
		final long up = NanoFeatures.upgrade(someOff);
		log(String.format(Locale.ROOT, "switches: old with water+scan off -> water %b scan %b pull %b vein %b marker %b listen %b junk %b"
				+ " (expect false false true true true true false)",
			NanoFeatures.has(up, NanoFeatures.WATER), NanoFeatures.has(up, NanoFeatures.SCAN), NanoFeatures.has(up, NanoFeatures.PULL),
			NanoFeatures.has(up, NanoFeatures.VEIN), NanoFeatures.has(up, NanoFeatures.MARKER), NanoFeatures.has(up, NanoFeatures.LISTEN),
			NanoFeatures.has(up, NanoFeatures.JUNK)));
		// (a whole round trip through the saved form: the high half kept)
		final NanoState state = NanoState.DEFAULT.withAbsorbed(true).withFeatures(NanoFeatures.ALL | NanoFeatures.JUNK);
		final var saved = NanoState.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, state).getOrThrow();
		final NanoState loaded = NanoState.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, saved).getOrThrow();
		log(String.format(Locale.ROOT, "switches: saved and loaded with junk on: same %b (expect true) [%s]", loaded.features() == state.features(),
			saved.getAsJsonObject().get("features2")));
		// (and one saved before 1.12.0: no high half)
		saved.getAsJsonObject().remove("features2");
		saved.getAsJsonObject().addProperty("features", (int) (oldAll & ~NanoFeatures.WATER));
		final NanoState old = NanoState.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, saved).getOrThrow();
		log(String.format(Locale.ROOT, "switches: a 1.11 save: water %b pull %b junk %b (expect false true false)",
			NanoFeatures.has(old.features(), NanoFeatures.WATER), NanoFeatures.has(old.features(), NanoFeatures.PULL),
			NanoFeatures.has(old.features(), NanoFeatures.JUNK)));
	}

	/** Drops within 3 blocks come in along a thread; a player's throw, one behind a wall, and one with the switch off don't. */
	private static void pull(final ClientGameTestContext context, final TestServerContext server) {
		reset(context, server, X + 0.5, 0.5, 0.0F, 30.0F);
		final int lying = drop(server, new ItemStack(Items.DIAMOND), X + 0.5, GROUND, 3.0, false);
		// (drops are looked for every few ticks: wait for the thread to go out)
		int threads = 0;
		int waited = 0;
		while (waited < 20 && (threads = context.computeOnClient(client -> nanotechbody.client.look.PullLook.count())) == 0) {
			context.waitTicks(1);
			waited++;
		}
		ActionScreenshots.snap(context, "v112-1-pull");
		log("pull: threads out " + threads + " (expect 1), after " + waited + " ticks (expect under 8)");
		context.waitTicks(30);
		log("pull: the diamond came in " + (count(server, Items.DIAMOND) == 1) + " (expect true), still lying there " + exists(server, lying)
			+ " (expect false)");
		final int thrown = drop(server, new ItemStack(Items.EMERALD), X + 0.5, GROUND, 3.0, true);
		context.waitTicks(30);
		log("pull: a thrown emerald stays " + exists(server, thrown) + " (expect true)");
		server.runCommand("kill @e[type=item]");
		server.runCommand("fill " + X + " " + GROUND + " 2 " + (X + 1) + " " + (GROUND + 2) + " 2 minecraft:stone");
		final int walled = drop(server, new ItemStack(Items.GOLD_INGOT), X + 0.5, GROUND, 3.2, false);
		context.waitTicks(30);
		log("pull: gold behind a wall stays " + exists(server, walled) + " (expect true)");
		server.runCommand("fill " + X + " " + GROUND + " 2 " + (X + 1) + " " + (GROUND + 2) + " 2 minecraft:air");
		server.runCommand("kill @e[type=item]");
		context.runOnClient(client -> ClientPlayNetworking.send(new NanoPayloads.Toggle(NanoFeatures.PULL, false)));
		context.waitTicks(5);
		final int off = drop(server, new ItemStack(Items.IRON_INGOT), X + 0.5, GROUND, 3.0, false);
		context.waitTicks(30);
		log("pull: switched off, iron stays " + exists(server, off) + " (expect true)");
		context.runOnClient(client -> ClientPlayNetworking.send(new NanoPayloads.Toggle(NanoFeatures.PULL, true)));
		server.runCommand("kill @e[type=item]");
		context.waitTicks(5);
	}

	private static int blocks(final TestServerContext server, final BlockPos from, final BlockPos to, final net.minecraft.world.level.block.Block... kinds) {
		final int[] count = {0};
		server.runOnServer(s -> {
			for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
				for (net.minecraft.world.level.block.Block kind : kinds) {
					if (s.overworld().getBlockState(pos).is(kind)) {
						count[0]++;
					}
				}
			}
		});
		return count[0];
	}

	/** Crouching, the bare hand digs one ore and the rest of the vein follows; a tree comes down; a log wall doesn't. */
	private static void vein(final ClientGameTestContext context, final TestServerContext server) {
		reset(context, server, X + 0.5, 0.5, 0.0F, 20.0F);
		server.runCommand("clear @a");
		// a vein of iron (some in deepslate), touching side, edge and corner
		final int y = GROUND;
		server.runCommand("setblock " + X + " " + y + " 3 minecraft:iron_ore");
		server.runCommand("setblock " + X + " " + (y + 1) + " 3 minecraft:iron_ore");
		server.runCommand("setblock " + (X + 1) + " " + (y + 1) + " 4 minecraft:iron_ore");
		server.runCommand("setblock " + (X + 2) + " " + (y + 2) + " 5 minecraft:deepslate_iron_ore");
		server.runCommand("setblock " + X + " " + y + " 4 minecraft:deepslate_iron_ore");
		server.runCommand("setblock " + (X - 1) + " " + y + " 4 minecraft:iron_ore");
		server.runCommand("setblock " + (X - 1) + " " + (y + 1) + " 5 minecraft:coal_ore"); // (another ore: stays)
		server.runOnServer(s -> NanoAttachments.setEnergy(player(s), 100.0F));
		context.getInput().holdKey(options -> options.keyShift);
		context.waitTicks(5);
		server.runOnServer(s -> player(s).gameMode.destroyBlock(new BlockPos(X, y, 3)));
		context.waitTicks(3);
		context.runOnClient(client -> log("vein: lit blocks " + nanotechbody.client.look.VeinLook.count() + " (expect 5)"));
		ActionScreenshots.snap(context, "v112-2-vein");
		// (the lowest energy while it digs: it refills again a moment after the last block)
		final float[] energy = {100.0F};
		for (int tick = 0; tick < 30; tick++) {
			server.runOnServer(s -> energy[0] = Math.min(energy[0], NanoAttachments.energy(player(s))));
			context.waitTicks(1);
		}
		context.getInput().releaseKey(options -> options.keyShift);
		context.waitTicks(5); // (the world sees you stand up)
		final int left = blocks(server, new BlockPos(X - 2, y, 2), new BlockPos(X + 3, y + 3, 6), Blocks.IRON_ORE, Blocks.DEEPSLATE_IRON_ORE);
		final int coal = blocks(server, new BlockPos(X - 2, y, 2), new BlockPos(X + 3, y + 3, 6), Blocks.COAL_ORE);
		log(String.format(Locale.ROOT, "vein: iron left %d (expect 0), coal left %d (expect 1), raw iron %d (expect 6), the lowest energy %.1f (expect 95)", left, coal,
			count(server, Items.RAW_IRON), energy[0]));
		// standing: only the one (and the hint, once)
		server.runCommand("setblock " + X + " " + y + " 3 minecraft:iron_ore");
		server.runCommand("setblock " + X + " " + (y + 1) + " 3 minecraft:iron_ore");
		server.runOnServer(s -> player(s).gameMode.destroyBlock(new BlockPos(X, y, 3)));
		context.waitTicks(20);
		log("vein: standing, the one above stays " + (blocks(server, new BlockPos(X, y + 1, 3), new BlockPos(X, y + 1, 3), Blocks.IRON_ORE) == 1)
			+ " (expect true)");
		context.runOnClient(client -> log("vein: the hint " + nanotechbody.client.look.Notices.describe(client)));
		server.runCommand("fill " + (X - 3) + " " + y + " 2 " + (X + 3) + " " + (y + 4) + " 6 minecraft:air");
		// a tree (its own leaves) comes down whole; a log wall (no leaves) only the one dug
		for (int i = 0; i < 5; i++) {
			server.runCommand("setblock " + (X + 3) + " " + (y + i) + " 3 minecraft:oak_log");
			server.runCommand("setblock " + (X - 3) + " " + (y + i) + " 3 minecraft:oak_log");
		}
		server.runCommand("fill " + (X + 2) + " " + (y + 4) + " 2 " + (X + 4) + " " + (y + 5) + " 4 minecraft:oak_leaves[persistent=false] keep");
		server.runCommand("setblock " + (X + 3) + " " + (y + 4) + " 3 minecraft:oak_log");
		context.getInput().holdKey(options -> options.keyShift);
		context.waitTicks(5);
		server.runOnServer(s -> player(s).gameMode.destroyBlock(new BlockPos(X + 3, y, 3)));
		context.waitTicks(30);
		server.runOnServer(s -> player(s).gameMode.destroyBlock(new BlockPos(X - 3, y, 3)));
		context.waitTicks(30);
		context.getInput().releaseKey(options -> options.keyShift);
		log("vein: tree logs left " + blocks(server, new BlockPos(X + 3, y, 3), new BlockPos(X + 3, y + 5, 3), Blocks.OAK_LOG) + " (expect 0), wall logs left "
			+ blocks(server, new BlockPos(X - 3, y, 3), new BlockPos(X - 3, y + 5, 3), Blocks.OAK_LOG) + " (expect 4)");
		server.runCommand("fill " + (X - 4) + " " + y + " 1 " + (X + 5) + " " + (y + 6) + " 6 minecraft:air");
		server.runCommand("kill @e[type=item]");
	}

	/** Digging a block with lava right behind it: the warning. */
	private static void lava(final ClientGameTestContext context, final TestServerContext server) {
		reset(context, server, X + 0.5, -2.5, 0.0F, 30.0F);
		final int y = GROUND;
		server.runCommand("fill " + (X - 2) + " " + y + " 0 " + (X + 2) + " " + (y + 2) + " 3 minecraft:stone");
		server.runCommand("setblock " + X + " " + y + " 1 minecraft:lava");
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %d %.2f 0 40", X + 0.5, y, -1.2));
		context.waitTicks(10);
		final int[] before = {0};
		context.runOnClient(client -> before[0] = nanotechbody.client.look.LavaSense.warnings());
		context.getInput().holdKey(options -> options.keyAttack);
		context.waitTicks(4);
		ActionScreenshots.snap(context, "v112-3-lava-warning");
		context.getInput().releaseKey(options -> options.keyAttack);
		context.waitTicks(4);
		context.runOnClient(client -> log("lava: warned " + (nanotechbody.client.look.LavaSense.warnings() > before[0]) + " (expect true); note: "
			+ nanotechbody.client.look.Notices.describe(client)));
		server.runCommand("fill " + (X - 3) + " " + y + " -1 " + (X + 3) + " " + (y + 3) + " 4 minecraft:air");
	}

	/** Underground: the scan lights the lava, sketches the cave and points home. */
	private static void scan(final ClientGameTestContext context, final TestServerContext server) {
		reset(context, server, X + 0.5, 0.5, 0.0F, 15.0F);
		final int y = GROUND;
		// a block of rock over us with a winding tunnel, a side room and a lava pool in it
		server.runCommand("fill " + (X - 14) + " " + y + " -14 " + (X + 14) + " " + (y + 10) + " 14 minecraft:stone");
		server.runCommand("fill " + (X - 1) + " " + y + " -1 " + (X + 1) + " " + (y + 2) + " 12 minecraft:air");
		server.runCommand("fill " + (X + 2) + " " + y + " 6 " + (X + 9) + " " + (y + 2) + " 8 minecraft:air");
		server.runCommand("fill " + (X - 8) + " " + y + " 10 " + (X - 2) + " " + (y + 3) + " 12 minecraft:air");
		server.runCommand("fill " + (X - 7) + " " + y + " 10 " + (X - 4) + " " + y + " 12 minecraft:lava");
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %d %.2f 0 10", X + 0.5, y, 0.5));
		server.runOnServer(s -> NanoAttachments.setEnergy(player(s), 100.0F));
		context.waitTicks(20);
		context.getInput().pressKey(NanoInput.SCAN_KEY);
		context.waitTicks(30);
		context.runOnClient(client -> log("scan: lava surfaces " + nanotechbody.client.look.ScanPulse.surfaceCount(true) + " (expect 4: the ones within 12 blocks), cave lines "
			+ nanotechbody.client.look.ScanPulse.edgeCount() + " (expect many), home shown " + nanotechbody.client.look.HorizonMarks.showing("home").size()
			+ " (expect 1)"));
		ActionScreenshots.snap(context, "v112-4-scan-cave");
		// home with a Recall Vial whose hub is in this world: the hub
		server.runOnServer(s -> {
			final ItemStack vial = new ItemStack(nanotechbody.gadget.Gadgets.RECALL_VIAL);
			vial.set(nanotechbody.gadget.Recall.HUB, net.minecraft.core.GlobalPos.of(s.overworld().dimension(), new BlockPos(X + 40, y, 40)));
			player(s).getInventory().add(vial);
			final NanoPayloads.Home home = nanotechbody.server.HomeServer.home(player(s));
			log("scan: home with a vial: kind " + (home == null ? -1 : home.kind()) + " (expect " + nanotechbody.server.HomeServer.HUB + ") at "
				+ (home == null ? "-" : home.pos().toShortString()));
		});
		context.waitTicks(200);
		server.runCommand("fill " + (X - 14) + " " + y + " -14 " + (X + 14) + " " + (y + 10) + " 14 minecraft:air");
	}

	/** Listening for villages: stand still and an echo comes back (or nothing is out there); moving spoils it; then the wait. */
	private static void listen(final ClientGameTestContext context, final TestServerContext server) {
		reset(context, server, X + 0.5, 0.5, 0.0F, 0.0F);
		server.runOnServer(s -> {
			ListenServer.forgetWait(player(s));
			NanoAttachments.setEnergy(player(s), 100.0F);
		});
		context.getInput().pressKey(NanoInput.LISTEN_KEY);
		context.waitTicks(2);
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %d %.2f 0 0", X + 3.5, GROUND, 0.5));
		context.waitTicks(10);
		final float[] energy = {0};
		server.runOnServer(s -> energy[0] = NanoAttachments.energy(player(s)));
		log(String.format(Locale.ROOT, "listen: moved, energy %.0f (expect 100)", energy[0]));
		context.getInput().pressKey(NanoInput.LISTEN_KEY);
		// (the lowest energy while it listens: it refills again a moment after)
		energy[0] = 100.0F;
		for (int tick = 0; tick < 60; tick++) {
			server.runOnServer(s -> energy[0] = Math.min(energy[0], NanoAttachments.energy(player(s))));
			context.waitTicks(1);
		}
		context.runOnClient(client -> log(String.format(Locale.ROOT, "listen: villages shown %d, the lowest energy %.0f (expect 70)",
			nanotechbody.client.look.HorizonMarks.showing("villages").size(), energy[0])));
		ActionScreenshots.snap(context, "v112-5-listen");
		context.getInput().pressKey(NanoInput.LISTEN_KEY);
		context.waitTicks(5);
		context.runOnClient(client -> log("listen: again at once: " + nanotechbody.client.look.ListenLook.whyNot(client.player) + " (expect the wait)"));
	}

	/** Markers: put one in a block (named), the energy it holds, shown with a scan, taken back, all eight out, the block going. */
	private static void markers(final ClientGameTestContext context, final TestServerContext server) {
		reset(context, server, X + 0.5, 0.5, 0.0F, 0.0F);
		final int y = GROUND;
		server.runCommand("setblock " + X + " " + (y + 1) + " 12 minecraft:gold_block");
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %d %.2f 0 0", X + 0.5, y, 0.5)); // (level: the block is at eye height)
		context.waitTicks(10);
		context.getInput().pressKey(NanoInput.MARKER_KEY);
		context.waitTicks(5);
		context.runOnClient(client -> log("markers: the screen open: " + (client.gui.screen() == null ? "none" : client.gui.screen().getClass().getSimpleName())
			+ " (expect NameScreen)"));
		context.getInput().typeChars("Gold");
		context.waitTicks(2);
		context.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.Type.KEYBOARD.getOrCreate(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN));
		context.waitTicks(10);
		final float[] most = {0};
		final String[] names = {""};
		server.runOnServer(s -> {
			most[0] = nanotechbody.form.EnergyRules.max(player(s));
			names[0] = Markers.of(player(s)).toString();
		});
		log(String.format(Locale.ROOT, "markers: %s; the most energy %.0f (expect 98)", names[0], most[0]));
		server.runOnServer(s -> NanoAttachments.setEnergy(player(s), 100.0F));
		context.waitTicks(5);
		context.getInput().pressKey(NanoInput.SCAN_KEY);
		context.waitTicks(15);
		context.runOnClient(client -> log("markers: shown with the scan " + nanotechbody.client.look.HorizonMarks.showing("markers").size() + " (expect 1)"));
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %d %.2f 160 0", X + 0.5, y, 0.5));
		context.waitTicks(5);
		ActionScreenshots.snap(context, "v112-6-marker-behind");
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %d %.2f 0 0", X + 0.5, y, 0.5));
		context.waitTicks(5);
		ActionScreenshots.snap(context, "v112-7-marker-ahead");
		// the powers screen lists it (1.19.0: on its Nanites tab)
		context.runOnClient(client -> {
			final nanotechbody.client.NanoScreen screen = new nanotechbody.client.NanoScreen(null);
			client.gui.setScreen(screen);
			screen.show(nanotechbody.client.NanoScreen.Page.NANITES);
		});
		context.waitTicks(10);
		ActionScreenshots.snap(context, "v112-8-powers-screen");
		context.runOnClient(client -> client.gui.setScreen(new nanotechbody.client.pickup.PickupScreen(null)));
		context.waitTicks(10);
		ActionScreenshots.snap(context, "v112-9-junk-screen");
		context.runOnClient(client -> client.gui.setScreen(null));
		// taken back by using it on the marked block
		context.getInput().pressKey(NanoInput.MARKER_KEY);
		context.waitTicks(10);
		server.runOnServer(s -> names[0] = String.valueOf(Markers.of(player(s)).size()));
		log("markers: after taking it back " + names[0] + " (expect 0)");
		// all eight out: the ninth refused
		server.runOnServer(s -> {
			final java.util.List<Markers.Marker> eight = new java.util.ArrayList<>();
			for (int i = 0; i < Markers.MOST; i++) {
				eight.add(new Markers.Marker(s.overworld().dimension(), new BlockPos(X + 20, y - 1, -20 + i * 2), "M" + i));
			}
			player(s).setAttached(NanoAttachments.MARKERS, java.util.List.copyOf(eight));
		});
		context.waitTicks(5);
		context.runOnClient(client -> ClientPlayNetworking.send(new NanoPayloads.MarkerEdit(MarkerServer.ADD, new BlockPos(X, y + 1, 12), "ninth")));
		context.waitTicks(5);
		server.runOnServer(s -> names[0] = String.valueOf(Markers.of(player(s)).size()));
		log("markers: a ninth refused, still " + names[0] + " (expect 8)");
		// a marked block dug: its marker comes home
		server.runOnServer(s -> player(s).setAttached(NanoAttachments.MARKERS,
			java.util.List.of(new Markers.Marker(s.overworld().dimension(), new BlockPos(X, y + 1, 12), "Gold"))));
		server.runOnServer(s -> player(s).gameMode.destroyBlock(new BlockPos(X, y + 1, 12)));
		context.waitTicks(5);
		server.runOnServer(s -> names[0] = String.valueOf(Markers.of(player(s)).size()));
		log("markers: the block dug, markers " + names[0] + " (expect 0)");
		server.runCommand("kill @e[type=item]");
	}

	/** Eat junk (off at first): with a full stack carried, picked-up cobblestone is eaten; a named one isn't. */
	private static void junk(final ClientGameTestContext context, final TestServerContext server) {
		reset(context, server, X + 0.5, 0.5, 0.0F, 30.0F);
		server.runCommand("clear @a");
		server.runCommand("give @a minecraft:cobblestone 64");
		context.waitTicks(5);
		drop(server, new ItemStack(Items.COBBLESTONE, 5), X + 0.5, GROUND, 0.9, false);
		context.waitTicks(20);
		log("junk: off, picked up as usual: cobblestone " + count(server, Items.COBBLESTONE) + " (expect 69)");
		server.runCommand("clear @a");
		server.runCommand("give @a minecraft:cobblestone 64");
		context.runOnClient(client -> ClientPlayNetworking.send(new NanoPayloads.Toggle(NanoFeatures.JUNK, true)));
		context.waitTicks(5);
		drop(server, new ItemStack(Items.COBBLESTONE, 5), X + 0.5, GROUND, 0.9, false);
		context.waitTicks(20);
		final int[] eaten = {0};
		server.runOnServer(s -> eaten[0] = JunkServer.eatenToday(player(s), Items.COBBLESTONE));
		log("junk: on, eaten: cobblestone carried " + count(server, Items.COBBLESTONE) + " (expect 64), eaten today " + eaten[0] + " (expect 5)");
		final ItemStack named = new ItemStack(Items.COBBLESTONE, 2);
		named.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Lucky"));
		drop(server, named, X + 0.5, GROUND, 0.9, false);
		context.waitTicks(20);
		log("junk: a named one kept: cobblestone " + count(server, Items.COBBLESTONE) + " (expect 66)");
		// just past one stack: the part that fits under it picked up, the rest eaten
		server.runCommand("clear @a");
		server.runCommand("give @a minecraft:cobblestone 62");
		context.waitTicks(5);
		drop(server, new ItemStack(Items.COBBLESTONE, 5), X + 0.5, GROUND, 0.9, false);
		context.waitTicks(20);
		server.runOnServer(s -> eaten[0] = JunkServer.eatenToday(player(s), Items.COBBLESTONE));
		log("junk: 62 carried, 5 picked up: cobblestone " + count(server, Items.COBBLESTONE) + " (expect 64), eaten today " + eaten[0] + " (expect 8)");
		context.runOnClient(client -> ClientPlayNetworking.send(new NanoPayloads.Toggle(NanoFeatures.JUNK, false)));
		server.runCommand("clear @a");
		server.runCommand("kill @e[type=item]");
		context.waitTicks(5);
	}
}
