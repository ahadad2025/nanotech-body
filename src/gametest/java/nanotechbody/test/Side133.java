package nanotechbody.test;

import java.util.Locale;
import nanotechbody.bloom.BloomMobs;
import nanotechbody.client.NanoInput;
import nanotechbody.client.NanoSettings;
import nanotechbody.form.Looks;
import nanotechbody.form.LooksMore;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.net.NanoPayloads;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.CameraType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** (Test-only) Pictures of this version to put next to Bedrock's, from the same spots, and pictures for the mod's pages. */
final class Side133 {
	private Side133() {
	}

	static final int G = ActionScreenshots.GROUND;

	static void log(final String text) {
		System.out.println("[nanotech-test] side133: " + text);
	}

	static void run(final TestServerContext server, final String command, final Object... values) {
		server.runCommand(values.length == 0 ? command : String.format(Locale.ROOT, command, values));
	}

	/** The camera at one point, looking at another. */
	static void aim(final double cx, final double cy, final double cz, final double tx, final double ty, final double tz) {
		final double dx = tx - cx;
		final double dy = ty - cy;
		final double dz = tz - cz;
		FixedCamera.set(cx, cy, cz, (float) Math.toDegrees(Math.atan2(-dx, dz)), (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz))));
	}

	static void form(final TestServerContext server, final NanoForm form) {
		ActionScreenshots.setFormEverywhere(server, form);
	}

	static void act(final ClientGameTestContext context, final int action) {
		context.runOnClient(client -> ClientPlayNetworking.send(new NanoPayloads.Action(action)));
	}

	static Vec3 me(final ClientGameTestContext context) {
		return context.computeOnClient(client -> client.player.position());
	}

	/** Absorbed, nothing worn or held, no effects, in the usual colors, seen from outside. */
	static void clean(final ClientGameTestContext context, final TestServerContext server) {
		form(server, NanoForm.HUMAN);
		run(server, "clear @a");
		run(server, "effect clear @a");
		run(server, "gamerule advance_time false");
		run(server, "weather clear");
		run(server, "nanoworld costs off");
		server.runOnServer(s -> s.getPlayerList().getPlayers().forEach(p -> {
			if (!NanoAttachments.get(p).absorbed()) {
				NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven());
			}
		}));
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, false);
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			client.options.fov().set(70);
		});
	}

	private static final int BX = -61000;

	/** The Bedrock trailer's bridge shot, the same camera: a gap of 10 blocks, out over it and across. */
	static void bridge(final ClientGameTestContext context, final TestServerContext server) {
		context.getInput().resizeWindow(1920, 1080);
		clean(context, server);
		run(server, "gamemode survival @a");
		run(server, "effect give @a minecraft:resistance 600 4 true");
		run(server, "tp @a %.1f %d 0.5 0 0", BX + 0.5, G + 12);
		context.waitTicks(40);
		run(server, "fill %d %d -9 %d %d 24 minecraft:grass_block", BX - 14, G + 11, BX + 14, G + 11);
		run(server, "fill %d %d -9 %d %d 24 minecraft:dirt", BX - 14, G + 8, BX + 14, G + 10);
		run(server, "fill %d %d -9 %d %d 24 minecraft:stone", BX - 14, G + 1, BX + 14, G + 7);
		run(server, "fill %d %d 4 %d %d 14 minecraft:air", BX - 14, G + 2, BX + 14, G + 11);
		run(server, "fill %d %d 4 %d %d 14 minecraft:water", BX - 14, G + 2, BX + 14, G + 3);
		run(server, "time set 4500");
		final int top = G + 12;
		run(server, "tp @a %.1f %d 3.1 0 20", BX + 0.5, top);
		context.waitTicks(40);
		aim(BX + 0.5 - 6.6, top + 2.5, 3.1 - 4.4, BX + 0.5, top + 0.2, 3.1 + 2.6);
		context.waitTicks(20);
		act(context, NanoPayloads.Action.BRIDGE);
		for (int t = 0; t < 46; t++) {
			if (t == 11) {
				context.getInput().holdKey(options -> options.keyUp);
			}
			final Vec3 p = me(context);
			final double s = t / 20.0;
			aim(p.x - (6.6 - s * 0.35), p.y + 2.5 - s * 0.15, p.z - 4.4, p.x, p.y + 0.2, p.z + 2.6);
			if (t % 3 == 0) {
				ActionScreenshots.snap(context, String.format("bridge-side-%02d", t));
			} else {
				context.waitTick();
			}
		}
		context.getInput().releaseKey(options -> options.keyUp);
		log("bridge: form " + context.computeOnClient(client -> NanoAttachments.get(client.player).form()) + ", at z " + me(context).z);
		FixedCamera.active = false;
		context.waitTicks(20);
	}

	// ---------------------------------------------------------------- the studio: a floor of smooth stone, grass and flowers round it

	private static final int SX = -62000;
	private static final double CX = SX + 0.5;
	private static final double CZ = 0.5;

	/** Built once: the floor (61 by 61), a strip of flowers round it, a square of Bloom Moss at one side. */
	static void studio(final ClientGameTestContext context, final TestServerContext server) {
		context.getInput().resizeWindow(1920, 1080);
		clean(context, server);
		run(server, "gamemode creative @a");
		run(server, "tp @a %.1f %d 0.5 0 0", CX, G);
		context.waitTicks(40);
		run(server, "kill @e[type=!player]");
		run(server, "fill %d %d -30 %d %d 30 minecraft:smooth_stone", SX - 30, G - 1, SX + 30, G - 1);
		final java.util.Random random = new java.util.Random(5);
		final String[] plants = {"short_grass", "short_grass", "poppy", "dandelion", "oxeye_daisy", "short_grass", "azure_bluet", "cornflower"};
		for (int i = 0; i < 260; i++) {
			final int a = random.nextInt(81) - 40;
			final int b = 31 + random.nextInt(9);
			final int[] at = switch (i % 4) {
				case 0 -> new int[] {a, b};
				case 1 -> new int[] {a, -b};
				case 2 -> new int[] {b, a};
				default -> new int[] {-b, a};
			};
			run(server, "setblock %d %d %d minecraft:%s keep", SX + at[0], G, at[1], plants[random.nextInt(plants.length)]);
		}
		run(server, "time set noon");
		context.runOnClient(client -> {
			NanoSettings.firstSteps |= nanotechbody.client.look.FirstSteps.FINISHED;
			NanoSettings.hints = false;
			NanoSettings.setSuitColors(0, 0);
		});
		looks(context, 0);
		context.waitTicks(20);
	}

	static void looks(final ClientGameTestContext context, final int packed) {
		context.runOnClient(client -> {
			NanoSettings.looks = Looks.clean(packed);
			NanoInput.sendLooks();
		});
		context.waitTicks(6);
	}

	static void more(final ClientGameTestContext context, final int packed) {
		context.runOnClient(client -> {
			NanoSettings.looksMore = LooksMore.clean(packed);
			NanoInput.sendLooks();
		});
		context.waitTicks(6);
	}

	static void suit(final ClientGameTestContext context, final boolean on) {
		if (context.computeOnClient(client -> NanoAttachments.get(client.player).suited()) != on) {
			context.getInput().pressKey(NanoInput.SUIT_KEY);
			context.waitTicks(56);
		}
	}

	static void face(final ClientGameTestContext context, final float yaw) {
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

	/** Stands in the middle looking south, the camera at (dx, y, dz) from the feet, looking at height {@code at}. */
	private static void portrait(final ClientGameTestContext context, final TestServerContext server, final String name, final double dx, final double y,
		final double dz, final double at) {
		run(server, "tp @a %.1f %d %.1f 0 0", CX, G, CZ);
		context.waitTicks(4);
		face(context, 0.0F);
		aim(CX + dx, G + y, CZ + dz, CX, G + at, CZ);
		context.waitTicks(8);
		// (between two pulses of the suit's light)
		ActionScreenshots.snap(context, "side-" + name);
		FixedCamera.active = false;
	}

	private static <T extends Mob> T place(final ServerLevel level, final EntityType<T> type, final double x, final double y, final double z, final float yaw) {
		final T mob = type.create(level, EntitySpawnReason.COMMAND);
		mob.snapTo(x, y, z, yaw, 0.0F);
		mob.setYHeadRot(yaw);
		mob.yBodyRot = yaw;
		mob.setNoAi(true);
		mob.setPersistenceRequired();
		level.addFreshEntity(mob);
		return mob;
	}

	/** (side133) The suit's looks, shapes, wings and steps, the threat arrows, the Bloom's creatures, the beacon, Glow Nanites and a torch. */
	static void looksAndMore(final ClientGameTestContext context, final TestServerContext server) {
		studio(context, server);
		suit(context, true);
		// 90. chest lights
		final String[] chests = {"core", "ring", "triangle", "star"};
		for (int c = 0; c < chests.length; c++) {
			looks(context, Looks.withChest(0, c));
			portrait(context, server, "90-" + chests[c], 0.25, 1.45, 1.35, 1.25);
		}
		// 93. patterns
		final String[] patterns = {"", "circuits", "stripes", "chevrons"};
		for (int p = 1; p < patterns.length; p++) {
			looks(context, Looks.withPattern(0, p));
			portrait(context, server, "93-" + patterns[p], 0.6, 1.4, 2.3, 0.95);
		}
		// 91. capes, from behind
		final String[] capes = {"", "short", "long", "split"};
		for (int c = 1; c < capes.length; c++) {
			looks(context, Looks.withCape(0, c));
			context.waitTicks(20);
			portrait(context, server, "91-" + capes[c], -1.1, 1.5, -2.3, 0.9);
		}
		// 96. any color: orange lights; from behind with the long cape: orange, lime, and white plates with red lights
		looks(context, Looks.withCompanion(0, Looks.COMPANION_ORB));
		context.runOnClient(client -> NanoSettings.setSuitColors(0, 2));
		context.waitTicks(40);
		portrait(context, server, "96-orange", -0.35, 1.5, 1.5, 1.25);
		looks(context, Looks.withCape(Looks.withCompanion(0, Looks.COMPANION_ORB), Looks.CAPE_LONG));
		final int[][] colors = {{0, 2}, {0, 6}, {1, 15}};
		final String[] names = {"orange-back", "lime-back", "white-red-back"};
		for (int k = 0; k < colors.length; k++) {
			final int[] c = colors[k];
			context.runOnClient(client -> NanoSettings.setSuitColors(c[0], c[1]));
			context.waitTicks(30);
			portrait(context, server, "96-" + names[k], -1.1, 1.6, -2.5, 0.95);
		}
		context.runOnClient(client -> NanoSettings.setSuitColors(0, 0));
		// 95. companions, over the shoulder
		run(server, "fill %d %d -9 %d %d 9 nanotechbody:bloom_moss", SX - 14, G - 1, SX + 14, G - 1);
		final String[] companions = {"", "orb", "ring", "cube"};
		for (int k = 1; k < companions.length; k++) {
			looks(context, Looks.withCompanion(0, k));
			context.waitTicks(30);
			portrait(context, server, "95-" + companions[k], -1.25, 1.75, 1.35, 1.5);
		}
		run(server, "fill %d %d -9 %d %d 9 minecraft:smooth_stone", SX - 14, G - 1, SX + 14, G - 1);
		looks(context, 0);
		// 89. shapes made of the suit
		run(server, "tp @a %.1f %d %.1f 0 0", CX, G, CZ);
		context.waitTicks(10);
		face(context, 0.0F);
		form(server, NanoForm.BALL);
		context.waitTicks(50);
		aim(CX + 1.9, G + 1.3, CZ - 2.4, CX, G + 0.6, CZ);
		context.waitTicks(4);
		ActionScreenshots.snap(context, "side-89-ball");
		form(server, NanoForm.HUMAN);
		context.waitTicks(30);
		act(context, NanoPayloads.Action.SWARM);
		context.waitTicks(40);
		aim(CX + 2.6, G + 1.5, CZ - 3.2, CX, G + 1.0, CZ);
		context.waitTicks(4);
		ActionScreenshots.snap(context, "side-89-swarm");
		form(server, NanoForm.HUMAN);
		context.waitTicks(30);
		run(server, "tp @a %.1f %d %.1f 0 0", CX, G, CZ);
		context.waitTicks(10);
		face(context, 0.0F);
		act(context, NanoPayloads.Action.WALL);
		context.waitTicks(60);
		aim(CX + 3.0, G + 1.7, CZ + 4.2, CX + 0.2, G + 1.05, CZ + 0.6);
		context.waitTicks(4);
		ActionScreenshots.snap(context, "side-89-wall");
		act(context, NanoPayloads.Action.UNWALL);
		context.waitTicks(40);
		run(server, "fill %d %d -6 %d %d -2 minecraft:stone_bricks", SX - 2, G, SX + 2, G + 3);
		run(server, "fill %d %d 5 %d %d 9 minecraft:stone_bricks", SX - 2, G, SX + 2, G + 3);
		run(server, "tp @a %.1f %d -1.4 0 20", CX, G + 4);
		context.waitTicks(20);
		act(context, NanoPayloads.Action.BRIDGE);
		context.waitTicks(50);
		aim(CX - 6.4, G + 6.0, 3.2, CX, G + 3.2, 1.8);
		context.waitTicks(4);
		ActionScreenshots.snap(context, "side-89-bridge");
		log("89 bridge: form " + context.computeOnClient(client -> NanoAttachments.get(client.player).form()));
		form(server, NanoForm.HUMAN);
		context.waitTicks(40);
		run(server, "tp @a %.1f %d %.1f 0 0", CX, G, CZ - 20.0);
		context.waitTicks(20);
		run(server, "fill %d %d -6 %d %d 9 minecraft:air", SX - 2, G, SX + 2, G + 4);
		// 88. the glider's wings, from above
		run(server, "gamemode survival @a");
		run(server, "effect give @a minecraft:resistance infinite 4 true");
		final String[] wings = {"swept", "bat", "bird", "jet"};
		for (int k = 0; k < wings.length; k++) {
			looks(context, Looks.withWings(0, k));
			run(server, "tp @a %.1f %d %.1f 0 12", CX, G + 34, CZ - 26.0);
			context.waitTicks(3);
			context.runOnClient(client -> NanoInput.send(new NanoPayloads.Action(NanoPayloads.Action.GLIDE)));
			context.waitTicks(24);
			for (int tick = 0; tick < 4; tick++) {
				context.runOnClient(client -> {
					final Vec3 at = client.player.position().add(client.player.getDeltaMovement()).add(0.0, 0.3, 0.0);
					aim(at.x + 0.7, at.y + 3.7, at.z - 1.9, at.x, at.y, at.z);
				});
				context.waitTick();
			}
			ActionScreenshots.snap(context, "side-88-" + wings[k]);
			FixedCamera.active = false;
			form(server, NanoForm.HUMAN);
			run(server, "tp @a %.1f %d %.1f 0 0", CX, G, CZ);
			context.waitTicks(20);
		}
		looks(context, 0);
		// 97. footsteps, at dusk
		run(server, "time set 13400");
		final String[] steps = {"", "prints", "sparks", "ripples"};
		for (int k = 1; k < steps.length; k++) {
			more(context, LooksMore.withSteps(0, k));
			run(server, "tp @a %.1f %d %.1f 0 0", CX, G, CZ - 10.0);
			context.waitTicks(10);
			face(context, 0.0F);
			context.getInput().holdKey(options -> options.keyUp);
			for (int t = 0; t < 34; t++) {
				final Vec3 p = me(context);
				aim(p.x + 0.75, p.y + 2.1, p.z - 2.9, p.x + 0.3, p.y + 0.35, p.z - 0.6);
				if (t >= 22 && t % 2 == 0) {
					ActionScreenshots.snap(context, "side-97-" + steps[k] + "-" + t);
				} else {
					context.waitTick();
				}
			}
			context.getInput().releaseKey(options -> options.keyUp);
			FixedCamera.active = false;
			context.waitTicks(10);
		}
		more(context, 0);
		run(server, "time set noon");
		// 94. the threat arrows
		run(server, "tp @a %.1f %d %.1f 0 0", CX, G, CZ);
		run(server, "effect clear @a");
		context.runOnClient(client -> {
			client.options.setCameraType(CameraType.FIRST_PERSON);
			ActionScreenshots.setHud(client, true);
			NanoSettings.threats = true;
			client.gui.hud.getChat().clearMessages(false);
		});
		context.waitTicks(10);
		face(context, 0.0F);
		server.runOnServer(s -> {
			final Mob[] after = {place(s.overworld(), EntityTypes.ZOMBIE, CX - 10.0, G, CZ + 1.0, 0.0F), place(s.overworld(), EntityTypes.ZOMBIE, CX + 0.6, G, CZ - 12.0, 0.0F)};
			for (Mob mob : after) {
				mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
				mob.setTarget(s.getPlayerList().getPlayers().getFirst());
			}
		});
		context.waitTicks(30);
		face(context, 0.0F);
		context.runOnClient(client -> client.gui.hud.getChat().clearMessages(false));
		context.waitTicks(3);
		ActionScreenshots.snap(context, "side-94-threats");
		run(server, "kill @e[type=!player]");
		run(server, "gamemode creative @a");
		context.runOnClient(client -> {
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			ActionScreenshots.setHud(client, false);
		});
		suit(context, false);
		creatures(context, server);
		lights(context, server);
	}

	/** 76. the Bloom's creatures; 77. a Lurker on its moss. */
	private static void creatures(final ClientGameTestContext context, final TestServerContext server) {
		run(server, "gamemode spectator @a");
		run(server, "tp @a %.1f %d %.1f 0 0", CX, G + 12, CZ - 16.0);
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			place(level, BloomMobs.TUMBLER, CX + 3.2, G, CZ - 3.0, 200.0F);
			place(level, BloomMobs.LURKER, CX - 3.4, G, CZ - 2.6, 160.0F).setHidden(false);
			place(level, BloomMobs.SENTRY, CX + 6.0, G + 2.6, CZ + 5.0, 170.0F);
			place(level, BloomMobs.SENTRY, CX + 3.6, G + 2.9, CZ + 9.0, 190.0F);
			place(level, BloomMobs.BLOOMBACK, CX - 1.4, G, CZ + 2.4, 165.0F);
			place(level, BloomMobs.BLOOMBACK, CX - 3.8, G, CZ + 4.0, 175.0F).setBare(true);
			place(level, BloomMobs.BLOOMBACK, CX + 1.0, G, CZ + 3.4, 200.0F).setBaby(true);
			place(level, BloomMobs.SHARDLING, CX - 1.0, G + 2.6, CZ + 4.6, 180.0F);
			place(level, BloomMobs.SHARDLING, CX - 5.4, G + 2.2, CZ + 5.6, 170.0F);
			place(level, BloomMobs.GLIMMER, CX + 1.6, G + 2.0, CZ + 4.0, 180.0F);
			place(level, BloomMobs.GLIMMER, CX + 0.6, G + 1.5, CZ + 1.6, 180.0F);
		});
		aim(CX, G + 2.2, CZ - 6.0, CX, G + 1.35, CZ + 2.0);
		context.waitTicks(50);
		ActionScreenshots.snap(context, "side-76-creatures");
		run(server, "kill @e[type=!player]");
		context.waitTicks(60);
		run(server, "kill @e[type=item]");
		run(server, "kill @e[type=experience_orb]");
		run(server, "fill %d %d -7 %d %d 7 nanotechbody:bloom_moss", SX - 9, G - 1, SX + 9, G - 1);
		run(server, "setblock %d %d 2 nanotechbody:bloom_moss", SX + 3, G);
		run(server, "setblock %d %d 0 nanotechbody:bloom_moss", SX - 3, G);
		server.runOnServer(s -> place(s.overworld(), BloomMobs.LURKER, CX, G, CZ + 1.0, 150.0F).setHidden(false));
		aim(CX, G + 1.6, CZ - 2.1, CX - 0.1, G + 0.85, CZ + 1.0);
		context.waitTicks(40);
		ActionScreenshots.snap(context, "side-77-lurker");
		run(server, "kill @e[type=!player]");
		context.waitTicks(40);
		run(server, "kill @e[type=item]");
		run(server, "fill %d %d 0 %d %d 2 minecraft:air", SX - 3, G, SX + 3, G);
		run(server, "fill %d %d -7 %d %d 7 minecraft:smooth_stone", SX - 9, G - 1, SX + 9, G - 1);
		FixedCamera.active = false;
	}

	/** 86. the Nanite Beacon at night; 29. Glow Nanites next to a torch. */
	private static void lights(final ClientGameTestContext context, final TestServerContext server) {
		run(server, "time set 18000");
		run(server, "fill %d %d -1 %d %d 1 minecraft:iron_block", SX - 1, G, SX + 1, G);
		run(server, "setblock %d %d 0 nanotechbody:nanite_beacon", SX, G + 1);
		aim(CX, G + 1.9, CZ - 4.6, CX, G + 1.75, CZ);
		context.waitTicks(160);
		ActionScreenshots.snap(context, "side-86-beacon");
		run(server, "setblock %d %d 0 minecraft:air", SX, G + 1);
		run(server, "fill %d %d -1 %d %d 1 minecraft:air", SX - 1, G, SX + 1, G);
		run(server, "fill %d %d 6 %d %d 6 minecraft:smooth_sandstone", SX - 6, G, SX + 6, G + 4);
		run(server, "fill %d %d 5 %d %d 6 minecraft:polished_blackstone_bricks", SX, G, SX, G + 6);
		run(server, "setblock %d %d 5 nanotechbody:glow_nanites[south=true]", SX + 3, G + 1);
		run(server, "setblock %d %d 5 minecraft:wall_torch[facing=north]", SX - 3, G + 1);
		aim(CX, G + 1.9, CZ - 0.6, CX, G + 1.9, CZ + 5.0);
		context.waitTicks(60);
		ActionScreenshots.snap(context, "side-29-glow");
		run(server, "fill %d %d 5 %d %d 6 minecraft:air", SX - 6, G, SX + 6, G + 6);
		run(server, "time set noon");
		run(server, "gamemode creative @a");
		FixedCamera.active = false;
	}
}
