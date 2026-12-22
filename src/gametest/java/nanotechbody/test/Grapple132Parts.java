package nanotechbody.test;

import java.util.Locale;
import nanotechbody.form.GrappleHold;
import nanotechbody.form.GrappleRules;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.form.NanoState;
import nanotechbody.server.YankServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * (1.32.0) The grapple arm holds on (NANOTECH_ONLY=grapple132): held, it holds on until the button's let go and you
 * swing on its strand (no fall damage while it holds, your feet kept off the ground, your speed kept when you let go: early and you
 * go fast, late and you go high); standing, it lifts you into the swing, and something level with you it pulls you along to; jump reels you in and crouch
 * lets more out; under a ceiling you hang there; a quick tap lets go at once; it fires underwater; in the air, aimed at open
 * sky, it grabs the best spot ahead. One click moves you: held at a mob, it holds you the way a block does (jump reels you to
 * it, over what's in the way; you swing from a golem; a flying happy ghast carries you; the Ender Dragon and someone's pet hold
 * you too). A double-click moves the mob: pulled to you, kept in your grip while the second click's held, locking on to a
 * hostile one near your aim (without taking you off your thrusters), and a golem or someone's pet can't be. From the power
 * wheel, or with a screen open, it holds on by itself until a right-click. Quick Charge and Riptide make it faster; reeling
 * and the grip cost a little energy; it reaches 160 blocks. Each check says PASS or FAIL in the log.
 */
@SuppressWarnings("UnstableApiUsage")
final class Grapple132Parts {
	private Grapple132Parts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -15200;
	private static final double CX = X + 0.5;

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static void log(final String text) {
		System.out.println("[nanotech-test] grapple132: " + text);
	}

	private static void check(final String what, final boolean ok, final String detail) {
		log((ok ? "PASS " : "FAIL ") + what + " (" + detail + ")");
	}

	private static Entity tagged(final MinecraftServer s, final String tag) {
		return s.overworld().getEntities((Entity) null, new AABB(CX - 200, GROUND - 40, -200, CX + 200, GROUND + 80, 200),
			e -> e.entityTags().contains(tag)).stream().findFirst().orElse(null);
	}

	/** A clear flat field, everything else taken away, you at its start looking down it (+z). */
	private static void reset(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		noMobs(server);
		release(context);
		server.runCommand("clear @a");
		// (in two halves: one fill takes 32768 blocks at most)
		server.runCommand(String.format(Locale.ROOT, "fill %d %d -10 %d %d 17 minecraft:air", X - 12, GROUND, X + 12, GROUND + 44));
		server.runCommand(String.format(Locale.ROOT, "fill %d %d 18 %d %d 46 minecraft:air", X - 12, GROUND, X + 12, GROUND + 44));
		server.runCommand(String.format(Locale.ROOT, "fill %d %d -10 %d %d 46 minecraft:grass_block", X - 12, GROUND - 1, X + 12, GROUND - 1));
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d 0.5 0 0", CX, GROUND));
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			NanoAttachments.setEnergy(p, nanotechbody.form.EnergyRules.MAX);
			p.setHealth(p.getMaxHealth());
			p.resetFallDistance();
			p.setDeltaMovement(Vec3.ZERO);
		});
		context.waitTicks(15);
	}

	private static void release(final ClientGameTestContext context) {
		context.getInput().releaseKey(options -> options.keyUse);
		context.getInput().releaseKey(options -> options.keyJump);
		context.getInput().releaseKey(options -> options.keyShift);
		context.getInput().releaseKey(options -> options.keyUp);
	}

	/** You (your own game and the world) looking at this spot. */
	private static void lookAt(final ClientGameTestContext context, final TestServerContext server, final double x, final double y, final double z) {
		for (int k = 0; k < 2; k++) {
			final float[] turn = new float[2];
			context.runOnClient(client -> {
				final Vec3 way = new Vec3(x, y, z).subtract(client.player.getEyePosition());
				turn[0] = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
				turn[1] = (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance()));
				client.player.setYRot(turn[0]);
				client.player.setXRot(turn[1]);
			});
			server.runOnServer(s -> {
				player(s).setYRot(turn[0]);
				player(s).setXRot(turn[1]);
			});
			context.waitTicks(2);
		}
	}

	private static NanoState state(final TestServerContext server) {
		return server.computeOnServer(s -> NanoAttachments.get(player(s)));
	}

	private static GrappleHold clientHold(final ClientGameTestContext context) {
		return context.computeOnClient(client -> GrappleRules.hold(client.player));
	}

	/** Two quick clicks of the use button; {@code hold}: the second one's held down. */
	private static void doubleClick(final ClientGameTestContext context, final boolean hold) {
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(2);
		context.getInput().releaseKey(options -> options.keyUse);
		context.waitTicks(2);
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(2);
		if (!hold) {
			context.getInput().releaseKey(options -> options.keyUse);
		}
	}

	/** Looking right at the mob with this tag, turned this many degrees to the side of it. (Not by the world's lookAt: that turns you a tick later.) */
	private static void lookAtMob(final ClientGameTestContext context, final TestServerContext server, final float off) {
		final float[] turn = new float[2];
		server.runOnServer(s -> {
			final Vec3 way = tagged(s, "g132").getBoundingBox().getCenter().subtract(player(s).getEyePosition());
			turn[0] = (float) Math.toDegrees(Math.atan2(-way.x, way.z)) + off;
			turn[1] = (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance()));
			player(s).setYRot(turn[0]);
			player(s).setXRot(turn[1]);
		});
		context.runOnClient(client -> {
			client.player.setYRot(turn[0]);
			client.player.setXRot(turn[1]);
		});
		context.waitTicks(2);
	}

	/** Every mob gone at once (killed, they'd stay a second as they fall over). */
	private static void noMobs(final TestServerContext server) {
		server.runOnServer(s -> {
			final java.util.List<Entity> all = new java.util.ArrayList<>();
			s.overworld().getAllEntities().forEach(all::add);
			for (Entity e : all) {
				if (!(e instanceof net.minecraft.world.entity.player.Player)) {
					e.discard();
				}
			}
		});
	}

	private static Vec3 mobAt(final TestServerContext server) {
		return server.computeOnServer(s -> {
			final Entity mob = tagged(s, "g132");
			return mob == null ? Vec3.ZERO : mob.position();
		});
	}

	private static Vec3 meAt(final TestServerContext server) {
		return server.computeOnServer(s -> player(s).position());
	}

	private static double mobOff(final TestServerContext server) {
		return server.computeOnServer(s -> {
			final Entity mob = tagged(s, "g132");
			return mob == null ? -1.0 : (double) mob.distanceTo(player(s));
		});
	}

	private static boolean mobHeld(final TestServerContext server) {
		return server.computeOnServer(s -> YankServer.pulling(player(s)));
	}

	private static String said(final ClientGameTestContext context) {
		return context.computeOnClient(client -> {
			final net.minecraft.network.chat.Component text = ((nanotechbody.client.mixin.HudAccessor) client.gui.hud).nanotech$getOverlayMessage();
			return text == null ? "-" : text.getString();
		});
	}

	/** The suit's enchantments: just these (pairs of an enchantment and its level), all on. */
	private static void suit(final TestServerContext server, final Object... pairs) {
		server.runOnServer(s -> {
			final net.minecraft.world.item.enchantment.ItemEnchantments.Mutable all = new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(
				net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
			for (int i = 0; i < pairs.length; i += 2) {
				@SuppressWarnings("unchecked")
				final net.minecraft.resources.ResourceKey<net.minecraft.world.item.enchantment.Enchantment> key =
					(net.minecraft.resources.ResourceKey<net.minecraft.world.item.enchantment.Enchantment>) pairs[i];
				all.set(s.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).getOrThrow(key), (Integer) pairs[i + 1]);
			}
			nanotechbody.form.SuitEnchants.setOff(player(s), java.util.List.of());
			nanotechbody.form.SuitEnchants.set(player(s), all.toImmutable());
		});
	}

	/** Reeling in with jump along a line to a far wall: the fastest you go (blocks a tick). */
	private static double reelSpeed(final ClientGameTestContext context) {
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(6);
		context.getInput().holdKey(options -> options.keyJump);
		final double[] most = {0.0};
		for (int t = 0; t < 34; t++) {
			context.waitTick();
			context.runOnClient(client -> most[0] = Math.max(most[0], client.player.getDeltaMovement().length()));
		}
		release(context);
		context.waitTicks(5);
		return most[0];
	}

	/**
	 * (NANOTECH_ONLY=wild132, in a normal world: NANOTECH_WORLD=normal) Swinging through the world as it comes, hills, trees, houses
	 * and all: 15 seconds of it in each kind of place, and how far that gets you.
	 */
	static void wild(final ClientGameTestContext context, final TestServerContext server) {
		server.runCommand("time set noon");
		server.runCommand("weather clear");
		server.runCommand("difficulty peaceful");
		server.runCommand("nanoworld costs off");
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, false);
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			client.options.renderDistance().set(8);
		});
		final String only = System.getenv().getOrDefault("NANOTECH_PLACES", "");
		final String[] places = {"forest", "dark_forest", "jungle", "taiga", "savanna", "plains", "village", "windswept_hills"};
		for (String place : places) {
			if (!only.isEmpty() && !only.contains(place)) {
				continue;
			}
			final net.minecraft.core.BlockPos at = server.computeOnServer(s -> {
				final net.minecraft.server.level.ServerLevel level = s.overworld();
				final net.minecraft.core.BlockPos from = new net.minecraft.core.BlockPos(0, 80, 0);
				if (place.equals("village")) {
					return level.findNearestMapStructure(net.minecraft.tags.StructureTags.VILLAGE, from, 100, false);
				}
				final var found = level.findClosestBiome3d(biome -> biome.unwrapKey().map(key -> key.identifier().getPath().equals(place)).orElse(false), from, 6400, 32, 64);
				return found == null ? null : found.getFirst();
			});
			if (at == null) {
				log("wild " + place + ": none found");
				continue;
			}
			ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
			release(context);
			server.runCommand("gamemode spectator @a");
			final int x = at.getX();
			final int z = at.getZ() - (place.equals("village") ? 60 : 0);
			server.runCommand(String.format(Locale.ROOT, "tp @a %d 150 %d 0 20", x, z));
			server.runCommand(String.format(Locale.ROOT, "forceload add %d %d %d %d", x - 48, z - 16, x + 48, z + 300));
			context.waitTicks(20);
			final long start = System.nanoTime();
			boolean drawn = false;
			while (!drawn && System.nanoTime() - start < 150e9) {
				context.waitTicks(20);
				drawn = server.computeOnServer(s -> {
					for (int cz = z - 16 >> 4; cz <= z + 300 >> 4; cz++) {
						for (int cx = x - 48 >> 4; cx <= x + 48 >> 4; cx++) {
							if (!s.overworld().hasChunk(cx, cz)) {
								return false;
							}
						}
					}
					return true;
				});
			}
			final double gy = server.computeOnServer(s -> (double) s.overworld().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z));
			server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %.1f %.1f 0 -6", x + 0.5, gy, z + 0.5));
			context.waitTicks(10);
			server.runCommand("gamemode survival @a");
			ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
			try {
				ActionScreenshots.connection.waitForChunksRender(true, 1200);
			} catch (AssertionError e) {
				log("wild " + place + ": still drawing");
			}
			final Swinger me = new Swinger(0.0F);
			final Vec3 from = meAt(server);
			final StringBuilder way = new StringBuilder();
			for (int t = 0; t < 300; t++) {
				me.tick(context);
				if (t % 10 == 0) {
					final Vec3 now = context.computeOnClient(client -> client.player.position());
					final double over = context.computeOnClient(client -> client.player.getY()
						- client.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, client.player.getBlockX(), client.player.getBlockZ()));
					way.append(String.format(Locale.ROOT, "%.0f/%.0f ", now.z - from.z, over));
				}
				if (t % 30 == 15) {
					ActionScreenshots.snap(context, "wild-" + place + "-" + t);
				} else {
					context.waitTick();
				}
			}
			me.stop(context);
			final Vec3 to = meAt(server);
			final double hurt = server.computeOnServer(s -> (double) (player(s).getMaxHealth() - player(s).getHealth()));
			log(String.format(Locale.ROOT, "wild %s at %d, %d%s: %.0f blocks on (%.1f a second), %d swings, on the ground %d times, bumped %d ticks, %.0f a second at the fastest, "
				+ "%.2f the longest step, %.0f up at the highest from %.0f, hurt %.0f", place, x, z, drawn ? "" : " (not all loaded)", Math.hypot(to.x - from.x, to.z - from.z),
				Math.hypot(to.x - from.x, to.z - from.z) / 15.0, me.swings, me.grounds, me.bumps, me.fastest * 20.0, me.leap, me.highest, from.y, hurt));
			log("wild " + place + " the way (along/off the ground, every half second): " + way);
			log(String.format(Locale.ROOT, "wild %s: picking a spot took %.2f ms each time (%d times)", place, nanotechbody.client.NanoInput.spotNanos / 1.0E6
				/ Math.max(1, nanotechbody.client.NanoInput.spotPicks), nanotechbody.client.NanoInput.spotPicks));
			nanotechbody.client.NanoInput.spotNanos = 0L;
			nanotechbody.client.NanoInput.spotPicks = 0;
			context.waitTicks(20);
			server.runCommand(String.format(Locale.ROOT, "forceload remove %d %d %d %d", x - 48, z - 16, x + 48, z + 300));
		}
		release(context);
		log("wild done");
	}

	/**
	 * (NANOTECH_ONLY=swing132) Swinging from tree to tree the way you'd play it, from the ground: ordinary trees, 6 to 11 blocks
	 * high, 14 to 20 apart, to either side of the way. Run, jump, hold the button at the top of the jump, let go on the way up,
	 * hold it again as you start to fall, looking straight ahead all the while. How far that gets you in 15 seconds, how fast,
	 * and how often you touch the ground.
	 */
	static void swingChain(final ClientGameTestContext context, final TestServerContext server) {
		final int x = X + 300;
		final double cx = x + 0.5;
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d 0.5 0 0", cx, GROUND));
		context.waitTicks(40);
		server.runCommand("gamemode survival @a");
		server.runCommand("time set noon");
		server.runCommand("nanoworld costs off");
		server.runCommand("difficulty peaceful");
		server.runCommand(String.format(Locale.ROOT, "forceload add %d -20 %d 300", x - 16, x + 16));
		context.waitTicks(40);
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, false);
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			client.options.renderDistance().set(12);
		});
		noMobs(server);
		release(context);
		server.runCommand("clear @a");
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		// the trees
		final int[][] trees = {{-5, 16, 8}, {4, 32, 7}, {-4, 50, 10}, {6, 66, 8}, {-6, 82, 6}, {3, 98, 9}, {-5, 116, 11}, {5, 132, 7}, {-3, 148, 8}, {6, 166, 9},
			{-5, 182, 7}, {4, 198, 10}, {-6, 214, 8}, {5, 232, 8}, {-4, 248, 9}, {4, 264, 7}};
		for (int[] tree : trees) {
			final int tx = x + tree[0];
			final int tz = tree[1];
			final int top = GROUND + tree[2] - 1;
			server.runCommand(String.format(Locale.ROOT, "fill %d %d %d %d %d %d minecraft:oak_leaves[persistent=true]", tx - 2, top - 2, tz - 2, tx + 2, top - 1, tz + 2));
			server.runCommand(String.format(Locale.ROOT, "fill %d %d %d %d %d %d minecraft:oak_leaves[persistent=true]", tx - 1, top, tz - 1, tx + 1, top, tz + 1));
			server.runCommand(String.format(Locale.ROOT, "fill %d %d %d %d %d %d minecraft:oak_log", tx, GROUND, tz, tx, top - 1, tz));
		}
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d -2.5 0 -5", cx, GROUND));
		context.waitTicks(20);
		try {
			ActionScreenshots.connection.waitForChunksRender(true, 1200);
		} catch (AssertionError e) {
			log("the trees still drawing");
		}
		final double[] v = new double[6];
		final boolean[] is = new boolean[3];
		int jumped = -20;
		final StringBuilder trail = new StringBuilder();
		boolean held = false;
		int since = 0;
		double fastest = 0.0;
		int grounds = 0;
		boolean wasOn = true;
		double before = 0.0;
		int grabs = 0;
		context.getInput().holdKey(options -> options.keyUp);
		context.getInput().holdKey(options -> options.keySprint);
		final StringBuilder path = new StringBuilder();
		for (int t = 0; t < 300; t++) {
			context.runOnClient(client -> {
				client.player.setYRot((float) Math.toDegrees(Math.atan2(client.player.getX() - cx, 24.0)) * 0.8F);
				client.player.setXRot(-5.0F);
				final Vec3 d = client.player.getDeltaMovement();
				v[0] = d.y;
				v[1] = d.horizontalDistance();
				v[2] = client.player.getZ();
				v[3] = client.player.getY() - GROUND;
				is[0] = client.player.onGround();
				is[1] = GrappleRules.hold(client.player) != null;
				is[2] = GrappleRules.hauled;
				v[4] = GrappleRules.strand;
				final GrappleHold h = GrappleRules.hold(client.player);
				v[5] = h == null ? 1.0E9 : h.point().z; // (past it yet?)
			});
			if (is[0] && !held && t > 6 && t - jumped > 10) { // (two jumps close together are the thrusters)
				context.getInput().holdKeyFor(options -> options.keyJump, 1);
				jumped = t;
			}
			trail.append(String.format(Locale.ROOT, "%d:%.1f/%.1f/%.1f v%.2f,%.2f%s%s ", t, v[2], v[3], v[4], v[1], v[0], is[1] ? is[2] ? "h" : "s" : held ? "." : "", is[0] ? "G" : ""));
			fastest = Math.max(fastest, Math.hypot(v[0], v[1]));
			if (is[0] && !wasOn && t > 20) {
				grounds++;
				log(String.format(Locale.ROOT, "  touched the ground at z %.0f, tick %d", v[2], t));
			}
			wasOn = is[0];
			since++;
			if (!held && !is[0] && v[0] < 0.1 && since > 2 && t > 8) {
				context.getInput().holdKey(options -> options.keyUse);
				held = true;
				since = 0;
			} else if (held && since > 6 && (v[0] > 0.15 && v[0] < before && (v[5] < v[2] || since > 30) || is[0] && since > 12 || since > 50)) {
				final String on = context.computeOnClient(client -> {
					final GrappleHold h = GrappleRules.hold(client.player);
					return h == null ? "nothing" : String.format(Locale.ROOT, "%.0f, %.0f up, %.0f along, strand %.1f", h.point().x - cx, h.point().y - GROUND, h.point().z, GrappleRules.strand);
				});
				context.getInput().releaseKey(options -> options.keyUse);
				held = false;
				since = 0;
				grabs++;
				log(String.format(Locale.ROOT, "  swing %d: from %s; let go at z %.0f, %.1f up, %.2f along and %.2f up a tick, tick %d", grabs, on, v[2], v[3], v[1], v[0], t));
			}
			before = v[0];
			if (t % 10 == 0) {
				path.append(String.format(Locale.ROOT, "%.0f/%.0f ", v[2], v[3]));
			}
			if (t % 6 == 0 && t < 120) {
				ActionScreenshots.snap(context, String.format(Locale.ROOT, "swing132-%03d", t));
			} else {
				context.waitTick();
			}
		}
		release(context);
		context.getInput().releaseKey(options -> options.keySprint);
		log("the way (along/up, every half second): " + path);
		log("every tick (along/up/strand, speed along, up; s: on a strand, h: hauled, G: on the ground): " + trail);
		final double far = v[2] + 2.5;
		check("swinging from tree to tree: 15 seconds gets you a long way", far > 150.0, String.format(Locale.ROOT, "%.0f blocks, %.1f a second, %d swings, %.0f a second at the fastest",
			far, far / 15.0, grabs, fastest * 20.0));
		check("swinging from tree to tree: hardly ever on the ground", grounds <= 2, grounds + " times");
		server.runCommand(String.format(Locale.ROOT, "forceload remove %d -20 %d 300", x - 16, x + 16));
		context.runOnClient(client -> client.options.renderDistance().set(8));
		server.runCommand("difficulty normal");
	}

	static void grapple(final ClientGameTestContext context, final TestServerContext server) {
		server.runCommand(String.format(Locale.ROOT, "forceload add %d -220 %d 220", X - 40, X + 40));
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d 0.5 0 0", CX, GROUND));
		context.waitTicks(40);
		server.runCommand("gamemode survival @a");
		server.runCommand("time set noon");
		server.runCommand("nanoworld costs off");
		server.runCommand("difficulty peaceful");
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, false);
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		});
		check("the reach is 160 blocks", GrappleRules.range() == 160.0, "range " + GrappleRules.range());

		// 1. held: it holds on, you swing (reeled up a little to start, then on the strand), no fall damage, it never lets go
		// by itself; let go of the button and you fly off with your speed
		reset(context, server);
		server.runCommand(String.format(Locale.ROOT, "fill %d %d 10 %d %d 14 minecraft:stone", X - 2, GROUND + 18, X + 2, GROUND + 18));
		context.waitTicks(5);
		lookAt(context, server, CX, GROUND + 18.0, 12.5);
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(10);
		final GrappleHold hold = clientHold(context);
		check("held: the arm has hold", hold != null && state(server).form() == NanoForm.GRAPPLE, "form " + state(server).form());
		// reel up a little, then swing
		context.getInput().holdKey(options -> options.keyJump);
		context.waitTicks(12);
		context.getInput().releaseKey(options -> options.keyJump);
		final double[] most = {0.0, Double.MAX_VALUE, Double.MIN_VALUE, 0.0, 0.0};
		final boolean[] crossed = {false, false};
		FixedCamera.set(CX + 13.0, GROUND + 9.0, 12.5, 90.0F, 0.0F);
		FixedCamera.active = true;
		for (int t = 0; t < 80; t++) {
			if (t % 8 == 0) {
				ActionScreenshots.snap(context, String.format(Locale.ROOT, "g132-swing-%02d", t));
			}
			context.waitTick();
			context.runOnClient(client -> {
				final GrappleHold h = GrappleRules.hold(client.player);
				if (h == null) {
					return;
				}
				final Vec3 hands = client.player.position().add(0.0, GrappleRules.HANDS, 0.0);
				most[0] = Math.max(most[0], GROUND + 1.0 - client.player.getY());
				most[1] = Math.min(most[1], client.player.getZ());
				most[2] = Math.max(most[2], client.player.getZ());
				most[3] = Math.max(most[3], client.player.getDeltaMovement().length());
				most[4] = Math.max(most[4], client.player.fallDistance);
				crossed[client.player.getZ() < 12.5 ? 0 : 1] = true;
			});
		}
		FixedCamera.active = false;
		check("held: still holding on after 4 seconds", state(server).form() == NanoForm.GRAPPLE, "form " + state(server).form());
		check("held: it swings through under the spot (both sides of it)", crossed[0] && crossed[1],
			String.format(Locale.ROOT, "z from %.1f to %.1f, the spot at 12.5", most[1], most[2]));
		check("held: your feet keep about a block off the ground", most[0] < 0.4, String.format(Locale.ROOT, "%.2f up at the lowest", 1.0 - most[0]));
		// (26.4 counts a tick's fall after you've moved: at most that one tick's is ever there)
		check("held: no fall building up", most[4] < most[3] + 0.05, String.format(Locale.ROOT, "fall %.2f at most, one tick's", most[4]));
		check("held: no faster than 60 blocks a second", most[3] <= GrappleRules.FASTEST + 1.0E-3, String.format(Locale.ROOT, "fastest %.2f", most[3]));
		final double[] speed = new double[1];
		context.runOnClient(client -> speed[0] = client.player.getDeltaMovement().horizontalDistance());
		context.getInput().releaseKey(options -> options.keyUse);
		context.waitTicks(2);
		final double[] after = new double[1];
		context.runOnClient(client -> after[0] = client.player.getDeltaMovement().horizontalDistance());
		check("let go: the arm lets go", state(server).form() != NanoForm.GRAPPLE, "form " + state(server).form());
		check("let go: you keep your speed", after[0] > speed[0] * 0.6 - 0.02, String.format(Locale.ROOT, "%.2f before, %.2f after", speed[0], after[0]));
		context.waitTicks(60);

		// 1b. standing, no jump: it gets you off your feet and into the swing; crouching, you stay on them
		reset(context, server);
		server.runCommand(String.format(Locale.ROOT, "fill %d %d 18 %d %d 20 minecraft:stone", X - 2, GROUND + 16, X + 2, GROUND + 16));
		context.waitTicks(5);
		lookAt(context, server, CX, GROUND + 16.0, 19.0);
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(16);
		final Vec3 lifted = meAt(server);
		context.waitTicks(20);
		final Vec3 further = meAt(server);
		check("standing, no jump: it lifts you into the swing", lifted.y > GROUND + 0.5 && further.z > 9.0 && further.y > GROUND + 0.6,
			String.format(Locale.ROOT, "%.1f up after 0.8 seconds; %.1f up at z %.1f after 1.8", lifted.y - GROUND, further.y - GROUND, further.z));
		// left to itself (no keys), it settles under the spot
		context.waitTicks(180);
		final Vec3 rest = meAt(server);
		check("no keys: you settle down under it", Math.abs(rest.z - 19.0) < 1.5 && Math.abs(rest.x - CX) < 1.0 && rest.y > GROUND + 0.6,
			String.format(Locale.ROOT, "%.1f from under it after 10 seconds, %.1f up", Math.abs(rest.z - 19.0), rest.y - GROUND));
		release(context);
		context.waitTicks(30);
		reset(context, server);
		server.runCommand(String.format(Locale.ROOT, "fill %d %d 18 %d %d 20 minecraft:stone", X - 2, GROUND + 16, X + 2, GROUND + 16));
		context.waitTicks(5);
		lookAt(context, server, CX, GROUND + 16.0, 19.0);
		context.getInput().holdKey(options -> options.keyShift);
		context.waitTicks(3);
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(30);
		check("crouching: you stay on your feet, holding on", meAt(server).y < GROUND + 0.1 && meAt(server).z < 1.5 && state(server).form() == NanoForm.GRAPPLE,
			String.format(Locale.ROOT, "%.1f up at z %.1f, form %s", meAt(server).y - GROUND, meAt(server).z, state(server).form()));
		release(context);
		context.waitTicks(10);

		// 1c. something about level with you: holding on pulls you along to it, for a little energy; once you're there, you stand
		reset(context, server);
		server.runCommand(String.format(Locale.ROOT, "fill %d %d 24 %d %d 25 minecraft:stone", X - 4, GROUND, X + 4, GROUND + 5));
		server.runCommand("nanoworld costs on");
		context.waitTicks(5);
		lookAt(context, server, CX, GROUND + 1.6, 24.0);
		server.runOnServer(s -> NanoAttachments.setEnergy(player(s), 50.0F));
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(8);
		final float hauledFrom = server.computeOnServer(s -> NanoAttachments.energy(player(s)));
		context.waitTicks(20);
		final float hauledTo = server.computeOnServer(s -> NanoAttachments.energy(player(s)));
		context.waitTicks(30);
		check("level with you: held, it pulls you there", meAt(server).z > 22.0 && meAt(server).y < GROUND + 1.6 && state(server).form() == NanoForm.GRAPPLE,
			String.format(Locale.ROOT, "at z %.1f (the wall's at 24), %.1f up", meAt(server).z, meAt(server).y - GROUND));
		check("level with you: that costs a little energy", hauledTo < hauledFrom - 0.6F && hauledTo > hauledFrom - 1.3F,
			String.format(Locale.ROOT, "%.2f -> %.2f in a second", hauledFrom, hauledTo));
		server.runCommand("nanoworld costs off");
		release(context);
		context.waitTicks(10);

		// 1d. when you let go decides where it takes you: early in the upswing you go fast, at the top you go high
		final double[][] went = new double[2][];
		for (int way = 0; way < 2; way++) {
			reset(context, server);
			server.runCommand(String.format(Locale.ROOT, "fill %d %d 18 %d %d 20 minecraft:stone", X + 4, GROUND + 22, X + 6, GROUND + 24));
			context.waitTicks(5);
			lookAt(context, server, X + 5.5, GROUND + 22.0, 19.0);
			context.getInput().holdKey(options -> options.keyUse);
			context.waitTicks(4);
			context.runOnClient(client -> {
				client.player.setYRot(0.0F);
				client.player.setXRot(0.0F);
			});
			context.getInput().holdKey(options -> options.keyUp);
			final double[] at = {0.0, 0.0, 0.0, 0.0, 1.0};
			boolean held = true;
			double wasUp = 0.0;
			int took = 0;
			for (int t = 0; t < 200; t++) {
				took++;
				context.waitTick();
				context.runOnClient(client -> {
					final Vec3 d = client.player.getDeltaMovement();
					at[0] = d.y;
					at[1] = d.horizontalDistance();
					at[2] = client.player.getZ();
					at[3] = Math.max(at[3], client.player.getY() - GROUND);
					at[4] = client.player.onGround() ? 1.0 : 0.0;
				});
				if (held && at[2] > 20.0 && (way == 0 ? at[0] > at[1] * 0.45 : at[0] < 0.1 && wasUp > at[0])) {
					context.getInput().releaseKey(options -> options.keyUse);
					held = false;
				}
				wasUp = at[0];
				if (!held && at[4] > 0.5) {
					break;
				}
			}
			went[way] = new double[] {at[2], at[3], at[2] / took * 20.0};
			release(context);
			context.waitTicks(10);
		}
		check("let go early and you go fast, late and you go high", went[0][2] > went[1][2] + 1.0 && went[1][1] > went[0][1] + 2.0,
			String.format(Locale.ROOT, "early: %.1f blocks a second, %.0f in all, %.1f up at the highest; at the top: %.1f a second, %.0f in all, %.1f up", went[0][2], went[0][0],
				went[0][1], went[1][2], went[1][0], went[1][1]));

		// 2. a quick tap: it lets go again at once (no more zip), and says how to hold on
		reset(context, server);
		server.runCommand(String.format(Locale.ROOT, "fill %d %d 20 %d %d 22 minecraft:stone", X - 1, GROUND, X + 1, GROUND + 9));
		context.waitTicks(5);
		lookAt(context, server, CX, GROUND + 10.0, 21.5);
		context.runOnClient(client -> ActionScreenshots.setHud(client, true));
		context.getInput().holdKeyFor(options -> options.keyUse, 2);
		context.waitTicks(3);
		final String note = said(context);
		context.waitTicks(12);
		final double[] top = new double[3];
		server.runOnServer(s -> {
			top[0] = player(s).getY() - GROUND;
			top[1] = player(s).getZ();
		});
		check("a quick tap: lets go at once, you stay where you are", top[0] < 0.5 && top[1] < 1.5 && state(server).form() != NanoForm.GRAPPLE,
			String.format(Locale.ROOT, "%.1f up at z %.1f, form %s", top[0], top[1], state(server).form()));
		check("a quick tap: says how to hold on", note.contains("Hold right-click"), "on screen: " + note);
		context.runOnClient(client -> ActionScreenshots.setHud(client, false));

		// 2b. held, and jump held: up over the edge onto the top of the pillar, where you stand, still holding on
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(6);
		context.getInput().holdKey(options -> options.keyJump);
		context.waitTicks(50);
		context.getInput().releaseKey(options -> options.keyJump);
		context.waitTicks(10);
		server.runOnServer(s -> {
			top[0] = player(s).getY() - GROUND;
			top[1] = player(s).getZ();
		});
		check("held and reeled in: on top of the pillar, still holding on", top[0] > 9.5 && state(server).form() == NanoForm.GRAPPLE,
			String.format(Locale.ROOT, "%.1f up at z %.1f, form %s", top[0], top[1], state(server).form()));
		release(context);
		context.waitTicks(4);
		check("held and reeled in: let go of the button and it lets go", state(server).form() != NanoForm.GRAPPLE, "form " + state(server).form());

		// 3. reeled all the way in under a ceiling, you hang there; crouch lets out more strand
		reset(context, server);
		server.runCommand(String.format(Locale.ROOT, "fill %d %d 4 %d %d 12 minecraft:stone", X - 3, GROUND + 14, X + 3, GROUND + 14));
		context.waitTicks(5);
		lookAt(context, server, CX, GROUND + 14.0, 8.5);
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(8);
		context.getInput().holdKey(options -> options.keyJump);
		context.waitTicks(50);
		context.getInput().releaseKey(options -> options.keyJump);
		context.waitTicks(40);
		final double[] hang = new double[2];
		server.runOnServer(s -> hang[0] = player(s).getY() - GROUND);
		check("reeled in: hanging under the ceiling", state(server).form() == NanoForm.GRAPPLE && hang[0] > 11.0,
			String.format(Locale.ROOT, "%.1f up (the ceiling's underside at 14), form %s", hang[0], state(server).form()));
		context.getInput().holdKey(options -> options.keyShift);
		context.waitTicks(20);
		context.getInput().releaseKey(options -> options.keyShift);
		context.waitTicks(20);
		server.runOnServer(s -> hang[1] = player(s).getY() - GROUND);
		check("crouch: lets out more strand", hang[1] < hang[0] - 3.0, String.format(Locale.ROOT, "%.1f up, from %.1f", hang[1], hang[0]));
		context.getInput().releaseKey(options -> options.keyUse);
		context.waitTicks(40);

		// 4. underwater: it grabs a block, and reels you in
		reset(context, server);
		server.runCommand(String.format(Locale.ROOT, "fill %d %d -2 %d %d 16 minecraft:stone", X - 4, GROUND - 9, X + 4, GROUND - 1));
		server.runCommand(String.format(Locale.ROOT, "fill %d %d -1 %d %d 15 minecraft:water", X - 3, GROUND - 8, X + 3, GROUND - 1));
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d 0.5 0 0", CX, GROUND - 7));
		context.waitTicks(20);
		lookAt(context, server, CX, GROUND - 5.0, 16.0);
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(10);
		final double[] wet = new double[2];
		server.runOnServer(s -> wet[0] = player(s).getZ());
		check("underwater: the arm has hold", state(server).form() == NanoForm.GRAPPLE, "form " + state(server).form());
		context.getInput().holdKey(options -> options.keyJump);
		context.waitTicks(30);
		context.getInput().releaseKey(options -> options.keyJump);
		server.runOnServer(s -> wet[1] = player(s).getZ());
		check("underwater: reeled toward the wall", wet[1] > wet[0] + 5.0, String.format(Locale.ROOT, "z %.1f to %.1f", wet[0], wet[1]));
		release(context);
		context.waitTicks(10);
		server.runCommand(String.format(Locale.ROOT, "fill %d %d -2 %d %d 16 minecraft:air", X - 4, GROUND - 9, X + 4, GROUND - 1));
		server.runCommand(String.format(Locale.ROOT, "fill %d %d -10 %d %d 40 minecraft:grass_block", X - 12, GROUND - 1, X + 12, GROUND - 1));

		// 5. in the air, aimed at open sky: it grabs a spot on the tower just off to the side, ahead and above
		reset(context, server);
		server.runCommand(String.format(Locale.ROOT, "fill %d %d 24 %d %d 26 minecraft:stone", X + 5, GROUND, X + 7, GROUND + 44));
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d 0.5 0 -8", CX, GROUND + 26));
		context.runOnClient(client -> {
			client.player.setYRot(0.0F);
			client.player.setXRot(-8.0F);
		});
		context.waitTicks(3);
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(4);
		final GrappleHold sky = clientHold(context);
		check("aimed at the sky: it grabs the tower", sky != null && sky.block().getX() >= X + 5 && sky.block().getX() <= X + 7 && sky.block().getY() > GROUND + 26,
			sky == null ? "no hold" : "grabbed " + sky.block().toShortString());
		release(context);
		context.waitTicks(40);

		// 6. one click at a cow, held: it holds you, the way a block does (it isn't pulled in); jump reels you to it
		final String cowAt = "summon minecraft:cow %.1f %d %.1f {Tags:[\"g132\"],Rotation:[180f,0f],PersistenceRequired:1b}";
		reset(context, server);
		server.runCommand(String.format(Locale.ROOT, cowAt, CX, GROUND, 18.5));
		context.waitTicks(10);
		lookAtMob(context, server, 0.0F);
		final Vec3 cowFrom = mobAt(server);
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(12);
		final NanoState onCow = state(server);
		check("one click at a cow, held: it holds you", onCow.form() == NanoForm.GRAPPLE && onCow.grapple().filter(GrappleHold::onMob).isPresent() && !mobHeld(server),
			"form " + onCow.form() + ", being pulled " + mobHeld(server));
		context.waitTicks(45);
		check("one click at a cow, held: you're pulled to it, not it to you", mobOff(server) < 3.0 && meAt(server).z > 9.0 && mobAt(server).distanceTo(cowFrom) < 7.0,
			String.format(Locale.ROOT, "%.1f blocks off it, you're at z %.1f; it moved %.1f by itself", mobOff(server), meAt(server).z, mobAt(server).distanceTo(cowFrom)));
		release(context);
		context.waitTicks(4);
		check("one click at a cow: let go of the button and it lets go", state(server).form() != NanoForm.GRAPPLE, "form " + state(server).form());

		// 6a. the same with a wall two high in the way: up over it
		reset(context, server);
		server.runCommand(String.format(Locale.ROOT, "fill %d %d 9 %d %d 9 minecraft:stone", X - 4, GROUND, X + 4, GROUND + 1));
		server.runCommand(String.format(Locale.ROOT, "fill %d %d 16 %d %d 16 minecraft:gold_block", X - 1, GROUND + 3, X + 1, GROUND + 3));
		context.waitTicks(10);
		lookAt(context, server, CX, GROUND + 3.5, 16.0);
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(6);
		context.getInput().holdKey(options -> options.keyJump);
		context.waitTicks(45);
		context.getInput().releaseKey(options -> options.keyJump);
		check("reeled in over a wall in the way", meAt(server).z > 14.0, String.format(Locale.ROOT, "at z %.1f, %.1f up", meAt(server).z, meAt(server).y - GROUND));
		release(context);
		context.waitTicks(20);

		// 6b. a double-click: the cow's pulled all the way to you, and let go of there; paid for once
		reset(context, server);
		server.runCommand(String.format(Locale.ROOT, cowAt, CX, GROUND, 20.5));
		context.waitTicks(10);
		lookAtMob(context, server, 0.0F);
		server.runCommand("nanoworld costs on");
		context.waitTicks(3);
		server.runOnServer(s -> NanoAttachments.setEnergy(player(s), 50.0F));
		doubleClick(context, false);
		final float paid = server.computeOnServer(s -> NanoAttachments.energy(player(s)));
		context.waitTicks(8);
		final boolean coming = mobHeld(server);
		double nearest = 99.0;
		for (int t = 0; t < 42; t++) {
			context.waitTick();
			nearest = Math.min(nearest, mobOff(server)); // (once it's here it's free to wander off)
		}
		check("double-click: the cow comes to you, and you stay put", coming && nearest < 3.0 && meAt(server).z < 1.5,
			String.format(Locale.ROOT, "%.1f blocks off (from 20), on its way after 8 ticks: %b, you're at z %.1f", nearest, coming, meAt(server).z));
		check("double-click: let go of once it's here", !mobHeld(server), "held " + mobHeld(server));
		check("double-click: costs one shot", paid > 48.9F && paid < 51.3F && Math.abs((paid - 49.0F) / 1.1F - Math.round((paid - 49.0F) / 1.1F)) < 0.05F,
			String.format(Locale.ROOT, "50 -> %.2f (1 a shot; a tick of refill is 1.1)", paid));

		// 6c. the second click held: it stays in your grip, in front of you, as you turn right round and walk; that costs a
		// little energy, and out of it, it's let go
		reset(context, server);
		server.runCommand(String.format(Locale.ROOT, cowAt, CX, GROUND, 14.5));
		context.waitTicks(10);
		lookAtMob(context, server, 0.0F);
		doubleClick(context, true);
		context.waitTicks(45);
		final double gripped = mobOff(server);
		for (int t = 0; t < 30; t++) {
			context.runOnClient(client -> client.player.setYRot(client.player.getYRot() + 6.0F));
			context.waitTick();
		}
		context.waitTicks(10);
		final double[] grip = new double[1];
		server.runOnServer(s -> grip[0] = nanotechbody.form.YankRules.spot(player(s)).distanceTo(tagged(s, "g132").position()));
		check("double-click held: it stays in front of you as you turn round", mobHeld(server) && gripped < 3.0 && grip[0] < 1.2,
			String.format(Locale.ROOT, "%.1f off when it got here; after turning, %.2f from the spot in front of you", gripped, grip[0]));
		context.getInput().holdKey(options -> options.keyUp);
		context.waitTicks(30);
		context.getInput().releaseKey(options -> options.keyUp);
		context.waitTicks(10);
		check("double-click held: it comes along as you walk", mobHeld(server) && mobOff(server) < 3.0, String.format(Locale.ROOT, "%.1f blocks off", mobOff(server)));
		server.runCommand("nanoworld costs on");
		context.waitTicks(5);
		server.runOnServer(s -> NanoAttachments.setEnergy(player(s), 50.0F));
		context.waitTicks(40);
		final float gripCost = 50.0F - server.computeOnServer(s -> NanoAttachments.energy(player(s)));
		check("double-click held: the grip costs a little", gripCost > 1.8F && gripCost < 2.2F, String.format(Locale.ROOT, "%.2f in 2 seconds", gripCost));
		server.runOnServer(s -> NanoAttachments.setEnergy(player(s), 0.4F));
		context.waitTicks(20);
		check("double-click held: out of energy, it lets go", !mobHeld(server), "held " + mobHeld(server));
		server.runCommand("nanoworld costs off");
		release(context);

		// 6d. two clicks so quick that no tick sees the button up between them: still a double-click
		reset(context, server);
		server.runCommand(String.format(Locale.ROOT, cowAt, CX, GROUND, 14.5));
		context.waitTicks(10);
		lookAtMob(context, server, 0.0F);
		context.getInput().holdKey(options -> options.keyUse);
		context.getInput().releaseKey(options -> options.keyUse);
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(1);
		context.getInput().releaseKey(options -> options.keyUse);
		context.waitTicks(50);
		check("a double-click within one tick: the cow comes to you", mobOff(server) < 5.0, String.format(Locale.ROOT, "%.1f blocks off", mobOff(server)));

		// 6e. one quick tap at a mob: the arm has it for a moment (in case there's a second), then lets go; nobody goes anywhere
		reset(context, server);
		server.runCommand(String.format(Locale.ROOT, cowAt, CX, GROUND, 14.5));
		context.waitTicks(10);
		lookAtMob(context, server, 0.0F);
		context.getInput().holdKeyFor(options -> options.keyUse, 2);
		context.waitTicks(3);
		final boolean moment = mobHeld(server);
		context.waitTicks(15);
		check("one quick tap at a mob: let go of a moment later", moment && !mobHeld(server) && mobOff(server) > 9.0 && meAt(server).z < 1.5,
			String.format(Locale.ROOT, "held at first %b, now %b, %.1f blocks off", moment, mobHeld(server), mobOff(server)));

		// 6f. a husk 40 blocks off, aimed 3 degrees to the side of it at the wall behind: one click goes for the wall, a
		// double-click locks on to the husk, and squeezes it on the way
		final String huskAt = "summon minecraft:husk %.1f %d %.1f {Tags:[\"g132\"],Rotation:[180f,0f],PersistenceRequired:1b}";
		reset(context, server);
		server.runCommand("difficulty normal");
		server.runCommand(String.format(Locale.ROOT, "fill %d %d 44 %d %d 45 minecraft:stone", X - 12, GROUND, X + 12, GROUND + 12));
		server.runCommand("effect give @a minecraft:resistance 60 4 true");
		server.runCommand(String.format(Locale.ROOT, huskAt, CX, GROUND, 40.5));
		server.runCommand("effect give @e[tag=g132] minecraft:slowness 60 9 true");
		context.waitTicks(10);
		lookAtMob(context, server, 3.0F);
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(8);
		final NanoState past = state(server);
		check("one click near a far husk: goes where you aim, for the wall", past.form() == NanoForm.GRAPPLE && past.grapple().filter(h -> !h.onMob()).isPresent() && !mobHeld(server),
			"form " + past.form() + ", has the husk " + mobHeld(server));
		release(context);
		context.waitTicks(12);
		lookAtMob(context, server, 3.0F);
		doubleClick(context, false);
		context.waitTicks(6);
		final boolean locked = mobHeld(server);
		final int[] squeezed = {0};
		for (int t = 0; t < 60; t++) {
			context.waitTick();
			server.runOnServer(s -> squeezed[0] = Math.max(squeezed[0], YankServer.squeezes(player(s))));
		}
		check("a double-click near it: locks on, and pulls it to you", locked && mobOff(server) < 6.0, String.format(Locale.ROOT, "locked on %b, %.1f blocks off", locked, mobOff(server)));
		check("a double-click at a hostile mob: squeezes it on the way", squeezed[0] >= 2, "squeezed " + squeezed[0] + " times");

		// 6g. flying on your thrusters, a double-click near a husk: it's pulled up to you, and you keep flying
		noMobs(server);
		context.waitTicks(5);
		server.runCommand(String.format(Locale.ROOT, huskAt, CX, GROUND, 16.5));
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d 0.5 0 0", CX, GROUND + 7));
		ActionScreenshots.setFormEverywhere(server, NanoForm.THRUST);
		context.waitTicks(10);
		lookAtMob(context, server, 3.0F);
		final boolean[] off = {false};
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(2);
		off[0] |= state(server).form() != NanoForm.THRUST;
		context.getInput().releaseKey(options -> options.keyUse);
		context.waitTicks(2);
		off[0] |= state(server).form() != NanoForm.THRUST;
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(6);
		final boolean fromAir = mobHeld(server);
		for (int t = 0; t < 20; t++) {
			context.waitTicks(2);
			off[0] |= state(server).form() != NanoForm.THRUST;
		}
		check("flying, a double-click near a husk: it's pulled up to you, and you keep flying", fromAir && !off[0] && mobOff(server) < 4.0,
			String.format(Locale.ROOT, "locked on %b, off the thrusters at any time %b, %.1f blocks off, form %s", fromAir, off[0], mobOff(server), state(server).form()));
		release(context);
		context.waitTicks(6);

		// 6h. a villager right under the crosshair with a husk beside it (a raid, say): a double-click goes for the husk
		reset(context, server);
		server.runCommand(String.format(Locale.ROOT, "summon minecraft:villager %.1f %d 16.5 {NoAI:1b,PersistenceRequired:1b}", CX, GROUND));
		server.runCommand(String.format(Locale.ROOT, "summon minecraft:husk %.1f %d 16.5 {Tags:[\"g132\"],NoAI:0b,PersistenceRequired:1b}", CX + 1.2, GROUND));
		server.runCommand("effect give @e[tag=g132] minecraft:slowness 60 9 true");
		context.waitTicks(6);
		lookAt(context, server, CX, GROUND + 1.0, 16.5);
		doubleClick(context, false);
		context.waitTicks(5);
		check("a double-click at a villager with a husk beside it: goes for the husk", mobHeld(server) && server.computeOnServer(s -> YankServer.pulls(player(s), tagged(s, "g132"))),
			"has the husk " + server.computeOnServer(s -> YankServer.pulls(player(s), tagged(s, "g132"))));
		context.waitTicks(40);
		noMobs(server);
		server.runCommand("difficulty peaceful");

		// 7. an iron golem: one click holds you, and jump reels you to it; a double-click says it's too heavy
		reset(context, server);
		final String golemAt = "summon minecraft:iron_golem %.1f %d %.1f {Tags:[\"g132\"],NoAI:1b,PersistenceRequired:1b}";
		server.runCommand(String.format(Locale.ROOT, golemAt, CX, GROUND, 14.5));
		context.waitTicks(10);
		lookAt(context, server, CX, GROUND + 1.4, 14.5);
		context.runOnClient(client -> ActionScreenshots.setHud(client, true));
		doubleClick(context, false);
		context.waitTicks(16);
		final String heavy = said(context);
		check("a double-click at an iron golem: too heavy, and says what to do", heavy.contains("Too heavy") && !mobHeld(server) && mobAt(server).z > 14.0 && meAt(server).z < 1.5,
			"on screen: " + heavy);
		context.runOnClient(client -> ActionScreenshots.setHud(client, false));
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(12);
		final NanoState onGolem = state(server);
		check("one click at an iron golem, held: it holds you", onGolem.form() == NanoForm.GRAPPLE && onGolem.grapple().filter(GrappleHold::onMob).isPresent(), "form " + onGolem.form());
		context.getInput().holdKey(options -> options.keyJump);
		context.waitTicks(25);
		context.getInput().releaseKey(options -> options.keyJump);
		check("one click at an iron golem, held: jump gets you there quicker", mobOff(server) < 3.0, String.format(Locale.ROOT, "%.1f blocks off", mobOff(server)));
		release(context);
		context.waitTicks(10);

		// 7b. a golem up on a post: you swing from it, through under it and out the other side
		reset(context, server);
		server.runCommand(String.format(Locale.ROOT, "setblock %d %d 14 minecraft:stone", X, GROUND + 18));
		server.runCommand(String.format(Locale.ROOT, golemAt, CX, GROUND + 19, 14.5));
		context.waitTicks(10);
		lookAt(context, server, CX, GROUND + 20.4, 14.5);
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(10);
		context.getInput().holdKey(options -> options.keyJump);
		context.waitTicks(12);
		context.getInput().releaseKey(options -> options.keyJump);
		final double[] swung = {Double.MAX_VALUE, -Double.MAX_VALUE, Double.MAX_VALUE};
		for (int t = 0; t < 80; t++) {
			context.waitTick();
			context.runOnClient(client -> {
				swung[0] = Math.min(swung[0], client.player.getZ());
				swung[1] = Math.max(swung[1], client.player.getZ());
				swung[2] = Math.min(swung[2], client.player.getY() - GROUND);
			});
		}
		check("swinging from an iron golem: through under it, both sides", state(server).form() == NanoForm.GRAPPLE && swung[0] < 13.0 && swung[1] > 16.0 && swung[2] > 0.5,
			String.format(Locale.ROOT, "z from %.1f to %.1f (it's at 14.5), lowest %.1f off the ground, form %s", swung[0], swung[1], swung[2], state(server).form()));
		release(context);
		context.waitTicks(40);

		// 7c. a happy ghast flying up and off carries you
		reset(context, server);
		server.runCommand(String.format(Locale.ROOT, "summon minecraft:happy_ghast %.1f %d 8.5 {Tags:[\"g132\"],NoAI:1b,PersistenceRequired:1b}", CX, GROUND + 12));
		context.waitTicks(10);
		lookAt(context, server, CX, GROUND + 14.0, 8.5);
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(12);
		final Vec3 before = meAt(server);
		for (int t = 0; t < 80; t++) {
			server.runOnServer(s -> {
				final Entity ghast = tagged(s, "g132");
				ghast.setPos(ghast.getX(), ghast.getY() + 0.12, ghast.getZ() + 0.15);
			});
			context.waitTick();
		}
		final Vec3 carried = meAt(server).subtract(before);
		check("a flying happy ghast: carries you along", carried.y > 4.0 && carried.z > 6.0 && state(server).form() == NanoForm.GRAPPLE,
			String.format(Locale.ROOT, "up %.1f, on %.1f (it flew up 9.6, on 12), form %s", carried.y, carried.z, state(server).form()));
		release(context);
		context.waitTicks(60);

		// 7d. someone else's wolf: a double-click can't pull it, one click still holds you; and the Ender Dragon holds you
		reset(context, server);
		server.runCommand(String.format(Locale.ROOT, "summon minecraft:wolf %.1f %d 14.5 {Tags:[\"g132\"],NoAI:1b,PersistenceRequired:1b,Owner:[I;1,2,3,4]}", CX, GROUND));
		context.waitTicks(10);
		lookAtMob(context, server, 0.0F);
		context.runOnClient(client -> ActionScreenshots.setHud(client, true));
		doubleClick(context, false);
		context.waitTicks(10);
		final String cant = said(context);
		context.runOnClient(client -> ActionScreenshots.setHud(client, false));
		final double wolfAt = mobAt(server).z;
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(10);
		check("someone else's wolf: can't be pulled (it says so), but holds you", cant.contains("Can't pull") && wolfAt > 14.0 && state(server).form() == NanoForm.GRAPPLE,
			"on screen: " + cant + "; form " + state(server).form());
		release(context);
		context.waitTicks(6);
		reset(context, server);
		server.runCommand(String.format(Locale.ROOT, "summon minecraft:ender_dragon %.1f %d 30.5 {Tags:[\"g132\"],NoAI:1b}", CX, GROUND + 14));
		context.waitTicks(10);
		lookAt(context, server, CX, GROUND + 17.0, 30.5);
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(10);
		check("the Ender Dragon: holds you", state(server).form() == NanoForm.GRAPPLE && state(server).grapple().filter(GrappleHold::onMob).isPresent(), "form " + state(server).form());
		release(context);
		context.waitTicks(20);

		// 9. from the power wheel (no button held): it holds on until a right-click, which doesn't fire it again
		reset(context, server);
		server.runCommand(String.format(Locale.ROOT, "fill %d %d 4 %d %d 12 minecraft:stone", X - 3, GROUND + 14, X + 3, GROUND + 14));
		context.waitTicks(5);
		lookAt(context, server, CX, GROUND + 14.0, 8.5);
		context.runOnClient(client -> nanotechbody.client.NanoInput.grappleFromWheel(null, new net.minecraft.world.phys.BlockHitResult(new Vec3(CX, GROUND + 14.0, 8.5),
			net.minecraft.core.Direction.DOWN, new net.minecraft.core.BlockPos(X, GROUND + 14, 8), false)));
		context.waitTicks(10);
		context.getInput().holdKey(options -> options.keyJump);
		context.waitTicks(20);
		context.getInput().releaseKey(options -> options.keyJump);
		context.waitTicks(30);
		final double wheelUp = server.computeOnServer(s -> player(s).getY() - GROUND);
		check("from the power wheel: holds on with no button held", state(server).form() == NanoForm.GRAPPLE && wheelUp > 3.0, String.format(Locale.ROOT, "%.1f up, form %s", wheelUp,
			state(server).form()));
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(12);
		check("from the power wheel: a right-click lets go (and doesn't fire again)", state(server).form() != NanoForm.GRAPPLE, "form " + state(server).form());
		release(context);
		context.waitTicks(30);

		// 10. a screen opened while you hang there: it keeps holding, and after it's closed too, until a right-click
		reset(context, server);
		server.runCommand(String.format(Locale.ROOT, "fill %d %d 4 %d %d 12 minecraft:stone", X - 3, GROUND + 14, X + 3, GROUND + 14));
		context.waitTicks(5);
		lookAt(context, server, CX, GROUND + 14.0, 8.5);
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(6);
		context.getInput().holdKey(options -> options.keyJump);
		context.waitTicks(20);
		context.getInput().releaseKey(options -> options.keyJump);
		context.runOnClient(client -> client.gui.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(client.player)));
		context.waitTicks(20);
		final boolean open = state(server).form() == NanoForm.GRAPPLE;
		context.getInput().releaseKey(options -> options.keyUse);
		context.runOnClient(client -> client.gui.setScreen(null));
		context.waitTicks(20);
		check("your inventory opened while you hang: it keeps holding", open && state(server).form() == NanoForm.GRAPPLE, "with it open " + open + ", after it's closed " + state(server).form());
		context.getInput().holdKeyFor(options -> options.keyUse, 2);
		context.waitTicks(6);
		check("your inventory closed: a right-click lets go", state(server).form() != NanoForm.GRAPPLE, "form " + state(server).form());
		context.waitTicks(30);

		// 11. reeling in costs a little (fair play); hanging there doesn't
		reset(context, server);
		server.runCommand(String.format(Locale.ROOT, "fill %d %d 4 %d %d 12 minecraft:stone", X - 3, GROUND + 14, X + 3, GROUND + 14));
		server.runCommand("nanoworld costs on");
		context.waitTicks(5);
		lookAt(context, server, CX, GROUND + 14.0, 8.5);
		server.runOnServer(s -> NanoAttachments.setEnergy(player(s), 50.0F));
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(8);
		final float shot = server.computeOnServer(s -> NanoAttachments.energy(player(s)));
		context.getInput().holdKey(options -> options.keyJump);
		context.waitTicks(20);
		context.getInput().releaseKey(options -> options.keyJump);
		context.waitTicks(1);
		final float reeled = server.computeOnServer(s -> NanoAttachments.energy(player(s)));
		context.waitTicks(40);
		final float hung = server.computeOnServer(s -> NanoAttachments.energy(player(s)));
		// (a tick or two of refill, 1.1 each, can come in before the shot)
		check("energy: a shot, then a little as you reel in", shot < 51.3F && shot > 48.9F && Math.abs((shot - 49.0F) / 1.1F - Math.round((shot - 49.0F) / 1.1F)) < 0.05F
			&& reeled < shot - 0.3F && reeled > shot - 1.2F, String.format(Locale.ROOT, "50 -> %.2f for the shot -> %.2f after a second of reeling", shot, reeled));
		check("energy: hanging there is free", hung >= reeled - 0.01F, String.format(Locale.ROOT, "%.2f -> %.2f after 2 seconds", reeled, hung));
		release(context);
		server.runCommand("nanoworld costs off");
		context.waitTicks(30);

		// 12. Quick Charge: out sooner, and reeling faster; Riptide: faster in the rain
		reset(context, server);
		server.runCommand(String.format(Locale.ROOT, "fill %d %d 100 %d %d 101 minecraft:stone", X - 2, GROUND, X + 2, GROUND + 12));
		context.waitTicks(20);
		lookAt(context, server, CX, GROUND + 11.0, 100.0);
		final double plain = reelSpeed(context);
		reset(context, server);
		suit(server, net.minecraft.world.item.enchantment.Enchantments.QUICK_CHARGE, 3);
		context.waitTicks(5);
		final int soon = context.computeOnClient(client -> GrappleRules.shoot(client.player));
		lookAt(context, server, CX, GROUND + 11.0, 100.0);
		final double quick = reelSpeed(context);
		check("Quick Charge III: the arm's out in a tick", soon == 1, soon + " ticks (3 without)");
		check("Quick Charge III: reels three quarters faster", plain > 0.9 && plain < 1.05 && quick > plain * 1.6, String.format(Locale.ROOT, "%.2f blocks a tick, %.2f without", quick, plain));
		reset(context, server);
		suit(server, net.minecraft.world.item.enchantment.Enchantments.RIPTIDE, 3);
		context.waitTicks(5);
		final double dry = context.computeOnClient(client -> GrappleRules.faster(client.player));
		server.runCommand("weather rain");
		context.waitTicks(60);
		final double inRain = context.computeOnClient(client -> GrappleRules.faster(client.player));
		check("Riptide III: faster in the rain, not in the dry", dry == 1.0 && inRain == 1.75, String.format(Locale.ROOT, "%.2f dry, %.2f in the rain", dry, inRain));
		server.runCommand("weather clear");
		suit(server);

		farOff(context, server);
		server.runCommand("difficulty normal");
		log("done");
	}

	/** (NANOTECH_ONLY=far132, and the last of grapple132) A wall 150 blocks away: within reach now (with the world drawn that far). */
	static void farOff(final ClientGameTestContext context, final TestServerContext server) {
		server.runCommand("gamemode survival @a");
		server.runCommand("difficulty peaceful");
		context.runOnClient(client -> {
			client.options.renderDistance().set(12);
			client.options.broadcastOptions(); // (the world only sends as far as your game last told it)
		});
		reset(context, server);
		server.runCommand(String.format(Locale.ROOT, "fill %d %d 100 %d %d 101 minecraft:air", X - 2, GROUND, X + 2, GROUND + 12));
		server.runCommand(String.format(Locale.ROOT, "forceload add %d 140 %d 160", X - 1, X + 1));
		context.waitTicks(40);
		server.runCommand(String.format(Locale.ROOT, "fill %d %d 150 %d %d 152 minecraft:stone", X - 1, GROUND, X + 1, GROUND + 3));
		context.waitTicks(20);
		try {
			ActionScreenshots.connection.waitForChunksRender(true, 600);
		} catch (AssertionError e) {
			log("the far chunks still drawing");
		}
		// (the world's sent bit by bit, the nearest first: wait till the wall's here)
		for (int t = 0; t < 60 && !context.computeOnClient(client -> !client.level.getBlockState(new net.minecraft.core.BlockPos(X, GROUND + 1, 150)).isAir()); t++) {
			context.waitTicks(10);
		}
		log(context.computeOnClient(client -> "the wall's here: " + !client.level.getBlockState(new net.minecraft.core.BlockPos(X, GROUND + 1, 150)).isAir() + ", drawn "
			+ client.options.renderDistance().get() + " chunks off, the world sends " + client.options.getEffectiveRenderDistance()));
		lookAt(context, server, CX, GROUND + 2.0, 150.0);
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(8);
		final String far = context.computeOnClient(client -> {
			final Vec3 eye = client.player.getEyePosition();
			final var hit = client.level.clip(new net.minecraft.world.level.ClipContext(eye, eye.add(client.player.getViewVector(1.0F).scale(160.0)),
				net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
			return hit.getType() + String.format(Locale.ROOT, " %.1f blocks off, looking %.2f, %.2f", hit.getLocation().distanceTo(eye), client.player.getYRot(), client.player.getXRot());
		});
		check("150 blocks away: it grabs", state(server).form() == NanoForm.GRAPPLE, "form " + state(server).form() + "; aimed at " + far + "; on screen: " + said(context));
		release(context);
		context.waitTicks(20);
		server.runCommand(String.format(Locale.ROOT, "fill %d %d 150 %d %d 152 minecraft:air", X - 1, GROUND, X + 1, GROUND + 3));
		server.runCommand(String.format(Locale.ROOT, "forceload remove %d 140 %d 160", X - 1, X + 1));
		reset(context, server);
	}
}
