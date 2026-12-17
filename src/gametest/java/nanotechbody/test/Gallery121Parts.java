package nanotechbody.test;

import java.util.Locale;
import nanotechbody.client.NanoInput;
import nanotechbody.client.NanoSettings;
import nanotechbody.form.Inside;
import nanotechbody.form.Looks;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * (1.21.0) The new looks and the visor's zoom: the nanite capes (NANOTECH_ONLY=capes121), the swarm made of the suit with
 * its lights and a suited landing's ring of light and the suit's lights coming up as it forms (lights121), and the
 * visor's zoom with its rangefinder (zoom121).
 */
final class Gallery121Parts {
	private Gallery121Parts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -53200;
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

	/** The camera at (dx, y, dz) from (x0, ground, z0), looking at height {@code at} there. */
	private static void camera(final ClientGameTestContext context, final double x0, final double z0, final double dx, final double y, final double dz,
		final double at) {
		final float yaw = (float) Math.toDegrees(Math.atan2(dx, -dz));
		final float pitch = (float) Math.toDegrees(Math.atan2(y - at, Math.hypot(dx, dz)));
		FixedCamera.set(x0 + dx, GROUND + y, z0 + dz, yaw, pitch);
		context.waitTicks(4);
	}

	/** The camera following the player: at {@code off} from their feet, looking at {@code at} above them. */
	private static void follow(final ClientGameTestContext context, final double[] off, final double at) {
		context.runOnClient(client -> {
			final Vec3 feet = client.player.position().add(0.0, at, 0.0);
			final Vec3 eye = client.player.position().add(off[0], off[1], off[2]);
			final Vec3 d = feet.subtract(eye);
			FixedCamera.set(eye.x, eye.y, eye.z, (float) Math.toDegrees(Math.atan2(-d.x, d.z)),
				(float) Math.toDegrees(-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z))));
		});
	}

	private static void setup(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 0", CX, GROUND, CZ));
		context.waitTicks(40);
		server.runCommand("fill " + (X - 12) + " " + GROUND + " -12 " + (X + 12) + " " + (GROUND + 20) + " 40 minecraft:air");
		server.runCommand("fill " + (X - 12) + " " + (GROUND - 1) + " -12 " + (X + 12) + " " + (GROUND - 1) + " 40 minecraft:grass_block");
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

	private static void pick(final ClientGameTestContext context, final int packed) {
		context.runOnClient(client -> {
			NanoSettings.looks = Looks.clean(packed);
			NanoInput.sendLooks();
		});
		context.waitTicks(10);
	}

	private static int looksSeen(final TestServerContext server) {
		final int[] seen = {0};
		server.runOnServer(s -> seen[0] = Looks.of(player(s)));
		return seen[0];
	}

	/** (NANOTECH_ONLY=capes121) Each cape from behind and the side, the long one running and at night, and one forming. */
	static void capes(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "capes121";
		setup(context, server);
		suit(context, true, part);
		server.runCommand("time set noon");
		final String[] names = {"none", "short", "long", "split"};
		for (int c = 1; c < names.length; c++) {
			pick(context, Looks.withCape(0, c));
			log(part, String.format(Locale.ROOT, "%s: this game sees cape %d, the world has %d (expect %d, %d)", names[c],
				Looks.cape(NanoSettings.looks), Looks.cape(looksSeen(server)), c, c));
			server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 0", CX, GROUND, CZ));
			context.waitTicks(10);
			still(context);
			camera(context, CX, CZ, 1.0, 1.45, -1.9, 0.85);
			ActionScreenshots.snap(context, "cape-" + names[c] + "-back");
			camera(context, CX, CZ, 2.3, 1.25, 0.4, 0.85);
			ActionScreenshots.snap(context, "cape-" + names[c] + "-side");
			FixedCamera.active = false;
		}
		// the long cape running: it leans back and ripples (the camera alongside)
		pick(context, Looks.withCape(0, Looks.CAPE_LONG));
		server.runCommand("gamemode survival @a");
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 0", CX, GROUND, CZ - 8.0));
		context.waitTicks(10);
		still(context);
		context.getInput().holdKey(options -> options.keySprint);
		context.getInput().holdKey(options -> options.keyUp);
		for (int t = 0; t < 16; t++) {
			follow(context, new double[] {3.2, 1.3, 0.6}, 0.9);
			context.waitTick();
		}
		context.runOnClient(client -> log(part, String.format(Locale.ROOT, "running: speed %.1f blocks a second", client.player.getDeltaMovement().horizontalDistance() * 20.0)));
		ActionScreenshots.snap(context, "cape-long-running");
		context.getInput().releaseKey(options -> options.keyUp);
		context.getInput().releaseKey(options -> options.keySprint);
		server.runCommand("gamemode creative @a");
		FixedCamera.active = false;
		context.waitTicks(20);
		// at night, its edge lights glowing
		server.runCommand("time set midnight");
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 0", CX, GROUND, CZ));
		context.waitTicks(10);
		still(context);
		camera(context, CX, CZ, 1.0, 1.45, -1.9, 0.85);
		ActionScreenshots.snap(context, "cape-long-night");
		// forming with the suit: row by row from the shoulders down
		pick(context, Looks.withCape(0, Looks.CAPE_SPLIT));
		suit(context, false, part);
		context.getInput().pressKey(NanoInput.SUIT_KEY);
		for (int t = 0; t <= 24; t++) {
			if (t == 8 || t == 14 || t == 24) {
				ActionScreenshots.snap(context, "cape-forming-" + t);
			} else {
				context.waitTick();
			}
		}
		context.waitTicks(30);
		FixedCamera.active = false;
		server.runCommand("time set noon");
		pick(context, 0);
		server.runCommand("gamerule advance_time true");
		log(part, "done");
	}

	/**
	 * (NANOTECH_ONLY=lights121) At night: the suit's lights coming up together as it forms, the swarm made of the suit with its
	 * lights (still, and flying with its tail lit), and a suited superhero landing's ring of light.
	 */
	static void lights(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "lights121";
		setup(context, server);
		server.runCommand("time set midnight");
		suit(context, false, part);
		still(context);
		camera(context, CX, CZ, 0.3, 1.5, 2.2, 1.2);
		context.getInput().pressKey(NanoInput.SUIT_KEY);
		// (the plating takes a second to ripple out from the chest; then every light comes up together)
		for (int t = 0; t <= 40; t++) {
			if (t == 14 || t == 22 || t == 25 || t == 28 || t == 32 || t == 36 || t == 40) {
				ActionScreenshots.snap(context, "boot-" + t);
			} else {
				context.waitTick();
			}
		}
		context.waitTicks(20);
		log(part, "suited " + suited(context) + " (expect true)");
		// the swarm made of the suit
		ActionScreenshots.setFormEverywhere(server, NanoForm.SWARM);
		context.waitTicks(50);
		camera(context, CX, CZ, 1.2, 0.9, 1.4, 0.35);
		ActionScreenshots.snap(context, "swarm-still");
		// flying: forward where it looks (along +x, a little up), with its boost, the camera alongside
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f -90 -8", CX - 8.0, GROUND + 1, CZ + 3.0));
		context.waitTicks(6);
		context.runOnClient(client -> {
			client.player.setYRot(-90.0F);
			client.player.setXRot(-8.0F);
		});
		context.getInput().holdKey(options -> options.keySprint);
		context.getInput().holdKey(options -> options.keyUp);
		for (int t = 0; t < 22; t++) {
			follow(context, new double[] {-0.6, 1.0, -2.6}, 0.35);
			context.waitTick();
		}
		context.runOnClient(client -> log(part, String.format(Locale.ROOT, "flying swarm: %.1f blocks a second", client.player.getDeltaMovement().length() * 20.0)));
		context.runOnClient(client -> log(part, "flying swarm: form " + NanoAttachments.get(client.player).form() + " (expect SWARM)"));
		ActionScreenshots.snap(context, "swarm-flying");
		context.getInput().releaseKey(options -> options.keyUp);
		context.getInput().releaseKey(options -> options.keySprint);
		FixedCamera.active = false;
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		context.waitTicks(40);
		// a suited superhero landing: from 14 blocks up, holding crouch
		log(part, "before the landing: suited " + suited(context) + " (expect true), light rings so far " + nanotechbody.client.cloud.LightRings.made);
		server.runCommand("gamemode survival @a");
		server.runCommand("effect give @a minecraft:resistance 60 4 true");
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 0", CX, GROUND + 14, CZ));
		FixedCamera.set(CX + 3.0, GROUND + 2.4, CZ + 3.0, 135.0F, 26.0F);
		context.getInput().holdKey(options -> options.keyShift);
		int landed = -1;
		boolean up = false;
		for (int t = 0; t < 100 && landed < 0; t++) {
			context.waitTick();
			final boolean ground = context.computeOnClient(client -> client.player.onGround());
			if (!ground) {
				up = true; // (off the ground first: the move up there has reached this game)
			} else if (up) {
				landed = t;
			}
		}
		for (int k = 1; k <= 9; k++) {
			if (k == 2 || k == 5 || k == 8) {
				ActionScreenshots.snap(context, "landing-ring-" + k);
			} else {
				context.waitTick();
			}
		}
		context.getInput().releaseKey(options -> options.keyShift);
		context.runOnClient(client -> log(part, "landed after " + client.player.fallDistance + " fall, health " + client.player.getHealth()));
		log(part, "landing: on the ground after " + (landed < 0 ? "never" : landed + " ticks") + " (expect about 20), light rings now "
			+ nanotechbody.client.cloud.LightRings.made + " (expect one more)");
		FixedCamera.active = false;
		server.runCommand("gamemode creative @a");
		server.runCommand("effect clear @a");
		context.waitTicks(30);
		server.runCommand("time set noon");
		server.runCommand("gamerule advance_time true");
		log(part, "done");
	}

	/** (NANOTECH_ONLY=zoom121) The visor's zoom, held: how far it closes in, the rangefinder on a zombie, and back out. */
	static void zoom(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "zoom121";
		setup(context, server);
		server.runCommand("time set noon");
		suit(context, true, part);
		server.runCommand(String.format(Locale.ROOT, "fill %d %d %d %d %d %d minecraft:air", X - 6, GROUND, 40, X + 6, GROUND + 6, 130));
		server.runCommand(String.format(Locale.ROOT, "fill %d %d %d %d %d %d minecraft:grass_block", X - 6, GROUND - 1, 40, X + 6, GROUND - 1, 130));
		server.runCommand(String.format(Locale.ROOT, "fill %d %d %d %d %d %d minecraft:stone", X - 1, GROUND, 120, X + 1, GROUND + 4, 121));
		server.runOnServer(s -> {
			final net.minecraft.world.entity.monster.zombie.Zombie zombie = net.minecraft.world.entity.EntityTypes.ZOMBIE.create(s.overworld(),
				net.minecraft.world.entity.EntitySpawnReason.COMMAND);
			zombie.snapTo(CX, GROUND, CZ + 40.0, 180.0F, 0.0F);
			zombie.setNoAi(true);
			// (a helmet: no burning in the noon sun)
			zombie.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.LEATHER_HELMET));
			zombie.setPersistenceRequired();
			s.overworld().addFreshEntity(zombie);
		});
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 0", CX, GROUND, CZ));
		context.runOnClient(client -> {
			client.options.setCameraType(CameraType.FIRST_PERSON);
			ActionScreenshots.setHud(client, true);
			NanoInput.ZOOM_KEY.setKey(com.mojang.blaze3d.platform.InputConstants.Type.KEYBOARD.getOrCreate(com.mojang.blaze3d.platform.InputConstants.KEY_K));
			net.minecraft.client.KeyMapping.resetMapping();
			NanoSettings.zoom = 4;
		});
		context.waitTicks(20);
		// aim at the zombie's middle
		context.runOnClient(client -> {
			final Vec3 eye = client.player.getEyePosition();
			final Vec3 d = new Vec3(CX, GROUND + 1.0, CZ + 40.0).subtract(eye);
			client.player.setYRot((float) Math.toDegrees(Math.atan2(-d.x, d.z)));
			client.player.setXRot((float) Math.toDegrees(-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z))));
		});
		context.runOnClient(client -> client.gui.hud.getChat().clearMessages(false));
		context.waitTicks(4);
		ActionScreenshots.snap(context, "zoom-off");
		context.getInput().holdKey(NanoInput.ZOOM_KEY);
		context.waitTicks(20);
		context.runOnClient(client -> log(part, String.format(Locale.ROOT, "held %s: the view %.3f of the usual (expect 0.25), on %s, %.1f blocks (expect Zombie, about 39)",
			nanotechbody.client.look.VisorZoom.held(), nanotechbody.client.look.VisorZoom.factor(), nanotechbody.client.look.VisorZoom.targetName(),
			nanotechbody.client.look.VisorZoom.targetDistance())));
		ActionScreenshots.snap(context, "zoom-x4");
		context.runOnClient(client -> nanotechbody.client.look.VisorZoom.scroll(client, 1));
		context.waitTicks(20);
		context.runOnClient(client -> log(part, String.format(Locale.ROOT, "scrolled up: zoom %d, the view %.3f (expect 8, 0.125)", nanotechbody.client.look.VisorZoom.level(),
			nanotechbody.client.look.VisorZoom.factor())));
		ActionScreenshots.snap(context, "zoom-x8");
		// past the zombie, at the stone pillar
		server.runCommand("kill @e[type=minecraft:zombie]");
		context.waitTicks(10);
		context.runOnClient(client -> log(part, String.format(Locale.ROOT, "no zombie: on %s, %.1f blocks (expect a block past it: the grass or the stone)",
			nanotechbody.client.look.VisorZoom.targetName(), nanotechbody.client.look.VisorZoom.targetDistance())));
		ActionScreenshots.snap(context, "zoom-x8-stone");
		context.getInput().releaseKey(NanoInput.ZOOM_KEY);
		context.waitTicks(20);
		context.runOnClient(client -> {
			log(part, String.format(Locale.ROOT, "let go: held %s, the view %.3f (expect false, 1.000)", nanotechbody.client.look.VisorZoom.held(),
				nanotechbody.client.look.VisorZoom.factor()));
			NanoSettings.zoom = 4;
		});
		// not suited: nothing
		suit(context, false, part);
		context.getInput().holdKey(NanoInput.ZOOM_KEY);
		context.waitTicks(15);
		context.runOnClient(client -> log(part, String.format(Locale.ROOT, "not suited, held: zooming %s, the view %.3f (expect false, 1.000)",
			nanotechbody.client.look.VisorZoom.held(), nanotechbody.client.look.VisorZoom.factor())));
		context.getInput().releaseKey(NanoInput.ZOOM_KEY);
		context.runOnClient(client -> {
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			ActionScreenshots.setHud(client, false);
		});
		log(part, "done");
	}
}
