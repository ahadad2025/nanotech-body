package nanotechbody.test;

import java.util.Locale;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.server.SwarmShotServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Nanite shots hitting what an arrow would (NANOTECH_ONLY=shothits, 1.8.0): the swarm shot blows up an end crystal,
 * shoots down a shulker bullet, turns a ghast's fireball and a wind charge where you look, gives a target block its
 * signal and rings a bell; it still stings the ender dragon; the kinetic blast blows up a crystal in front of you.
 */
final class ShotHitParts {
	private ShotHitParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -22400;
	private static final double CX = X + 0.5;

	private static void log(final String text) {
		System.out.println("[nanotech-test] shothits: " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static Entity tagged(final MinecraftServer s, final String tag) {
		return s.overworld().getEntities((Entity) null, new AABB(X - 40, GROUND - 8, -40, X + 40, GROUND + 40, 60),
			e -> e.entityTags().contains(tag)).stream().findFirst().orElse(null);
	}

	/** Throws a swarm shot at that entity (or at the spot you look at, for -1), the way the world takes a throw. */
	private static void throwAt(final TestServerContext server, final String tag) {
		server.runOnServer(s -> {
			final Entity target = tag != null ? tagged(s, tag) : null;
			SwarmShotServer.throwAt(player(s), target != null ? target.getId() : -1);
		});
	}

	/** Throws a swarm shot at a spot, looking right at it as it goes (the player's game can turn the view back a little after a teleport). */
	private static void throwAtSpot(final TestServerContext server, final Vec3 spot) {
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, spot);
			SwarmShotServer.throwAt(p, -1);
		});
	}

	static void shots(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand("tp @a " + CX + " " + GROUND + " 0.5 0 0");
		context.waitTicks(40);
		server.runCommand("fill " + (X - 20) + " " + (GROUND - 3) + " -20 " + (X + 20) + " " + (GROUND - 1) + " 40 minecraft:stone");
		server.runCommand("fill " + (X - 20) + " " + GROUND + " -20 " + (X + 20) + " " + (GROUND + 20) + " 40 minecraft:air");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("gamemode survival @a");
		server.runCommand("effect give @a minecraft:resistance 600 4 true");
		server.runCommand("effect give @a minecraft:instant_health 1 5 true");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			if (!NanoAttachments.get(p).absorbed()) {
				nanotechbody.server.NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven());
			}
		});
		context.waitTicks(5);

		// 1. an end crystal ten blocks ahead: the swarm shot's aim picks it, and the shot blows it up
		server.runCommand("summon minecraft:end_crystal " + CX + " " + (GROUND + 1) + " 10.5 {ShowBottom:0b,Tags:[\"crystal\"]}");
		server.runCommand("tp @a " + CX + " " + GROUND + " 0.5 facing " + CX + " " + (GROUND + 2) + " 10.5");
		context.waitTicks(10);
		context.runOnClient(client -> {
			final Entity aimed = nanotechbody.form.SwarmShotRules.aim(client.player, client.player.getEyePosition(), client.player.getLookAngle(), null, false);
			log("looking at the crystal, the swarm shot would lock on to: " + (aimed == null ? "nothing" : aimed.getType().toShortString()) + " (end_crystal)");
		});
		throwAt(server, "crystal");
		context.waitTicks(40);
		server.runOnServer(s -> log("the end crystal after the shot: " + (tagged(s, "crystal") == null ? "gone" : "still there") + " (gone); the crater: "
			+ (s.overworld().getBlockState(new BlockPos(X, GROUND - 1, 10)).isAir() ? "yes" : "no") + " (yes)"));
		server.runCommand("fill " + (X - 20) + " " + (GROUND - 3) + " -20 " + (X + 20) + " " + (GROUND - 1) + " 40 minecraft:stone");

		// 2. a shulker bullet hanging in the air: shot down
		server.runCommand("summon minecraft:shulker_bullet " + CX + " " + (GROUND + 2) + " 7.5 {NoGravity:1b,Tags:[\"bullet\"]}");
		server.runCommand("tp @a " + CX + " " + GROUND + " 0.5 facing " + CX + " " + (GROUND + 2) + " 7.5");
		context.waitTicks(3);
		throwAt(server, "bullet");
		context.waitTicks(30);
		server.runOnServer(s -> log("the shulker bullet: " + (tagged(s, "bullet") == null ? "gone" : "still there") + " (gone)"));

		// 3. a ghast's fireball drifting in: hit, it turns the way you look (here: up and away to the left) and is yours now
		server.runCommand("summon minecraft:fireball " + CX + " " + (GROUND + 2) + " 14.5 {Motion:[0.0,0.0,-0.05],acceleration_power:0.0d,ExplosionPower:0b,Tags:[\"fireball\"]}");
		server.runCommand("tp @a " + CX + " " + GROUND + " 0.5 facing " + CX + " " + (GROUND + 2) + " 14.5");
		context.waitTicks(3);
		throwAt(server, "fireball");
		for (int t = 0; t < 40; t++) {
			context.waitTick();
			final boolean hit = server.computeOnServer(s -> tagged(s, "fireball") instanceof net.minecraft.world.entity.projectile.Projectile p
				&& p.getOwner() == player(s));
			if (hit) {
				break;
			}
		}
		server.runOnServer(s -> {
			final Entity ball = tagged(s, "fireball");
			final Vec3 look = player(s).getLookAngle();
			if (ball instanceof net.minecraft.world.entity.projectile.Projectile p) {
				final Vec3 going = p.getDeltaMovement().normalize();
				log(String.format(Locale.ROOT, "the fireball: thrown back by you %s (true); heading the way you look: %.2f (near 1.00)",
					p.getOwner() == player(s), going.dot(look)));
			} else {
				log("the fireball: gone (it should have been knocked back, not gone)");
			}
		});
		server.runCommand("kill @e[tag=fireball]");

		// 4. a wind charge: the same
		server.runCommand("summon minecraft:wind_charge " + CX + " " + (GROUND + 2) + " 12.5 {Motion:[0.0,0.0,-0.05],acceleration_power:0.0d,Tags:[\"wind\"]}");
		server.runCommand("tp @a " + CX + " " + GROUND + " 0.5 facing " + CX + " " + (GROUND + 2) + " 12.5");
		context.waitTicks(3);
		throwAt(server, "wind");
		for (int t = 0; t < 40; t++) {
			context.waitTick();
			final boolean hit = server.computeOnServer(s -> tagged(s, "wind") instanceof net.minecraft.world.entity.projectile.Projectile p && p.getOwner() == player(s));
			if (hit) {
				break;
			}
		}
		server.runOnServer(s -> log("the wind charge: knocked back by you " + (tagged(s, "wind") instanceof net.minecraft.world.entity.projectile.Projectile p
			&& p.getOwner() == player(s)) + " (true)"));
		server.runCommand("kill @e[tag=wind]");

		// 5. a target block, shot at (no creature): its signal; then a bell rings (what the crystal knocked loose cleared away
		// first: a shot at a spot locks on to something lying near the crosshair instead)
		server.runCommand("kill @e[type=item]");
		server.runCommand("kill @e[type=experience_orb]");
		server.runCommand("setblock " + X + " " + (GROUND + 1) + " 9 minecraft:target");
		server.runCommand("tp @a " + CX + " " + GROUND + " 0.5 facing " + CX + " " + (GROUND + 1.5) + " 9.0");
		context.waitTicks(3);
		throwAtSpot(server, new Vec3(CX, GROUND + 1.5, 9.02));
		int power = 0;
		for (int t = 0; t < 30 && power == 0; t++) {
			context.waitTick();
			power = server.computeOnServer(s -> s.overworld().getBlockState(new BlockPos(X, GROUND + 1, 9))
				.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWER));
		}
		log("the target block's signal after the shot: " + power + " (1 to 15)");
		server.runCommand("setblock " + X + " " + (GROUND + 1) + " 9 minecraft:bell[attachment=floor,facing=north]");
		context.waitTicks(30);
		throwAtSpot(server, new Vec3(CX, GROUND + 1.5, 9.02));
		boolean rang = false;
		for (int t = 0; t < 30 && !rang; t++) {
			context.waitTick();
			rang = server.computeOnServer(s -> s.overworld().getBlockEntity(new BlockPos(X, GROUND + 1, 9))
				instanceof net.minecraft.world.level.block.entity.BellBlockEntity bell && bell.shaking);
		}
		log("the bell rang: " + rang + " (true)");
		server.runCommand("setblock " + X + " " + (GROUND + 1) + " 9 minecraft:air");
		context.waitTicks(30);

		// 6. the ender dragon (a creature, held still): the swarm stings it
		server.runCommand("summon minecraft:ender_dragon " + CX + " " + (GROUND + 6) + " 20.5 {NoAI:1b,Tags:[\"dragon\"]}");
		server.runCommand("tp @a " + CX + " " + GROUND + " 0.5 facing " + CX + " " + (GROUND + 6) + " 20.5");
		context.waitTicks(5);
		final float before = server.computeOnServer(s -> tagged(s, "dragon") instanceof net.minecraft.world.entity.LivingEntity d ? d.getHealth() : -1.0F);
		throwAt(server, "dragon");
		context.waitTicks(60);
		server.runOnServer(s -> log(String.format(Locale.ROOT, "the ender dragon's health: %.1f -> %.1f (lower)", before,
			tagged(s, "dragon") instanceof net.minecraft.world.entity.LivingEntity d ? d.getHealth() : -1.0F)));
		server.runCommand("kill @e[tag=dragon]");
		context.waitTicks(5);

		// 7. the kinetic blast, charged up, a crystal in front of you: it blows up
		server.runCommand("summon minecraft:end_crystal " + CX + " " + GROUND + " 5.5 {ShowBottom:0b,Tags:[\"crystal2\"]}");
		server.runCommand("tp @a " + CX + " " + GROUND + " 0.5 facing " + CX + " " + (GROUND + 1) + " 5.5");
		server.runOnServer(s -> NanoAttachments.setCharge(player(s), nanotechbody.form.KineticRules.MAX)); // (full: it reaches 8 blocks)
		context.waitTicks(5);
		context.runOnClient(client -> nanotechbody.client.NanoInput.send(new nanotechbody.net.NanoPayloads.Action(nanotechbody.net.NanoPayloads.Action.KINETIC_KEY)));
		context.waitTicks(10);
		server.runOnServer(s -> log("the kinetic blast at a crystal 5 blocks off: the crystal " + (tagged(s, "crystal2") == null ? "gone" : "still there") + " (gone)"));

		server.runCommand("kill @e[type=!player]");
		server.runCommand("effect clear @a");
	}
}
