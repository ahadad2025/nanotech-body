package nanotechbody.test;

import java.util.Locale;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.form.NanoForm;
import nanotechbody.form.NanoState;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;

/**
 * The cold (NANOTECH_ONLY=chill), arrows slipping through a nanite body (arrowsthrough), streaming through any gap a
 * block leaves (gaps), and nanite mobs throwing snowballs (snowthrow): what each does, logged, with pictures.
 */
final class ChillParts {
	private ChillParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int CHILL_X = -18800;
	private static final int ARROW_X = -19100;
	private static final int GAP_X = -19400;
	private static final int SNOW_X = -19700;

	private static void log(final String part, final String text) {
		System.out.println("[nanotech-test] " + part + ": " + text);
	}

	private static ServerPlayer me(final MinecraftServer s) {
		return s.getPlayerList().getPlayers().getFirst();
	}

	/** A flat, empty, lit stretch of ground round x0, from z -10 to {@code length}. */
	static void ground(final TestServerContext server, final int x0, final int r, final int length) {
		for (int z = -10; z <= length; z += 25) {
			final int z1 = Math.min(length, z + 24);
			server.runCommand("fill " + (x0 - r) + " " + (GROUND - 3) + " " + z + " " + (x0 + r) + " " + (GROUND - 1) + " " + z1 + " minecraft:grass_block");
			server.runCommand("fill " + (x0 - r) + " " + GROUND + " " + z + " " + (x0 + r) + " " + (GROUND + 30) + " " + z1 + " minecraft:air");
		}
		server.runCommand("kill @e[type=!player]");
		server.runCommand("effect clear @a");
		server.runCommand("time set 6000");
	}

	private static void tp(final TestServerContext server, final double x, final double y, final double z, final float yaw, final float pitch) {
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f %.1f %.1f", x, y, z, yaw, pitch));
	}

	/** A nanite body in survival, in its own shape, every power on, a full energy bar, warm, and healed. */
	static void fresh(final TestServerContext server) {
		server.runCommand("gamemode survival @a");
		server.runOnServer(s -> {
			final ServerPlayer p = me(s);
			NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withForm(NanoForm.HUMAN).withSuited(false)
				.withFeatures(NanoFeatures.ALL).withChill(0L));
			NanoAttachments.setEnergy(p, nanotechbody.form.EnergyRules.MAX);
			p.setHealth(p.getMaxHealth());
			p.clearFire();
			p.setTicksFrozen(0);
			p.setArrowCount(0); // (no arrows left sticking out from a hit before)
		});
	}

	/** How long the chill on you has left (ticks; 0: none). */
	private static long left(final MinecraftServer s) {
		final NanoState state = NanoAttachments.get(me(s));
		return state.chilled() ? Math.max(0L, state.chillEnds() - s.overworld().getGameTime()) : 0L;
	}

	/** A snowball flying at you from just in front (no thrower). */
	static void snowballAt(final TestServerContext server) {
		server.runOnServer(s -> {
			final ServerPlayer p = me(s);
			final net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball ball =
				new net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball(s.overworld(), p.getX(), p.getY() + p.getBbHeight() * 0.5, p.getZ() + 2.5,
					new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SNOWBALL));
			ball.setDeltaMovement(0.0, 0.0, -1.2);
			s.overworld().addFreshEntity(ball);
		});
	}

	// ------------------------------------------------------------------ the cold

	static void chill(final ClientGameTestContext context, final TestServerContext server) {
		final double x = CHILL_X + 0.5;
		tp(server, x, GROUND, 0.5, 180.0F, 0.0F);
		context.waitTicks(30);
		ground(server, CHILL_X, 10, 40);
		fresh(server);
		context.waitTicks(10);

		// 1. a snowball, then two more right after: each a shorter chill; a while later a full one again
		final long[] lengths = new long[4];
		for (int k = 0; k < 3; k++) {
			snowballAt(server);
			context.waitTicks(5);
			final int i = k;
			server.runOnServer(s -> lengths[i] = left(s) + 3); // (a few ticks since it hit)
			if (k == 0) {
				// how it looks: third person, the frost and the snowflakes (once the red of the hit is gone), and the bar by the hotbar
				context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
				context.waitTicks(8);
				ActionScreenshots.snap(context, "chill-1-frosted");
				context.runOnClient(client -> {
					client.options.setCameraType(CameraType.FIRST_PERSON);
					ActionScreenshots.setHud(client, true);
				});
				context.waitTicks(3);
				ActionScreenshots.snap(context, "chill-2-hud");
				context.runOnClient(client -> ActionScreenshots.setHud(client, false));
			}
			context.waitTicks(k == 0 ? 4 : 10);
		}
		context.waitTicks(220);
		snowballAt(server);
		context.waitTicks(5);
		server.runOnServer(s -> lengths[3] = left(s) + 3);
		log("chill", String.format(Locale.ROOT, "chill lengths (ticks): first %d, right after %d, again %d; after 11 s unhit %d (want about 50, 30, 20, 50)",
			lengths[0], lengths[1], lengths[2], lengths[3]));
		context.waitTicks(60);
		server.runOnServer(s -> log("chill", "worn off after: chilled=" + NanoAttachments.get(me(s)).chilled()));

		// 2. what it stops: rolled up, a giant, see-through... a snowball, and back to your own shape and size
		fresh(server);
		context.waitTicks(220); // (a full chill again)
		final String[] forms = {"BALL", "SWARM", "THRUST"};
		for (String name : forms) {
			final NanoForm form = NanoForm.valueOf(name);
			server.runOnServer(s -> NanoServer.setForm(me(s), NanoAttachments.get(me(s)).withForm(form)));
			context.waitTicks(10);
			snowballAt(server);
			context.waitTicks(12);
			server.runOnServer(s -> log("chill", "hit while " + name + ": now " + NanoAttachments.get(me(s)).form() + ", chilled "
				+ NanoAttachments.get(me(s)).chilled() + ", slip " + NanoAttachments.get(me(s)).feature(NanoFeatures.SLIP)
				+ " (switched on " + NanoAttachments.get(me(s)).switchedOn(NanoFeatures.SLIP) + "), glider " + NanoAttachments.get(me(s)).feature(NanoFeatures.GLIDER)
				+ ", suit " + NanoAttachments.get(me(s)).feature(NanoFeatures.SUIT)));
			server.runOnServer(s -> NanoServer.setForm(me(s), NanoAttachments.get(me(s)).withForm(NanoForm.HUMAN).withChill(0L)));
			context.waitTicks(220);
		}
		server.runOnServer(s -> me(s).setAttached(NanoAttachments.SIZE, nanotechbody.form.SizeRules.GIANT));
		context.waitTicks(40);
		snowballAt(server);
		context.waitTicks(30);
		server.runOnServer(s -> log("chill", String.format(Locale.ROOT, "hit as a giant: size now %s, scale %.2f",
			nanotechbody.form.SizeRules.name(nanotechbody.form.SizeRules.size(me(s))), me(s).getScale())));

		// 3. warming up early: Medical Nanites, fire, water, a big fall, a smaller one; and powder snow keeps it on
		final String[] ways = {"medical", "fire", "water", "fall10", "fall5", "powdersnow"};
		for (String way : ways) {
			fresh(server);
			server.runCommand("fill " + (CHILL_X - 3) + " " + (GROUND - 1) + " 6 " + (CHILL_X + 3) + " " + (GROUND + 12) + " 12 minecraft:air");
			server.runCommand("fill " + (CHILL_X - 3) + " " + (GROUND - 1) + " 6 " + (CHILL_X + 3) + " " + (GROUND - 1) + " 12 minecraft:grass_block");
			tp(server, x, GROUND, 9.5, 180.0F, 0.0F);
			context.waitTicks(220);
			if (way.equals("powdersnow")) {
				server.runCommand("setblock " + CHILL_X + " " + GROUND + " 9 minecraft:powder_snow");
				context.waitTicks(80);
				server.runOnServer(s -> log("chill", "in powder snow 4 s: chilled " + NanoAttachments.get(me(s)).chilled() + ", left " + left(s)));
				server.runCommand("setblock " + CHILL_X + " " + GROUND + " 9 minecraft:air");
				context.waitTicks(30);
				server.runOnServer(s -> log("chill", "1.5 s out of the powder snow: chilled " + NanoAttachments.get(me(s)).chilled()));
				continue;
			}
			if (way.startsWith("fall")) {
				final int height = Integer.parseInt(way.substring(4));
				tp(server, x, GROUND + height, 9.5, 180.0F, 0.0F);
				context.waitTicks(2);
			}
			snowballAt(server);
			context.waitTicks(4);
			final long[] before = {0L};
			server.runOnServer(s -> before[0] = left(s));
			if (way.startsWith("fall")) {
				// right as you land: how much of it the landing took off
				final long[] landedLeft = {-1L};
				final long[] fallen = {0L};
				final StringBuilder track = new StringBuilder();
				for (int t = 0; t < 40 && landedLeft[0] < 0; t++) {
					context.waitTick();
					final int tick = t;
					server.runOnServer(s -> {
						track.append(String.format(Locale.ROOT, " %.1f/%.1f", me(s).getY() - GROUND, me(s).fallDistance));
						// (landed, as far as the world is concerned: on the ground there, and the fall counted and done with)
						if (me(s).getY() - GROUND < 0.05 && me(s).fallDistance < 1.0E-3) {
							landedLeft[0] = left(s);
							fallen[0] = tick;
						}
					});
				}
				log("chill", way + ": height/fall each tick:" + track);
				server.runOnServer(s -> log("chill", String.format(Locale.ROOT, "%s: chill left %d before the fall, landed after %d ticks with %s", way, before[0],
					fallen[0], landedLeft[0] > 0 ? landedLeft[0] + " left (it would have had " + Math.max(0L, before[0] - fallen[0]) + ")" : "none left: warm")));
				continue;
			}
			switch (way) {
				case "medical" -> server.runOnServer(s -> new net.minecraft.world.item.ItemStack(nanotechbody.item.NanoItems.MEDICAL_NANITES)
					.finishUsingItem(s.overworld(), me(s)));
				case "fire" -> server.runOnServer(s -> me(s).igniteForSeconds(1.0F));
				case "water" -> server.runCommand("setblock " + CHILL_X + " " + GROUND + " 9 minecraft:water");
				default -> {
				}
			}
			context.waitTicks(way.startsWith("fall") ? 30 : 3);
			server.runOnServer(s -> log("chill", String.format(Locale.ROOT, "%s: chill left %d before, now %s", way, before[0],
				NanoAttachments.get(me(s)).chilled() ? left(s) + " left" : "warm")));
			server.runCommand("setblock " + CHILL_X + " " + GROUND + " 9 minecraft:air");
			server.runOnServer(s -> me(s).clearFire());
		}

		// 4. creative, and a world with the chill off: no chill at all
		fresh(server);
		context.waitTicks(220);
		server.runCommand("gamemode creative @a");
		snowballAt(server);
		context.waitTicks(8);
		server.runOnServer(s -> log("chill", "in creative, hit: chilled " + NanoAttachments.get(me(s)).chilled()));
		server.runCommand("gamemode survival @a");
		server.runCommand("nanoworld chill off");
		snowballAt(server);
		context.waitTicks(8);
		server.runOnServer(s -> log("chill", "chill off for the world, hit: chilled " + NanoAttachments.get(me(s)).chilled()));
		server.runCommand("nanoworld chill on");

		// 5. a Stray's arrow: it hits, and it chills
		fresh(server);
		context.waitTicks(220);
		server.runOnServer(s -> {
			final ServerPlayer p = me(s);
			final net.minecraft.world.entity.monster.skeleton.Stray stray = net.minecraft.world.entity.EntityTypes.STRAY.create(s.overworld(),
				net.minecraft.world.entity.EntitySpawnReason.COMMAND);
			stray.setPos(p.getX(), p.getY(), p.getZ() + 8.0);
			stray.setNoAi(true);
			s.overworld().addFreshEntity(stray);
			final net.minecraft.world.entity.projectile.arrow.Arrow arrow = new net.minecraft.world.entity.projectile.arrow.Arrow(s.overworld(),
				p.getX(), p.getY() + 1.2, p.getZ() + 3.0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ARROW), null);
			arrow.setOwner(stray);
			arrow.setDeltaMovement(0.0, 0.0, -2.0);
			s.overworld().addFreshEntity(arrow);
		});
		context.waitTicks(8);
		server.runOnServer(s -> log("chill", String.format(Locale.ROOT, "a Stray's arrow: health %.1f of %.1f, chilled %s",
			me(s).getHealth(), me(s).getMaxHealth(), NanoAttachments.get(me(s)).chilled())));

		// 6. snowballs stack to 64
		server.runOnServer(s -> log("chill", "snowballs stack to " + new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SNOWBALL).getMaxStackSize()));
		context.runOnClient(client -> log("chill", "(in your own game: " + new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SNOWBALL).getMaxStackSize() + ")"));
		fresh(server);
		server.runCommand("kill @e[type=!player]");
		ActionScreenshots.playerCamera(context);
	}

	// ------------------------------------------------------------------ arrows slipping through

	/** An arrow (of this kind) flying at you from 4 blocks in front; its id. */
	private static int arrowAt(final TestServerContext server, final String kind) {
		return arrowAt(server, kind, 4.0, 2.2);
	}

	/** An arrow (of this kind) flying at you from this far in front, this fast (blocks a tick); its id. */
	static int arrowAt(final TestServerContext server, final String kind, final double from, final double speed) {
		return server.computeOnServer(s -> {
			final ServerPlayer p = me(s);
			final double y = p.getY() + p.getBbHeight() * 0.5;
			final net.minecraft.world.entity.projectile.arrow.AbstractArrow arrow = switch (kind) {
				case "tracker" -> new nanotechbody.gadget.TrackerArrow(s.overworld(), p.getX(), y, p.getZ() + from,
					new net.minecraft.world.item.ItemStack(nanotechbody.gadget.Gadgets.TRACKER_ARROW), null);
				case "nanite" -> new nanotechbody.gadget.NaniteArrow(s.overworld(), p.getX(), y, p.getZ() + from,
					new net.minecraft.world.item.ItemStack(nanotechbody.gadget.Gadgets.NANITE_ARROW), null);
				default -> new net.minecraft.world.entity.projectile.arrow.Arrow(s.overworld(), p.getX(), y, p.getZ() + from,
					new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ARROW), null);
			};
			// (aimed a little high for the way it drops on the way: it gets there at the middle of the body)
			arrow.setDeltaMovement(0.0, 0.5 * 0.05 * from / speed, -speed);
			arrow.pickup = net.minecraft.world.entity.projectile.arrow.AbstractArrow.Pickup.DISALLOWED;
			s.overworld().addFreshEntity(arrow);
			return arrow.getId();
		});
	}

	static void arrows(final ClientGameTestContext context, final TestServerContext server) {
		final double x = ARROW_X + 0.5;
		tp(server, x, GROUND, 0.5, 0.0F, 0.0F);
		context.waitTicks(30);
		ground(server, ARROW_X, 10, 40);
		server.runCommand("nanoworld costs on"); // (arrows cost energy: see it go down)
		final String[][] cases = {
			{"plain", "plain", "your own shape"},
			{"plain", "plain", "again, on camera"},
			{"suit", "plain", "suited up (the suit is nanites too)"},
			{"chilled", "plain", "chilled"},
			{"low", "plain", "almost out of energy"},
			{"swarm", "plain", "as the swarm"},
			{"ball", "plain", "rolled into a ball"},
			{"off", "plain", "with the power switched off"},
			{"plain", "tracker", "a Tracker Arrow"},
			{"plain", "nanite", "a Nanite Arrow"},
		};
		final int before = nanotechbody.server.ArrowServer.passed;
		for (String[] c : cases) {
			fresh(server);
			context.waitTicks(10);
			switch (c[0]) {
				case "suit" -> server.runOnServer(s -> NanoServer.setForm(me(s), NanoAttachments.get(me(s)).withSuited(true)));
				case "chilled" -> server.runOnServer(s -> nanotechbody.server.ChillServer.chill(me(s), "the test"));
				case "low" -> {
				}
				case "swarm" -> server.runOnServer(s -> NanoServer.setForm(me(s), NanoAttachments.get(me(s)).withForm(NanoForm.SWARM)));
				case "ball" -> server.runOnServer(s -> NanoServer.setForm(me(s), NanoAttachments.get(me(s)).withForm(NanoForm.BALL)));
				case "off" -> server.runOnServer(s -> NanoServer.setForm(me(s), NanoAttachments.get(me(s)).withFeatures(NanoFeatures.ALL & ~NanoFeatures.ARROWS)));
				default -> {
				}
			}
			context.waitTicks(6);
			final float[] health = {0.0F};
			final float[] energy = {0.0F};
			server.runOnServer(s -> {
				health[0] = me(s).getHealth();
				energy[0] = NanoAttachments.energy(me(s));
			});
			final boolean film = c[2].startsWith("again");
			if (film) {
				final double[] at = server.computeOnServer(s -> new double[] {me(s).getX(), me(s).getY(), me(s).getZ()});
				// from in front and off to one side of the arrow's way: looking into the hole as it opens
				ActionScreenshots.lookFrom(at[0] + 1.9, at[1] + 1.35, at[2] + 2.9, at[0], at[1] + 1.1, at[2]);
				context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
				context.waitTicks(2);
			}
			if (c[0].equals("low")) {
				server.runOnServer(s -> NanoAttachments.setEnergy(me(s), 1.0F)); // (right as it comes: it refills fast standing still)
			}
			final int id = film ? arrowAt(server, c[1], 9.0, 1.1) : arrowAt(server, c[1]);
			for (int t = 0; t < (film ? 20 : 12); t++) {
				if (film) {
					ActionScreenshots.snap(context, String.format(Locale.ROOT, "arrow-through-%02d", t));
				} else {
					context.waitTick();
				}
			}
			FixedCamera.active = false;
			if (film) {
				context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
			}
			server.runOnServer(s -> {
				final Entity arrow = s.overworld().getEntity(id);
				log("arrowsthrough", String.format(Locale.ROOT, "%s: health %.1f -> %.1f, energy %.1f -> %.1f, the arrow %s", c[2], health[0], me(s).getHealth(),
					energy[0], NanoAttachments.energy(me(s)), arrow == null || arrow.isRemoved() ? "gone (it hit)"
						: String.format(Locale.ROOT, "flew on to %.1f blocks behind you", me(s).getZ() - arrow.getZ())));
			});
			server.runCommand("kill @e[type=!player]");
		}
		log("arrowsthrough", "arrows let through in all: " + (nanotechbody.server.ArrowServer.passed - before));
		server.runCommand("nanoworld costs off"); // as the rest of the tests have it
		fresh(server);
	}

	// ------------------------------------------------------------------ any gap

	static void gaps(final ClientGameTestContext context, final TestServerContext server) {
		final double x = GAP_X + 0.5;
		tp(server, x, GROUND, 0.5, 0.0F, 0.0F);
		context.waitTicks(30);
		ground(server, GAP_X, 10, 40);
		fresh(server);
		// one lane each, straight down z: a wall three high with this at your feet, air above it, a block over that (no room
		// to step up onto it: the only way on is through it)
		final String[][] lanes = {
			{"minecraft:stone_brick_stairs[facing=east]", "a stair turned sideways (you can see past it)"},
			{"minecraft:stone_brick_stairs[facing=north]", "a stair facing you (no way past)"},
			{"minecraft:chest[facing=north]", "a chest"},
			{"minecraft:stone_brick_slab[type=bottom]", "a slab"},
			{"minecraft:stone_bricks", "a full block"},
			{"minecraft:cauldron", "a cauldron"},
		};
		for (int k = 0; k < lanes.length; k++) {
			final int lx = GAP_X - 5 + 2 * k;
			server.runCommand("fill " + (lx - 1) + " " + GROUND + " 6 " + (lx + 1) + " " + (GROUND + 2) + " 6 minecraft:stone_bricks");
			server.runCommand("setblock " + lx + " " + GROUND + " 6 " + lanes[k][0]);
			server.runCommand("setblock " + lx + " " + (GROUND + 1) + " 6 minecraft:air");
		}
		context.waitTicks(10);
		for (int k = 0; k < lanes.length; k++) {
			final double lx = GAP_X - 5 + 2 * k + 0.5;
			fresh(server);
			tp(server, lx, GROUND, 3.5, 0.0F, 10.0F);
			context.waitTicks(10);
			final boolean film = k == 0;
			if (film) {
				// from in front and to the side the stair is open on
				ActionScreenshots.lookFrom(lx - 2.3, GROUND + 1.9, 3.4, lx, GROUND + 0.8, 6.2);
				context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
			}
			context.getInput().holdKey(options -> options.keyUp);
			int through = -1;
			for (int t = 0; t < 80; t++) {
				final double[] z = {0.0};
				context.runOnClient(client -> {
					client.player.setYRot(0.0F);
					z[0] = client.player.getZ();
				});
				if (through < 0 && z[0] - 0.3 > 7.0) {
					through = t;
				}
				if (film && t % 2 == 0 && t < 70) {
					ActionScreenshots.snap(context, String.format(Locale.ROOT, "gap-stair-%02d", t / 2));
				} else {
					context.waitTick();
				}
			}
			context.getInput().releaseKey(options -> options.keyUp);
			FixedCamera.active = false;
			final int got = through;
			context.runOnClient(client -> System.out.printf(Locale.ROOT, "[nanotech-test] gaps: walking into %s: %s (ended at z=%.2f)%n",
				lanesName(lanes, lx), got >= 0 ? String.format(Locale.ROOT, "through after %.1f s", got / 20.0) : "stopped there", client.player.getZ()));
		}
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));

		// chilled: no way into the sideways stair; chilled part way in: you still get out
		final double sx = GAP_X - 5 + 0.5;
		fresh(server);
		tp(server, sx, GROUND, 3.5, 0.0F, 10.0F);
		context.waitTicks(10);
		server.runOnServer(s -> nanotechbody.server.ChillServer.chill(me(s), "the test"));
		context.getInput().holdKey(options -> options.keyUp);
		for (int t = 0; t < 40; t++) {
			context.runOnClient(client -> client.player.setYRot(0.0F));
			context.waitTick();
		}
		context.getInput().releaseKey(options -> options.keyUp);
		context.runOnClient(client -> log("gaps", String.format(Locale.ROOT, "chilled, walking into the sideways stair: ended at z=%.2f (stopped before it if under 6)",
			client.player.getZ())));
		context.waitTicks(60);
		fresh(server);
		tp(server, sx, GROUND, 3.5, 0.0F, 10.0F);
		context.waitTicks(10);
		context.getInput().holdKey(options -> options.keyUp);
		boolean chilled = false;
		for (int t = 0; t < 80; t++) {
			final double[] z = {0.0};
			context.runOnClient(client -> {
				client.player.setYRot(0.0F);
				z[0] = client.player.getZ();
			});
			if (!chilled && z[0] > 6.2) {
				chilled = true;
				server.runOnServer(s -> nanotechbody.server.ChillServer.chill(me(s), "the test"));
				context.runOnClient(client -> log("gaps", String.format(Locale.ROOT, "chilled part way through, at z=%.2f", client.player.getZ())));
			}
			context.waitTick();
		}
		context.getInput().releaseKey(options -> options.keyUp);
		context.runOnClient(client -> log("gaps", String.format(Locale.ROOT, "...then: ended at z=%.2f (out the far side if over 7.3)", client.player.getZ())));

		// crouched still on top: a chest (only a sliver round its lid) holds you up; iron bars standing alone (open all round
		// their thin post) let you sink through. (A fence holds you up: you stand on its post, which pokes up above its block.)
		final String[][] tops = {{"minecraft:chest[facing=north]", "a chest"}, {"minecraft:iron_bars", "iron bars"}};
		for (int k = 0; k < tops.length; k++) {
			final int tx = GAP_X - 4 + 6 * k;
			server.runCommand("setblock " + tx + " " + GROUND + " 16 " + tops[k][0]);
			context.waitTicks(5);
			fresh(server);
			tp(server, tx + 0.5, GROUND + 1.7, 16.5, 0.0F, 40.0F);
			context.waitTicks(20);
			final double[] before = {0.0};
			context.runOnClient(client -> before[0] = client.player.getY());
			context.getInput().holdKey(options -> options.keyShift);
			context.waitTicks(60);
			context.getInput().releaseKey(options -> options.keyShift);
			final String what = tops[k][1];
			context.runOnClient(client -> log("gaps", String.format(Locale.ROOT, "crouched still on %s for 3 s: from y+%.2f to y+%.2f (%s)", what,
				before[0] - GROUND, client.player.getY() - GROUND, client.player.getY() < before[0] - 0.4 ? "sank through" : "held up")));
		}
		fresh(server);
	}

	private static String lanesName(final String[][] lanes, final double lx) {
		final int k = (int) Math.round((lx - 0.5 - (GAP_X - 5)) / 2.0);
		return lanes[Math.max(0, Math.min(lanes.length - 1, k))][1];
	}

	// ------------------------------------------------------------------ nanite mobs throwing snowballs

	static void snowThrow(final ClientGameTestContext context, final TestServerContext server) {
		final double x = SNOW_X + 0.5;
		tp(server, x, GROUND, 0.5, 0.0F, 0.0F);
		context.waitTicks(30);
		ground(server, SNOW_X, 14, 40);
		server.runCommand("difficulty normal");
		server.runCommand("time set midnight");
		final String[] as = {"BALL", "HUMAN"};
		for (String form : as) {
			fresh(server);
			server.runCommand("effect give @a minecraft:resistance 60 4 true");
			server.runOnServer(s -> NanoServer.setForm(me(s), NanoAttachments.get(me(s)).withForm(NanoForm.valueOf(form))));
			context.waitTicks(5);
			final int thrownBefore = nanotechbody.mob.NaniteMobTricks.snowThrown;
			server.runOnServer(s -> {
				final ServerPlayer p = me(s);
				final net.minecraft.world.entity.monster.zombie.Zombie zombie = net.minecraft.world.entity.EntityTypes.ZOMBIE.create(s.overworld(),
					net.minecraft.world.entity.EntitySpawnReason.COMMAND);
				zombie.setPos(p.getX(), p.getY(), p.getZ() + 8.0);
				zombie.setPersistenceRequired();
				zombie.addTag("thrower");
				s.overworld().addFreshEntity(zombie);
				nanotechbody.mob.NaniteMobs.set(zombie, true);
				zombie.setTarget(p);
			});
			int chilledAt = -1;
			for (int t = 0; t < 200 && chilledAt < 0; t++) {
				// (hold it back: it's here to throw, not to walk up and hit)
				server.runOnServer(s -> s.overworld().getEntities((Entity) null, new AABB(x - 20, GROUND - 4, -20, x + 20, GROUND + 10, 50),
					e -> e.entityTags().contains("thrower")).forEach(e -> {
						final ServerPlayer p = me(s);
						e.setPos(p.getX(), e.getY(), p.getZ() + 8.0);
						e.setDeltaMovement(0.0, e.getDeltaMovement().y, 0.0);
						if (e instanceof net.minecraft.world.entity.Mob mob) {
							mob.setTarget(p);
						}
					}));
				if (t == 30 && form.equals("BALL")) {
					ActionScreenshots.lookFrom(x + 5.0, GROUND + 2.0, 4.5, x, GROUND + 1.0, 4.5);
				}
				if (t >= 30 && t < 70 && form.equals("BALL") && t % 2 == 0) {
					ActionScreenshots.snap(context, String.format(Locale.ROOT, "snowthrow-%02d", (t - 30) / 2));
				} else {
					context.waitTick();
				}
				final boolean[] now = {false};
				server.runOnServer(s -> now[0] = NanoAttachments.get(me(s)).chilled());
				if (now[0]) {
					chilledAt = t;
				}
			}
			FixedCamera.active = false;
			final int at = chilledAt;
			server.runOnServer(s -> log("snowthrow", String.format(Locale.ROOT, "a nanite zombie 8 blocks away, you %s: threw %d, chilled %s, form now %s",
				form.equals("BALL") ? "rolled into a ball" : "in your own shape", nanotechbody.mob.NaniteMobTricks.snowThrown - thrownBefore,
				at >= 0 ? String.format(Locale.ROOT, "after %.1f s", at / 20.0) : "never (10 s)", NanoAttachments.get(me(s)).form())));
			server.runCommand("kill @e[type=!player]");
		}
		server.runCommand("time set 6000");
		fresh(server);
	}

	// ------------------------------------------------------------------ a pillager, met the way a player meets one

	/**
	 * Pillagers as a player meets them, with their own AI and crossbow (no target given to them): a plain one that isn't
	 * one of the throwers, a plain one that is, nanite ones 8, 2.5 and 1.5 blocks off, and a nanite one with you in
	 * creative. For each, whether it went for you, how many snowballs it threw and when the first came, and whether you
	 * got chilled. And how many plain mobs in a hundred are throwers.
	 */
	static void pillagerSnow(final ClientGameTestContext context, final TestServerContext server) {
		nanotechbody.mob.NaniteMobTricks.plainThrowers = true;
		final java.util.Random random = new java.util.Random(7);
		int throwers = 0;
		for (int i = 0; i < 10000; i++) {
			if (nanotechbody.mob.NaniteMobTricks.plainThrower(new java.util.UUID(random.nextLong(), random.nextLong()))) {
				throwers++;
			}
		}
		log("pillagersnow", String.format(Locale.ROOT, "plain mobs that throw snowballs: %.1f in a hundred", throwers / 100.0));
		final double x = SNOW_X + 0.5;
		tp(server, x, GROUND, 0.5, 0.0F, 0.0F);
		context.waitTicks(30);
		ground(server, SNOW_X, 14, 40);
		server.runCommand("difficulty normal");
		// {what, nanite, a thrower (plain ones), how far, you in creative, seconds}
		final Object[][] cases = {
			{"a plain pillager that isn't a thrower, 8 blocks away", false, false, 8.0, false, 30},
			{"a plain pillager that is a thrower, 8 blocks away", false, true, 8.0, false, 30},
			{"a nanite pillager 8 blocks away", true, false, 8.0, false, 15},
			{"a nanite pillager 2.5 blocks away", true, false, 2.5, false, 15},
			{"a nanite pillager 1.5 blocks away", true, false, 1.5, false, 15},
			{"a nanite pillager 8 blocks away, you in creative", true, false, 8.0, true, 15},
		};
		for (final Object[] c : cases) {
			fresh(server);
			server.runCommand("effect give @a minecraft:resistance 60 4 true");
			if ((Boolean) c[4]) {
				server.runCommand("gamemode creative @a");
			}
			context.waitTicks(5);
			final int before = nanotechbody.mob.NaniteMobTricks.snowThrown;
			final double away = (Double) c[3];
			final String[] name = {""};
			server.runOnServer(s -> {
				final ServerPlayer p = me(s);
				final net.minecraft.world.entity.monster.illager.Pillager pillager = net.minecraft.world.entity.EntityTypes.PILLAGER.create(s.overworld(),
					net.minecraft.world.entity.EntitySpawnReason.COMMAND);
				// (a plain one: one of the throwers or not, as asked)
				java.util.UUID id = java.util.UUID.randomUUID();
				while (nanotechbody.mob.NaniteMobTricks.plainThrower(id) != (Boolean) c[2]) {
					id = java.util.UUID.randomUUID();
				}
				pillager.setUUID(id);
				pillager.setPos(p.getX(), p.getY(), p.getZ() + away);
				pillager.setPersistenceRequired();
				pillager.addTag("pill");
				pillager.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.CROSSBOW));
				s.overworld().addFreshEntity(pillager);
				nanotechbody.mob.NaniteMobs.set(pillager, (Boolean) c[1]);
				name[0] = pillager.getDisplayName().getString();
			});
			int first = -1;
			int chilledAt = -1;
			boolean wentForYou = false;
			final int ticks = (Integer) c[5] * 20;
			for (int t = 0; t < ticks; t++) {
				final boolean[] now = {false, false};
				// (kept where it is, as one keeping its distance would be)
				server.runOnServer(s -> s.overworld().getEntities((Entity) null, new AABB(x - 20, GROUND - 4, -20, x + 20, GROUND + 10, 50),
					e -> e.entityTags().contains("pill")).forEach(e -> {
						final ServerPlayer p = me(s);
						e.setPos(p.getX(), e.getY(), p.getZ() + away);
						e.setDeltaMovement(0.0, e.getDeltaMovement().y, 0.0);
						if (e instanceof net.minecraft.world.entity.Mob mob && mob.getTarget() == p) {
							now[0] = true;
						}
						now[1] = NanoAttachments.get(p).chilled();
					}));
				wentForYou |= now[0];
				if (now[1] && chilledAt < 0) {
					chilledAt = t;
				}
				if (first < 0 && nanotechbody.mob.NaniteMobTricks.snowThrown > before) {
					first = t;
				}
				context.waitTick();
			}
			final int thrown = nanotechbody.mob.NaniteMobTricks.snowThrown - before;
			log("pillagersnow", String.format(Locale.ROOT, "%s (\"%s\"): went for you %s, threw %d in %d s%s, you chilled %s", c[0], name[0], wentForYou, thrown,
				(Integer) c[5], first >= 0 ? String.format(Locale.ROOT, " (the first after %.1f s)", first / 20.0) : "",
				chilledAt >= 0 ? String.format(Locale.ROOT, "after %.1f s", chilledAt / 20.0) : "never"));
			server.runCommand("kill @e[type=!player]");
		}
		nanotechbody.mob.NaniteMobTricks.plainThrowers = false;
		fresh(server);
	}
}
