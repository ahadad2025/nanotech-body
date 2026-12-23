package nanotechbody.test;

import java.util.List;
import java.util.Locale;
import nanotechbody.client.pickup.PickupScreen;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.form.NanoForm;
import nanotechbody.net.NanoPayloads;
import nanotechbody.pickup.PickupFilter;
import nanotechbody.server.JunkServer;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;

/**
 * What your nanites pick up (NANOTECH_ONLY=pickup), 1.19.5: the screen (a group, brushes, a click, a drag, a shift-click
 * range, a right-click flip, the search; pictures), then the rules in the world: what's left alone isn't drawn in but is
 * still picked up by walking over it, unless that's switched off (and with nanites out, walking over it always picks it
 * up); and what's painted Eat is eaten past one stack with Eating on.
 */
final class PickupParts {
	private PickupParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -41600;

	private static void log(final String text) {
		System.out.println("[nanotech-test] pickup: " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	/** Moves the mouse to a point on the screen given in GUI coordinates. */
	private static void cursor(final ClientGameTestContext context, final int[] at) {
		final double scale = context.computeOnClient(client -> client.getWindow().getGuiScale());
		context.getInput().setCursorPos(at[0] * scale, at[1] * scale);
		context.waitTicks(1);
	}

	private static PickupScreen screen(final ClientGameTestContext context) {
		return context.computeOnClient(client -> client.gui.screen() instanceof PickupScreen screen ? screen : null);
	}

	private static String names(final List<Item> items) {
		final StringBuilder out = new StringBuilder();
		for (Item item : items) {
			out.append(out.isEmpty() ? "" : ", ").append(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getPath());
		}
		return out.toString();
	}

	private static int itemsNear(final ServerLevel level, final double x, final double z, final Item item) {
		int count = 0;
		for (ItemEntity entity : level.getEntitiesOfClass(ItemEntity.class, new AABB(x - 6, GROUND - 2, z - 6, x + 6, GROUND + 4, z + 6))) {
			if (entity.getItem().is(item)) {
				count += entity.getItem().getCount();
			}
		}
		return count;
	}

	private static void drop(final TestServerContext server, final Item item, final int count, final double x, final double z) {
		server.runOnServer(s -> {
			final ItemEntity entity = new ItemEntity(s.overworld(), x, GROUND + 0.1, z, new ItemStack(item, count));
			entity.setDeltaMovement(0, 0, 0);
			entity.setPickUpDelay(10);
			s.overworld().addFreshEntity(entity);
		});
	}

	static void pickup(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %d %.2f 0 0", X + 0.5, GROUND, 0.5));
		context.waitTicks(40);
		server.runCommand("fill " + (X - 12) + " " + GROUND + " -12 " + (X + 12) + " " + (GROUND + 6) + " 12 minecraft:air");
		server.runCommand("fill " + (X - 12) + " " + (GROUND - 3) + " -12 " + (X + 12) + " " + (GROUND - 1) + " 12 minecraft:stone");
		server.runCommand("kill @e[type=item]");
		server.runCommand("gamemode survival @a");
		server.runCommand("time set 6000");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			if (!NanoAttachments.get(p).absorbed()) {
				NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven());
			}
			p.getInventory().clearContent();
			p.setAttached(NanoAttachments.PICKUP, PickupFilter.DEFAULT);
		});
		context.waitTicks(10);

		// 1. the screen
		context.runOnClient(client -> client.gui.setScreen(new PickupScreen(null)));
		context.waitTicks(10);
		cursor(context, new int[] {2, 2});
		context.waitTicks(2);
		ActionScreenshots.snap(context, "pickup-1-everything");
		context.runOnClient(client -> screen(context).showGroup(2));
		context.waitTicks(4);
		final PickupScreen screen = screen(context);
		log("the Junk group shows " + screen.shownForTest().size() + " kinds, first " + names(screen.shownForTest().subList(0, 3))
			+ " (expect cobblestone, cobbled_deepslate, dirt)");
		// the Leave brush, then a click on the first
		cursor(context, screen.brushCenter(PickupFilter.LEAVE));
		context.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		cursor(context, screen.slotCenter(0));
		context.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		log("clicked cobblestone with Leave: " + screen.filterForTest().mode(Items.COBBLESTONE) + " (expect 1)");
		// a drag across the next three
		cursor(context, screen.slotCenter(1));
		context.getInput().holdMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(1);
		for (int i = 2; i <= 3; i++) {
			cursor(context, screen.slotCenter(i));
		}
		context.getInput().releaseMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		final List<Item> shown = screen.shownForTest();
		log("dragged over 1-3: " + screen.filterForTest().mode(shown.get(1)) + screen.filterForTest().mode(shown.get(2))
			+ screen.filterForTest().mode(shown.get(3)) + " (expect 111), the 5th untouched " + screen.filterForTest().mode(shown.get(4)) + " (expect 0)");
		// shift-click the 9th: 3 to 8 painted
		context.getInput().holdShift();
		context.waitTicks(1);
		cursor(context, screen.slotCenter(8));
		context.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		context.getInput().releaseShift();
		context.waitTicks(2);
		int painted = 0;
		for (int i = 0; i <= 8; i++) {
			painted += screen.filterForTest().mode(shown.get(i)) == PickupFilter.LEAVE ? 1 : 0;
		}
		log("shift-clicked the 9th: " + painted + " of the first 9 left alone (expect 9)");
		// right-click flips the first back
		cursor(context, screen.slotCenter(0));
		context.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT);
		context.waitTicks(2);
		log("right-clicked cobblestone: " + screen.filterForTest().mode(Items.COBBLESTONE) + " (expect 0)");
		cursor(context, new int[] {2, 2});
		context.waitTicks(3);
		ActionScreenshots.snap(context, "pickup-2-junk-painted");
		// the Eat brush on gravel
		cursor(context, screen.brushCenter(PickupFilter.EAT));
		context.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		final int gravel = screen.shownForTest().indexOf(Items.GRAVEL);
		cursor(context, screen.slotCenter(gravel));
		context.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		log("gravel painted Eat: " + screen.filterForTest().mode(Items.GRAVEL) + " (expect 2)");
		// the search, in Everything
		context.runOnClient(client -> {
			screen(context).showGroup(0);
			screen(context).searchFor("diamond");
		});
		cursor(context, new int[] {2, 2});
		context.waitTicks(3);
		log("searched \"diamond\": " + screen(context).shownForTest().size() + " kinds, has the diamond " + screen(context).shownForTest().contains(Items.DIAMOND)
			+ " (expect true)");
		ActionScreenshots.snap(context, "pickup-3-search");
		context.runOnClient(client -> {
			screen(context).searchFor("");
			screen(context).showGroup(5);
		});
		context.waitTicks(3);
		ActionScreenshots.snap(context, "pickup-4-not-picked");
		context.runOnClient(client -> client.gui.setScreen(null));
		context.waitTicks(10);
		server.runOnServer(s -> {
			final PickupFilter got = PickupFilter.of(player(s));
			log("sent to the world: leaving " + got.leaving() + " (expect 7), eating gravel " + got.eats(Items.GRAVEL) + " (expect true), cobblestone picked up "
				+ (got.mode(Items.COBBLESTONE) == PickupFilter.PICK_UP) + " (expect true)");
		});

		// 2. in the world: dirt left alone, a diamond drawn in
		context.runOnClient(client -> ClientPlayNetworking.send(new NanoPayloads.PickupSet(new PickupFilter(List.of(Items.DIRT), List.of(), false))));
		context.waitTicks(5);
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %d %.2f 0 0", X + 0.5, GROUND, 0.5));
		drop(server, Items.DIRT, 3, X + 2.9, 0.5);
		drop(server, Items.DIAMOND, 1, X + 0.5, 3.0);
		context.waitTicks(50);
		server.runOnServer(s -> log("2.5 blocks off after a while: dirt on the ground " + itemsNear(s.overworld(), X, 0, Items.DIRT) + " (expect 3), diamond carried "
			+ player(s).getInventory().countItem(Items.DIAMOND) + " (expect 1)"));
		// walking over it still picks it up
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %d %.2f 0 0", X + 2.9, GROUND, 0.5));
		context.waitTicks(20);
		server.runOnServer(s -> log("walked over the dirt: carried " + player(s).getInventory().countItem(Items.DIRT) + " (expect 3)"));
		// unless that's switched off
		context.runOnClient(client -> ClientPlayNetworking.send(new NanoPayloads.PickupSet(new PickupFilter(List.of(Items.DIRT), List.of(), true))));
		context.waitTicks(5);
		drop(server, Items.DIRT, 2, X + 2.9, 0.5);
		context.waitTicks(40);
		server.runOnServer(s -> log("walking over it switched to leave it: still on the ground " + itemsNear(s.overworld(), X, 0, Items.DIRT) + " (expect 2)"));
		// nanites out: plain Minecraft, picked up
		server.runOnServer(s -> NanoServer.setForm(player(s), NanoAttachments.get(player(s)).withAbsorbed(false)));
		context.waitTicks(30);
		server.runOnServer(s -> log("nanites out, standing on it: carried " + player(s).getInventory().countItem(Items.DIRT) + " (expect 5)"));
		server.runOnServer(s -> NanoServer.setForm(player(s), NanoAttachments.get(player(s)).withAbsorbed(true)));
		context.waitTicks(5);

		// 3. eaten: cobblestone past one stack, with Eating on
		context.runOnClient(client -> ClientPlayNetworking.send(new NanoPayloads.PickupSet(new PickupFilter(List.of(), List.of(Items.COBBLESTONE), false))));
		context.runOnClient(client -> ClientPlayNetworking.send(new NanoPayloads.Toggle(NanoFeatures.JUNK, true)));
		server.runOnServer(s -> player(s).getInventory().add(new ItemStack(Items.COBBLESTONE, 64)));
		context.waitTicks(5);
		drop(server, Items.COBBLESTONE, 5, X + 2.9, 0.5);
		context.waitTicks(40);
		server.runOnServer(s -> log("cobblestone with a stack carried: eaten today " + JunkServer.eatenToday(player(s), Items.COBBLESTONE)
			+ " (expect 5), carried " + player(s).getInventory().countItem(Items.COBBLESTONE) + " (expect 64)"));
		context.runOnClient(client -> ClientPlayNetworking.send(new NanoPayloads.Toggle(NanoFeatures.JUNK, false)));
		server.runOnServer(s -> player(s).setAttached(NanoAttachments.PICKUP, PickupFilter.DEFAULT));
		server.runCommand("kill @e[type=item]");
		context.waitTicks(2);
	}
}
