package nanotechbody.test;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import nanotechbody.client.NanoSettings;
import nanotechbody.form.EnergyRules;
import nanotechbody.form.LooksMore;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.form.NanoForm;
import nanotechbody.form.ShareRules;
import nanotechbody.form.SuitColors;
import nanotechbody.server.Advance;
import nanotechbody.server.NanoServer;
import nanotechbody.server.ShareServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/**
 * 1.30.0: suit to suit. share130: sharing energy (the rules, with a stand-in friend); flock130: flying together;
 * team130: team colors (and teammates' markers in their colors); sharepics130: the pictures.
 */
final class Gallery130Parts {
	private Gallery130Parts() {
	}

	private static final int X = -68000;
	private static final int GROUND = ActionScreenshots.GROUND;

	private static void log(final String part, final String text) {
		System.out.println("[nanotech-test] " + part + ": " + text);
	}

	private static ServerPlayer player(final MinecraftServer s) {
		return s.getPlayerList().getPlayers().getFirst();
	}

	private static void tp(final TestServerContext server, final double x, final double y, final double z, final float yaw, final float pitch) {
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f %.1f %.1f", x, y, z, yaw, pitch));
	}

	private static void setup(final ClientGameTestContext context, final TestServerContext server, final int x) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		tp(server, x + 0.5, GROUND, 0.5, 0.0F, 0.0F);
		context.waitTicks(30);
		server.runCommand("fill " + (x - 16) + " " + GROUND + " -16 " + (x + 16) + " " + (GROUND + 14) + " 24 minecraft:air");
		server.runCommand("fill " + (x - 16) + " " + (GROUND - 1) + " -16 " + (x + 16) + " " + (GROUND - 1) + " 24 minecraft:grass_block");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("effect clear @a");
		server.runCommand("clear @a");
		server.runCommand("gamemode survival @a");
		server.runCommand("op @a");
		server.runCommand("nanoworld costs on");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			NanoServer.setForm(p, NanoAttachments.get(p).withForm(NanoForm.HUMAN).withAbsorbed(true).withStarterGiven()
				.withFeatures(NanoFeatures.ALL).withSuited(false).withChill(0L));
			p.getFoodData().setFoodLevel(20);
			p.setAttached(NanoAttachments.UPGRADES, 0);
			NanoAttachments.setEnergy(p, EnergyRules.MAX);
		});
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		context.waitTicks(10);
	}

	/**
	 * A stand-in friend with nanites in them (the world's list of players doesn't have them: ShareRules.STAND_INS does), on
	 * whatever team their name is on, as a real player is.
	 */
	private static FakePlayer friend(final ServerLevel level, final double x, final double y, final double z, final String name, final int n) {
		final FakePlayer friend = new TeamedStandIn(level, new com.mojang.authlib.GameProfile(
			UUID.fromString(String.format(Locale.ROOT, "0d0d0d0d-0000-4000-8000-00000000130%d", n)), name));
		friend.snapTo(x, y, z, 180.0F, 0.0F);
		friend.setGameMode(GameType.SURVIVAL);
		NanoAttachments.set(friend, NanoAttachments.get(friend).withForm(NanoForm.HUMAN).withAbsorbed(true).withStarterGiven()
			.withFeatures(NanoFeatures.ALL));
		ShareRules.STAND_INS.remove(friend);
		ShareRules.STAND_INS.add(friend);
		return friend;
	}

	private static String energies(final ServerPlayer p, final FakePlayer f) {
		return String.format(Locale.ROOT, "%.1f -> %.1f", NanoAttachments.energy(p), NanoAttachments.energy(f));
	}

	/**
	 * (NANOTECH_ONLY=share130) Sharing energy, the rules: who's in view (the friend; not looking away, not through a wall),
	 * the checks (no nanites, free play, a creative friend, too little, they're full), the flow (10 a second out, 8 in, no
	 * refill for the giver meanwhile), and every way it stops (pressed again, apart, out of sight, full, down to 10, their
	 * nanites out); Pass It On at 100 given.
	 */
	static void share(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "share130";
		setup(context, server, X);
		final int x = X;
		final FakePlayer[] f = new FakePlayer[1];
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final ServerPlayer p = player(s);
			f[0] = friend(level, x + 0.5, GROUND, 5.5, "Friend", 1);
			NanoAttachments.setEnergy(f[0], 20.0F);
			log(part, "costs count: " + EnergyRules.fair(p) + " " + EnergyRules.fair(f[0]) + " (expect true true); the friend takes energy: "
				+ ShareRules.takes(p, f[0]) + " (expect true)");
			p.snapTo(x + 0.5, GROUND, 0.5, 0.0F, 0.0F);
			log(part, "looking at the friend 5 blocks away: target " + name(ShareRules.target(p, List.of(f[0]))) + " (expect Friend)");
			p.snapTo(x + 0.5, GROUND, 0.5, 90.0F, 0.0F);
			p.setYHeadRot(90.0F); // (a player's view follows the head: the world hears it from their game)
			log(part, "looking away: target " + name(ShareRules.target(p, List.of(f[0]))) + " (expect none)");
			p.snapTo(x + 0.5, GROUND, 0.5, 0.0F, 0.0F);
			p.setYHeadRot(0.0F);
			level.setBlockAndUpdate(new BlockPos(x, GROUND + 1, 3), Blocks.STONE.defaultBlockState());
			log(part, "a block in the way: target " + name(ShareRules.target(p, List.of(f[0]))) + " (expect none)");
			level.setBlockAndUpdate(new BlockPos(x, GROUND + 1, 3), Blocks.AIR.defaultBlockState());
			f[0].snapTo(x + 0.5, GROUND, 9.9, 180.0F, 0.0F);
			log(part, "the friend 9.4 blocks away: target " + name(ShareRules.target(p, List.of(f[0]))) + " (expect none: 8 at most)");
			f[0].snapTo(x + 0.5, GROUND, 5.5, 180.0F, 0.0F);
			// no nanites in them
			NanoAttachments.set(f[0], NanoAttachments.get(f[0]).withAbsorbed(false));
			log(part, "no nanites in them: starts " + ShareServer.start(p, f[0]) + " (expect false)");
			NanoAttachments.set(f[0], NanoAttachments.get(f[0]).withAbsorbed(true));
			// a creative friend
			f[0].setGameMode(GameType.CREATIVE);
			log(part, "a creative friend: starts " + ShareServer.start(p, f[0]) + " (expect false)");
			f[0].setGameMode(GameType.SURVIVAL);
			// too little to give
			NanoAttachments.setEnergy(p, 10.5F);
			log(part, "10.5 energy to give: starts " + ShareServer.start(p, f[0]) + " (expect false)");
			NanoAttachments.setEnergy(p, EnergyRules.MAX);
			// they're full
			NanoAttachments.setEnergy(f[0], EnergyRules.MAX);
			log(part, "the friend full: starts " + ShareServer.start(p, f[0]) + " (expect false)");
			NanoAttachments.setEnergy(f[0], 20.0F);
		});
		// free play: nothing to share
		server.runCommand("nanoworld costs off");
		context.waitTicks(3);
		server.runOnServer(s -> log(part, "free play: starts " + ShareServer.start(player(s), f[0]) + " (expect false)"));
		server.runCommand("nanoworld costs on");
		context.waitTicks(3);
		// the real thing: crouch + the suit key's action (the world finds who you're looking at), for 2 seconds
		final int started = ShareServer.started;
		final float[] before = new float[2];
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			NanoAttachments.setEnergy(p, EnergyRules.MAX);
			NanoAttachments.setEnergy(f[0], 20.0F);
			before[0] = NanoAttachments.energy(p);
			before[1] = NanoAttachments.energy(f[0]);
			ShareServer.toggle(p);
			log(part, "toggled: sharing " + ShareServer.sharing(p) + " with " + name(ShareServer.to(p)) + ", the stream's attachment "
				+ (NanoAttachments.sharing(p) == f[0].getId()) + " (expect true Friend true); started " + (ShareServer.started - started) + " (expect 1)");
		});
		context.waitTicks(40);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			log(part, String.format(Locale.ROOT, "after 2 seconds: the giver %.1f -> %.1f (expect about 80: 10 a second out, no refill), the friend %.1f -> %.1f"
				+ " (expect about 36: 8 a second in)", before[0], NanoAttachments.energy(p), before[1], NanoAttachments.energy(f[0])));
		});
		// your own game sees the stream (the attachment synced), and the keys would stop it
		final boolean[] seen = context.computeOnClient(client -> new boolean[] {NanoAttachments.sharing(client.player) != 0,
			nanotechbody.client.look.ShareStream.aimed(client.player) != null});
		log(part, "on your screen: giving " + seen[0] + ", the keys would act " + seen[1] + " (expect true true)");
		context.runOnClient(client -> ActionScreenshots.setHud(client, true));
		context.waitTicks(4);
		context.takeScreenshot(part + "-giving-hud");
		// pressed again
		server.runOnServer(s -> {
			ShareServer.toggle(player(s));
			log(part, "pressed again: sharing " + ShareServer.sharing(player(s)) + ", why " + ShareServer.lastStop + ", the attachment "
				+ NanoAttachments.sharing(player(s)) + " (expect false pressed 0)");
		});
		// apart
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			NanoAttachments.setEnergy(f[0], 20.0F);
			ShareServer.start(p, f[0]);
			f[0].snapTo(x + 0.5, GROUND, 14.5, 180.0F, 0.0F);
		});
		context.waitTicks(3);
		server.runOnServer(s -> log(part, "moved 14 blocks apart: sharing " + ShareServer.sharing(player(s)) + ", why " + ShareServer.lastStop
			+ " (expect false apart)"));
		// out of sight (a moment's fine; a second and a half isn't)
		server.runOnServer(s -> {
			f[0].snapTo(x + 0.5, GROUND, 5.5, 180.0F, 0.0F);
			ShareServer.start(player(s), f[0]);
		});
		server.runCommand("fill " + (x - 2) + " " + GROUND + " 3 " + (x + 2) + " " + (GROUND + 3) + " 3 minecraft:stone");
		context.waitTicks(15);
		server.runOnServer(s -> log(part, "behind a wall for 15 ticks: sharing " + ShareServer.sharing(player(s)) + " (expect true)"));
		context.waitTicks(25);
		server.runOnServer(s -> log(part, "behind it for 40: sharing " + ShareServer.sharing(player(s)) + ", why " + ShareServer.lastStop
			+ " (expect false sight)"));
		server.runCommand("fill " + (x - 2) + " " + GROUND + " 3 " + (x + 2) + " " + (GROUND + 3) + " 3 minecraft:air");
		// they fill up
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			NanoAttachments.setEnergy(p, EnergyRules.MAX);
			NanoAttachments.setEnergy(f[0], 99.0F);
			log(part, "the friend at 99: starts " + ShareServer.start(p, f[0]) + " (expect true)");
		});
		context.waitTicks(10);
		server.runOnServer(s -> log(part, "then: sharing " + ShareServer.sharing(player(s)) + ", why " + ShareServer.lastStop + ", "
			+ energies(player(s), f[0]) + " (expect false full, about 98.8 -> 100.0)"));
		// down to the last 10
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			NanoAttachments.setEnergy(p, 13.0F);
			NanoAttachments.setEnergy(f[0], 20.0F);
			log(part, "the giver at 13: starts " + ShareServer.start(p, f[0]) + " (expect true)");
		});
		context.waitTicks(15);
		server.runOnServer(s -> log(part, "then: sharing " + ShareServer.sharing(player(s)) + ", why " + ShareServer.lastStop + ", "
			+ energies(player(s), f[0]) + " (expect false low, 10.0 -> 22.4)"));
		// their nanites out
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			NanoAttachments.setEnergy(p, EnergyRules.MAX);
			NanoAttachments.setEnergy(f[0], 20.0F);
			ShareServer.start(p, f[0]);
			NanoAttachments.set(f[0], NanoAttachments.get(f[0]).withAbsorbed(false));
		});
		context.waitTicks(3);
		server.runOnServer(s -> {
			log(part, "their nanites out: sharing " + ShareServer.sharing(player(s)) + ", why " + ShareServer.lastStop + " (expect false taker)");
			NanoAttachments.set(f[0], NanoAttachments.get(f[0]).withAbsorbed(true));
		});
		// refilling afterwards: the giver's bar comes back as usual (from food)
		context.waitTicks(30);
		server.runOnServer(s -> log(part, String.format(Locale.ROOT, "a second and a half after: the giver at %.1f (expect 100: it refills again)",
			NanoAttachments.energy(player(s)))));
		// a long one, for Pass It On (100 given in all)
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			log(part, "Pass It On before: " + Advance.done(p, "pass_it_on") + " (expect false)");
			NanoAttachments.setEnergy(p, EnergyRules.MAX);
			NanoAttachments.setEnergy(f[0], 0.0F);
			ShareServer.start(p, f[0]);
		});
		context.waitTicks(200);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			log(part, "after the long one: sharing " + ShareServer.sharing(p) + ", why " + ShareServer.lastStop + ", " + energies(p, f[0])
				+ " (expect false low, the giver refilling again from 10, 72.0); Pass It On " + Advance.done(p, "pass_it_on") + " (expect true)");
			log(part, String.format(Locale.ROOT, "in all: %.1f out, %.1f in (in is 0.8 of out: %s)", ShareServer.movedOut, ShareServer.movedIn,
				Math.abs(ShareServer.movedIn - 0.8F * ShareServer.movedOut) < 0.05F));
			ShareRules.STAND_INS.clear();
		});
		context.runOnClient(client -> ActionScreenshots.setHud(client, false));
		log(part, "done");
	}

	private static String teamName(final net.minecraft.world.entity.player.Player player) {
		return player.getTeam() == null ? "none" : player.getTeam().getName();
	}

	private static String name(final net.minecraft.world.entity.player.Player player) {
		return player == null ? "none" : player.getName().getString();
	}

	/**
	 * (NANOTECH_ONLY=flock130) Flying together: on thrusters with a stand-in teammate flying 3 blocks away, the thrusters
	 * cost a quarter less (measured over 2 seconds against flying alone); who counts (no teams, the same team: yes; another
	 * team, 7 blocks away, not flying: no); Birds of a Feather after 10 seconds.
	 */
	static void flock(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "flock130";
		final int x = X + 60;
		setup(context, server, x);
		final FakePlayer[] f = new FakePlayer[1];
		final double y = GROUND + 8.0;
		tp(server, x + 0.5, y, 0.5, 0.0F, 0.0F);
		context.waitTicks(5);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			NanoServer.setForm(p, NanoAttachments.get(p).withForm(NanoForm.THRUST));
			f[0] = friend(s.overworld(), x + 3.5, y, 0.5, "Wingmate", 2);
			f[0].startFallFlying();
			log(part, "the wingmate flying " + ShareRules.flying(f[0]) + ", teammates " + nanotechbody.form.Friendly.teammates(p, f[0])
				+ " (expect true true: neither on a team)");
		});
		context.waitTicks(20);
		final float[] e = new float[4];
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			log(part, "on thrusters beside them: flying together " + NanoServer.flocking(p) + " (expect true)");
			NanoAttachments.setEnergy(p, EnergyRules.MAX);
			e[0] = NanoAttachments.energy(p);
		});
		context.waitTicks(40);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			e[1] = NanoAttachments.energy(p);
			// the wingmate lands: alone
			f[0].stopFallFlying();
			log(part, "the wingmate stopped flying: flying " + ShareRules.flying(f[0]) + " (expect false)");
		});
		context.waitTicks(20);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			log(part, "alone: flying together " + NanoServer.flocking(p) + " (expect false)");
			NanoAttachments.setEnergy(p, EnergyRules.MAX);
			e[2] = NanoAttachments.energy(p);
		});
		context.waitTicks(40);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			e[3] = NanoAttachments.energy(p);
			final float together = e[0] - e[1];
			final float alone = e[2] - e[3];
			log(part, String.format(Locale.ROOT, "2 seconds on thrusters: together %.2f, alone %.2f, %.2f of it (expect 0.75; alone about 2.0)",
				together, alone, alone > 0.0F ? together / alone : -1.0F));
			f[0].startFallFlying();
			// who counts
			final net.minecraft.world.scores.Scoreboard board = s.getScoreboard();
			final net.minecraft.world.scores.PlayerTeam red = board.addPlayerTeam("t130red");
			final net.minecraft.world.scores.PlayerTeam blue = board.addPlayerTeam("t130blue");
			board.addPlayerToTeam(p.getScoreboardName(), red);
			log(part, "you on a team, they on none: " + ShareRules.flocking(p, List.of(f[0])) + " (expect false)");
			board.addPlayerToTeam(f[0].getScoreboardName(), blue);
			log(part, "on different teams: " + ShareRules.flocking(p, List.of(f[0])) + " (expect false)");
			board.addPlayerToTeam(f[0].getScoreboardName(), red);
			log(part, "on the same team: " + ShareRules.flocking(p, List.of(f[0])) + " (expect true); teams " + teamName(p) + " " + teamName(f[0])
				+ ", teammates " + nanotechbody.form.Friendly.teammates(p, f[0]) + ", flying " + ShareRules.flying(f[0]) + String.format(Locale.ROOT,
				", %.1f apart", Math.sqrt(p.distanceToSqr(f[0]))));
			board.removePlayerTeam(red);
			board.removePlayerTeam(blue);
			f[0].snapTo(x + 7.5, y, 0.5, 0.0F, 0.0F);
			log(part, "7 blocks away: " + ShareRules.flocking(p, List.of(f[0])) + " (expect false)");
			f[0].snapTo(x + 3.5, y, 0.5, 0.0F, 0.0F);
			NanoServer.setForm(p, NanoAttachments.get(p).withForm(NanoForm.GLIDER));
			log(part, "you on the glider (free anyway): " + ShareRules.flocking(p, List.of(f[0])) + " (expect false: it's the thrusters and the swarm)");
			NanoServer.setForm(p, NanoAttachments.get(p).withForm(NanoForm.SWARM));
			log(part, "you as the swarm: " + ShareRules.flocking(p, List.of(f[0])) + " (expect true)");
			NanoServer.setForm(p, NanoAttachments.get(p).withForm(NanoForm.THRUST));
			log(part, "Birds of a Feather so far: " + Advance.done(p, "birds_of_a_feather") + " (expect false)");
		});
		context.waitTicks(220);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			log(part, "after 11 more seconds together: Birds of a Feather " + Advance.done(p, "birds_of_a_feather") + " (expect true); ticks together "
				+ NanoServer.flockedTicks);
			ShareRules.STAND_INS.clear();
			NanoServer.setForm(p, NanoAttachments.get(p).withForm(NanoForm.HUMAN));
		});
		context.waitTicks(10);
		log(part, "done");
	}

	/**
	 * (NANOTECH_ONLY=team130) Team colors: off, your own lights on a team; on, the team's (red, blue, gold), the same on your
	 * screen; a team with no color, or none, your own again; the nearest lights to the sixteen team colors; and a
	 * teammate's shared marker on your visor in their color (as the world sends it). Pictures of a red and a blue suit.
	 */
	static void team(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "team130";
		final int x = X + 120;
		setup(context, server, x);
		server.runCommand("time set noon");
		server.runCommand("weather clear");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			NanoServer.setForm(p, NanoAttachments.get(p).withSuited(true));
			// (the lights you picked: lime)
			p.setAttached(NanoAttachments.SUIT_COLORS, SuitColors.pack(0, 6));
			p.setAttached(NanoAttachments.LOOKS_MORE, 0);
		});
		server.runCommand("team add t130red");
		server.runCommand("team modify t130red color red");
		server.runCommand("team join t130red @a");
		context.waitTicks(10);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			log(part, "on the red team, Team colors off: lights " + SuitColors.lights(SuitColors.of(p)) + " (expect 6, lime: your own)");
			p.setAttached(NanoAttachments.LOOKS_MORE, LooksMore.withTeamLights(0, true));
			final int lights = SuitColors.lights(SuitColors.of(p));
			log(part, String.format(Locale.ROOT, "Team colors on: lights %d, %06X (expect a red near FF5555); kept as picked: %d (expect 6)", lights,
				SuitColors.lightColor(lights), SuitColors.lights(SuitColors.stored(p))));
		});
		context.waitTicks(10);
		final int[] client = context.computeOnClient(c -> new int[] {SuitColors.lights(SuitColors.of(c.player)), LooksMore.of(c.player)});
		log(part, String.format(Locale.ROOT, "on your screen: lights %d, %06X (expect the same red), your look's bits %d (expect 4)", client[0],
			SuitColors.lightColor(client[0]), client[1]));
		// pictures: you, in red (third person, from the front)
		context.runOnClient(c -> {
			ActionScreenshots.setHud(c, false);
			c.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
		});
		tp(server, x + 0.5, GROUND, 0.5, 200.0F, 0.0F);
		context.waitTicks(30);
		context.takeScreenshot(part + "-red");
		server.runCommand("team add t130blue");
		server.runCommand("team modify t130blue color aqua");
		server.runCommand("team join t130blue @a");
		context.waitTicks(20);
		server.runOnServer(s -> {
			final int lights = SuitColors.lights(SuitColors.of(player(s)));
			log(part, String.format(Locale.ROOT, "the aqua team: lights %d, %06X (expect near 55FFFF)", lights, SuitColors.lightColor(lights)));
		});
		context.takeScreenshot(part + "-aqua");
		server.runCommand("team modify t130blue color reset");
		context.waitTicks(5);
		server.runOnServer(s -> log(part, "a team with no color: lights " + SuitColors.lights(SuitColors.of(player(s))) + " (expect 6: your own)"));
		server.runCommand("team leave @a");
		context.waitTicks(5);
		server.runOnServer(s -> log(part, "on no team: lights " + SuitColors.lights(SuitColors.of(player(s))) + " (expect 6)"));
		// the nearest lights to every team color
		final StringBuilder nearest = new StringBuilder();
		for (net.minecraft.world.scores.TeamColor color : net.minecraft.world.scores.TeamColor.values()) {
			final int light = SuitColors.nearestLight(color.rgb());
			nearest.append(String.format(Locale.ROOT, " %s %06X->%06X", color.getSerializedName(), color.rgb(), SuitColors.lightColor(light)));
		}
		log(part, "nearest lights:" + nearest + " (each close; black never black)");
		server.runCommand("team remove t130red");
		server.runCommand("team remove t130blue");
		// a teammate's shared marker, in their color: what the world sends, through the wire and on to your visor
		final boolean[] wire = new boolean[1];
		server.runOnServer(s -> {
			final nanotechbody.form.Markers.Marker marker = new nanotechbody.form.Markers.Marker(s.overworld().dimension(), new BlockPos(x + 40, GROUND, 60),
				"Base");
			final nanotechbody.net.NanoPayloads.TeamMarkers sent = new nanotechbody.net.NanoPayloads.TeamMarkers(List.of("Alex"), List.of(marker), 9,
				List.of(0xFF5555));
			final net.minecraft.network.RegistryFriendlyByteBuf buf = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(),
				s.registryAccess());
			nanotechbody.net.NanoPayloads.TeamMarkers.CODEC.encode(buf, sent);
			final nanotechbody.net.NanoPayloads.TeamMarkers back = nanotechbody.net.NanoPayloads.TeamMarkers.CODEC.decode(buf);
			wire[0] = back.equals(sent);
			log(part, "the shared marker through the wire: " + back.owners() + " " + back.colors() + " the same " + wire[0] + " (expect [Alex] [16733525] true)");
		});
		context.runOnClient(c -> {
			c.options.setCameraType(CameraType.FIRST_PERSON);
			ActionScreenshots.setHud(c, true);
		});
		tp(server, x + 0.5, GROUND, 0.5, -34.0F, 0.0F);
		context.waitTicks(10);
		context.runOnClient(c -> nanotechbody.client.look.MarkerLook.team(new nanotechbody.net.NanoPayloads.TeamMarkers(List.of("Alex"),
			List.of(new nanotechbody.form.Markers.Marker(c.level.dimension(), new BlockPos(x + 40, GROUND, 60), "Base")), 9, List.of(0xFF5555))));
		context.waitTicks(10);
		context.takeScreenshot(part + "-marker");
		context.runOnClient(c -> ActionScreenshots.setHud(c, false));
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			p.setAttached(NanoAttachments.LOOKS_MORE, 0);
			p.setAttached(NanoAttachments.SUIT_COLORS, 0);
			NanoServer.setForm(p, NanoAttachments.get(p).withSuited(false));
		});
		log(part, "done");
	}

	/**
	 * (NANOTECH_ONLY=vault130) The Hive's richer rewards: the vault's loot rolled 400 times (what turns up, and how often:
	 * supplies every time, one upgrade food, one or two gadgets, a treasure, and one unique reward, the Hive Armor Trim's
	 * template about half the time); the chests (the template about one in ten); the trim itself (its pattern known, the
	 * smithing table puts it on, 7 diamonds and a Bloomstone copy it); the disc's new label. Pictures of the trim.
	 */
	static void vault(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "vault130";
		final int x = X + 240;
		setup(context, server, x);
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			for (String name : List.of("vaults/hive", "chests/hive")) {
				final net.minecraft.world.level.storage.loot.LootTable table = s.reloadableRegistries().getLootTable(
					net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE,
						net.minecraft.resources.Identifier.fromNamespaceAndPath("nanotechbody", name)));
				final java.util.Map<String, Integer> times = new java.util.TreeMap<>();
				int stacks = 0;
				int enchanted = 0;
				final int rolls = 400;
				for (int i = 0; i < rolls; i++) {
					final List<net.minecraft.world.item.ItemStack> got = table.getRandomItems(new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
						.create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.EMPTY));
					final java.util.Set<String> seen = new java.util.HashSet<>();
					for (net.minecraft.world.item.ItemStack stack : got) {
						stacks++;
						seen.add(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath());
						if (stack.isEnchanted() || stack.has(net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS)) {
							enchanted++;
						}
					}
					seen.forEach(id -> times.merge(id, 1, Integer::sum));
				}
				final StringBuilder out = new StringBuilder();
				times.entrySet().stream().sorted((p, q) -> q.getValue() - p.getValue())
					.forEach(e -> out.append(String.format(Locale.ROOT, " %s %d%%", e.getKey(), Math.round(100.0 * e.getValue() / rolls))));
				log(part, String.format(Locale.ROOT, "%s, %d openings: %.1f stacks each, %d enchanted; in how many:%s", name, rolls, stacks / (double) rolls,
					enchanted, out));
				final int unique = times.getOrDefault("hive_armor_trim_smithing_template", 0) + times.getOrDefault("music_disc_nightbloom", 0)
					+ times.getOrDefault("enchanted_golden_apple", 0);
				if (name.startsWith("vaults")) {
					log(part, "  a unique reward every time: " + unique + " of " + rolls + " (expect 400: the trim about 50%, the disc 37%, the apple 12%)");
				} else {
					log(part, "  the trim in a chest: " + times.getOrDefault("hive_armor_trim_smithing_template", 0) + " of " + rolls + " (expect about 40)");
				}
			}
			// the trim: its pattern, the smithing table, the copy
			final net.minecraft.core.Registry<net.minecraft.world.item.equipment.trim.TrimPattern> patterns = s.registryAccess()
				.lookupOrThrow(net.minecraft.core.registries.Registries.TRIM_PATTERN);
			log(part, "the pattern nanotechbody:hive known: " + patterns.containsKey(net.minecraft.resources.Identifier.fromNamespaceAndPath("nanotechbody", "hive"))
				+ " (expect true)");
			final net.minecraft.world.item.ItemStack template = new net.minecraft.world.item.ItemStack(nanotechbody.hive.HiveContent.HIVE_ARMOR_TRIM);
			final net.minecraft.world.item.crafting.SmithingRecipeInput smith = new net.minecraft.world.item.crafting.SmithingRecipeInput(template.copy(),
				new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_CHESTPLATE), new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GOLD_INGOT));
			final net.minecraft.world.item.ItemStack trimmed = s.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.SMITHING, smith, level)
				.map(h -> h.value().assemble(smith)).orElse(net.minecraft.world.item.ItemStack.EMPTY);
			final net.minecraft.world.item.equipment.trim.ArmorTrim trim = trimmed.get(net.minecraft.core.component.DataComponents.TRIM);
			log(part, "smithing a diamond chestplate with gold: " + (trim == null ? "no trim" : trim.pattern().unwrapKey().map(k -> k.identifier().toString()).orElse("?")
				+ " in " + trim.material().unwrapKey().map(k -> k.identifier().toString()).orElse("?")) + " (expect nanotechbody:hive in minecraft:gold)");
			final net.minecraft.world.item.ItemStack d = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND);
			final net.minecraft.world.item.crafting.CraftingInput grid = net.minecraft.world.item.crafting.CraftingInput.of(3, 3, List.of(d.copy(), template.copy(), d.copy(),
				d.copy(), new net.minecraft.world.item.ItemStack(nanotechbody.bloom.Bloom.BLOOMSTONE_ITEM), d.copy(), d.copy(), d.copy(), d.copy()));
			final net.minecraft.world.item.ItemStack copies = s.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, grid, level)
				.map(h -> h.value().assemble(grid)).orElse(net.minecraft.world.item.ItemStack.EMPTY);
			log(part, "copying it: " + copies.getCount() + " " + copies.getHoverName().getString() + " (expect 2 Smithing Template)");
		});
		final String label = context.computeOnClient(c -> net.minecraft.network.chat.Component.translatable("jukebox_song.nanotechbody.nightbloom").getString());
		final String trimName = context.computeOnClient(c -> net.minecraft.network.chat.Component.translatable("trim_pattern.nanotechbody.hive").getString());
		log(part, "the disc's label: " + label + " (expect CLDE — Nightbloom); the trim's name: " + trimName + " (expect Hive Armor Trim)");
		// pictures: the trim on diamond armor in gold, on netherite in amethyst, on iron in diamond
		server.runCommand("time set noon");
		server.runCommand("weather clear");
		server.runCommand("gamerule advance_time false");
		context.runOnClient(c -> {
			ActionScreenshots.setHud(c, false);
			c.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		});
		// (nanites out for these: in you, your armor's drawn in your cubes)
		server.runOnServer(s -> NanoServer.setForm(player(s), NanoAttachments.get(player(s)).withAbsorbed(false)));
		tp(server, x + 0.5, GROUND, 0.5, 180.0F, 0.0F);
		FixedCamera.set(x + 1.1, GROUND + 1.45, -1.2, 25.0F, 12.0F); // (in front of you, a little to one side)
		for (String[] kind : List.of(new String[] {"diamond", "gold"}, new String[] {"netherite", "amethyst"}, new String[] {"iron", "diamond"})) {
			for (String slot : List.of("head:helmet", "chest:chestplate", "legs:leggings", "feet:boots")) {
				final String[] sp = slot.split(":");
				server.runCommand(String.format(Locale.ROOT, "item replace entity @a armor.%s with minecraft:%s_%s[minecraft:trim={pattern:\"nanotechbody:hive\",material:\"minecraft:%s\"}]",
					sp[0], kind[0], sp[1], kind[1]));
			}
			context.waitTicks(20);
			context.takeScreenshot(part + "-" + kind[0] + "-" + kind[1]);
		}
		FixedCamera.active = false;
		server.runCommand("clear @a");
		server.runCommand("gamerule advance_time true");
		server.runOnServer(s -> NanoServer.setForm(player(s), NanoAttachments.get(player(s)).withAbsorbed(true)));
		context.runOnClient(c -> c.options.setCameraType(CameraType.FIRST_PERSON));
		log(part, "done");
	}

	/**
	 * (NANOTECH_ONLY=bugs130) Two things a player found: (1) jumping twice while swimming through the rain didn't light
	 * the thrusters; (2) on thrusters, holding the sprint key (its key repeating) flicked cruise on and off and could leave it
	 * on. Each as it plays: the keys pressed as a player would.
	 */
	static void bugs(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "bugs130";
		final int x = X + 300;
		setup(context, server, x);
		server.runCommand("time set 6000");
		server.runCommand("effect give @a minecraft:saturation 600 1 true");
		// (1) Riptide in the suit, rain, Control + Space: swimming through the rain
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final net.minecraft.world.item.enchantment.ItemEnchantments.Mutable riptide = new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(
				net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
			riptide.set(s.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
				.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.RIPTIDE), 3);
			nanotechbody.form.SuitEnchants.set(p, riptide.toImmutable());
		});
		server.runCommand("weather rain 6000");
		context.waitTicks(80);
		context.getInput().holdKey(options -> options.keySprint);
		context.getInput().holdKeyFor(options -> options.keyJump, 3);
		context.getInput().releaseKey(options -> options.keySprint);
		context.waitTicks(4);
		context.getInput().holdKeyFor(options -> options.keyJump, 16);
		context.waitTicks(6);
		final String held = context.computeOnClient(c -> String.format(Locale.ROOT, "swimming through the rain %b, %.1f up, pose %s, form %s",
			nanotechbody.form.RiptideRules.airSwimming(c.player), c.player.getY() - GROUND, c.player.getPose(), NanoAttachments.get(c.player).form()));
		log(part, "Control + Space, then up a little: " + held + " (expect true, HUMAN)");
		// two quick presses of Space, the way the thrusters light anywhere else in the air
		context.getInput().holdKeyFor(options -> options.keyJump, 2);
		context.waitTicks(2);
		context.getInput().holdKeyFor(options -> options.keyJump, 2);
		context.waitTicks(8);
		final String after = context.computeOnClient(c -> String.format(Locale.ROOT, "form %s, swimming %b, %.1f up", NanoAttachments.get(c.player).form(),
			nanotechbody.form.RiptideRules.airSwimming(c.player), c.player.getY() - GROUND));
		server.runOnServer(s -> log(part, "jumped twice in the rain: on your screen " + after + "; the world: form " + NanoAttachments.get(player(s)).form()
			+ " (expect THRUST)"));
		ActionScreenshots.snap(context, part + "-rain-thrust");
		// the same with an elytra inside (it stood in for the thrusters, and can't open in the rain). (One worn takes the jump
		// the game's own way, as ever: it opens, and the rain never holds you)
		for (String elytra : List.of("inside")) {
			server.runOnServer(s -> {
				final ServerPlayer p = player(s);
				NanoServer.setForm(p, NanoAttachments.get(p).withForm(NanoForm.HUMAN));
				if (elytra.equals("inside")) {
					nanotechbody.form.Inside.set(p, nanotechbody.form.Inside.of(p).with(nanotechbody.form.InsideKind.ELYTRA,
						new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ELYTRA)));
				} else {
					nanotechbody.form.Inside.set(p, nanotechbody.form.Inside.EMPTY);
					p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ELYTRA));
				}
				NanoAttachments.setEnergy(p, EnergyRules.MAX);
			});
			tp(server, x + 0.5, GROUND, 0.5, 0.0F, 0.0F);
			context.waitTicks(20);
			context.getInput().holdKey(options -> options.keySprint);
			context.getInput().holdKeyFor(options -> options.keyJump, 3);
			context.getInput().releaseKey(options -> options.keySprint);
			context.waitTicks(4);
			context.getInput().holdKeyFor(options -> options.keyJump, 16);
			context.waitTicks(6);
			final boolean swimming = context.computeOnClient(c -> nanotechbody.form.RiptideRules.airSwimming(c.player));
			context.getInput().holdKeyFor(options -> options.keyJump, 2);
			context.waitTicks(2);
			context.getInput().holdKeyFor(options -> options.keyJump, 2);
			context.waitTicks(8);
			final String took = context.computeOnClient(c -> String.format(Locale.ROOT, "form %s, gliding %b, swimming %b", NanoAttachments.get(c.player).form(),
				c.player.isFallFlying(), nanotechbody.form.RiptideRules.airSwimming(c.player)));
			server.runOnServer(s -> log(part, "an elytra " + elytra + ": held by the rain " + swimming + ", then two jumps: " + took + "; the world: form "
				+ NanoAttachments.get(player(s)).form() + ", gliding " + player(s).isFallFlying() + (elytra.equals("inside") ? " (expect THRUST)" : " (expect gliding)")));
			context.waitTicks(40);
		}
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			nanotechbody.form.Inside.set(p, nanotechbody.form.Inside.EMPTY);
			p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.item.ItemStack.EMPTY);
		});
		// (2) on thrusters: hold W and the sprint key (boosting) for 3 seconds, its key repeating as a held key does
		server.runCommand("weather clear");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			nanotechbody.form.SuitEnchants.set(p, net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
			NanoServer.setForm(p, NanoAttachments.get(p).withForm(NanoForm.THRUST));
			NanoAttachments.setEnergy(p, EnergyRules.MAX);
		});
		tp(server, x + 0.5, GROUND + 12, 0.5, 0.0F, 0.0F);
		context.waitTicks(10);
		context.getInput().holdKey(options -> options.keyUp);
		context.getInput().holdKey(options -> options.keySprint);
		final int[] flips = new int[2];
		final boolean[] last = new boolean[1];
		for (int i = 0; i < 60; i++) {
			// (a held key repeats: the game hears another press of it about every other tick)
			if (i > 10 && i % 2 == 0) {
				context.runOnClient(c -> net.minecraft.client.KeyMapping.click(net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.getBoundKeyOf(c.options.keySprint)));
			}
			context.waitTicks(1);
			final boolean now = context.computeOnClient(c -> nanotechbody.form.ThrustRules.cruising(c.player));
			if (now != last[0]) {
				flips[now ? 0 : 1]++;
				last[0] = now;
			}
		}
		context.getInput().releaseKey(options -> options.keySprint);
		context.getInput().releaseKey(options -> options.keyUp);
		context.waitTicks(10);
		final boolean left = context.computeOnClient(c -> nanotechbody.form.ThrustRules.cruising(c.player));
		log(part, "W and sprint held 3 seconds on thrusters: cruise came on " + flips[0] + " times, went off " + flips[1] + "; on after letting go: " + left
			+ " (expect 0, 0, false)");
		// cruise still comes on from two quick taps, and one tap stops it
		context.getInput().holdKeyFor(options -> options.keySprint, 2);
		context.waitTicks(2);
		context.getInput().holdKeyFor(options -> options.keySprint, 2);
		context.waitTicks(4);
		final boolean on = context.computeOnClient(c -> nanotechbody.form.ThrustRules.cruising(c.player));
		context.getInput().holdKeyFor(options -> options.keySprint, 2);
		context.waitTicks(4);
		final boolean off = context.computeOnClient(c -> nanotechbody.form.ThrustRules.cruising(c.player));
		log(part, "sprint tapped twice: cruising " + on + " (expect true); tapped once more: cruising " + off + " (expect false)");
		server.runOnServer(s -> NanoServer.setForm(player(s), NanoAttachments.get(player(s)).withForm(NanoForm.HUMAN)));
		context.waitTicks(10);
		log(part, "done");
	}

	/**
	 * (NANOTECH_ONLY=sharepics130) The stream, for the pictures: you sharing with a friend (a mannequin stands in, drawn in
	 * cubes: a stand-in player doesn't show on your screen), from the side, from behind you, and in first person; in your
	 * light color.
	 */
	static void pictures(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "sharepics130";
		final int x = X + 180;
		setup(context, server, x);
		server.runCommand("time set 6000");
		server.runCommand("weather clear");
		server.runCommand("gamerule advance_time false");
		final boolean[] cubes = new boolean[2];
		context.runOnClient(c -> {
			cubes[0] = NanoSettings.cubeMannequins;
			cubes[1] = NanoSettings.aimMark;
			NanoSettings.cubeMannequins = true;
			NanoSettings.aimMark = false; // (the swarm shot's aiming frame would sit round the stand-in)
			ActionScreenshots.setHud(c, false);
			c.options.setCameraType(CameraType.THIRD_PERSON_BACK); // (a camera of its own: you're drawn, as a friend sees you)
		});
		server.runCommand(String.format(Locale.ROOT, "summon minecraft:mannequin %.1f %d %.1f {Rotation:[180f,0f]}", x + 0.5, GROUND, 5.5));
		context.waitTicks(10);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			NanoServer.setForm(p, NanoAttachments.get(p).withSuited(true));
			p.snapTo(x + 0.5, GROUND, 0.5, 0.0F, 0.0F);
			final Mannequin friend = s.overworld().getEntitiesOfClass(Mannequin.class, p.getBoundingBox().inflate(10.0)).getFirst();
			// (the stream as the world sends it: your id to theirs)
			p.setAttached(NanoAttachments.SHARING, friend.getId());
			log(part, "a stand-in friend at " + friend.blockPosition() + ", the stream to them set");
		});
		context.waitTicks(30);
		FixedCamera.set(x + 6.5, GROUND + 1.6, 3.0, 90.0F, 5.0F);
		context.waitTicks(10);
		context.takeScreenshot(part + "-side");
		FixedCamera.set(x - 1.6, GROUND + 2.4, -2.4, -25.0F, 14.0F);
		context.waitTicks(10);
		context.takeScreenshot(part + "-behind");
		FixedCamera.active = false;
		context.runOnClient(c -> c.options.setCameraType(CameraType.FIRST_PERSON));
		context.waitTicks(4);
		context.takeScreenshot(part + "-first-person");
		context.runOnClient(c -> c.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		// in gold lights (as earned), from the side again
		server.runOnServer(s -> player(s).setAttached(NanoAttachments.SUIT_COLORS, SuitColors.pack(0, SuitColors.GOLD)));
		FixedCamera.set(x + 6.5, GROUND + 1.6, 3.0, 90.0F, 5.0F);
		context.waitTicks(10);
		context.takeScreenshot(part + "-gold");
		FixedCamera.active = false;
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			p.removeAttached(NanoAttachments.SHARING);
			p.setAttached(NanoAttachments.SUIT_COLORS, 0);
			NanoServer.setForm(p, NanoAttachments.get(p).withSuited(false));
		});
		context.runOnClient(c -> {
			NanoSettings.cubeMannequins = cubes[0];
			NanoSettings.aimMark = cubes[1];
			c.options.setCameraType(CameraType.FIRST_PERSON);
		});
		server.runCommand("kill @e[type=minecraft:mannequin]");
		server.runCommand("gamerule advance_time true");
		log(part, "done");
	}
}
