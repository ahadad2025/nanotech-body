package nanotechbody.test;

import java.util.List;
import nanotechbody.form.Inside;
import nanotechbody.form.InsideKind;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.server.InsideServer;
import nanotechbody.server.NanoServer;
import nanotechbody.server.PocketServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;

/**
 * A shulker box inside is a pocket (NANOTECH_ONLY=pocket, 1.8.0): the button in the inventory and the Inside you page
 * open it as the game's shulker box screen; shift-click both ways, writing straight into the box inside; no box in a
 * box; the box taken out while the pocket's open closes it, and a click on the closed pocket moves nothing (nothing
 * doubles).
 */
final class PocketParts {
	private PocketParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -27600;
	private static final double CX = X + 0.5;

	private static void log(final String text) {
		System.out.println("[nanotech-test] pocket: " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	/** How many of this item the box inside holds. */
	private static int inBox(final ServerPlayer p, final Item item) {
		final ItemStack box = Inside.of(p).get(InsideKind.SHULKER_BOX);
		return box.isEmpty() ? -1 : box.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyItemCopyStream()
			.filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
	}

	private static int carried(final ServerPlayer p, final Item item) {
		int n = 0;
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
			final ItemStack stack = p.getInventory().getItem(i);
			n += stack.is(item) ? stack.getCount() : 0;
			if (stack.has(DataComponents.CONTAINER)) {
				n += stack.get(DataComponents.CONTAINER).nonEmptyItemCopyStream().filter(one -> one.is(item)).mapToInt(ItemStack::getCount).sum();
			}
		}
		return n;
	}

	private static String screen(final net.minecraft.client.Minecraft client) {
		final var screen = client.gui.screen();
		return screen == null ? "none" : screen.getClass().getSimpleName() + " \"" + screen.getTitle().getString() + "\"";
	}

	static void pocket(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand("tp @a " + CX + " " + GROUND + " 0.5 0 0");
		context.waitTicks(40);
		server.runCommand("kill @e[type=!player]");
		server.runCommand("clear @a");
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			if (!NanoAttachments.get(p).absorbed()) {
				NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven());
			}
			final ItemStack box = new ItemStack(Items.DYED_SHULKER_BOX.purple());
			final List<ItemStack> slots = new java.util.ArrayList<>(java.util.Collections.nCopies(27, ItemStack.EMPTY));
			slots.set(0, new ItemStack(Items.DIAMOND, 10));
			slots.set(5, new ItemStack(Items.DIRT, 64));
			box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(slots));
			Inside.set(p, Inside.EMPTY.with(InsideKind.SHULKER_BOX, box));
			p.getInventory().setItem(0, new ItemStack(Items.STONE, 32));
			p.getInventory().setItem(1, new ItemStack(Items.SHULKER_BOX));
		});
		// (the hotbar's third slot, picked on the player's side, the way a player does: the server hears of it; set only on
		// the server's side, the two disagree about what's in hand for every part after this one)
		context.runOnClient(client -> client.player.getInventory().setSelectedSlot(2));
		context.waitTicks(10);

		// 1. the Inside you page has it; the inventory has its button
		context.runOnClient(client -> nanotechbody.client.PowerWheel.openInside(client, client.player));
		context.waitTicks(4);
		context.runOnClient(client -> {
			if (client.gui.screen() instanceof nanotechbody.client.PowerWheel wheel) {
				log("the Inside you page: " + wheel.names() + "; Open the pocket says: " + wheel.describe("Open the pocket"));
			}
			client.gui.setScreen(new InventoryScreen(client.player));
		});
		context.waitTicks(4);
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, true);
			final var widgets = net.fabricmc.fabric.api.client.screen.v1.Screens.getWidgets(client.gui.screen());
			log("the inventory's pocket button: " + widgets.stream().filter(w -> w instanceof nanotechbody.client.PocketButton).count() + " (expect 1)");
		});
		ActionScreenshots.snap(context, "pocket-button");

		// 2. the button opens it: the game's shulker box screen
		context.runOnClient(client -> net.fabricmc.fabric.api.client.screen.v1.Screens.getWidgets(client.gui.screen()).stream()
			.filter(w -> w instanceof nanotechbody.client.PocketButton).findFirst().ifPresent(w -> ((nanotechbody.client.PocketButton) w).onPress(null)));
		context.waitTicks(6);
		context.runOnClient(client -> log("pressing it: the screen " + screen(client) + " (expect ShulkerBoxScreen \"Pocket: Purple Shulker Box\")"));
		server.runOnServer(s -> log("  the world has it open: " + PocketServer.isOpen(player(s))));
		ActionScreenshots.snap(context, "pocket-open");

		// 3. shift-click out (the diamonds), shift-click in (the stone), and a box can't go in
		context.runOnClient(client -> {
			final int id = client.player.containerMenu.containerId;
			client.gameMode.handleContainerInput(id, 0, 0, ContainerInput.QUICK_MOVE, client.player); // the box's first slot
			client.gameMode.handleContainerInput(id, 54, 0, ContainerInput.QUICK_MOVE, client.player); // the hotbar's first (the stone)
			client.gameMode.handleContainerInput(id, 55, 0, ContainerInput.QUICK_MOVE, client.player); // the hotbar's second (a shulker box)
		});
		context.waitTicks(4);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			log("shift-clicks: the box inside now holds diamonds " + inBox(p, Items.DIAMOND) + " (expect 0), stone " + inBox(p, Items.STONE) + " (expect 32), dirt "
				+ inBox(p, Items.DIRT) + " (expect 64); you carry diamonds " + p.getInventory().countItem(Items.DIAMOND) + " (expect 10), the empty box still in the"
				+ " hotbar: " + p.getInventory().getItem(1).getItem() + " (expect shulker_box: no box in a box)");
		});

		// 4. closed and opened again: it's all still there
		context.runOnClient(client -> client.player.closeContainer());
		context.waitTicks(4);
		server.runOnServer(s -> {
			log("closed: open " + PocketServer.isOpen(player(s)) + " (expect false); the box inside: stone " + inBox(player(s), Items.STONE) + ", dirt " + inBox(player(s), Items.DIRT));
			PocketServer.open(player(s));
		});
		context.waitTicks(6);

		// 5. the box taken out while the pocket's open: it closes, and a click on it then moves nothing (nothing doubles)
		final int[] oldId = new int[1];
		context.runOnClient(client -> oldId[0] = client.player.containerMenu.containerId);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			log("before taking it out: stone carried in all " + carried(p, Items.STONE) + " + in the box inside " + inBox(p, Items.STONE));
			InsideServer.takeOut(p, InsideKind.SHULKER_BOX);
			log("taken out: the pocket open " + PocketServer.isOpen(p) + " (expect false); the box in your hand: "
				+ p.getMainHandItem().getHoverName().getString() + " holding stone " + p.getMainHandItem().getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY)
					.nonEmptyItemCopyStream().filter(one -> one.is(Items.STONE)).mapToInt(ItemStack::getCount).sum());
		});
		context.waitTicks(4);
		context.runOnClient(client -> {
			log("  your screen now: " + screen(client));
			client.gameMode.handleContainerInput(oldId[0], 5, 0, ContainerInput.QUICK_MOVE, client.player); // the old pocket's dirt
		});
		context.waitTicks(4);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			log("  a click on the closed pocket's dirt: dirt carried loose " + p.getInventory().countItem(Items.DIRT) + " (expect 0), in all (the box too) "
				+ carried(p, Items.DIRT) + " (expect 64: nothing doubled); stone in all " + carried(p, Items.STONE) + " (expect 32)");
		});

		context.runOnClient(client -> {
			client.gui.setScreen(null);
			ActionScreenshots.setHud(client, false);
			client.player.getInventory().setSelectedSlot(0);
		});
		server.runCommand("clear @a");
		server.runOnServer(s -> Inside.set(player(s), Inside.EMPTY));
		context.waitTicks(5);
	}
}
