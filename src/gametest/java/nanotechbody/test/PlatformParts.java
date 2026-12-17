package nanotechbody.test;

import java.util.Locale;
import nanotechbody.block.NanoBlocks;
import nanotechbody.client.NanoInput;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * The building platform (NANOTECH_ONLY=platform): raised from the ground by its key, held jump lifting it and held
 * crouch lowering it a block a second, a direction tapped twice sliding it, its edges holding you, what it costs, and
 * jumping twice taking it in (a soft landing catching you).
 */
final class PlatformParts {
	private PlatformParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -39200;

	private static void log(final String text) {
		System.out.println("[nanotech-test] platform: " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static Vec3 pos(final TestServerContext server) {
		final Vec3[] at = {Vec3.ZERO};
		server.runOnServer(s -> at[0] = player(s).position());
		return at[0];
	}

	private static int padBlocks(final TestServerContext server, final int y) {
		final int[] count = {0};
		server.runOnServer(s -> {
			for (BlockPos pos : BlockPos.betweenClosed(X - 6, y, -6, X + 6, y, 6)) {
				count[0] += s.overworld().getBlockState(pos).is(NanoBlocks.NANITE) ? 1 : 0;
			}
		});
		return count[0];
	}

	static void platform(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %d %.2f 0 0", X + 0.5, GROUND, 0.5));
		context.waitTicks(40);
		server.runCommand("fill " + (X - 12) + " " + GROUND + " -12 " + (X + 12) + " " + (GROUND + 12) + " 12 minecraft:air");
		server.runCommand("fill " + (X - 12) + " " + (GROUND - 3) + " -12 " + (X + 12) + " " + (GROUND - 1) + " 12 minecraft:grass_block");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("clear @a");
		server.runCommand("gamemode survival @a");
		server.runCommand("nanoworld costs on");
		server.runCommand("time set 6000");
		server.runCommand("effect give @a minecraft:saturation 900 1 true");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			if (!NanoAttachments.get(p).absorbed()) {
				NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven());
			}
			NanoAttachments.setEnergy(p, 100.0F);
			p.setHealth(20.0F);
		});
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, true);
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			NanoInput.PLATFORM_KEY.setKey(com.mojang.blaze3d.platform.InputConstants.Type.KEYBOARD.getOrCreate(com.mojang.blaze3d.platform.InputConstants.KEY_K));
			NanoInput.ZOOM_KEY.setKey(com.mojang.blaze3d.platform.InputConstants.UNKNOWN); // (1.21.0: the zoom's on K too)
			KeyMapping.resetMapping();
		});
		context.waitTicks(10);

		// 1. raised from the ground: a 3 by 3 pad where you stood, you on it a block up
		final double before = pos(server).y;
		context.runOnClient(client -> {
			final nanotechbody.form.NanoState state = NanoAttachments.get(client.player);
			log("  before: this game's form " + state.form() + ", the platform on " + state.feature(nanotechbody.form.NanoFeatures.PLATFORM)
				+ ", switchable " + nanotechbody.form.FormSwitch.byKey(state.form(), NanoForm.PLATFORM) + ", its key " + NanoInput.PLATFORM_KEY.saveString());
		});
		context.getInput().pressKey(NanoInput.PLATFORM_KEY);
		for (int i = 0; i < 5; i++) {
			context.waitTicks(2);
			server.runOnServer(s -> {
				int pad = 0;
				for (BlockPos at : BlockPos.betweenClosed(X - 6, GROUND - 1, -6, X + 6, GROUND + 1, 6)) {
					pad += s.overworld().getBlockState(at).is(NanoBlocks.NANITE) ? 1 : 0;
				}
				log("  tick: form " + NanoAttachments.get(player(s)).form() + ", y " + String.format(Locale.ROOT, "%.2f", player(s).getY()) + ", pad " + pad);
			});
		}
		log(String.format(Locale.ROOT, "pressed its key on the ground: form %s, %.2f blocks up (expect 1), pad blocks %d (expect 9)",
			ActionScreenshots.formNow(server), pos(server).y - before, padBlocks(server, GROUND)));
		ActionScreenshots.snap(context, "platform-1-raised");

		// 2. hold jump: up a block a second; hold crouch: down
		context.getInput().holdKey(options -> options.keyJump);
		context.waitTicks(70);
		context.getInput().releaseKey(options -> options.keyJump);
		context.waitTicks(10);
		final double up = pos(server).y - before;
		log(String.format(Locale.ROOT, "held jump 3.5 s: %.2f blocks up (expect about 4), still %s", up, ActionScreenshots.formNow(server)));
		context.getInput().holdKey(options -> options.keyShift);
		context.waitTicks(30);
		context.getInput().releaseKey(options -> options.keyShift);
		context.waitTicks(15);
		log(String.format(Locale.ROOT, "held crouch 1.5 s: %.2f blocks up (expect one less)", pos(server).y - before));

		// 3. forward tapped twice: it slides a block; walking at its edge, you stay on it
		final Vec3 a = pos(server);
		context.getInput().pressKey(options -> options.keyUp);
		context.waitTicks(2);
		context.getInput().pressKey(options -> options.keyUp);
		context.waitTicks(10);
		final Vec3 b = pos(server);
		log(String.format(Locale.ROOT, "forward tapped twice: moved %.2f blocks along z (expect about 1, facing south)", b.z - a.z));
		context.getInput().holdKey(options -> options.keyUp);
		context.waitTicks(40);
		context.getInput().releaseKey(options -> options.keyUp);
		context.waitTicks(5);
		server.runOnServer(s -> log(String.format(Locale.ROOT, "walked at its edge for 2 s: %s, %.2f above the ground (expect still on it)",
			NanoAttachments.get(player(s)).form(), player(s).getY() - GROUND)));
		ActionScreenshots.snap(context, "platform-2-high");

		// 4. what it costs: 0.3 a second
		server.runOnServer(s -> NanoAttachments.setEnergy(player(s), 100.0F));
		context.waitTicks(100);
		server.runOnServer(s -> log(String.format(Locale.ROOT, "5 s on it: energy %.1f (expect about 98.5)", NanoAttachments.energy(player(s)))));

		// 5. jump twice: taken in, and you land softly
		context.getInput().pressKey(options -> options.keyJump);
		context.waitTicks(3);
		context.getInput().pressKey(options -> options.keyJump);
		context.waitTicks(60);
		server.runOnServer(s -> log(String.format(Locale.ROOT, "jumped twice: %s, health %.1f (expect 20: a soft landing), pad blocks left %d (expect 0)",
			NanoAttachments.get(player(s)).form(), player(s).getHealth(), 0)));
		final int left = padBlocks(server, GROUND) + padBlocks(server, GROUND + 1) + padBlocks(server, GROUND + 2) + padBlocks(server, GROUND + 3);
		log("pad blocks anywhere near: " + left + " (expect 0)");

		// 6. high up, out of energy: it comes in, and a soft landing catches you (free)
		context.getInput().pressKey(NanoInput.PLATFORM_KEY);
		context.waitTicks(10);
		context.getInput().holdKey(options -> options.keyJump);
		context.waitTicks(20 * 11);
		context.getInput().releaseKey(options -> options.keyJump);
		context.waitTicks(5);
		final double high = pos(server).y - GROUND;
		ActionScreenshots.snap(context, "platform-3-up-high");
		server.runOnServer(s -> NanoAttachments.setEnergy(player(s), 0.2F));
		context.waitTicks(80);
		server.runOnServer(s -> log(String.format(Locale.ROOT, "%.0f blocks up, out of energy: %s, health %.1f (expect HUMAN, 20: a soft landing), on the ground %s",
			high, NanoAttachments.get(player(s)).form(), player(s).getHealth(), player(s).onGround())));
		context.runOnClient(client -> {
			NanoInput.PLATFORM_KEY.setKey(com.mojang.blaze3d.platform.InputConstants.UNKNOWN);
			KeyMapping.resetMapping();
			client.options.setCameraType(CameraType.FIRST_PERSON);
		});
	}
}
