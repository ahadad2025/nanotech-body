package nanotechbody.test;

import java.util.Locale;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.server.YankServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;

/**
 * The grapple arm on a mob (NANOTECH_ONLY=yank): right-click a far mob with an empty hand and the arm grabs it and
 * reels it in to just in front of you, unhurt (a hostile one takes a little damage the whole time it's held). A heavy
 * mob (an iron golem) doesn't budge, and someone else's pet can't be grabbed (the arm goes for the block behind it instead).
 */
@SuppressWarnings("UnstableApiUsage")
final class YankParts {
	private YankParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -13800;
	private static final double CX = X + 0.5;

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static void log(final String text) {
		System.out.println("[nanotech-test] yank: " + text);
	}

	private static Entity tagged(final MinecraftServer s, final String tag) {
		return s.overworld().getEntities((Entity) null, new AABB(CX - 48, GROUND - 8, -48, CX + 48, GROUND + 40, 48),
			e -> e.entityTags().contains(tag)).stream().findFirst().orElse(null);
	}

	private static String where(final MinecraftServer s, final String tag) {
		final Entity e = tagged(s, tag);
		if (e == null) {
			return tag + " gone";
		}
		final ServerPlayer p = player(s);
		return String.format(Locale.ROOT, "%s at %.2f %.2f %.2f, %.2f from the player, health %.1f, fall %.2f", tag, e.getX() - CX, e.getY() - GROUND, e.getZ(),
			Math.sqrt(e.distanceToSqr(p.getX(), e.getY(), p.getZ())), e instanceof LivingEntity l ? l.getHealth() : -1.0F, e.fallDistance);
	}

	/** Back to the player's own body, at the start, looking down the field (+z) at this pitch. */
	private static void reset(final ClientGameTestContext context, final TestServerContext server, final float pitch) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		// (taken away at once: killed, they'd drop things and puff into smoke in the next pictures)
		server.runOnServer(s -> {
			final java.util.List<Entity> all = new java.util.ArrayList<>();
			s.overworld().getAllEntities().forEach(all::add);
			for (Entity e : all) {
				if (!(e instanceof net.minecraft.world.entity.player.Player)) {
					e.discard();
				}
			}
		});
		server.runCommand("clear @a");
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d 0.5 0 %.1f", CX, GROUND, pitch));
		server.runOnServer(s -> NanoAttachments.setEnergy(player(s), nanotechbody.form.EnergyRules.MAX));
		context.waitTicks(15);
	}

	/** (1.32.0) A double-click pulls a mob all the way in, the way one click used to. */
	private static void rightClick(final ClientGameTestContext context) {
		ActionScreenshots.doubleClick(context);
	}

	static void yank(final ClientGameTestContext context, final TestServerContext server) {
		server.runCommand("tp @a " + CX + " " + GROUND + " 0.5 0 0");
		context.waitTicks(40);
		server.runCommand("fill " + (X - 20) + " " + GROUND + " -8 " + (X + 20) + " " + (GROUND + 20) + " 44 minecraft:air");
		server.runCommand("fill " + (X - 20) + " " + (GROUND - 1) + " -8 " + (X + 20) + " " + (GROUND - 1) + " 44 minecraft:grass_block");
		server.runCommand("gamemode survival @a");
		server.runCommand("time set noon");
		server.runCommand("nanoworld costs on");
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, false);
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		});

		// 1. a cow 14 blocks off: grabbed and reeled in, set down in front of you unhurt
		reset(context, server, 4.0F);
		server.runCommand("summon minecraft:cow " + CX + " " + GROUND + " 14.5 {Tags:[\"yk\"],Rotation:[180f,0f],PersistenceRequired:1b}");
		context.waitTicks(10);
		server.runOnServer(s -> log("before: " + where(s, "yk") + ", energy " + NanoAttachments.energy(player(s))));
		rightClick(context);
		context.waitTicks(2);
		server.runOnServer(s -> log("right after the click: pulling " + YankServer.pulling(player(s)) + ", form " + NanoAttachments.get(player(s)).form()));
		context.waitTicks(8);
		ActionScreenshots.snap(context, "yank-1-cow-on-its-way");
		server.runOnServer(s -> log("10 ticks in: " + where(s, "yk")));
		context.waitTicks(40);
		server.runOnServer(s -> log("after: " + where(s, "yk") + ", pulling " + YankServer.pulling(player(s)) + ", energy " + NanoAttachments.energy(player(s))));
		ActionScreenshots.snap(context, "yank-2-cow-here");

		// 1b. the same off to the side, to see the arm: pictures as it reaches out, grabs and reels the cow in
		reset(context, server, 4.0F);
		server.runCommand("summon minecraft:cow " + (CX + 7.0) + " " + GROUND + " 13.5 {Tags:[\"yk\"],PersistenceRequired:1b}");
		context.waitTicks(10);
		server.runOnServer(s -> player(s).lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, tagged(s, "yk").getBoundingBox().getCenter()));
		context.runOnClient(client -> client.level.getEntitiesOfClass(net.minecraft.world.entity.animal.cow.Cow.class, client.player.getBoundingBox().inflate(30.0))
			.stream().findFirst().ifPresent(cow -> client.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,
				cow.getBoundingBox().getCenter())));
		context.waitTicks(3);
		// (a camera off to the side: from behind you, your own body hides the arm and the cow)
		FixedCamera.set(CX - 3.5, GROUND + 2.6, 5.0, -100.0F, 14.0F);
		FixedCamera.active = true;
		rightClick(context);
		for (int k = 1; k <= 6; k++) {
			context.waitTicks(k == 1 ? 2 : 3);
			ActionScreenshots.snap(context, "yank-side-" + k);
		}
		FixedCamera.active = false;
		context.waitTicks(30);
		server.runOnServer(s -> log("side cow after: " + where(s, "yk")));

		// 1c. a husk (hostile, and the sun doesn't burn it): it takes a little damage the whole time the hand holds it
		reset(context, server, 4.0F);
		server.runCommand("summon minecraft:husk " + CX + " " + GROUND + " 16.5 {Tags:[\"yk\"],Rotation:[180f,0f],PersistenceRequired:1b}");
		context.waitTicks(10);
		server.runOnServer(s -> log("husk before: " + where(s, "yk")));
		rightClick(context);
		final int[] most = {-1};
		final int[] held = {0};
		for (int k = 0; k < 50; k++) {
			context.waitTick();
			server.runOnServer(s -> {
				final int squeezes = YankServer.squeezes(player(s));
				most[0] = Math.max(most[0], squeezes);
				if (squeezes >= 0) {
					held[0]++;
				}
			});
			if (k == 9) {
				ActionScreenshots.snap(context, "yank-3-husk-squeezed");
			}
		}
		server.runOnServer(s -> log("husk after: " + where(s, "yk") + ", held about " + held[0] + " ticks, squeezed " + most[0]
			+ " times, pulling " + YankServer.pulling(player(s))));
		// (the same cow as before, for comparison: never hurt)
		reset(context, server, 4.0F);
		server.runCommand("summon minecraft:cow " + CX + " " + GROUND + " 16.5 {Tags:[\"yk\"],Rotation:[180f,0f],PersistenceRequired:1b}");
		context.waitTicks(10);
		rightClick(context);
		final int[] cowMost = {-1};
		for (int k = 0; k < 40; k++) {
			context.waitTick();
			server.runOnServer(s -> cowMost[0] = Math.max(cowMost[0], YankServer.squeezes(player(s))));
		}
		server.runOnServer(s -> log("cow for comparison: " + where(s, "yk") + ", squeezed " + cowMost[0] + " times"));

		// 2. a cow up on a tower 6 high: brought down to you, no fall damage
		reset(context, server, -12.0F);
		server.runCommand("fill " + (X - 1) + " " + GROUND + " 11 " + (X + 1) + " " + (GROUND + 5) + " 13 minecraft:stone");
		server.runCommand("summon minecraft:cow " + CX + " " + (GROUND + 6) + " 12.5 {Tags:[\"yk\"],PersistenceRequired:1b}");
		context.waitTicks(10);
		// (1.25.0: back to the middle of the tower top first: a cow that had wandered to its far side was hidden by the
		// tower's edge, and the arm rightly took the tower instead)
		server.runCommand("tp @e[tag=yk] " + CX + " " + (GROUND + 6) + " 12.5");
		server.runOnServer(s -> {
			// (looking right at it)
			final ServerPlayer p = player(s);
			final Entity cow = tagged(s, "yk");
			p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, cow.getBoundingBox().getCenter());
			log("tower cow before: " + where(s, "yk"));
		});
		context.runOnClient(client -> {
			final Entity cow = client.level.getEntitiesOfClass(net.minecraft.world.entity.animal.cow.Cow.class, client.player.getBoundingBox().inflate(30.0)).stream()
				.findFirst().orElse(null);
			if (cow != null) {
				client.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, cow.getBoundingBox().getCenter());
			}
		});
		context.waitTicks(3);
		rightClick(context);
		context.waitTicks(3);
		server.runOnServer(s -> log("tower cow 3 ticks in: pulling " + YankServer.pulling(player(s)) + ", form " + NanoAttachments.get(player(s)).form()));
		context.waitTicks(57);
		server.runOnServer(s -> log("tower cow after: " + where(s, "yk") + ", pulling " + YankServer.pulling(player(s))));
		server.runCommand("fill " + (X - 1) + " " + GROUND + " 11 " + (X + 1) + " " + (GROUND + 5) + " 13 minecraft:air");

		// 2b. a cow a map maker set to stand still (no AI): the game doesn't move those, so the arm only tugs
		reset(context, server, 4.0F);
		server.runCommand("summon minecraft:cow " + CX + " " + GROUND + " 12.5 {Tags:[\"yk\"],NoAI:1b,PersistenceRequired:1b}");
		context.waitTicks(10);
		rightClick(context);
		context.waitTicks(4);
		server.runOnServer(s -> log("still cow 4 ticks in: pulling " + YankServer.pulling(player(s))));
		context.waitTicks(30);
		server.runOnServer(s -> log("still cow after: " + where(s, "yk") + ", pulling " + YankServer.pulling(player(s))));

		// 3. an iron golem 12 blocks off: too heavy, it stays where it is
		reset(context, server, 2.0F);
		server.runCommand("summon minecraft:iron_golem " + CX + " " + GROUND + " 12.5 {Tags:[\"yk\"],PersistenceRequired:1b}");
		context.waitTicks(10);
		server.runOnServer(s -> log("golem before: " + where(s, "yk")));
		rightClick(context);
		context.waitTicks(6);
		server.runOnServer(s -> log("golem 6 ticks in: pulling " + YankServer.pulling(player(s))));
		context.waitTicks(30);
		server.runOnServer(s -> log("golem after: " + where(s, "yk") + ", pulling " + YankServer.pulling(player(s))));

		// 4. someone else's wolf: the arm won't take it (it goes for the ground behind it instead)
		reset(context, server, 4.0F);
		server.runCommand("summon minecraft:wolf " + CX + " " + GROUND + " 12.5 {Tags:[\"yk\"],NoAI:1b,PersistenceRequired:1b,"
			+ "Owner:[I;1,2,3,4]}");
		context.waitTicks(10);
		server.runOnServer(s -> log("wolf before: " + where(s, "yk")));
		rightClick(context);
		context.waitTicks(3);
		server.runOnServer(s -> log("wolf 3 ticks in: pulling " + YankServer.pulling(player(s)) + ", form " + NanoAttachments.get(player(s)).form()));
		context.waitTicks(40);
		server.runOnServer(s -> log("wolf after: " + where(s, "yk")));

		// 5. with the grapple arm switched off, nothing happens
		reset(context, server, 4.0F);
		context.runOnClient(client -> nanotechbody.client.NanoInput.send(new nanotechbody.net.NanoPayloads.Toggle(nanotechbody.form.NanoFeatures.GRAPPLE, false)));
		server.runCommand("summon minecraft:cow " + CX + " " + GROUND + " 14.5 {Tags:[\"yk\"],NoAI:1b,PersistenceRequired:1b}");
		context.waitTicks(10);
		rightClick(context);
		context.waitTicks(20);
		server.runOnServer(s -> log("switched off: pulling " + YankServer.pulling(player(s)) + ", " + where(s, "yk")));
		context.runOnClient(client -> nanotechbody.client.NanoInput.send(new nanotechbody.net.NanoPayloads.Toggle(nanotechbody.form.NanoFeatures.GRAPPLE, true)));
		context.waitTicks(5);

		reset(context, server, 0.0F);
		server.runCommand("nanoworld costs off");
	}
}
