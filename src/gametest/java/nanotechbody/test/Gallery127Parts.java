package nanotechbody.test;

import java.util.Locale;
import nanotechbody.bloom.Bloom;
import nanotechbody.bloom.BloomMobs;
import nanotechbody.bloom.LatticeBlock;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.form.NanoForm;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** 1.27.0: storms over the Bloom (Charged Lattice, Storm Sentries, storm bloom, the storm's refill). */
final class Gallery127Parts {
	private Gallery127Parts() {
	}

	private static final int X = -64000;
	private static final int GROUND = ActionScreenshots.GROUND;

	private static void log(final String part, final String text) {
		System.out.println("[nanotech-test] " + part + ": " + text);
	}

	private static ServerPlayer player(final net.minecraft.server.MinecraftServer s) {
		return s.getPlayerList().getPlayers().getFirst();
	}

	private static void tp(final TestServerContext server, final double x, final double y, final double z, final float yaw, final float pitch) {
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f %.1f %.1f", x, y, z, yaw, pitch));
	}

	private static void setup(final ClientGameTestContext context, final TestServerContext server, final int x, final String time) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		tp(server, x + 0.5, GROUND, 0.5, 0.0F, 10.0F);
		context.waitTicks(30);
		server.runCommand("fill " + (x - 16) + " " + GROUND + " -16 " + (x + 16) + " " + (GROUND + 14) + " 16 minecraft:air");
		server.runCommand("fill " + (x - 16) + " " + (GROUND - 1) + " -16 " + (x + 16) + " " + (GROUND - 1) + " 16 minecraft:grass_block");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("effect clear @a");
		server.runCommand("clear @a");
		server.runCommand("weather clear");
		server.runCommand("gamerule advance_time false");
		server.runCommand("time set " + time);
		server.runCommand("difficulty normal");
		server.runCommand("gamemode survival @a");
		server.runCommand("effect give @a minecraft:instant_health 1 5 true");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			NanoServer.setForm(p, NanoAttachments.get(p).withForm(NanoForm.HUMAN).withAbsorbed(true).withStarterGiven()
				.withFeatures(NanoFeatures.ALL).withSuited(false).withChill(0L));
			p.getFoodData().setFoodLevel(20);
		});
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, false);
			client.options.setCameraType(CameraType.FIRST_PERSON);
		});
		context.waitTicks(10);
	}

	private static int charged(final ServerLevel level, final BlockPos from, final BlockPos to) {
		int n = 0;
		for (BlockPos p : BlockPos.betweenClosed(from, to)) {
			final net.minecraft.world.level.block.state.BlockState state = level.getBlockState(p);
			if (state.is(Bloom.LATTICE) && state.getValue(LatticeBlock.CHARGED)) {
				n++;
			}
		}
		return n;
	}

	private static int items(final ServerLevel level, final Vec3 at, final double r, final net.minecraft.world.item.Item item) {
		int n = 0;
		for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, new AABB(at, at).inflate(r))) {
			if (e.getItem().is(item)) {
				n += e.getItem().getCount();
			}
		}
		return n;
	}

	/** Waits this many game ticks, sped up. */
	private static void sprint(final ClientGameTestContext context, final TestServerContext server, final int ticks) {
		final long[] started = new long[1];
		server.runOnServer(s -> started[0] = s.overworld().getGameTime());
		server.runCommand("tick sprint " + ticks);
		for (int k = 0; k < 200; k++) {
			context.waitTicks(20);
			final boolean[] done = new boolean[1];
			server.runOnServer(s -> done[0] = s.overworld().getGameTime() - started[0] >= ticks - 5);
			if (done[0]) {
				break;
			}
		}
		context.waitTicks(10);
	}

	/**
	 * (NANOTECH_ONLY=storm127) Lightning on a lattice tower: the lattice near it and joined to it charges (light 12, a full
	 * redstone signal: a lamp beside it lights), lattice 9 blocks off that isn't joined doesn't; "Caught lightning"; beside
	 * it a starving player with nanites gains 10 energy a second, away from it nothing; a minute later it's all plain
	 * again. Lightning on a Sentry: a Storm Sentry (no harm, no fire); hit it and its small bolt comes down where you stood
	 * (2 hearts and fire), or misses you if you step off; it always drops a lens. Lightning on a bare Bloomback: its garden
	 * back in storm bloom, unhurt, and brushed it gives 3 Glow Nanites. In a Bloom while it thunders, energy refills a
	 * third faster than in clear weather.
	 */
	static void storm(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "storm127";
		final int x = X;
		setup(context, server, x, "18000");
		server.runCommand("nanoworld costs on");
		// a lattice tower (5 high, an arm of 3, then a line of 12 along the ground joined to it), and a lone block 9 off
		final BlockPos base = new BlockPos(x, GROUND, 4);
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			for (int i = 0; i < 5; i++) {
				level.setBlockAndUpdate(base.above(i), Bloom.LATTICE.defaultBlockState());
			}
			for (int i = 1; i <= 3; i++) {
				level.setBlockAndUpdate(base.above(4).east(i), Bloom.LATTICE.defaultBlockState());
			}
			for (int i = 1; i <= 12; i++) {
				level.setBlockAndUpdate(base.west(i), Bloom.LATTICE.defaultBlockState());
			}
			level.setBlockAndUpdate(base.east(9), Bloom.LATTICE.defaultBlockState());
			level.setBlockAndUpdate(base.west(12).south(), Blocks.REDSTONE_LAMP.defaultBlockState());
		});
		server.runCommand("summon minecraft:lightning_bolt " + x + " " + (GROUND + 5) + " 4");
		context.waitTicks(10);
		server.runCommand("fill " + (x - 16) + " " + GROUND + " -16 " + (x + 16) + " " + (GROUND + 14) + " 16 minecraft:air replace minecraft:fire");
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			log(part, String.format(Locale.ROOT, "lightning on the tower: %d of 20 joined lattice charged, the lone one 9 off %s; the lamp at the line's end %s;"
				+ " block light beside the tower %d; \"Caught lightning\" %s (expect 20, plain, lit, 11, done)",
				charged(level, base.offset(-12, 0, 0), base.offset(3, 4, 0)), level.getBlockState(base.east(9)).getValue(LatticeBlock.CHARGED) ? "charged" : "plain",
				level.getBlockState(base.west(12).south()).getValue(net.minecraft.world.level.block.RedstoneLampBlock.LIT) ? "lit" : "dark",
				level.getBrightness(LightLayer.BLOCK, base.north()), nanotechbody.server.Advance.done(player(s), "caught_lightning") ? "done" : "not done"));
		});
		tp(server, x + 4.5, GROUND + 2, -3.5, 30.0F, 15.0F);
		context.waitTicks(20);
		ActionScreenshots.snap(context, "storm127-charged");
		// fed beside it (starving, so nothing else refills you); nothing away from it
		server.runOnServer(s -> {
			player(s).getFoodData().setFoodLevel(0);
			NanoAttachments.setEnergy(player(s), 10.0F);
		});
		tp(server, x + 0.5, GROUND, 2.5, 0.0F, 10.0F);
		context.waitTicks(40);
		final float[] e = new float[2];
		server.runOnServer(s -> {
			e[0] = NanoAttachments.energy(player(s));
			NanoAttachments.setEnergy(player(s), 10.0F);
		});
		tp(server, x + 0.5, GROUND, -10.5, 0.0F, 10.0F);
		context.waitTicks(40);
		server.runOnServer(s -> {
			e[1] = NanoAttachments.energy(player(s));
			log(part, String.format(Locale.ROOT, "starving, 2 seconds beside the charged tower: 10 -> %.1f energy; 2 seconds 13 blocks off: 10 -> %.1f (expect about 30, 10)", e[0], e[1]));
			player(s).getFoodData().setFoodLevel(20);
		});
		// a minute on: plain again
		sprint(context, server, 1260);
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			log(part, String.format(Locale.ROOT, "a minute later: %d charged, the lamp %s (expect 0, dark)", charged(level, base.offset(-12, 0, 0), base.offset(3, 4, 0)),
				level.getBlockState(base.west(12).south()).getValue(net.minecraft.world.level.block.RedstoneLampBlock.LIT) ? "lit" : "dark"));
		});
		// a Storm Sentry
		final nanotechbody.bloom.Sentry[] sentry = new nanotechbody.bloom.Sentry[1];
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final nanotechbody.bloom.Sentry one = BloomMobs.SENTRY.create(level, EntitySpawnReason.COMMAND);
			one.snapTo(x + 8.5, GROUND + 1, 8.5, 0.0F, 0.0F);
			one.setNoAi(true);
			one.setPersistenceRequired();
			level.addFreshEntity(one);
			sentry[0] = one;
		});
		server.runCommand("summon minecraft:lightning_bolt " + (x + 8) + " " + GROUND + " 8");
		context.waitTicks(10);
		server.runCommand("fill " + (x - 16) + " " + GROUND + " -16 " + (x + 16) + " " + (GROUND + 14) + " 16 minecraft:air replace minecraft:fire");
		server.runOnServer(s -> log(part, String.format(Locale.ROOT, "lightning on a Sentry: %s, health %.0f of %.0f, %s (expect a Storm Sentry, 20 of 20, not burning)",
			sentry[0].storm() ? "a Storm Sentry" : "plain", sentry[0].getHealth(), sentry[0].getMaxHealth(), sentry[0].isOnFire() ? "burning" : "not burning")));
		server.runCommand("kill @e[type=minecraft:item]");
		server.runCommand("fill " + (x + 5) + " " + GROUND + " 5 " + (x + 11) + " " + (GROUND + 3) + " 11 minecraft:air");
		tp(server, x + 8.5, GROUND + 1, 3.5, 0.0F, -5.0F);
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		context.waitTicks(20);
		ActionScreenshots.snap(context, "storm127-sentry");
		// hit it: its bolt where you stood (you invisible, so it's the hit that sets it off, not its light finding you)
		server.runCommand("effect give @a minecraft:invisibility 60 0 true");
		tp(server, x + 8.5, GROUND, 4.5, 0.0F, -5.0F);
		context.waitTicks(5);
		server.runOnServer(s -> {
			player(s).setHealth(20.0F);
			player(s).clearFire();
			sentry[0].hurtServer(s.overworld(), s.overworld().damageSources().playerAttack(player(s)), 1.0F);
		});
		context.waitTicks(12);
		ActionScreenshots.snap(context, "storm127-warning");
		context.waitTicks(14);
		server.runOnServer(s -> log(part, String.format(Locale.ROOT, "hit it and stayed put: health %.1f, %s (expect 16, burning)", player(s).getHealth(),
			player(s).isOnFire() ? "burning" : "not burning")));
		server.runCommand("effect give @a minecraft:fire_resistance 2 0 true");
		context.waitTicks(150);
		server.runOnServer(s -> {
			player(s).setHealth(20.0F);
			player(s).clearFire();
			sentry[0].hurtServer(s.overworld(), s.overworld().damageSources().playerAttack(player(s)), 1.0F);
		});
		context.waitTicks(6);
		tp(server, x + 12.5, GROUND, 4.5, 0.0F, -5.0F);
		context.waitTicks(24);
		server.runOnServer(s -> log(part, String.format(Locale.ROOT, "hit it and stepped 4 blocks off: health %.1f, %s (expect 20, not burning)", player(s).getHealth(),
			player(s).isOnFire() ? "burning" : "not burning")));
		server.runOnServer(s -> {
			sentry[0].kill(s.overworld());
			log(part, "the Storm Sentry killed");
		});
		context.waitTicks(10);
		server.runOnServer(s -> log(part, String.format(Locale.ROOT, "its drops: %d Sentry Lens (expect at least 1)",
			items(s.overworld(), new Vec3(x + 8.5, GROUND + 1, 8.5), 6.0, Bloom.SENTRY_LENS))));
		// storm bloom
		final nanotechbody.bloom.Bloomback[] back = new nanotechbody.bloom.Bloomback[1];
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final nanotechbody.bloom.Bloomback b = BloomMobs.BLOOMBACK.create(level, EntitySpawnReason.COMMAND);
			b.snapTo(x - 7.5, GROUND, 9.5, 0.0F, 0.0F);
			b.setNoAi(true);
			b.setPersistenceRequired();
			level.addFreshEntity(b);
			b.setBare(true);
			back[0] = b;
		});
		server.runCommand("summon minecraft:lightning_bolt " + (x - 8) + " " + GROUND + " 9");
		context.waitTicks(10);
		server.runCommand("fill " + (x - 16) + " " + GROUND + " -16 " + (x + 16) + " " + (GROUND + 14) + " 16 minecraft:air replace minecraft:fire");
		server.runOnServer(s -> log(part, String.format(Locale.ROOT, "lightning on a bare Bloomback: %s, %s, health %.0f of %.0f, %s (expect grown, in storm bloom, 14 of 14, not burning)",
			back[0].bare() ? "bare" : "grown", back[0].storm() ? "in storm bloom" : "not in storm bloom", back[0].getHealth(), back[0].getMaxHealth(),
			back[0].isOnFire() ? "burning" : "not burning")));
		server.runCommand("fill " + (x - 11) + " " + GROUND + " 6 " + (x - 4) + " " + (GROUND + 3) + " 13 minecraft:air");
		tp(server, x - 7.5, GROUND + 1, 5.5, 0.0F, 20.0F);
		context.waitTicks(20);
		ActionScreenshots.snap(context, "storm127-bloom");
		server.runOnServer(s -> player(s).setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.BRUSH)));
		tp(server, x - 7.5, GROUND, 7.6, 0.0F, 35.0F);
		context.waitTicks(10);
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(10);
		server.runOnServer(s -> log(part, String.format(Locale.ROOT, "brushed in storm bloom: %d Glow Nanites, %s, %s (expect 3, bare, no longer in storm bloom)",
			items(s.overworld(), back[0].position(), 4.0, nanotechbody.gadget.Gadgets.GLOW_NANITES), back[0].bare() ? "bare" : "not bare",
			back[0].storm() ? "still in storm bloom" : "no longer in storm bloom")));
		// the storm's refill, in a Bloom: thunder against clear weather (midnight, so no sun)
		server.runCommand("fillbiome " + (x - 16) + " " + (GROUND - 4) + " -16 " + (x + 16) + " " + (GROUND + 20) + " 16 nanotechbody:nanite_bloom");
		tp(server, x + 0.5, GROUND, -6.5, 0.0F, 10.0F);
		final float[] r = new float[2];
		for (int k = 0; k < 2; k++) {
			final int which = k;
			server.runCommand(k == 0 ? "weather thunder" : "weather clear");
			// the sky takes a few seconds to darken into a storm: set it there at once
			server.runOnServer(s -> {
				s.overworld().setRainLevel(which == 0 ? 1.0F : 0.0F);
				s.overworld().setThunderLevel(which == 0 ? 1.0F : 0.0F);
			});
			context.waitTicks(30);
			server.runOnServer(s -> NanoAttachments.setEnergy(player(s), 0.0F));
			context.waitTicks(40);
			server.runOnServer(s -> r[which] = NanoAttachments.energy(player(s)));
		}
		server.runOnServer(s -> log(part, String.format(Locale.ROOT, "2 seconds' refill in a Bloom: %.1f while it thunders, %.1f in clear weather (ratio %.2f, expect 1.33)",
			r[0], r[1], r[1] > 0.0F ? r[0] / r[1] : 0.0F)));
		server.runCommand("weather clear");
		server.runCommand("nanoworld costs off");
		server.runCommand("time set noon");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("fill " + (x - 16) + " " + GROUND + " -16 " + (x + 16) + " " + (GROUND + 14) + " 16 minecraft:air");
		log(part, "done");
	}

	// ------------------------------------------------------------------------------------------------ riding the Lattice

	private static void swarm(final TestServerContext server) {
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			NanoServer.setForm(p, NanoAttachments.get(p).withForm(NanoForm.SWARM).withAbsorbed(true).withFeatures(NanoFeatures.ALL));
			NanoAttachments.setEnergy(p, 50.0F);
		});
	}

	private static void look(final ClientGameTestContext context, final float yaw, final float pitch) {
		context.runOnClient(client -> {
			client.player.setYRot(yaw);
			client.player.setXRot(pitch);
			client.player.yRotO = yaw;
			client.player.xRotO = pitch;
		});
	}

	private static String where(final net.minecraft.world.entity.Entity e) {
		return String.format(Locale.ROOT, "(%.1f, %.1f, %.1f)", e.getX(), e.getY(), e.getZ());
	}

	/** Gets on at the line's west end (a real jump, as a swarm, looking east). */
	private static void board(final ClientGameTestContext context, final TestServerContext server, final int x, final int y) {
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			nanotechbody.form.LatticeRideRules.off(p);
		});
		swarm(server);
		tp(server, x - 0.5, y + 0.2, 0.5, 270.0F, 0.0F);
		context.waitTicks(10);
		look(context, 270.0F, 0.0F);
		context.runOnClient(client -> log("lattice127", String.format(Locale.ROOT,
			"before the jump (your game): form %s, may ride %s, touching %s, yaw %.0f, at %.2f %.2f %.2f, box %.2f",
			NanoAttachments.get(client.player).form(), nanotechbody.form.LatticeRideRules.mayRide(client.player),
			nanotechbody.form.LatticeRideRules.touching(client.player, 0.25), client.player.getYRot(), client.player.getX(), client.player.getY(),
			client.player.getZ(), client.player.getBbWidth())));
		// held for 2 ticks: a press alone is a click, which the movement keys don't see
		context.getInput().holdKeyFor(options -> options.keyJump, 2);
		context.runOnClient(client -> log("lattice127", "after the jump (your game): asked " + nanotechbody.client.look.LatticeRide.asked()
			+ ", riding " + nanotechbody.client.look.LatticeRide.riding() + ", jump held " + client.player.input.keyPresses.jump()));
	}

	/**
	 * (NANOTECH_ONLY=lattice127) A Lattice road 2 blocks up: 30 blocks east, a branch north at 20 (10 long), and up 6 at
	 * its east end. As a swarm, a real jump at its west end gets you on (1 energy); looking east you go to the end, up the
	 * climb and out above it; looking north at the fork you take the branch, out past its end; crouch drops you out above
	 * the line where you are; a gap in the line ends the ride there. 30 blocks a second at full speed.
	 */
	static void lattice(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "lattice127";
		final int x = X + 100;
		setup(context, server, x, "noon");
		server.runCommand("fill " + (x - 4) + " " + GROUND + " -14 " + (x + 36) + " " + (GROUND + 14) + " 4 minecraft:air");
		server.runCommand("fill " + (x - 4) + " " + (GROUND - 1) + " -14 " + (x + 36) + " " + (GROUND - 1) + " 4 minecraft:grass_block");
		server.runCommand("nanoworld costs on");
		final int y = GROUND + 2;
		server.runCommand("fill " + x + " " + y + " 0 " + (x + 30) + " " + y + " 0 nanotechbody:lattice");
		server.runCommand("fill " + (x + 20) + " " + y + " -10 " + (x + 20) + " " + y + " -1 nanotechbody:lattice");
		server.runCommand("fill " + (x + 30) + " " + (y + 1) + " 0 " + (x + 30) + " " + (y + 6) + " 0 nanotechbody:lattice");
		// 1: east all the way, up the climb, out above it
		board(context, server, x, y);
		context.waitTicks(4);
		final float[] energy = new float[1];
		server.runOnServer(s -> {
			energy[0] = NanoAttachments.energy(player(s));
			log(part, String.format(Locale.ROOT, "jumped at the line's end as a swarm: riding %s, energy 50 -> %.1f, you at %s (expect yes, about 49)",
				NanoAttachments.latticeRiding(player(s)) ? "yes" : "no", energy[0], where(player(s))));
		});
		final double[] at = new double[2];
		server.runOnServer(s -> at[0] = player(s).getX());
		context.waitTicks(10);
		server.runOnServer(s -> {
			at[1] = player(s).getX();
			log(part, String.format(Locale.ROOT, "half a second on: %.1f blocks east along it, y %.1f (expect about 11-14, %d.2)", at[1] - at[0], player(s).getY(), y));
		});
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		ActionScreenshots.snap(context, "lattice127-ride");
		context.waitTicks(40);
		server.runOnServer(s -> log(part, String.format(Locale.ROOT, "looking east to the end: riding %s, you at %s, \"Road of light\" %s (expect no, out above the climb: about (%d.5, %d, 0.5), done)",
			NanoAttachments.latticeRiding(player(s)) ? "yes" : "no", where(player(s)), nanotechbody.server.Advance.done(player(s), "lattice_road") ? "done" : "not done",
			x + 30, y + 7)));
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		// 2: looking north at the fork
		board(context, server, x, y);
		context.waitTicks(10);
		look(context, 180.0F, 0.0F);
		context.waitTicks(40);
		server.runOnServer(s -> log(part, String.format(Locale.ROOT, "turned to look north before the fork: riding %s, you at %s (expect no, out past the branch: about (%d.5, %d, -10.5))",
			NanoAttachments.latticeRiding(player(s)) ? "yes" : "no", where(player(s)), x + 20, y)));
		// 3: crouch off part way
		board(context, server, x, y);
		context.waitTicks(8);
		context.getInput().holdKey(options -> options.keyShift);
		context.waitTicks(3);
		context.getInput().releaseKey(options -> options.keyShift);
		context.waitTicks(10);
		server.runOnServer(s -> log(part, String.format(Locale.ROOT, "crouched part way: riding %s, you at %s (expect no, just above the line: y about %d)",
			NanoAttachments.latticeRiding(player(s)) ? "yes" : "no", where(player(s)), y + 1)));
		// 4: a gap in the line ends it there
		server.runCommand("setblock " + (x + 12) + " " + y + " 0 minecraft:air");
		board(context, server, x, y);
		context.waitTicks(40);
		server.runOnServer(s -> log(part, String.format(Locale.ROOT, "a gap at %d: riding %s, you at %s (expect no, at the gap: x about %d.5)",
			x + 12, NanoAttachments.latticeRiding(player(s)) ? "yes" : "no", where(player(s)), x + 12)));
		server.runCommand("nanoworld costs off");
		server.runOnServer(s -> nanotechbody.form.LatticeRideRules.off(player(s)));
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand("fill " + (x - 4) + " " + GROUND + " -14 " + (x + 36) + " " + (GROUND + 14) + " 4 minecraft:air");
		log(part, "done");
	}
}
