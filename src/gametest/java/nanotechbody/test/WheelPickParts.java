package nanotechbody.test;

import java.util.Locale;
import nanotechbody.client.NanoInput;
import nanotechbody.client.PowerWheel;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.form.NanoForm;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.level.ServerPlayer;

/**
 * The power wheel and a real mouse (NANOTECH_ONLY=wheelpick; 1.16.1): held open, the pointer onto a power and off it
 * again (into the middle, out past the ring, and moved off the way a hand does), and what letting go then picks.
 */
final class WheelPickParts {
	private WheelPickParts() {
	}

	private static void log(final String text) {
		System.out.println("[nanotech-test] wheelpick: " + text);
	}

	private static String pointed(final ClientGameTestContext context) {
		return context.computeOnClient(client -> client.gui.screen() instanceof PowerWheel wheel
			? wheel.pointedNow() + (wheel.pointedNow() >= 0 ? " (" + wheel.names().get(wheel.pointedNow()) + ")" : "") : "no wheel");
	}

	static void wheelPick(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> {
			final ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven().withFeatures(NanoFeatures.ALL).withChill(0L));
		});
		context.runOnClient(client -> {
			client.options.setCameraType(CameraType.FIRST_PERSON);
			ActionScreenshots.setHud(client, true);
		});
		context.waitTicks(10);
		for (int round = 0; round < 3; round++) {
			context.getInput().holdKey(NanoInput.WHEEL_KEY);
			context.waitTicks(8);
			final double scale = context.computeOnClient(client -> client.getWindow().getGuiScale());
			final int[] slot = context.computeOnClient(client -> client.gui.screen() instanceof PowerWheel wheel ? wheel.slotAt(2) : new int[] {0, 0});
			final int[] middle = context.computeOnClient(client -> new int[] {client.getWindow().getGuiScaledWidth() / 2, client.getWindow().getGuiScaledHeight() / 2});
			context.getInput().setCursorPos(slot[0] * scale, slot[1] * scale);
			context.waitTicks(4);
			log("round " + round + ": pointer on the third power: pointing at " + pointed(context) + " (expect 2)");
			if (round == 0) {
				ActionScreenshots.snap(context, "wheelpick-1-on-a-power");
				context.getInput().setCursorPos(middle[0] * scale, middle[1] * scale);
				context.waitTicks(4);
				log("  moved to the middle: pointing at " + pointed(context) + " (expect -1)");
				ActionScreenshots.snap(context, "wheelpick-2-off-it");
			} else if (round == 1) {
				// off the way a hand moves it: a few small steps outward, past the ring
				for (int i = 0; i < 8; i++) {
					context.getInput().moveCursor(0.0, -12.0 * scale);
					context.waitTicks(1);
				}
				context.waitTicks(3);
				log("  moved out past the ring in small steps: pointing at " + pointed(context) + " (expect -1)");
			} else {
				context.getInput().moveCursor(60.0 * scale, 0.0);
				context.waitTicks(1);
				log("  moved off sideways and let go the next moment: pointing at " + pointed(context) + " (expect -1)");
			}
			final NanoForm before = context.computeOnClient(client -> NanoAttachments.get(client.player).form());
			context.getInput().releaseKey(NanoInput.WHEEL_KEY);
			context.waitTicks(10);
			context.runOnClient(client -> {
				final net.minecraft.network.chat.Component said = ((nanotechbody.client.mixin.HudAccessor) client.gui.hud).nanotech$getOverlayMessage();
				log(String.format(Locale.ROOT, "  let go: wheel %s, form %s -> %s (expect no change), on screen: %s",
					client.gui.screen() instanceof PowerWheel ? "still open" : "closed", before, NanoAttachments.get(client.player).form(),
					said == null ? "-" : said.getString()));
			});
			context.runOnClient(client -> client.gui.setScreen(null));
			context.waitTicks(10);
		}
		// "Wheel keeps your pick" on (off unless you switch it on): off a power, it stays picked; the middle lets go of it
		context.runOnClient(client -> nanotechbody.client.NanoSettings.wheelKeepsPick = true);
		context.getInput().holdKey(NanoInput.WHEEL_KEY);
		context.waitTicks(8);
		final double scale = context.computeOnClient(client -> client.getWindow().getGuiScale());
		final int[] slot = context.computeOnClient(client -> client.gui.screen() instanceof PowerWheel wheel ? wheel.slotAt(2) : new int[] {0, 0});
		final int[] middle = context.computeOnClient(client -> new int[] {client.getWindow().getGuiScaledWidth() / 2, client.getWindow().getGuiScaledHeight() / 2});
		// (straight out from the ring's middle through that power, so the way out crosses no other power on any layout)
		final double[] out = context.computeOnClient(client -> {
			if (!(client.gui.screen() instanceof PowerWheel wheel) || wheel.names().size() < 2) {
				return new double[] {0.0, -1.0};
			}
			double x = 0.0;
			double y = 0.0;
			final int count = wheel.names().size();
			for (int i = 0; i < count; i++) {
				x += wheel.slotAt(i)[0] / (double) count;
				y += wheel.slotAt(i)[1] / (double) count;
			}
			final double length = Math.max(1.0E-6, Math.hypot(slot[0] - x, slot[1] - y));
			return new double[] {(slot[0] - x) / length, (slot[1] - y) / length};
		});
		context.getInput().setCursorPos(slot[0] * scale, slot[1] * scale);
		context.waitTicks(4);
		for (int i = 0; i < 8; i++) {
			context.getInput().moveCursor(out[0] * 12.0 * scale, out[1] * 12.0 * scale);
			context.waitTicks(1);
		}
		context.waitTicks(3);
		log("keeps your pick, on: moved out past the ring: pointing at " + pointed(context) + " (expect 2)");
		context.getInput().setCursorPos(middle[0] * scale, middle[1] * scale);
		context.waitTicks(4);
		log("  back to the middle: pointing at " + pointed(context) + " (expect -1)");
		context.getInput().releaseKey(NanoInput.WHEEL_KEY);
		context.waitTicks(10);
		context.runOnClient(client -> {
			nanotechbody.client.NanoSettings.wheelKeepsPick = false;
			client.gui.setScreen(null);
		});
	}
}
