package nanotechbody.test;

import java.util.Locale;
import nanotechbody.client.NanoInput;
import nanotechbody.client.NanoScreen;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.Upgrades;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/**
 * The mod's screens at three screen sizes (NANOTECH_ONLY=screenlook, 1.19.0): the powers screen's tabs (each from the
 * top, and scrolled to its end when it has more), Your look, What counts as junk and the Handbook.
 */
final class ScreenLookParts {
	private ScreenLookParts() {
	}

	/** The left Ctrl key's modifier bit (the game reads keys the SDL way now: left and right each have their own). */
	private static final int CONTROL = 0x40;

	private static void log(final String text) {
		System.out.println("[nanotech-test] screenlook: " + text);
	}

	private static NanoScreen screen(final net.minecraft.client.Minecraft client) {
		return client.gui.screen() instanceof NanoScreen screen ? screen : null;
	}

	static void screenLook(final ClientGameTestContext context, final TestServerContext server) {
		WheelLookParts.setup(context, server);
		// (some upgrades fed, and food for the next ones, so the Nanites tab shows both)
		server.runOnServer(s -> {
			final ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			int packed = Upgrades.with(Upgrades.of(p), Upgrades.Track.CAPACITY, 2);
			packed = Upgrades.with(packed, Upgrades.Track.REFILL, 1);
			packed = Upgrades.with(packed, Upgrades.Track.TOUGHNESS, 3);
			p.setAttached(NanoAttachments.UPGRADES, packed);
		});
		server.runCommand("give @a minecraft:diamond 9");
		server.runCommand("give @a minecraft:gold_block 1");
		context.waitTicks(10);
		for (WheelLookParts.Size size : WheelLookParts.SIZES) {
			WheelLookParts.size(context, size);
			context.getInput().pressKey(NanoInput.MENU_KEY);
			context.waitTicks(10);
			for (NanoScreen.Page page : NanoScreen.Page.values()) {
				context.runOnClient(client -> {
					if (screen(client) != null) {
						screen(client).show(page);
					}
				});
				context.waitTicks(4);
				final String name = page.name().toLowerCase(Locale.ROOT);
				final int[] scroll = context.computeOnClient(client -> screen(client) != null
					? new int[] {screen(client).listRows(), screen(client).listMaxScroll()} : new int[] {-1, -1});
				log(String.format(Locale.ROOT, "%s, %s: %d rows, %d more to scroll", size.name(), name, scroll[0], scroll[1]));
				ActionScreenshots.snap(context, "screenlook-" + size.name() + "-" + name);
				if (scroll[1] > 0) {
					context.runOnClient(client -> screen(client).scrollToEnd());
					context.waitTicks(3);
					ActionScreenshots.snap(context, "screenlook-" + size.name() + "-" + name + "-end");
				}
			}
			// Ctrl + Tab goes on to the next tab, and round
			context.runOnClient(client -> {
				if (screen(client) != null) {
					screen(client).show(NanoScreen.Page.LOOK);
				}
			});
			context.waitTicks(2);
			// (the test's own keyboard sends no modifiers with a key: the event a player's Ctrl + Tab makes, straight to the screen)
			context.runOnClient(client -> {
				if (screen(client) != null) {
					screen(client).keyPressed(new net.minecraft.client.input.KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_TAB, 0, CONTROL, false));
				}
			});
			context.waitTicks(2);
			log(size.name() + ": Ctrl + Tab from Look: " + context.computeOnClient(client -> screen(client) != null ? screen(client).page().name() : "no screen")
				+ " (expect POWERS)");
			// the screens it opens
			context.runOnClient(client -> client.gui.setScreen(new nanotechbody.client.LookScreen(screen(client))));
			context.waitTicks(10);
			ActionScreenshots.snap(context, "screenlook-" + size.name() + "-your-look");
			context.runOnClient(client -> client.gui.setScreen(new nanotechbody.client.pickup.PickupScreen(null)));
			context.waitTicks(6);
			ActionScreenshots.snap(context, "screenlook-" + size.name() + "-junk");
			context.runOnClient(client -> client.gui.setScreen(new nanotechbody.client.HandbookScreen()));
			context.waitTicks(6);
			ActionScreenshots.snap(context, "screenlook-" + size.name() + "-handbook");
			// a base's screen, and a Nanite Beacon's (as the world sends them: a formed dome with friends let in, and people near)
			context.runOnClient(client -> nanotechbody.client.base.BaseScreen.open(new nanotechbody.base.BaseScreenServer.View(
				new nanotechbody.base.BaseScreenServer.Head(new java.util.UUID(1L, 2L), "Player0", true, true, true, 1, 1, 4, 32, 24, 1, 0),
				java.util.List.of(new nanotechbody.base.BaseScreenServer.Who(new java.util.UUID(3L, 4L), "Alex"),
					new nanotechbody.base.BaseScreenServer.Who(new java.util.UUID(5L, 6L), "Sam")),
				java.util.List.of(new nanotechbody.base.BaseScreenServer.Who(new java.util.UUID(7L, 8L), "Robin")))));
			context.waitTicks(6);
			ActionScreenshots.snap(context, "screenlook-" + size.name() + "-base");
			context.runOnClient(client -> {
				// (a Nanite Beacon's screen as the server fills it in: a full pyramid, three powers paid, a custom effect)
				final nanotechbody.beacon.NaniteBeaconMenu menu = new nanotechbody.beacon.NaniteBeaconMenu(0, client.player.getInventory());
				final int[] data = {4, 0b100111, 1, 1, nanotechbody.beacon.NaniteBeaconMenu.encode(net.minecraft.world.effect.MobEffects.NIGHT_VISION), 0, 0, 0, 0, 0};
				for (int i = 0; i < data.length; i++) {
					menu.setData(i, data[i]);
				}
				client.gui.setScreen(new nanotechbody.client.base.NaniteBeaconScreen(menu, client.player.getInventory(),
					net.minecraft.network.chat.Component.literal("Nanite Beacon (Player0's)")));
			});
			context.waitTicks(6);
			ActionScreenshots.snap(context, "screenlook-" + size.name() + "-beacon");
			// the pause menu (its Nanotech Body button) and the inventory (the pocket's button: a shulker box is inside)
			context.runOnClient(client -> client.gui.setScreen(new net.minecraft.client.gui.screens.PauseScreen(true)));
			context.waitTicks(6);
			ActionScreenshots.snap(context, "screenlook-" + size.name() + "-pause");
			context.runOnClient(client -> client.gui.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(client.player)));
			context.waitTicks(6);
			ActionScreenshots.snap(context, "screenlook-" + size.name() + "-inventory");
			context.runOnClient(client -> client.gui.setScreen(null));
			context.waitTicks(6);
		}
		context.getInput().resizeWindow(1280, 720);
		context.runOnClient(client -> {
			client.options.guiScale().set(0);
			client.resizeGui();
		});
		server.runCommand("clear @a");
		server.runOnServer(s -> {
			final ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			nanotechbody.form.Inside.set(p, nanotechbody.form.Inside.EMPTY);
			nanotechbody.form.SuitEnchants.set(p, ItemEnchantments.EMPTY);
			p.removeAttached(NanoAttachments.UPGRADES);
		});
		context.waitTicks(10);
		log("done");
	}
}
