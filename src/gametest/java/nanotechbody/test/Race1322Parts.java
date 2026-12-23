package nanotechbody.test;

import nanotechbody.client.cloud.CloudRegistry;
import nanotechbody.form.NanoAttachments;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.level.ServerPlayer;

/**
 * 1.32.2's check (NANOTECH_ONLY=race1322): the world's word that there are nanites in you comes between two ticks, and the very next picture is
 * drawn before the game's clock moves on. The cubes have to fly in all the same.
 */
final class Race1322Parts {
	private Race1322Parts() {
	}

	static void race(final ClientGameTestContext context, final TestServerContext server) {
		for (int round = 0; round < 2; round++) {
			server.runOnServer(s -> {
				final ServerPlayer p = s.getPlayerList().getPlayers().get(0);
				NanoAttachments.set(p, NanoAttachments.get(p).withAbsorbed(false));
			});
			context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
			context.waitTicks(40);
			final boolean between = round == 0;
			context.takeScreenshot("race-" + round + "-before");
			// between two ticks: this client hears of it, and draws at once
			context.runOnClient(client -> NanoAttachments.set(client.player, NanoAttachments.get(client.player).withAbsorbed(true)));
			if (!between) {
				context.waitTick();
			}
			context.takeScreenshot("race-" + round + "-first");
			server.runOnServer(s -> {
				final ServerPlayer p = s.getPlayerList().getPlayers().get(0);
				NanoAttachments.set(p, NanoAttachments.get(p).withAbsorbed(true));
			});
			context.waitTicks(3);
			context.takeScreenshot("race-" + round + "-flying");
			final String now = context.computeOnClient(client -> CloudRegistry.describe(client.player.getId()));
			System.out.println("[nanotech-test] race1322: " + (now.contains("cloud=none") ? "FAIL" : "PASS") + " the cubes fly in when it's heard "
				+ (between ? "between two ticks" : "just before a tick") + " (" + now + ")");
			context.waitTicks(60);
		}
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
	}

	/**
	 * (NANOTECH_ONLY=toolarmor1322) A pickaxe made of your hand while you wear a chestplate: one pickaxe, made of your arm, with the sleeve
	 * drawn back; and your own face as a picture (/nano say :face) while you wear a helmet.
	 */
	static void toolArmor(final ClientGameTestContext context, final TestServerContext server) {
		final int x = -170;
		final int ground = ActionScreenshots.GROUND;
		server.runCommand("forceload add " + (x - 8) + " -8 " + (x + 8) + " 16");
		server.runCommand("clear @a");
		server.runOnServer(s -> {
			final ServerPlayer p = s.getPlayerList().getPlayers().get(0);
			NanoAttachments.set(p, NanoAttachments.get(p).withAbsorbed(true).withSuited(false));
		});
		final String[][] worn = {{"none", ""}, {"diamond", "minecraft:diamond_chestplate"}, {"gold", "minecraft:golden_chestplate"}, {"suit", ""}};
		for (String[] one : worn) {
			server.runCommand("item replace entity @p armor.chest with " + (one[1].isEmpty() ? "minecraft:air" : one[1]));
			server.runOnServer(s -> {
				final ServerPlayer p = s.getPlayerList().getPlayers().get(0);
				NanoAttachments.set(p, NanoAttachments.get(p).withSuited(one[0].equals("suit")));
			});
			server.runCommand("tp @a " + (x + 0.5) + " " + ground + " 0.5 0 4");
			context.waitTicks(30);
			server.runCommand("fill " + (x - 3) + " " + ground + " -2 " + (x + 3) + " " + (ground + 3) + " 6 minecraft:air");
			server.runCommand("setblock " + x + " " + (ground + 1) + " 2 minecraft:obsidian");
			FixedCamera.holdAttack = true;
			FixedCamera.set(x - 1.4, ground + 1.7, 1.3, -90.0F, 14.0F);
			context.runOnClient(client -> {
				client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
				ActionScreenshots.setHud(client, false);
			});
			context.waitTicks(4);
			context.getInput().holdKey(options -> options.keyAttack);
			for (int frame = 0; frame < 14; frame++) {
				if (frame % 3 == 1) {
					context.takeScreenshot("toolarmor-" + one[0] + "-" + frame);
				}
				context.waitTick();
			}
			context.getInput().releaseKey(options -> options.keyAttack);
			context.waitTicks(20);
		}
		FixedCamera.holdAttack = false;
	}

	/** (NANOTECH_ONLY=face1322) Your own face as a picture (/nano say :face): with a helmet on it's still your face. */
	static void face(final ClientGameTestContext context, final TestServerContext server) {
		final int x = -170;
		final int ground = ActionScreenshots.GROUND;
		server.runCommand("forceload add " + (x - 8) + " -8 " + (x + 8) + " 16");
		server.runCommand("tp @a " + (x + 0.5) + " " + ground + " 0.5 0 0");
		context.waitTicks(30);
		server.runCommand("fill " + (x - 3) + " " + ground + " -2 " + (x + 3) + " " + (ground + 3) + " 6 minecraft:air");
		context.runOnClient(client -> {
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			ActionScreenshots.setHud(client, false);
		});
		// your own face as a picture, with a helmet on
		server.runOnServer(s -> {
			final ServerPlayer p = s.getPlayerList().getPlayers().get(0);
			NanoAttachments.set(p, NanoAttachments.get(p).withAbsorbed(true).withSuited(false));
		});
		for (String helmet : new String[] {"minecraft:air", "minecraft:diamond_helmet"}) {
			server.runCommand("item replace entity @p armor.head with " + helmet);
			context.waitTicks(20);
			ActionScreenshots.typeCommand(context, "/nano emote face");
			FixedCamera.set(x + 0.5, ground + 2.2, 5.5, 180.0F, 4.0F);
			context.waitTicks(50);
			context.takeScreenshot("sayface-" + (helmet.endsWith("air") ? "bare" : "helmet"));
			ActionScreenshots.typeCommand(context, "/nano emote face");
			context.waitTicks(40);
		}
		FixedCamera.active = false;
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
	}
}
