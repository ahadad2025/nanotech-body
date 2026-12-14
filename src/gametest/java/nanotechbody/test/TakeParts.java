package nanotechbody.test;

import java.util.Locale;
import nanotechbody.client.look.TakeLook;
import nanotechbody.form.Inside;
import nanotechbody.form.InsideKind;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.server.InsideServer;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Taking things in and out, as it looks (NANOTECH_ONLY=takefx, 1.8.0): a diamond sword lifting off the palm and spiralling up
 * the arm, coming back out printing in the hand, a swap, and the same in first person. Frames every two ticks.
 */
final class TakeParts {
	private TakeParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -29600;
	private static final double CX = X + 0.5;

	private static void log(final String text) {
		System.out.println("[nanotech-test] take: " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	static void take(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand("tp @a " + CX + " " + GROUND + " 0.5 0 0");
		context.waitTicks(40);
		server.runCommand("fill " + (X - 6) + " " + GROUND + " -6 " + (X + 6) + " " + (GROUND + 5) + " 6 minecraft:air");
		server.runCommand("fill " + (X - 6) + " " + (GROUND - 1) + " -6 " + (X + 6) + " " + (GROUND - 1) + " 6 minecraft:grass_block");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("time set 6000");
		server.runCommand("clear @a");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			if (!NanoAttachments.get(p).absorbed()) {
				NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven());
			}
			Inside.set(p, Inside.EMPTY);
			p.getInventory().setSelectedSlot(0);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
		});
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, false);
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		});
		context.waitTicks(10);
		// from in front and to the right of you (the sword hand)
		FixedCamera.set(CX - 1.6, GROUND + 1.6, 0.5 + 2.4, -146.0F, 8.0F);
		context.runOnClient(client -> {
			client.player.setYBodyRot(0.0F);
			client.player.yBodyRotO = 0.0F;
		});
		context.waitTicks(3);
		ActionScreenshots.snap(context, "take-before");

		// 1. in
		server.runOnServer(s -> InsideServer.takeIn(player(s)));
		frames(context, "take-in", 13);
		server.runOnServer(s -> log(String.format(Locale.ROOT, "after taking it in: inside %s, in hand %s (expect a diamond sword, nothing)",
			Inside.of(player(s)).get(InsideKind.SWORD).getHoverName().getString(), player(s).getMainHandItem().getHoverName().getString())));
		context.waitTicks(10);

		// 2. out
		server.runOnServer(s -> InsideServer.takeOut(player(s), InsideKind.SWORD));
		context.waitTick();
		context.runOnClient(client -> log("printing: the sword hidden in your hand " + TakeLook.hidesHeld(client.player, false) + " (expect true)"));
		frames(context, "take-out", 12);
		context.runOnClient(client -> log("after: hidden " + TakeLook.hidesHeld(client.player, false) + " (expect false), in hand "
			+ client.player.getMainHandItem().getHoverName().getString()));
		context.waitTicks(10);

		// 3. a swap: an iron sword in hand, the diamond one inside
		server.runOnServer(s -> {
			Inside.set(player(s), Inside.EMPTY.with(InsideKind.SWORD, new ItemStack(Items.DIAMOND_SWORD)));
			player(s).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
		});
		context.waitTicks(5);
		server.runOnServer(s -> InsideServer.takeIn(player(s)));
		frames(context, "take-swap", 12);
		server.runOnServer(s -> log(String.format(Locale.ROOT, "after the swap: inside %s, in hand %s (expect an iron sword, a diamond sword)",
			Inside.of(player(s)).get(InsideKind.SWORD).getHoverName().getString(), player(s).getMainHandItem().getHoverName().getString())));
		context.waitTicks(10);

		// 4. first person: the iron sword out of the hand and in, then back out
		FixedCamera.active = false;
		context.runOnClient(client -> {
			client.options.setCameraType(CameraType.FIRST_PERSON);
			client.player.setXRot(10.0F);
		});
		context.waitTicks(5);
		server.runOnServer(s -> {
			Inside.set(player(s), Inside.EMPTY);
			player(s).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GOLDEN_AXE));
		});
		context.waitTicks(10);
		server.runOnServer(s -> InsideServer.takeIn(player(s)));
		frames(context, "take-fp-in", 12);
		context.waitTicks(10);
		server.runOnServer(s -> InsideServer.takeOut(player(s), InsideKind.AXE));
		frames(context, "take-fp-out", 12);
		context.runOnClient(client -> log("first person, after: in hand " + client.player.getMainHandItem().getHoverName().getString() + ", effects going "
			+ TakeLook.going()));
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		server.runOnServer(s -> {
			Inside.set(player(s), Inside.EMPTY);
			player(s).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		});
		context.waitTicks(5);
	}

	/** A picture every other tick. */
	private static void frames(final ClientGameTestContext context, final String name, final int count) {
		for (int k = 0; k < count; k++) {
			ActionScreenshots.snap(context, String.format(Locale.ROOT, "%s-%02d", name, k));
			context.waitTicks(2);
		}
	}
}
