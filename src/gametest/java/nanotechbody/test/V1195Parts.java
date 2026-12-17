package nanotechbody.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import nanotechbody.base.BaseItems;
import nanotechbody.base.NaniteBeacons;
import nanotechbody.base.Rods;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.form.NanoForm;
import nanotechbody.net.NanoPayloads;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

/**
 * 1.19.5's smaller parts: Long reach (NANOTECH_ONLY=reach: how far you reach with it on, off, with nanites out and as the
 * ball; digging and building a block 6 away, with pictures of the strand and the cyan outline) and /locate
 * (NANOTECH_ONLY=locate: your base and your Nanite Beacon for anyone; the game's own parts still for operators only;
 * every base, a player's bases and every Nanite Beacon for operators; a structure told exactly, a stronghold's portal room).
 */
final class V1195Parts {
	private V1195Parts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -42400;

	private static void log(final String part, final String text) {
		System.out.println("[nanotech-test] " + part + ": " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static void flat(final ClientGameTestContext context, final TestServerContext server, final int x) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %d %.2f 0 0", x + 0.5, GROUND, 0.5));
		context.waitTicks(40);
		server.runCommand("fill " + (x - 30) + " " + GROUND + " -30 " + (x + 30) + " " + (GROUND + 20) + " 30 minecraft:air");
		server.runCommand("fill " + (x - 30) + " " + (GROUND - 3) + " -30 " + (x + 30) + " " + (GROUND - 1) + " 30 minecraft:stone");
		server.runCommand("kill @e[type=item]");
		server.runCommand("gamemode survival @a");
		server.runCommand("time set 6000");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			if (!NanoAttachments.get(p).absorbed()) {
				NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven());
			}
			p.getInventory().clearContent();
		});
		context.waitTicks(10);
	}

	// ---------------------------------------------------------------- Long reach

	static void reach(final ClientGameTestContext context, final TestServerContext server) {
		flat(context, server, X);
		server.runOnServer(s -> log("reach", "with nanites in: " + player(s).blockInteractionRange() + " (expect 6.5)"));
		context.runOnClient(client -> log("reach", "  as the game sees it: " + client.player.blockInteractionRange() + " (expect 6.5)"));
		context.runOnClient(client -> ClientPlayNetworking.send(new NanoPayloads.Toggle(NanoFeatures.REACH, false)));
		context.waitTicks(10);
		server.runOnServer(s -> log("reach", "switched off: " + player(s).blockInteractionRange() + " (expect 4.5)"));
		context.runOnClient(client -> ClientPlayNetworking.send(new NanoPayloads.Toggle(NanoFeatures.REACH, true)));
		context.waitTicks(10);
		server.runOnServer(s -> NanoServer.setForm(player(s), NanoAttachments.get(player(s)).withAbsorbed(false)));
		context.waitTicks(10);
		server.runOnServer(s -> log("reach", "nanites out: " + player(s).blockInteractionRange() + " (expect 4.5)"));
		server.runOnServer(s -> NanoServer.setForm(player(s), NanoAttachments.get(player(s)).withAbsorbed(true)));
		context.waitTicks(10);
		server.runOnServer(s -> log("reach", "back in: " + player(s).blockInteractionRange() + " (expect 6.5)"));
		// digging a block 6 away (dirt, by hand)
		final BlockPos dirt = new BlockPos(X, GROUND, 6);
		server.runCommand("setblock " + dirt.getX() + " " + dirt.getY() + " " + dirt.getZ() + " minecraft:dirt");
		server.runCommand(String.format(Locale.ROOT, "execute anchored eyes run tp @a %.2f %d %.2f facing %.2f %.2f %.2f", X + 0.5, GROUND, 0.5,
			X + 0.5, GROUND + 0.5, 6.0));
		context.waitTicks(10);
		ActionScreenshots.snap(context, "reach-1-outline");
		context.getInput().holdKey(options -> options.keyAttack);
		context.waitTicks(8);
		ActionScreenshots.snap(context, "reach-2-digging");
		context.waitTicks(30);
		context.getInput().releaseKey(options -> options.keyAttack);
		server.runOnServer(s -> log("reach", "dug the dirt 6 blocks off: " + s.overworld().getBlockState(dirt).isAir() + " (expect true)"));
		// setting a block down 6 away (against the stone)
		server.runOnServer(s -> player(s).setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.OAK_PLANKS, 8)));
		server.runCommand(String.format(Locale.ROOT, "execute anchored eyes run tp @a %.2f %d %.2f facing %.2f %.2f %.2f", X + 0.5, GROUND, 0.5,
			X + 0.5, GROUND - 0.02, 6.4));
		context.waitTicks(10);
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(2);
		ActionScreenshots.snap(context, "reach-3-placing");
		context.waitTicks(5);
		server.runOnServer(s -> log("reach", "set planks down 6 blocks off: " + s.overworld().getBlockState(new BlockPos(X, GROUND, 6)).is(Blocks.OAK_PLANKS)
			+ " (expect true)"));
		// as the ball: the usual reach
		server.runOnServer(s -> NanoServer.setForm(player(s), NanoAttachments.get(player(s)).withForm(NanoForm.BALL)));
		context.waitTicks(10);
		server.runOnServer(s -> log("reach", "as the ball: " + player(s).blockInteractionRange() + " (expect 6.5: it's your nanites' reach, whatever shape)"));
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		context.waitTicks(10);
	}

	// ---------------------------------------------------------------- /locate

	/** Runs a command as the player (as an operator or not), and what it said back. */
	private static List<String> run(final MinecraftServer server, final ServerPlayer player, final String command, final boolean op) {
		final List<String> said = new ArrayList<>();
		final CommandSource capture = new CommandSource() {
			@Override
			public void sendSystemMessage(final Component message) {
				said.add(message.getString());
			}

			@Override
			public boolean acceptsSuccess() {
				return true;
			}

			@Override
			public boolean acceptsFailure() {
				return true;
			}

			@Override
			public boolean shouldInformAdmins() {
				return false;
			}
		};
		final CommandSourceStack stack = player.createCommandSourceStack().withSource(capture)
			.withPermission(op ? PermissionSet.ALL_PERMISSIONS : PermissionSet.NO_PERMISSIONS);
		server.getCommands().performPrefixedCommand(stack, command);
		return said;
	}

	static void locate(final ClientGameTestContext context, final TestServerContext server) {
		final int x = X + 400;
		flat(context, server, x);
		// a base (four rods) and a Nanite Beacon
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final ServerPlayer p = player(s);
			ItemStack item = new ItemStack(BaseItems.ITEM);
			final int[][] spots = {{-12, -12}, {12, -12}, {12, 12}, {-12, 12}};
			for (int[] spot : spots) {
				final BlockPos rod = new BlockPos(x + spot[0], GROUND, spot[1]);
				level.setBlockAndUpdate(rod, BaseItems.ROD.defaultBlockState());
				final java.util.UUID id = Rods.placed(level, p, rod, item);
				item = item.copy();
				item.set(BaseItems.ROD_SET, id);
			}
			final BlockPos beacon = new BlockPos(x + 20, GROUND, 20);
			level.setBlockAndUpdate(beacon, Blocks.BEACON.defaultBlockState());
			NaniteBeacons.oldForTest(level, beacon, p, 1);
		});
		context.waitTicks(100);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			log("locate", "as a player, /locate base: " + run(s, p, "locate base", false) + " (expect Your base, its place)");
			log("locate", "as a player, /locate beacon: " + run(s, p, "locate beacon", false) + " (expect Your Nanite Beacon)");
			log("locate", "as a player, /locate structure: " + run(s, p, "locate structure minecraft:village_plains", false) + " (expect it refused)");
			log("locate", "as a player, /locate bases: " + run(s, p, "locate bases", false) + " (expect it refused)");
			log("locate", "as an operator, /locate bases: " + run(s, p, "locate bases", true) + " (expect Every base (1))");
			log("locate", "as an operator, /locate base " + p.getName().getString() + ": " + run(s, p, "locate base " + p.getName().getString(), true)
				+ " (expect their bases (1))");
			log("locate", "as an operator, /locate beacons: " + run(s, p, "locate beacons", true) + " (expect Every Nanite Beacon (1))");
			log("locate", "as an operator, a camp: " + run(s, p, "locate structure nanotechbody:nanite_camp", true) + " (expect x, y, z with a number for y)");
			log("locate", "as an operator, a stronghold: " + run(s, p, "locate structure minecraft:stronghold", true)
				+ " (expect x, y, z, and its end portal room)");
		});
		server.runCommand("fill " + (x - 13) + " " + GROUND + " -13 " + (x + 13) + " " + (GROUND + 2) + " 13 minecraft:air replace nanotechbody:nanite_rod");
		server.runCommand("setblock " + (x + 20) + " " + GROUND + " 20 minecraft:air");
		context.waitTicks(5);
	}

	// ---------------------------------------------------------------- the maxed-out nanites command (Dec 17, for Adam)

	/**
	 * NANOTECH_ONLY=maxnanites: the /give in NANOTECH_MAXCMD (a text file) run from a real command block, as a player would,
	 * then the Nanites it gives absorbed: every suit enchantment (the clashing ones off), the upgrades, the charge, and the 15
	 * things inside (the shulker box full). Pictures: you, and the Nanites tab.
	 */
	static void maxNanites(final ClientGameTestContext context, final TestServerContext server) {
		flat(context, server, X);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(false));
			p.getInventory().clearContent();
		});
		context.waitTicks(10);
		final String command;
		try {
			command = java.nio.file.Files.readString(java.nio.file.Path.of(System.getenv().getOrDefault("NANOTECH_MAXCMD",
				"/home/claude/out/max/max-nanites-command.txt"))).strip();
		} catch (final java.io.IOException e) {
			log("maxnanites", "FAIL: no command file: " + e);
			return;
		}
		log("maxnanites", "the command: " + command.length() + " characters (a command block takes 32,500)");
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final BlockPos at = new BlockPos(X - 3, GROUND, 0);
			level.setBlockAndUpdate(at, Blocks.COMMAND_BLOCK.defaultBlockState());
			if (level.getBlockEntity(at) instanceof net.minecraft.world.level.block.entity.CommandBlockEntity block) {
				block.getCommandBlock().setCommand(command);
				final boolean ran = block.getCommandBlock().performCommand(level);
				final Component said = block.getCommandBlock().getLastOutput();
				log("maxnanites", "a command block ran it: " + ran + ", worked " + block.getCommandBlock().getSuccessCount() + " time(s), it says: "
					+ (said != null ? said.getString() : "nothing") + " (expect true, 1)");
			}
			level.setBlockAndUpdate(at, Blocks.STONE.defaultBlockState());
		});
		context.waitTicks(5);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			int slot = -1;
			for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
				if (p.getInventory().getItem(i).is(nanotechbody.item.NanoItems.NANITES)) {
					slot = i;
				}
			}
			if (slot < 0) {
				log("maxnanites", "FAIL: no Nanites given");
				return;
			}
			final ItemStack nanites = p.getInventory().getItem(slot);
			log("maxnanites", "given: " + nanites.getHoverName().getString() + ", " + nanotechbody.form.SuitEnchants.of(nanites).size()
				+ " enchantments, upgrades " + nanites.get(nanotechbody.item.NanoItems.UPGRADES) + ", charge "
				+ nanites.get(nanotechbody.item.NanoItems.KINETIC_CHARGE) + ", carrying " + nanotechbody.server.InsideServer.carried(nanites).size()
				+ " (expect 38, 1023, 20, 15)");
			p.getInventory().setItem(slot, ItemStack.EMPTY);
			p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, nanites);
			final net.minecraft.world.InteractionResult used = nanites.use(s.overworld(), p, net.minecraft.world.InteractionHand.MAIN_HAND);
			log("maxnanites", "absorbed: " + used + ", nanites in you " + NanoAttachments.get(p).absorbed() + " (expect SUCCESS, true)");
		});
		context.waitTicks(10);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final net.minecraft.world.item.enchantment.ItemEnchantments all = nanotechbody.form.SuitEnchants.of(p);
			final List<String> on = new ArrayList<>();
			final List<String> off = new ArrayList<>();
			for (var entry : all.entrySet()) {
				final String name = entry.getKey().unwrapKey().map(k -> k.identifier().getPath()).orElse("?") + " " + entry.getIntValue();
				(nanotechbody.form.SuitEnchants.isOn(p, entry.getKey()) ? on : off).add(name);
			}
			on.sort(null);
			off.sort(null);
			log("maxnanites", "the suit has " + all.size() + " enchantments (expect 38): " + on.size() + " on, " + off.size() + " off (expect 27, 11)");
			log("maxnanites", "  on: " + String.join(", ", on));
			log("maxnanites", "  off: " + String.join(", ", off));
			final int upgrades = nanotechbody.form.Upgrades.of(p);
			final List<String> levels = new ArrayList<>();
			for (nanotechbody.form.Upgrades.Track track : nanotechbody.form.Upgrades.Track.values()) {
				levels.add(track.id + " " + nanotechbody.form.Upgrades.level(upgrades, track));
			}
			log("maxnanites", "upgrades: " + String.join(", ", levels) + " (expect all 3); kinetic charge " + NanoAttachments.charge(p) + " (expect 20)");
			final nanotechbody.form.Inside inside = nanotechbody.form.Inside.of(p);
			final List<String> kinds = new ArrayList<>();
			for (nanotechbody.form.InsideKind kind : nanotechbody.form.InsideKind.values()) {
				if (inside.has(kind)) {
					kinds.add(kind.name().toLowerCase(Locale.ROOT) + " (" + nanotechbody.form.SuitEnchants.of(inside.get(kind)).size() + ")");
				}
			}
			log("maxnanites", "inside: " + kinds.size() + " of " + nanotechbody.form.InsideKind.values().length + " (expect 15): " + String.join(", ", kinds));
			final ItemStack box = inside.get(nanotechbody.form.InsideKind.SHULKER_BOX);
			final net.minecraft.world.item.component.ItemContainerContents contents = box.get(net.minecraft.core.component.DataComponents.CONTAINER);
			final List<String> held = new ArrayList<>();
			if (contents != null) {
				contents.nonEmptyItemCopyStream().forEach(one -> held.add(one.getCount() + " " + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(one.getItem()).getPath()));
			}
			log("maxnanites", "in the shulker box: " + held.size() + " stacks (expect 27): " + String.join(", ", held));
			log("maxnanites", "left in your inventory: " + p.getInventory().getContainerSize() + " slots, Nanites item kept to take out later: "
				+ (p.getAttached(NanoAttachments.ABSORBED_NANITES) != null) + " (expect true)");
			// the suit on, for the picture
			NanoServer.setForm(p, NanoAttachments.get(p).withSuited(true));
		});
		context.waitTicks(40);
		FixedCamera.set(X + 0.5, GROUND + 1.6, 4.3, 180.0F, 10.0F);
		context.runOnClient(client -> client.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
		context.waitTicks(20);
		ActionScreenshots.snap(context, "maxnanites-1-you");
		FixedCamera.active = false;
		context.runOnClient(client -> client.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
		context.runOnClient(client -> client.gui.setScreen(new nanotechbody.client.NanoScreen(null)));
		context.waitTicks(10);
		context.runOnClient(client -> {
			if (client.gui.screen() instanceof nanotechbody.client.NanoScreen screen) {
				screen.show(nanotechbody.client.NanoScreen.Page.NANITES);
			}
		});
		context.waitTicks(10);
		ActionScreenshots.snap(context, "maxnanites-2-nanites-tab");
		context.runOnClient(client -> client.gui.setScreen(null));
		context.waitTicks(5);
		log("maxnanites", "done");
	}
}
