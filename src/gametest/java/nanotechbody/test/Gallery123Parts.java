package nanotechbody.test;

import java.util.Locale;
import nanotechbody.client.NanoInput;
import nanotechbody.client.NanoSettings;
import nanotechbody.form.Inside;
import nanotechbody.form.LooksMore;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * (1.23.0) Footsteps of light (NANOTECH_ONLY=steps123) and the visor's clock, biome name and threat ping (visor123).
 */
final class Gallery123Parts {
	private Gallery123Parts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -54000;
	private static final double CX = X + 0.5;
	private static final double CZ = 0.5;

	private static void log(final String part, final String text) {
		System.out.println("[nanotech-test] " + part + ": " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static boolean suited(final ClientGameTestContext context) {
		return context.computeOnClient(client -> NanoAttachments.get(client.player).suited());
	}

	private static void suit(final ClientGameTestContext context, final boolean on, final String part) {
		if (suited(context) != on) {
			context.getInput().pressKey(NanoInput.SUIT_KEY);
		}
		context.waitTicks(50);
		log(part, "suited " + suited(context) + " (expect " + on + ")");
	}

	private static void face(final ClientGameTestContext context, final float yaw) {
		context.runOnClient(client -> {
			client.player.setYBodyRot(yaw);
			client.player.yBodyRotO = yaw;
			client.player.setYHeadRot(yaw);
			client.player.yHeadRotO = yaw;
			client.player.setYRot(yaw);
			client.player.yRotO = yaw;
			client.player.setXRot(0.0F);
			client.player.xRotO = 0.0F;
		});
	}

	private static void setup(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 0", CX, GROUND, CZ));
		context.waitTicks(40);
		server.runCommand("fill " + (X - 10) + " " + GROUND + " -14 " + (X + 10) + " " + (GROUND + 20) + " 40 minecraft:air");
		server.runCommand("fill " + (X - 10) + " " + (GROUND - 1) + " -14 " + (X + 10) + " " + (GROUND - 1) + " 40 minecraft:grass_block");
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
			NanoSettings.hints = false;
			ActionScreenshots.setHud(client, false);
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		});
	}

	private static void pickMore(final ClientGameTestContext context, final int packed) {
		context.runOnClient(client -> {
			NanoSettings.looksMore = LooksMore.clean(packed);
			NanoInput.sendLooks();
		});
		context.waitTicks(10);
	}

	private static int seenMore(final TestServerContext server) {
		final int[] seen = {0};
		server.runOnServer(s -> seen[0] = LooksMore.of(player(s)));
		return seen[0];
	}

	private static int made(final ClientGameTestContext context) {
		return context.computeOnClient(client -> nanotechbody.client.look.FootstepLook.made());
	}

	/** Walks south (holding forward, or with crouch or sprint too) for this many ticks, the camera following from behind and above. */
	private static void walk(final ClientGameTestContext context, final int ticks, final boolean crouch, final boolean sprint, final String snapName,
		final int snapAt) {
		face(context, 0.0F);
		if (crouch) {
			context.getInput().holdKey(options -> options.keyShift);
		}
		if (sprint) {
			context.getInput().holdKey(options -> options.keySprint);
		}
		context.getInput().holdKey(options -> options.keyUp);
		for (int t = 0; t < ticks; t++) {
			context.runOnClient(client -> {
				final double x = client.player.getX();
				final double y = client.player.getY();
				final double z = client.player.getZ();
				FixedCamera.set(x + 2.2, y + 2.4, z - 3.2, (float) Math.toDegrees(Math.atan2(-(-2.2), 3.2)), 32.0F);
			});
			if (snapName != null && t == snapAt) {
				ActionScreenshots.snap(context, snapName);
			} else {
				context.waitTick();
			}
		}
		context.getInput().releaseKey(options -> options.keyUp);
		if (sprint) {
			context.getInput().releaseKey(options -> options.keySprint);
		}
		if (crouch) {
			context.getInput().releaseKey(options -> options.keyShift);
		}
	}

	/**
	 * (NANOTECH_ONLY=steps123) At night, suited, in survival: walking with each kind of footsteps (prints, sparks, ripples),
	 * the steps they leave and pictures; running; crouching (none); not suited (none); and the world keeping the choice.
	 */
	static void steps(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "steps123";
		setup(context, server);
		server.runCommand("time set midnight");
		suit(context, true, part);
		server.runCommand("gamemode survival @a");
		final String[] names = {"none", "prints", "sparks", "ripples"};
		for (int k = 1; k < names.length; k++) {
			pickMore(context, LooksMore.withSteps(0, k));
			final int seen = LooksMore.steps(seenMore(server));
			server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 0", CX, GROUND, CZ - 10.0));
			context.waitTicks(10);
			final int before = made(context);
			final double startZ = context.computeOnClient(client -> client.player.getZ());
			walk(context, 36, false, false, "steps-" + names[k], k == 1 ? 35 : 20);
			final int after = made(context);
			final double walked = context.computeOnClient(client -> client.player.getZ()) - startZ;
			log(part, String.format(Locale.ROOT, "%s: the world has %d (expect %d); walked %.1f blocks, %d steps (expect about one every 0.8)", names[k],
				seen, k, walked, after - before));
			if (k == 1) {
				// the prints stay a few seconds: the trail from behind, a moment later
				context.waitTicks(10);
				ActionScreenshots.snap(context, "steps-prints-trail");
			}
			FixedCamera.active = false;
		}
		// running: a longer stride
		pickMore(context, LooksMore.withSteps(0, LooksMore.STEPS_RIPPLES));
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 0", CX, GROUND, CZ - 10.0));
		context.waitTicks(10);
		int before = made(context);
		double startZ = context.computeOnClient(client -> client.player.getZ());
		walk(context, 30, false, true, "steps-ripples-running", 22);
		log(part, String.format(Locale.ROOT, "running: walked %.1f blocks, %d steps (expect about one every 1.15)",
			context.computeOnClient(client -> client.player.getZ()) - startZ, made(context) - before));
		FixedCamera.active = false;
		// crouching: none
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 0", CX, GROUND, CZ - 10.0));
		context.waitTicks(10);
		before = made(context);
		startZ = context.computeOnClient(client -> client.player.getZ());
		walk(context, 40, true, false, null, 0);
		log(part, String.format(Locale.ROOT, "crouching: walked %.1f blocks, %d steps (expect 0)",
			context.computeOnClient(client -> client.player.getZ()) - startZ, made(context) - before));
		FixedCamera.active = false;
		// not suited: none
		suit(context, false, part);
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 0", CX, GROUND, CZ - 10.0));
		context.waitTicks(10);
		before = made(context);
		walk(context, 30, false, false, null, 0);
		log(part, String.format(Locale.ROOT, "not suited: %d steps (expect 0)", made(context) - before));
		FixedCamera.active = false;
		pickMore(context, 0);
		server.runCommand("gamemode creative @a");
		server.runCommand("time set noon");
		server.runCommand("gamerule advance_time true");
		log(part, "done");
	}

	private static Mob spawn(final MinecraftServer server, final double x, final double z) {
		final Mob mob = EntityTypes.ZOMBIE.create(server.overworld(), EntitySpawnReason.COMMAND);
		mob.snapTo(x, GROUND, z, 0.0F, 0.0F);
		mob.setNoAi(true);
		mob.setPersistenceRequired();
		mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
		server.overworld().addFreshEntity(mob);
		mob.setTarget(player(server));
		return mob;
	}

	/**
	 * (NANOTECH_ONLY=visor123) Suited, first person: the visor's clock at a few times of day; the name of a biome you come into
	 * (a patch of desert made with /fillbiome); a threat arrow's ping, and none with the ping switched off or the clock.
	 */
	static void visor(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "visor123";
		setup(context, server);
		server.runCommand("time set noon");
		suit(context, true, part);
		context.runOnClient(client -> {
			client.options.setCameraType(CameraType.FIRST_PERSON);
			ActionScreenshots.setHud(client, true);
			NanoSettings.visorClock = true;
			NanoSettings.threatPing = true;
			NanoSettings.threats = true;
		});
		face(context, 0.0F);
		for (String[] time : new String[][] {{"noon", "12:00"}, {"midnight", "00:00"}, {"day", "07:00"}, {"night", "19:00"}}) {
			server.runCommand("time set " + time[0]);
			context.waitTicks(3);
			context.runOnClient(client -> log(part, String.format(Locale.ROOT, "time set %s: the visor's clock %s (expect %s)", time[0],
				nanotechbody.client.look.SuitHud.clock(client), time[1])));
		}
		server.runCommand("time set noon");
		// a patch of desert just south: walk into it
		server.runCommand(String.format(Locale.ROOT, "fillbiome %d %d %d %d %d %d minecraft:desert", X - 8, GROUND - 4, 8, X + 8, GROUND + 12, 30));
		server.runCommand(String.format(Locale.ROOT, "fill %d %d %d %d %d %d minecraft:sand", X - 8, GROUND - 1, 8, X + 8, GROUND - 1, 30));
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 0", CX, GROUND, CZ));
		context.waitTicks(100);
		context.runOnClient(client -> client.gui.hud.getChat().clearMessages(false));
		context.runOnClient(client -> log(part, "in the plains: the visor names " + nanotechbody.client.look.SuitHud.biomeName()));
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 0", CX, GROUND, CZ + 12.0));
		context.waitTicks(30);
		context.runOnClient(client -> client.gui.hud.getChat().clearMessages(false));
		context.waitTicks(2);
		context.runOnClient(client -> log(part, "come into the desert: the visor names " + nanotechbody.client.look.SuitHud.biomeName() + " (expect DESERT)"));
		ActionScreenshots.snap(context, "visor-desert");
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 0", CX, GROUND, CZ));
		context.waitTicks(20);
		// a threat coming up: one ping
		server.runCommand("gamemode survival @a");
		final int pings0 = context.computeOnClient(client -> nanotechbody.client.look.ThreatArrows.pings());
		server.runOnServer(s -> spawn(s, CX, CZ - 10.0));
		context.waitTicks(30);
		final int pings1 = context.computeOnClient(client -> nanotechbody.client.look.ThreatArrows.pings());
		log(part, String.format(Locale.ROOT, "a zombie after you, behind: %d ping (expect 1)", pings1 - pings0));
		// switched off: none for the next one
		context.runOnClient(client -> NanoSettings.threatPing = false);
		server.runOnServer(s -> spawn(s, CX + 6.0, CZ - 8.0));
		context.waitTicks(30);
		final int pings2 = context.computeOnClient(client -> nanotechbody.client.look.ThreatArrows.pings());
		log(part, String.format(Locale.ROOT, "the ping switched off, another zombie: %d pings (expect 0), %d arrows (expect 2)", pings2 - pings1,
			context.computeOnClient(client -> nanotechbody.client.look.ThreatArrows.drawn())));
		context.runOnClient(client -> {
			NanoSettings.threatPing = true;
			NanoSettings.visorClock = false;
		});
		context.waitTicks(2);
		context.runOnClient(client -> log(part, "the clock switched off: " + nanotechbody.client.look.SuitHud.clock(client) + " (expect null)"));
		context.runOnClient(client -> NanoSettings.visorClock = true);
		server.runCommand("kill @e[type=!player]");
		server.runCommand("gamemode creative @a");
		server.runCommand(String.format(Locale.ROOT, "fillbiome %d %d %d %d %d %d minecraft:plains", X - 8, GROUND - 4, 8, X + 8, GROUND + 12, 30));
		context.runOnClient(client -> {
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			ActionScreenshots.setHud(client, false);
		});
		server.runCommand("gamerule advance_time true");
		log(part, "done");
	}

	/** (NANOTECH_ONLY=colors123) Any color: the picker screen, a palette color for the plates and one for the lights, what the world keeps, and the suit in them. */
	static void colors(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "colors123";
		setup(context, server);
		server.runCommand("time set noon");
		suit(context, true, part);
		final int plates = nanotechbody.form.SuitColors.paletteIndex(11, 9);
		final int lights = nanotechbody.form.SuitColors.paletteIndex(1, 11);
		context.runOnClient(client -> client.gui.setScreen(new nanotechbody.client.ColorPickerScreen(null, true)));
		context.waitTicks(5);
		context.runOnClient(client -> ((nanotechbody.client.ColorPickerScreen) client.gui.screen()).pick(plates));
		context.waitTicks(5);
		ActionScreenshots.snap(context, "colors-picker");
		context.runOnClient(client -> {
			client.gui.setScreen(new nanotechbody.client.ColorPickerScreen(null, false));
		});
		context.waitTicks(3);
		context.runOnClient(client -> ((nanotechbody.client.ColorPickerScreen) client.gui.screen()).pick(lights));
		context.waitTicks(10);
		context.runOnClient(client -> client.gui.setScreen(null));
		final int[] world = {0};
		server.runOnServer(s -> world[0] = nanotechbody.form.SuitColors.of(player(s)));
		context.runOnClient(client -> log(part, String.format(Locale.ROOT, "picked plates %d and lights %d: this game has %d, %d; the world has %d, %d (expect %d, %d)",
			plates, lights, NanoSettings.suitPlates, NanoSettings.suitLights, nanotechbody.form.SuitColors.plates(world[0]),
			nanotechbody.form.SuitColors.lights(world[0]), plates, lights)));
		log(part, String.format(Locale.ROOT, "the plates' paint %06X, the lights' %06X", nanotechbody.form.SuitColors.plateTint(plates),
			nanotechbody.form.SuitColors.lightColor(lights)));
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 0", CX, GROUND, CZ));
		context.waitTicks(10);
		face(context, 0.0F);
		final float yaw = (float) Math.toDegrees(Math.atan2(0.6, -2.4));
		FixedCamera.set(CX + 0.6, GROUND + 1.3, CZ + 2.4, yaw, 6.0F);
		context.waitTicks(10);
		ActionScreenshots.snap(context, "colors-suit");
		FixedCamera.active = false;
		context.runOnClient(client -> NanoSettings.setSuitColors(0, 0));
		context.waitTicks(5);
		log(part, "done");
	}

	/**
	 * (NANOTECH_ONLY=lookfix123) The look fixes: the etching on your back, visible now (suited, a sword, a pickaxe and a bow
	 * inside); the glider in bat wings with an elytra inside (the pick wins); and Your look's preview showing example things
	 * inside when there's nothing in you, and the wings from above.
	 */
	static void lookFix(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "lookfix123";
		setup(context, server);
		server.runCommand("time set noon");
		server.runOnServer(s -> nanotechbody.form.Inside.set(player(s), nanotechbody.form.Inside.EMPTY
			.with(nanotechbody.form.InsideKind.SWORD, new ItemStack(Items.DIAMOND_SWORD))
			.with(nanotechbody.form.InsideKind.PICKAXE, new ItemStack(Items.IRON_PICKAXE))
			.with(nanotechbody.form.InsideKind.BOW, new ItemStack(Items.BOW))
			.with(nanotechbody.form.InsideKind.ELYTRA, new ItemStack(Items.ELYTRA))));
		context.runOnClient(client -> {
			NanoSettings.looks = nanotechbody.form.Looks.withWings(nanotechbody.form.Looks.withShowing(0, nanotechbody.form.Looks.ETCHED),
				nanotechbody.form.Looks.WINGS_BAT);
			NanoInput.sendLooks();
		});
		context.waitTicks(10);
		for (boolean on : new boolean[] {false, true}) {
			suit(context, on, part);
			server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 0", CX, GROUND, CZ));
			context.waitTicks(6);
			face(context, 0.0F);
			FixedCamera.set(CX + 0.4, GROUND + 1.35, CZ - 1.9, (float) Math.toDegrees(Math.atan2(-0.4, 1.9)), 4.0F);
			context.waitTicks(10);
			ActionScreenshots.snap(context, "etched-" + (on ? "suited" : "unsuited"));
			FixedCamera.active = false;
		}
		// gliding, an elytra inside, bat wings picked
		server.runCommand("gamemode survival @a");
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 0", CX, GROUND + 30, CZ));
		context.waitTicks(3);
		ActionScreenshots.jumpOnceFalling(context);
		context.waitTicks(12);
		context.runOnClient(client -> {
			log(part, "gliding: form " + NanoAttachments.get(client.player).form());
			final double x = client.player.getX();
			final double y = client.player.getY();
			final double z = client.player.getZ();
			FixedCamera.set(x, y + 4.0, z - 2.0, 0.0F, 62.0F);
		});
		context.waitTicks(2);
		ActionScreenshots.snap(context, "glider-bat-with-elytra");
		FixedCamera.active = false;
		server.runCommand("gamemode creative @a");
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 0", CX, GROUND, CZ));
		context.waitTicks(30);
		// Your look, nothing inside: the examples, and the wings from above
		server.runOnServer(s -> nanotechbody.form.Inside.set(player(s), nanotechbody.form.Inside.EMPTY));
		context.waitTicks(5);
		context.runOnClient(client -> client.gui.setScreen(new nanotechbody.client.LookScreen(null)));
		context.waitTicks(10);
		context.runOnClient(client -> {
			NanoSettings.looks = nanotechbody.form.Looks.withShowing(NanoSettings.looks, nanotechbody.form.Looks.SPIKES);
			final var drawn = nanotechbody.client.look.InsideOnBody.preview(client.player, NanoSettings.looks, true);
			log(part, "the preview with nothing inside shows " + (drawn == null ? 0 : drawn.items().size()) + " things (expect 4)");
		});
		context.waitTicks(10);
		ActionScreenshots.snap(context, "look-preview-examples");
		context.runOnClient(client -> ((nanotechbody.client.LookScreen) client.gui.screen()).showPage(1));
		context.waitTicks(10);
		ActionScreenshots.snap(context, "look-wings-from-above");
		context.runOnClient(client -> {
			client.gui.setScreen(null);
			NanoSettings.looks = 0;
			NanoInput.sendLooks();
		});
		context.waitTicks(5);
		log(part, "done");
	}

	/**
	 * (NANOTECH_ONLY=grab123) The grapple arm locking on: a zombie 20 blocks away, aimed 3 degrees off (locked on), 12 degrees off
	 * (not); a villager right under the crosshair with a zombie beside it (the zombie); a villager alone, 3 degrees off (not:
	 * peaceful mobs need aiming at); then a real right-click 3 degrees off a zombie, reeling it in.
	 */
	static void grab(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "grab123";
		setup(context, server);
		server.runCommand("time set noon");
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> {
			final var p = s.getPlayerList().getPlayers().get(0);
			nanotechbody.server.NanoServer.setForm(p, nanotechbody.form.NanoAttachments.get(p).withAbsorbed(true).withStarterGiven()
				.withFeatures(nanotechbody.form.NanoFeatures.ALL).withChill(0L));
		});
		final int[] zombie = {0};
		final int[] villager = {0};
		server.runOnServer(s -> {
			zombie[0] = spawn(s, CX, CZ + 20.0).getId();
			final net.minecraft.world.entity.npc.villager.Villager v = EntityTypes.VILLAGER.create(s.overworld(), EntitySpawnReason.COMMAND);
			v.snapTo(CX - 14.0, GROUND, CZ + 14.0, 0.0F, 0.0F);
			v.setNoAi(true);
			s.overworld().addFreshEntity(v);
			villager[0] = v.getId();
		});
		context.waitTicks(20);
		context.runOnClient(client -> {
			final var player = client.player;
			final net.minecraft.world.phys.Vec3 eye = player.getEyePosition();
			for (float off : new float[] {0.0F, 3.0F, 12.0F}) {
				final var target = client.level.getEntity(zombie[0]).getBoundingBox().getCenter();
				final double yaw = Math.atan2(-(target.x - eye.x), target.z - eye.z) + Math.toRadians(off);
				final double pitch = -Math.atan2(target.y - eye.y, Math.hypot(target.x - eye.x, target.z - eye.z));
				final net.minecraft.world.phys.Vec3 look = net.minecraft.world.phys.Vec3.directionFromRotation((float) Math.toDegrees(pitch), (float) Math.toDegrees(yaw));
				final var got = nanotechbody.form.YankRules.aim(player, eye, look, null, true, true);
				log(part, String.format(Locale.ROOT, "the zombie, %.0f degrees off: %s (expect %s)", off, got == null ? "nothing" : got.getType().getDescription().getString(),
					off < 10.0F ? "Zombie" : "nothing"));
			}
			// the villager, alone (the zombie far off to the side), right at it and 3 degrees off
			for (float off : new float[] {0.0F, 3.0F}) {
				final var target = client.level.getEntity(villager[0]).getBoundingBox().getCenter();
				final double yaw = Math.atan2(-(target.x - eye.x), target.z - eye.z) + Math.toRadians(off);
				final double pitch = -Math.atan2(target.y - eye.y, Math.hypot(target.x - eye.x, target.z - eye.z));
				final net.minecraft.world.phys.Vec3 look = net.minecraft.world.phys.Vec3.directionFromRotation((float) Math.toDegrees(pitch), (float) Math.toDegrees(yaw));
				final var got = nanotechbody.form.YankRules.aim(player, eye, look, null, true, true);
				log(part, String.format(Locale.ROOT, "the villager, %.0f degrees off: %s (expect %s)", off, got == null ? "nothing" : got.getType().getDescription().getString(),
					off < 1.0F ? "Villager" : "nothing"));
			}
		});
		// a zombie beside the villager: aimed right at the villager, the arm goes for the zombie
		server.runOnServer(s -> spawn(s, CX - 12.8, CZ + 14.0));
		context.waitTicks(10);
		context.runOnClient(client -> {
			final var player = client.player;
			final net.minecraft.world.phys.Vec3 eye = player.getEyePosition();
			final var target = client.level.getEntity(villager[0]).getBoundingBox().getCenter();
			final var got = nanotechbody.form.YankRules.aim(player, eye, target.subtract(eye).normalize(), null, true, true);
			log(part, "right at the villager, a zombie beside it: " + (got == null ? "nothing" : got.getType().getDescription().getString()) + " (expect Zombie)");
		});
		// for real: the grab 3 degrees off the zombie in front (it can move now, but slowly: so it's the arm that brings it)
		server.runOnServer(s -> {
			final var z = (Mob) s.overworld().getEntity(zombie[0]);
			z.setNoAi(false);
			z.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS, 400, 9));
		});
		context.runOnClient(client -> {
			final var player = client.player;
			final var target = client.level.getEntity(zombie[0]).getBoundingBox().getCenter();
			final net.minecraft.world.phys.Vec3 eye = player.getEyePosition();
			final float yaw = (float) Math.toDegrees(Math.atan2(-(target.x - eye.x), target.z - eye.z)) + 3.0F;
			player.setYRot(yaw);
			player.setXRot((float) -Math.toDegrees(Math.atan2(target.y - eye.y, Math.hypot(target.x - eye.x, target.z - eye.z))));
		});
		context.waitTicks(3);
		final double before = context.computeOnClient(client -> client.player.distanceTo(client.level.getEntity(zombie[0])));
		context.runOnClient(client -> {
			final var got = nanotechbody.form.YankRules.aim(client.player, client.player.getEyePosition(), client.player.getViewVector(1.0F), null, true, true);
			if (got != null) {
				nanotechbody.client.NanoInput.send(new nanotechbody.net.NanoPayloads.Yank(got.getId()));
				nanotechbody.client.NanoInput.send(new nanotechbody.net.NanoPayloads.Action(nanotechbody.net.NanoPayloads.Action.YANK_PULL));
				nanotechbody.client.NanoInput.send(new nanotechbody.net.NanoPayloads.Action(nanotechbody.net.NanoPayloads.Action.UNYANK));
			}
		});
		context.waitTicks(60);
		context.runOnClient(client -> {
			final var z = client.level.getEntity(zombie[0]);
			log(part, String.format(Locale.ROOT, "grabbed 3 degrees off: the zombie was %.1f blocks away, now %s (expect a few)", before,
				z == null ? "gone" : String.format(Locale.ROOT, "%.1f", client.player.distanceTo(z))));
		});
		server.runCommand("kill @e[type=!player]");
		server.runCommand("gamemode creative @a");
		log(part, "done");
	}

	/**
	 * (NANOTECH_ONLY=tag123) A Nanite Tag renamed "Rollo" put on a tamed Tumbler by a real right-click: it's tagged, named Rollo,
	 * and its outline shows through a stone wall (picture tag-tumbler-wall: the Tumbler is behind the wall).
	 */
	static void tag(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "tag123";
		setup(context, server);
		server.runCommand("time set noon");
		final int[] id = {0};
		server.runOnServer(s -> {
			final ServerPlayer p = s.getPlayerList().getPlayers().get(0);
			final nanotechbody.bloom.Tumbler t = nanotechbody.bloom.BloomMobs.TUMBLER.create(s.overworld(), EntitySpawnReason.COMMAND);
			t.snapTo(CX, GROUND, CZ + 2.5, 180.0F, 0.0F);
			s.overworld().addFreshEntity(t);
			t.tame(p);
			t.setOrderedToSit(true);
			id[0] = t.getId();
			final ItemStack tagStack = new ItemStack(nanotechbody.gadget.Gadgets.NANITE_TAG);
			tagStack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Rollo"));
			p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, tagStack);
		});
		context.waitTicks(10);
		context.runOnClient(client -> {
			final var t = client.level.getEntity(id[0]);
			final var eye = client.player.getEyePosition();
			final var c = t.getBoundingBox().getCenter();
			client.player.setYRot((float) Math.toDegrees(Math.atan2(-(c.x - eye.x), c.z - eye.z)));
			client.player.setXRot((float) -Math.toDegrees(Math.atan2(c.y - eye.y, Math.hypot(c.x - eye.x, c.z - eye.z))));
		});
		// in survival, so the tag is used up (creative keeps it); sitting is read on the server (the client isn't told it)
		server.runCommand("gamemode survival @a");
		context.waitTicks(3);
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(10);
		final String seen = context.computeOnClient(client -> {
			final var t = client.level.getEntity(id[0]);
			return String.format(Locale.ROOT, "tagged %s, name %s", nanotechbody.client.gadget.TrackerClient.tagged(t), t.getName().getString());
		});
		final String[] held = new String[1];
		server.runOnServer(s -> {
			final ServerPlayer p = s.getPlayerList().getPlayers().get(0);
			final var t = (nanotechbody.bloom.Tumbler) s.overworld().getEntity(id[0]);
			held[0] = String.format(Locale.ROOT, "tag left in hand %d, sitting still %s", p.getMainHandItem().getCount(), t.isOrderedToSit());
		});
		server.runCommand("gamemode creative @a");
		log(part, seen + ", " + held[0] + " (expect tagged true, name Rollo, 0 left, sitting true)");
		// a stone wall between: the outline shows through it
		server.runCommand(String.format(Locale.ROOT, "fill %d %d %d %d %d %d minecraft:stone", X - 3, GROUND, (int) Math.floor(CZ + 1.2), X + 3, GROUND + 3,
			(int) Math.floor(CZ + 1.2)));
		context.runOnClient(client -> ActionScreenshots.setHud(client, false));
		context.waitTicks(20);
		ActionScreenshots.snap(context, "tag-tumbler-wall");
		context.runOnClient(client -> ActionScreenshots.setHud(client, true));
		server.runCommand("kill @e[type=!player]");
		log(part, "done");
	}
}
