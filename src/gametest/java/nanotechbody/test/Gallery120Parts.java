package nanotechbody.test;

import java.util.Locale;
import nanotechbody.client.NanoInput;
import nanotechbody.client.NanoSettings;
import nanotechbody.form.Inside;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.net.NanoPayloads;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * (1.20.0, NANOTECH_ONLY=lines120) The suited forms' light lines: the shield wall, the ball and the bridge made of the
 * suit, at night and at noon, in the suit's own light and in a colored one.
 */
final class Gallery120Parts {
	private Gallery120Parts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -52400;
	private static final double CX = X + 0.5;
	private static final double CZ = 0.5;
	/** The bridge's cliffs: the near one z 0..5, a 6-block gap, the far one after it. */
	private static final int BRIDGE_X = -52800;
	private static final int CLIFF = GROUND + 4;

	private static void log(final String text) {
		System.out.println("[nanotech-test] lines120: " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static boolean suited(final ClientGameTestContext context) {
		return context.computeOnClient(client -> NanoAttachments.get(client.player).suited());
	}

	private static void suit(final ClientGameTestContext context, final boolean on) {
		if (suited(context) != on) {
			context.getInput().pressKey(NanoInput.SUIT_KEY);
		}
		context.waitTicks(50);
		log("suited " + suited(context) + " (expect " + on + ")");
	}

	private static void still(final ClientGameTestContext context) {
		context.runOnClient(client -> {
			client.player.setYBodyRot(0.0F);
			client.player.yBodyRotO = 0.0F;
			client.player.setYHeadRot(0.0F);
			client.player.yHeadRotO = 0.0F;
			client.player.setYRot(0.0F);
			client.player.setXRot(0.0F);
		});
	}

	/** The camera at (dx, y, dz) from (x, ground, z), looking at height {@code at} there. */
	private static void camera(final ClientGameTestContext context, final double x0, final double z0, final double dx, final double y, final double dz,
		final double at, final boolean turn) {
		final double lx = -dx;
		final double lz = -dz;
		final float yaw = (float) Math.toDegrees(Math.atan2(-lx, lz));
		final float pitch = (float) Math.toDegrees(Math.atan2(y - at, Math.hypot(lx, lz)));
		FixedCamera.set(x0 + dx, GROUND + y, z0 + dz, yaw, pitch);
		if (turn) {
			still(context);
		}
		context.waitTicks(4);
	}

	private static void setup(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 0", CX, GROUND, CZ));
		context.waitTicks(40);
		server.runCommand("fill " + (X - 8) + " " + GROUND + " -8 " + (X + 8) + " " + (GROUND + 10) + " 12 minecraft:air");
		server.runCommand("fill " + (X - 8) + " " + (GROUND - 1) + " -8 " + (X + 8) + " " + (GROUND - 1) + " 12 minecraft:grass_block");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("weather clear");
		server.runCommand("gamerule advance_time false");
		server.runCommand("clear @a");
		server.runCommand("effect clear @a");
		server.runCommand("gamemode creative @a");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			if (!NanoAttachments.get(p).absorbed()) {
				NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven());
			}
			Inside.set(p, Inside.EMPTY);
		});
		context.runOnClient(client -> {
			NanoSettings.setSuitColors(0, 0);
			ActionScreenshots.setHud(client, false);
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		});
	}

	/** The wall and the ball, at this time of day, named {@code tag}. */
	private static void wallAndBall(final ClientGameTestContext context, final TestServerContext server, final String tag) {
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 0", CX, GROUND, CZ));
		context.waitTicks(10);
		still(context);
		context.runOnClient(client -> net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(
			new NanoPayloads.Action(NanoPayloads.Action.WALL)));
		context.waitTicks(60);
		camera(context, CX, CZ, 3.2, 1.6, 3.4, 1.0, true);
		ActionScreenshots.snap(context, "lines-" + tag + "-wall");
		camera(context, CX, CZ, 0.4, 1.5, 4.6, 1.3, true);
		ActionScreenshots.snap(context, "lines-" + tag + "-wall-front");
		// a blow from a zombie standing in front of the wall, to its right and low: a ring runs out across it from there
		// (in survival: in creative mode no blow lands at all)
		server.runCommand("gamemode survival @a");
		context.waitTicks(2);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final net.minecraft.world.entity.monster.zombie.Zombie zombie = net.minecraft.world.entity.EntityTypes.ZOMBIE.create(s.overworld(),
				net.minecraft.world.entity.EntitySpawnReason.COMMAND);
			zombie.snapTo(CX + 1.0, GROUND, CZ + 2.6, 180.0F, 0.0F);
			zombie.setNoAi(true);
			s.overworld().addFreshEntity(zombie);
			final boolean hurt = p.hurtServer(s.overworld(), s.overworld().damageSources().mobAttack(zombie), 3.0F);
			log(tag + ": a zombie's blow on the wall soaked up: " + !hurt + ", health " + p.getHealth());
			// (gone before the picture: the ring it started is what's to see)
			zombie.discard();
		});
		context.waitTicks(6);
		context.runOnClient(client -> log(tag + ": rings from hits on the wall so far: " + nanotechbody.client.cloud.WallShape.struckRings));
		ActionScreenshots.snap(context, "lines-" + tag + "-wall-struck");
		server.runCommand("kill @e[type=minecraft:zombie]");
		server.runCommand("gamemode creative @a");
		context.runOnClient(client -> net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(
			new NanoPayloads.Action(NanoPayloads.Action.UNWALL)));
		context.waitTicks(40);
		ActionScreenshots.setFormEverywhere(server, NanoForm.BALL);
		context.waitTicks(50);
		camera(context, CX, CZ, 1.3, 0.9, 1.6, 0.4, true);
		ActionScreenshots.snap(context, "lines-" + tag + "-ball");
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		context.waitTicks(30);
	}

	private static void bridge(final ClientGameTestContext context, final TestServerContext server, final String tag) {
		FixedCamera.active = false;
		server.runCommand("tp @a " + (BRIDGE_X + 0.5) + " " + GROUND + " 8.5 0 0");
		context.waitTicks(40);
		server.runCommand("fill " + (BRIDGE_X - 6) + " " + (GROUND - 3) + " -4 " + (BRIDGE_X + 6) + " " + (CLIFF + 12) + " 30 minecraft:air");
		server.runCommand("fill " + (BRIDGE_X - 6) + " " + (GROUND - 3) + " -4 " + (BRIDGE_X + 6) + " " + (GROUND - 1) + " 30 minecraft:grass_block");
		server.runCommand("fill " + (BRIDGE_X - 2) + " " + GROUND + " 0 " + (BRIDGE_X + 2) + " " + (CLIFF - 1) + " 5 minecraft:stone");
		server.runCommand("fill " + (BRIDGE_X - 2) + " " + GROUND + " 12 " + (BRIDGE_X + 2) + " " + (CLIFF - 1) + " 17 minecraft:stone");
		server.runCommand("tp @a " + (BRIDGE_X + 0.5) + " " + CLIFF + " 5.6 0 25");
		context.waitTicks(30);
		context.getInput().holdKey(options -> options.keyShift);
		context.getInput().holdKey(options -> options.keyUp);
		for (int t = 0; t < 30 && context.computeOnClient(client -> NanoAttachments.get(client.player).form()) != NanoForm.BRIDGE; t++) {
			context.waitTick();
		}
		context.getInput().releaseKey(options -> options.keyShift);
		context.getInput().releaseKey(options -> options.keyUp);
		context.waitTicks(60);
		log(tag + ": bridge form " + context.computeOnClient(client -> NanoAttachments.get(client.player).form()) + " (expect BRIDGE)");
		FixedCamera.set(BRIDGE_X + 0.5 + 6.5, CLIFF + 2.6, 8.5, 90.0F, 16.0F);
		context.waitTicks(6);
		ActionScreenshots.snap(context, "lines-" + tag + "-bridge");
		FixedCamera.set(BRIDGE_X + 0.5, CLIFF + 3.4, 1.5, 0.0F, 30.0F);
		context.waitTicks(6);
		ActionScreenshots.snap(context, "lines-" + tag + "-bridge-along");
		FixedCamera.active = false;
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		context.waitTicks(30);
	}

	static void lines(final ClientGameTestContext context, final TestServerContext server) {
		setup(context, server);
		suit(context, true);
		server.runCommand("time set midnight");
		wallAndBall(context, server, "night");
		bridge(context, server, "night");
		// lights in a dye's color: magenta (3)
		context.runOnClient(client -> NanoSettings.setSuitColors(0, 3));
		context.waitTicks(10);
		wallAndBall(context, server, "night-magenta");
		context.runOnClient(client -> NanoSettings.setSuitColors(0, 0));
		server.runCommand("time set noon");
		wallAndBall(context, server, "noon");
		bridge(context, server, "noon");
		FixedCamera.active = false;
		server.runCommand("gamerule advance_time true");
		log("done");
	}

	private static void pick(final ClientGameTestContext context, final int packed) {
		context.runOnClient(client -> {
			NanoSettings.looks = nanotechbody.form.Looks.clean(packed);
			NanoInput.sendLooks();
		});
		context.waitTicks(10);
	}

	/**
	 * (NANOTECH_ONLY=looks120) The 1.20.0 look choices: each chest light and each kind of eyes close up at night, each glider's
	 * wings from above, and each glide trail behind a glide.
	 */
	static void looks(final ClientGameTestContext context, final TestServerContext server) {
		setup(context, server);
		suit(context, true);
		server.runCommand("time set midnight");
		still(context);
		final String[] chests = {"core", "ring", "triangle", "star", "bar", "none"};
		for (int c = 0; c < chests.length; c++) {
			pick(context, nanotechbody.form.Looks.withChest(0, c));
			camera(context, CX, CZ, 0.25, 1.45, 1.25, 1.3, true);
			ActionScreenshots.snap(context, "looks-chest-" + chests[c]);
		}
		final String[] eyes = {"slits", "round", "band", "angry", "t"};
		for (int e = 0; e < eyes.length; e++) {
			pick(context, nanotechbody.form.Looks.withEyes(0, e));
			camera(context, CX, CZ, 0.0, 1.75, 0.75, 1.72, true);
			ActionScreenshots.snap(context, "looks-eyes-" + eyes[e]);
		}
		pick(context, 0);
		server.runCommand("time set noon");
		server.runCommand("gamemode survival @a");
		// each glider's wings, then each trail, in a real glide from up high, the camera flying alongside
		final String[] wings = {"swept", "bat", "bird", "jet"};
		final String[] trails = {"wisps", "ribbons", "sparks", "none"};
		for (int k = 0; k < wings.length + trails.length; k++) {
			final boolean trail = k >= wings.length;
			final String name = trail ? "trail-" + trails[k - wings.length] : "wings-" + wings[k];
			pick(context, trail ? nanotechbody.form.Looks.withTrail(0, k - wings.length) : nanotechbody.form.Looks.withWings(0, k));
			server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 12", CX + k * 40.0, GROUND + 70, CZ - 60.0));
			context.waitTicks(3);
			context.runOnClient(client -> NanoInput.send(new NanoPayloads.Action(NanoPayloads.Action.GLIDE)));
			context.waitTicks(trail ? 30 : 20);
			final double[] off = trail ? new double[] {1.2, 1.4, -6.5} : new double[] {0.3, 4.2, -0.9};
			for (int tick = 0; tick < 4; tick++) {
				context.runOnClient(client -> {
					final net.minecraft.world.phys.Vec3 at = client.player.position().add(0.0, 0.3, 0.0);
					final net.minecraft.world.phys.Vec3 eye = at.add(off[0], off[1], off[2]);
					final net.minecraft.world.phys.Vec3 d = at.subtract(eye);
					FixedCamera.set(eye.x, eye.y, eye.z, (float) Math.toDegrees(Math.atan2(-d.x, d.z)),
						(float) Math.toDegrees(-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z))));
				});
				context.waitTick();
			}
			context.runOnClient(client -> log(String.format(Locale.ROOT, "%s: form %s (expect GLIDER), speed %.1f", name,
				NanoAttachments.get(client.player).form(), client.player.getDeltaMovement().length() * 20.0)));
			ActionScreenshots.snap(context, "looks-" + name);
			FixedCamera.active = false;
			server.runOnServer(s -> {
				player(s).stopFallFlying();
				NanoServer.setForm(player(s), NanoAttachments.get(player(s)).withForm(NanoForm.HUMAN));
			});
			server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 0", CX, GROUND, CZ));
			context.waitTicks(20);
		}
		server.runCommand("gamemode creative @a");
		pick(context, 0);
		server.runCommand("gamerule advance_time true");
		log("looks done");
	}

	/** (NANOTECH_ONLY=lookfit120) Each page of Your look (1.22.0: three): every choice clear of Done, and each page's name fitting its button. */
	static void lookFit(final ClientGameTestContext context, final TestServerContext server) {
		context.runOnClient(client -> client.gui.setScreen(new nanotechbody.client.LookScreen(null)));
		context.waitTicks(10);
		final String[] pages = {"Suit", "Lights & wings", "Extras"};
		for (int page = 0; page < pages.length; page++) {
			final int number = page + 1;
			context.runOnClient(client -> {
				final net.minecraft.client.gui.screens.Screen screen = client.gui.screen();
				if (number == 1) {
					for (var child : screen.children()) {
						if (child instanceof net.minecraft.client.gui.components.Button button && java.util.Arrays.asList(pages).contains(button.getMessage().getString())) {
							log(String.format(java.util.Locale.ROOT, "Your look, the page button %s: its name %d wide, the button %d (expect the first <= the second - 4)",
								button.getMessage().getString(), client.font.width(button.getMessage()), button.getWidth()));
						}
					}
				}
				int lowest = 0;
				int done = Integer.MAX_VALUE;
				int choices = 0;
				for (var child : screen.children()) {
					if (!(child instanceof net.minecraft.client.gui.components.AbstractWidget widget)) {
						continue;
					}
					final String text = widget.getMessage().getString();
					if (text.equals("Done")) {
						done = widget.getY();
					} else if (widget.getX() > screen.width / 3 && widget.getY() > 40 && !text.startsWith("Preview")) {
						lowest = Math.max(lowest, widget.getY() + widget.getHeight());
						choices++;
					}
				}
				log(String.format(java.util.Locale.ROOT, "Your look, page %d at %dx%d: %d choices, the last ends at %d, Done starts at %d (expect the first <= the second)",
					number, screen.width, screen.height, choices, lowest, done));
			});
			ActionScreenshots.snap(context, "lookfit-page" + number);
			if (page + 1 < pages.length) {
				final String next = pages[page + 1];
				context.runOnClient(client -> client.gui.screen().children().stream()
					.filter(w -> w instanceof net.minecraft.client.gui.components.Button button && button.getMessage().getString().equals(next))
					.findFirst().ifPresent(w -> ((net.minecraft.client.gui.components.Button) w).onPress(null)));
				context.waitTicks(5);
			}
		}
		context.runOnClient(client -> client.gui.setScreen(null));
		log("lookfit done");
	}
}
