package nanotechbody.test;

import java.util.Locale;
import nanotechbody.form.NanoForm;
import nanotechbody.mob.NaniteMobs;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;

/**
 * Nanite mobs (NANOTECH_ONLY=nanitemobs): the look (a plain one and a nanite one of each kind side by side), the name,
 * how often they come about on their own in different places, the world setting, and the Seed Nanites they drop.
 */
@SuppressWarnings("UnstableApiUsage")
final class NaniteMobParts {
	private NaniteMobParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -17600;
	private static final double CX = X + 0.5;

	private static void log(final String text) {
		System.out.println("[nanotech-test] nanitemobs: " + text);
	}

	private static Entity tagged(final MinecraftServer s, final String tag) {
		return s.overworld().getEntities((Entity) null, new AABB(CX - 48, GROUND - 8, -48, CX + 48, GROUND + 40, 60),
			e -> e.entityTags().contains(tag)).stream().findFirst().orElse(null);
	}

	private static void clearAll(final TestServerContext server) {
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

	/** A camera here, looking at that spot. */
	private static void cameraAt(final double x, final double y, final double z, final double tx, final double ty, final double tz) {
		final double dx = tx - x;
		final double dy = ty - y;
		final double dz = tz - z;
		FixedCamera.set(x, y, z, (float) Math.toDegrees(Math.atan2(-dx, dz)), (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz))));
		FixedCamera.active = true;
	}

	static void naniteMobs(final ClientGameTestContext context, final TestServerContext server) {
		server.runCommand("tp @a " + CX + " " + GROUND + " -6.5 0 0");
		context.waitTicks(40);
		server.runCommand("fill " + (X - 20) + " " + GROUND + " -12 " + (X + 20) + " " + (GROUND + 20) + " 30 minecraft:air");
		server.runCommand("fill " + (X - 20) + " " + (GROUND - 1) + " -12 " + (X + 20) + " " + (GROUND - 1) + " 30 minecraft:grass_block");
		server.runCommand("gamemode creative @a");
		server.runCommand("time set noon");
		server.runCommand("difficulty normal");
		server.runCommand("gamerule doMobLoot true");
		context.runOnClient(client -> ActionScreenshots.setHud(client, false));
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		clearAll(server);

		// 1. the look: a plain one (left) and a nanite one (right) of each kind, standing still
		final String[][] rows = {
			{"cow", "zombie", "skeleton", "creeper"},
			{"pig", "sheep", "spider", "villager"},
			{"chicken", "drowned", "slime", "enderman"},
		};
		for (int r = 0; r < rows.length; r++) {
			clearAll(server);
			for (int i = 0; i < rows[r].length; i++) {
				final String kind = rows[r][i];
				final double x = CX - 6.0 + i * 4.0;
				server.runCommand(String.format(Locale.ROOT, "summon minecraft:%s %.1f %d 4.5 {Tags:[\"plain%d\"],NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[180f,0f]%s}",
					kind, x - 0.8, GROUND, i, kind.equals("slime") ? ",Size:1" : ""));
				server.runCommand(String.format(Locale.ROOT, "summon minecraft:%s %.1f %d 4.5 {Tags:[\"nan%d\"],NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[180f,0f]%s}",
					kind, x + 0.8, GROUND, i, kind.equals("slime") ? ",Size:1" : ""));
				server.runCommand("nanoworld nanite @e[tag=nan" + i + "] on");
			}
			context.waitTicks(10);
			final int row = r;
			server.runOnServer(s -> {
				final StringBuilder names = new StringBuilder();
				for (int i = 0; i < 4; i++) {
					final Entity e = tagged(s, "nan" + i);
					names.append(e == null ? "?" : e.getName().getString()).append(i < 3 ? ", " : "");
				}
				log("row " + row + " names: " + names);
			});
			cameraAt(CX, GROUND + 2.3, -1.2, CX, GROUND + 0.9, 4.5);
			context.waitTicks(3);
			ActionScreenshots.snap(context, "nanitemobs-" + (r + 1) + "-row");
			// and close up on the nanite cow / first one
			cameraAt(CX - 5.2 + 0.0, GROUND + 1.5, 2.6, CX - 5.2, GROUND + 0.8, 4.5);
			context.waitTicks(3);
			ActionScreenshots.snap(context, "nanitemobs-" + (r + 1) + "-close");
		}
		FixedCamera.active = false;
		clearAll(server);

		// 2. how often they come about on their own (200 tries each; the usual chances are 3% / 5% / 12% / 25%)
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			log(String.format(Locale.ROOT, "on its own, surface cows: %s; surface zombies: %s; cave zombies (y -40): %s",
				rolls(level, net.minecraft.world.entity.EntityTypes.COW, new BlockPos(X, GROUND, 0)), rolls(level, net.minecraft.world.entity.EntityTypes.ZOMBIE, new BlockPos(X, GROUND, 0)),
				rolls(level, net.minecraft.world.entity.EntityTypes.ZOMBIE, new BlockPos(X, -40, 0))));
			log("a summoned or egg-made one stays plain: " + made(level, EntitySpawnReason.COMMAND) + ", " + made(level, EntitySpawnReason.SPAWN_ITEM_USE));
		});
		server.runCommand("nanoworld nanitemobs off");
		server.runOnServer(s -> log("with nanite mobs off: surface zombies: " + rolls(s.overworld(), net.minecraft.world.entity.EntityTypes.ZOMBIE, new BlockPos(X, GROUND, 0))));
		server.runCommand("nanoworld nanitemobs 400");
		server.runOnServer(s -> log("at 400%: surface zombies: " + rolls(s.overworld(), net.minecraft.world.entity.EntityTypes.ZOMBIE, new BlockPos(X, GROUND, 0))));
		server.runCommand("nanoworld nanitemobs on");

		// 3. what they drop: 40 nanite cows killed (about 35% drop 1-2 Seed Nanites); 40 plain ones (none)
		for (int pass = 0; pass < 2; pass++) {
			clearAll(server);
			final boolean nanite = pass == 0;
			server.runOnServer(s -> {
				for (int i = 0; i < 40; i++) {
					final Mob cow = net.minecraft.world.entity.EntityTypes.COW.create(s.overworld(), EntitySpawnReason.COMMAND);
					cow.setPos(CX - 8 + (i % 8) * 2, GROUND, 8 + (i / 8) * 2);
					cow.addTag("drop");
					s.overworld().addFreshEntity(cow);
					if (nanite) {
						NaniteMobs.set(cow, true);
					}
				}
			});
			context.waitTicks(5);
			server.runCommand("kill @e[tag=drop]");
			context.waitTicks(25);
			server.runOnServer(s -> {
				int seeds = 0;
				for (ItemEntity item : s.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(CX - 20, GROUND - 2, 0, CX + 20, GROUND + 6, 30))) {
					if (item.getItem().is(nanotechbody.item.NanoItems.SEED_NANITES)) {
						seeds += item.getItem().getCount();
					}
				}
				log((nanite ? "40 nanite cows" : "40 plain cows") + " dropped " + seeds + " Seed Nanites");
			});
		}
		clearAll(server);
		tricks(context, server);
		clearAll(server);
		server.runCommand("gamemode survival @a");
		server.runCommand("effect clear @a");
		server.runCommand("time set noon");
	}

	/** The Nanite Swarm: how it looks, coming at you, fire and arrows and water, sinking into a zombie, where it spawns, death messages. */
	public static void swarm(final ClientGameTestContext context, final TestServerContext server) {
		final net.minecraft.world.entity.EntityType<nanotechbody.mob.NaniteSwarm> type = nanotechbody.mob.Swarms.NANITE_SWARM;
		clearAll(server);
		server.runCommand("gamemode survival @a");
		server.runCommand("effect clear @a");
		server.runCommand("effect give @a minecraft:resistance 600 3 true");
		server.runCommand("effect give @a minecraft:regeneration 600 3 true");
		server.runCommand("time set midnight");
		server.runCommand("fill " + (X - 14) + " " + GROUND + " -12 " + (X + 14) + " " + (GROUND + 8) + " 30 minecraft:air");
		server.runCommand("fill " + (X - 14) + " " + (GROUND - 1) + " -12 " + (X + 14) + " " + (GROUND - 1) + " 30 minecraft:grass_block");
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d -8.5 0 0", CX, GROUND));
		context.waitTicks(10);

		// 1. how it looks: three swarms hanging still (one of them on fire)
		for (int i = 0; i < 3; i++) {
			server.runCommand(String.format(Locale.ROOT, "summon nanotechbody:nanite_swarm %.1f %.1f 4.5 {Tags:[\"look%d\"],NoAI:1b,PersistenceRequired:1b}", CX - 2.0 + 2.0 * i, GROUND + 0.6, i));
		}
		context.waitTicks(20);
		cameraAt(CX, GROUND + 1.4, 1.2, CX, GROUND + 1.0, 4.5);
		context.waitTicks(3);
		ActionScreenshots.snap(context, "swarm-1-close");
		server.runOnServer(s -> tagged(s, "look2").igniteForSeconds(4.0F));
		context.waitTicks(12);
		ActionScreenshots.snap(context, "swarm-2-burning");
		server.runOnServer(s -> {
			final StringBuilder out = new StringBuilder();
			for (int i = 0; i < 3; i++) {
				final Entity e = tagged(s, "look" + i);
				out.append(e instanceof LivingEntity l ? String.format(Locale.ROOT, "%.1f", l.getHealth()) : "gone").append(i < 2 ? ", " : "");
			}
			log("swarm look: health of the three (the third one burning) " + out + "; its name: " + tagged(s, "look0").getName().getString());
		});
		FixedCamera.active = false;
		clearAll(server);

		// 2. one comes at you: it gets on you and picks at you
		server.runCommand(String.format(Locale.ROOT, "summon nanotechbody:nanite_swarm %.1f %.1f 0.5 {Tags:[\"at\"],PersistenceRequired:1b}", CX, GROUND + 1.0));
		nanotechbody.mob.NaniteSwarm.bites = 0;
		final int[] on = {0, -1};
		final float[] lowest = {99.0F};
		for (int k = 0; k < 200; k++) {
			context.waitTick();
			final int tick = k;
			server.runOnServer(s -> {
				if (tagged(s, "at") instanceof nanotechbody.mob.NaniteSwarm swarm && swarm.swarming()) {
					on[0]++;
					if (on[1] < 0) {
						on[1] = tick;
					}
				}
				lowest[0] = Math.min(lowest[0], s.getPlayerList().getPlayers().getFirst().getHealth());
			});
			if (k == 90) {
				final net.minecraft.world.phys.Vec3 at = server.computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().position());
				cameraAt(at.x + 2.6, at.y + 1.8, at.z + 2.6, at.x, at.y + 0.9, at.z);
				context.waitTicks(2);
				ActionScreenshots.snap(context, "swarm-3-on-you");
				FixedCamera.active = false;
			}
		}
		server.runOnServer(s -> log("swarm at you: on you from tick " + on[1] + ", on you " + on[0] + " of 200 ticks, bites " + nanotechbody.mob.NaniteSwarm.bites
			+ ", your lowest health " + lowest[0] + " (resistance IV and regeneration on)"));
		clearAll(server);

		// 3. fire burns it twice as fast; arrows mostly go through; water and rain break it apart
		server.runCommand("gamemode creative @a");
		for (String tag : new String[] {"fire", "plain", "arrow", "wet"}) {
			server.runCommand(String.format(Locale.ROOT, "summon nanotechbody:nanite_swarm %.1f %.1f %d {Tags:[\"%s\"],NoAI:1b,PersistenceRequired:1b}",
				CX + ("fire".equals(tag) ? -4.0 : "plain".equals(tag) ? -1.5 : "arrow".equals(tag) ? 1.5 : 6.0), "wet".equals(tag) ? GROUND - 0.7 : GROUND + 0.5, 8, tag));
		}
		// (a pool sunk in the ground, so the water stays put)
		server.runCommand("fill " + (X + 5) + " " + (GROUND - 2) + " 7 " + (X + 7) + " " + (GROUND - 1) + " 9 minecraft:water");
		context.waitTicks(5);
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			((LivingEntity) tagged(s, "fire")).hurtServer(level, level.damageSources().inFire(), 2.0F);
			((LivingEntity) tagged(s, "plain")).hurtServer(level, level.damageSources().generic(), 2.0F);
			((LivingEntity) tagged(s, "arrow")).hurtServer(level, level.damageSources().thrown(null, null), 2.0F);
		});
		context.waitTicks(40);
		server.runOnServer(s -> {
			final StringBuilder out = new StringBuilder();
			for (String tag : new String[] {"fire", "plain", "arrow", "wet"}) {
				out.append(tag).append(' ').append(tagged(s, tag) instanceof LivingEntity l ? String.format(Locale.ROOT, "%.1f", l.getHealth()) : "gone").append("; ");
			}
			log("swarm health after 2 damage each (of 10): " + out + "(the wet one only sat in water for 2 s)");
		});
		server.runCommand("fill " + (X + 5) + " " + (GROUND - 2) + " 7 " + (X + 7) + " " + (GROUND - 1) + " 9 minecraft:dirt");
		server.runCommand("fill " + (X + 5) + " " + (GROUND - 1) + " 7 " + (X + 7) + " " + (GROUND - 1) + " 9 minecraft:grass_block");
		clearAll(server);

		// 4. a seeker with nothing to chase finds a plain zombie and sinks into it
		server.runCommand(String.format(Locale.ROOT, "summon minecraft:zombie %.1f %d 10.5 {Tags:[\"host\"],NoAI:1b,PersistenceRequired:1b,Health:8f}", CX + 4.0, GROUND));
		server.runCommand(String.format(Locale.ROOT, "summon nanotechbody:nanite_swarm %.1f %.1f 3.5 {Tags:[\"seek\"],PersistenceRequired:1b,Seeker:1b}", CX - 3.0, GROUND + 1.0));
		context.waitTicks(2);
		server.runOnServer(s -> ((nanotechbody.mob.NaniteSwarm) tagged(s, "seek")).setSeeker(true));
		cameraAt(CX + 0.5, GROUND + 2.4, 1.0, CX + 1.5, GROUND + 0.8, 8.0);
		int sankAt = -1;
		for (int k = 0; k < 300 && sankAt < 0; k++) {
			context.waitTick();
			final boolean gone = server.computeOnServer(s -> tagged(s, "seek") == null);
			if (k == 30) {
				ActionScreenshots.snap(context, "swarm-4-seeking");
			}
			if (gone) {
				sankAt = k;
			}
		}
		context.waitTicks(8);
		ActionScreenshots.snap(context, "swarm-5-sank-in");
		final int sank = sankAt;
		server.runOnServer(s -> {
			final Entity host = tagged(s, "host");
			log("swarm sinking in: swarm gone at tick " + sank + "; the zombie is now " + (host == null ? "gone" : host.getName().getString() + ", nanite "
				+ nanotechbody.mob.NaniteMobs.is(host) + ", health " + ((LivingEntity) host).getHealth()));
		});
		FixedCamera.active = false;
		clearAll(server);

		// 5. where it may spawn on its own: a dark pocket underground yes; in sight of the sky no; not three in one spot; not when nanite mobs are off
		server.runCommand("fill " + (X - 1) + " " + (GROUND - 2) + " 20 " + (X + 1) + " " + (GROUND - 2) + " 22 minecraft:air");
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final BlockPos pocket = new BlockPos(X, GROUND - 2, 21);
			final boolean underground = nanotechbody.mob.NaniteSwarm.canSpawn(type, level, net.minecraft.world.entity.EntitySpawnReason.NATURAL, pocket, level.getRandom());
			final boolean surface = nanotechbody.mob.NaniteSwarm.canSpawn(type, level, net.minecraft.world.entity.EntitySpawnReason.NATURAL,
				new BlockPos(X, GROUND, 24), level.getRandom());
			for (int i = 0; i < 2; i++) {
				final nanotechbody.mob.NaniteSwarm other = type.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
				other.setPos(CX + 6 + i, GROUND + 1, 16);
				other.setNoAi(true);
				level.addFreshEntity(other);
			}
			final boolean crowded = nanotechbody.mob.NaniteSwarm.canSpawn(type, level, net.minecraft.world.entity.EntitySpawnReason.NATURAL, pocket, level.getRandom());
			log("swarm spawning: dark pocket underground " + underground + " (true); on the surface " + surface + " (false); with two near " + crowded + " (false)");
		});
		clearAll(server);
		server.runCommand("nanoworld nanitemobs off");
		server.runOnServer(s -> log("swarm spawning with nanite mobs off: " + nanotechbody.mob.NaniteSwarm.canSpawn(type, s.overworld(),
			net.minecraft.world.entity.EntitySpawnReason.NATURAL, new BlockPos(X, GROUND - 2, 21), s.overworld().getRandom()) + " (false)"));
		server.runCommand("nanoworld nanitemobs on");
		server.runCommand("fill " + (X - 1) + " " + (GROUND - 2) + " 20 " + (X + 1) + " " + (GROUND - 2) + " 22 minecraft:dirt");

		// 6. it drops Seed Nanites; and the spawn egg makes one
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			int seeds = 0;
			for (int i = 0; i < 10; i++) {
				final nanotechbody.mob.NaniteSwarm swarm = type.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
				swarm.setPos(CX, GROUND + 1, 12);
				level.addFreshEntity(swarm);
				swarm.hurtServer(level, level.damageSources().playerAttack(s.getPlayerList().getPlayers().getFirst()), 100.0F);
			}
			for (net.minecraft.world.entity.item.ItemEntity item : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(CX - 4, GROUND - 1, 8, CX + 4, GROUND + 4, 16))) {
				if (item.getItem().is(nanotechbody.item.NanoItems.SEED_NANITES)) {
					seeds += item.getItem().getCount();
				}
			}
			log("10 swarms dropped " + seeds + " Seed Nanites; the egg makes a swarm: "
				+ net.minecraft.world.item.SpawnEggItem.spawnsEntity(new net.minecraft.world.item.ItemStack(nanotechbody.mob.Swarms.NANITE_SWARM_SPAWN_EGG), type));
		});
		clearAll(server);

		// 7. death messages: each kind, with no one to blame and with someone
		server.runCommand(String.format(Locale.ROOT, "summon minecraft:husk %.1f %d 12.5 {Tags:[\"dm\"],NoAI:1b,PersistenceRequired:1b,CustomName:\"Sam\"}", CX, GROUND));
		context.waitTicks(2);
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final LivingEntity sam = (LivingEntity) tagged(s, "dm");
			final net.minecraft.world.entity.player.Player you = s.getPlayerList().getPlayers().getFirst();
			for (net.minecraft.resources.ResourceKey<net.minecraft.world.damagesource.DamageType> kind : java.util.List.of(nanotechbody.NanoDamage.NANITES,
				nanotechbody.NanoDamage.SWARM_STING, nanotechbody.NanoDamage.GRAPPLE_SQUEEZE, nanotechbody.NanoDamage.KINETIC_BLAST, nanotechbody.NanoDamage.LANDING_SLAM,
				nanotechbody.NanoDamage.THROWN_BLOCKS)) {
				log("death message " + kind.identifier().getPath() + ": \"" + nanotechbody.NanoDamage.of(level, kind, null, null).getLocalizedDeathMessage(sam).getString()
					+ "\" / \"" + nanotechbody.NanoDamage.of(level, kind, you, you).getLocalizedDeathMessage(sam).getString() + "\"");
			}
			final nanotechbody.mob.NaniteSwarm swarm = type.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
			log("death message nanite_swarm: \"" + nanotechbody.NanoDamage.of(level, nanotechbody.NanoDamage.NANITE_SWARM, swarm, swarm).getLocalizedDeathMessage(sam).getString() + "\"");
		});
		clearAll(server);
		server.runCommand("gamemode survival @a");
		server.runCommand("effect clear @a");
		server.runCommand("time set noon");
	}

	/**
	 * Fair play (NANOTECH_ONLY=nanitefair): what you can do about each trick, and nothing unfair. A zombie never comes up
	 * inside a closed room it couldn't walk into (it does through a doorway), and not inside blocks put over its hole; a
	 * spider lets go when it's hit or meets a shield; a slime's things show inside it, and come back out on Peaceful; a
	 * splash water bottle breaks a swarm apart, and a swarm on you is easy to hit; fewer swarms in the deep dark; a nanite
	 * villager's trades, level by level; Peaceful sweeps swarms away but not nanite animals.
	 */
	static void fair(final ClientGameTestContext context, final TestServerContext server) {
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d -20.5 0 0", CX, GROUND));
		context.waitTicks(40); // (the ground here loads)
		clearAll(server);
		server.runCommand("gamemode survival @a");
		server.runCommand("effect clear @a");
		server.runCommand("effect give @a minecraft:resistance 900 4 true");
		server.runCommand("effect give @a minecraft:regeneration 900 4 true");
		server.runCommand("time set midnight");
		server.runCommand("difficulty normal");
		server.runCommand("fill " + (X - 14) + " " + GROUND + " -30 " + (X + 14) + " " + (GROUND + 8) + " 30 minecraft:air");
		server.runCommand("fill " + (X - 14) + " " + (GROUND - 1) + " -30 " + (X + 14) + " " + (GROUND - 1) + " 30 minecraft:grass_block");

		// 1. a closed glass room round you: a hurt nanite zombie outside it digs in, and comes up outside (where it went down)
		server.runCommand("fill " + (X - 6) + " " + GROUND + " -27 " + (X + 6) + " " + (GROUND + 3) + " -15 minecraft:glass hollow");
		server.runCommand("fill " + (X - 5) + " " + GROUND + " -26 " + (X + 5) + " " + GROUND + " -16 minecraft:air");
		final String sealed = digRun(context, server, "sealed", false);
		log("zombie outside a closed room: " + sealed);
		// (and with its hole covered by a block while it was down: it comes up beside it, on the ground)
		final String covered = digRun(context, server, "covered", true);
		log("zombie outside a closed room, its hole covered while it was down: " + covered);
		// the same with a doorway in the wall: it can walk in, so it may come up inside, near you
		server.runCommand("fill " + (X - 1) + " " + GROUND + " -15 " + X + " " + (GROUND + 1) + " -15 minecraft:air");
		final String door = digRun(context, server, "door", false);
		log("zombie outside a room with a doorway: " + door);
		server.runCommand("fill " + (X - 6) + " " + GROUND + " -27 " + (X + 6) + " " + (GROUND + 3) + " -15 minecraft:air");
		clearAll(server);

		// 2. a spider's strand: hit the spider and it lets go; hold a shield up to it and the strand breaks on it
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d -6.5 0 0", CX, GROUND));
		context.waitTicks(5);
		final int brokenBefore = nanotechbody.mob.NaniteMobTricks.strandsBroken;
		final String hit = strandRun(context, server, "hit");
		server.runCommand("item replace entity @a weapon.offhand with minecraft:shield");
		context.waitTicks(3);
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(12);
		final boolean blocking = server.computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().isBlocking());
		final String shield = strandRun(context, server, "shield");
		context.getInput().releaseKey(options -> options.keyUse);
		server.runCommand("item replace entity @a weapon.offhand with minecraft:air");
		log("nanite spider, hit while it pulls: " + hit);
		log("nanite spider, shield up (blocking " + blocking + "): " + shield + "; strands broken " + (nanotechbody.mob.NaniteMobTricks.strandsBroken - brokenBefore) + " (2)");
		clearAll(server);

		// 3. a nanite slime's things show inside it (a big one and a small one)
		server.runCommand(String.format(Locale.ROOT, "summon minecraft:slime %.1f %d 4.5 {Tags:[\"big\"],Size:3,NoAI:1b,PersistenceRequired:1b,Rotation:[200f,0f]}", CX - 1.2, GROUND));
		server.runCommand(String.format(Locale.ROOT, "summon minecraft:slime %.1f %d 2.5 {Tags:[\"small\"],Size:1,NoAI:1b,PersistenceRequired:1b,Rotation:[160f,0f]}", CX + 1.6, GROUND));
		server.runCommand("nanoworld nanite @e[tag=big] on");
		server.runCommand("nanoworld nanite @e[tag=small] on");
		context.waitTicks(2);
		server.runOnServer(s -> {
			final java.util.List<net.minecraft.world.item.ItemStack> big = new java.util.ArrayList<>();
			for (net.minecraft.world.item.Item item : java.util.List.of(net.minecraft.world.item.Items.DIAMOND, net.minecraft.world.item.Items.IRON_SWORD,
				net.minecraft.world.item.Items.APPLE, net.minecraft.world.item.Items.OAK_LOG, net.minecraft.world.item.Items.GOLDEN_CARROT,
				net.minecraft.world.item.Items.ENDER_PEARL, net.minecraft.world.item.Items.COMPASS, net.minecraft.world.item.Items.TORCH)) {
				big.add(new net.minecraft.world.item.ItemStack(item, item == net.minecraft.world.item.Items.DIAMOND ? 3 : 1));
			}
			tagged(s, "big").setAttached(nanotechbody.mob.NaniteMobTricks.SWALLOWED, java.util.List.copyOf(big));
			tagged(s, "small").setAttached(nanotechbody.mob.NaniteMobTricks.SWALLOWED, java.util.List.of(
				new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.EMERALD), new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BREAD)));
		});
		context.waitTicks(5);
		final int bigId = server.computeOnServer(s -> tagged(s, "big").getId());
		context.runOnClient(client -> {
			final Entity seen = client.level.getEntity(bigId);
			final java.util.List<net.minecraft.world.item.ItemStack> held = seen != null ? seen.getAttached(nanotechbody.mob.NaniteMobTricks.SWALLOWED) : null;
			log("nanite slime: your game knows what's in it: " + (held == null ? "nothing" : held.size() + " things"));
			if (seen != null && held != null) {
				final java.util.List<net.minecraft.client.renderer.item.ItemStackRenderState> drawn = nanotechbody.client.look.SwallowedLook.drawn(seen, held);
				final StringBuilder boxes = new StringBuilder();
				for (int i = 0; i < drawn.size(); i++) {
					final AABB box = drawn.get(i).getModelBoundingBox();
					boxes.append(held.get(i).getItem().getDescriptionId().replaceAll(".*\\.", "")).append(String.format(Locale.ROOT, " %.2fx%.2fx%.2f; ",
						box.getXsize(), box.getYsize(), box.getZsize()));
				}
				log("drawn sizes (as lying on the ground): " + boxes);
			}
		});
		server.runCommand("time set noon");
		cameraAt(CX - 0.4, GROUND + 1.7, 1.2, CX - 1.0, GROUND + 0.9, 4.5);
		context.waitTicks(3);
		ActionScreenshots.snap(context, "nanitefair-1-slime-things-inside");
		cameraAt(CX + 3.4, GROUND + 1.2, 1.6, CX - 0.5, GROUND + 0.8, 3.8);
		context.waitTicks(40);
		ActionScreenshots.snap(context, "nanitefair-2-slime-from-the-side");
		cameraAt(CX + 1.6, GROUND + 1.3, 0.6, CX + 1.6, GROUND + 0.5, 2.5);
		context.waitTicks(3);
		ActionScreenshots.snap(context, "nanitefair-2b-small-slime");
		FixedCamera.active = false;
		server.runCommand("time set midnight");

		// 4. Peaceful sweeps monsters away: a slime's things come back out (and a swarm goes; a nanite cow stays)
		server.runCommand(String.format(Locale.ROOT, "summon nanotechbody:nanite_swarm %.1f %.1f 10.5 {Tags:[\"pz\"],NoAI:1b}", CX, GROUND + 1.0));
		server.runCommand(String.format(Locale.ROOT, "summon minecraft:cow %.1f %d 12.5 {Tags:[\"pc\"],NoAI:1b,PersistenceRequired:1b}", CX + 3.0, GROUND));
		server.runCommand("nanoworld nanite @e[tag=pc] on");
		context.waitTicks(3);
		server.runCommand("difficulty peaceful");
		context.waitTicks(10);
		server.runOnServer(s -> {
			final StringBuilder out = new StringBuilder();
			int things = 0;
			for (ItemEntity item : s.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(CX - 8, GROUND - 1, -2, CX + 8, GROUND + 6, 10))) {
				out.append(item.getItem().getCount()).append(' ').append(item.getItem().getItem().getDescriptionId().replace("item.minecraft.", "").replace("block.minecraft.", "")).append("; ");
				things += item.getItem().getCount();
			}
			log("on Peaceful: the slimes are " + (tagged(s, "big") == null && tagged(s, "small") == null ? "gone" : "still here") + "; lying where they were: "
				+ things + " things (12): " + out + "the swarm is " + (tagged(s, "pz") == null ? "gone" : "still here") + "; the nanite cow is "
				+ (tagged(s, "pc") != null && NaniteMobs.is(tagged(s, "pc")) ? "still here" : "gone"));
		});
		server.runCommand("difficulty normal");
		clearAll(server);

		// 5. a splash water bottle breaks a swarm apart (a splash of a plain, do-nothing potion doesn't)
		server.runCommand("gamemode creative @a");
		server.runCommand(String.format(Locale.ROOT, "summon nanotechbody:nanite_swarm %.1f %.1f 8.5 {Tags:[\"sw\"],NoAI:1b,PersistenceRequired:1b}", CX - 3.0, GROUND + 0.6));
		server.runCommand(String.format(Locale.ROOT, "summon nanotechbody:nanite_swarm %.1f %.1f 8.5 {Tags:[\"sm\"],NoAI:1b,PersistenceRequired:1b}", CX + 3.0, GROUND + 0.6));
		context.waitTicks(3);
		server.runCommand(String.format(Locale.ROOT, "summon minecraft:splash_potion %.1f %.1f 8.5 {Item:{id:\"minecraft:splash_potion\",count:1,components:{\"minecraft:potion_contents\":{potion:\"minecraft:water\"}}},Motion:[0.0,-0.6,0.0]}", CX - 3.0, GROUND + 3.0));
		server.runCommand(String.format(Locale.ROOT, "summon minecraft:splash_potion %.1f %.1f 8.5 {Item:{id:\"minecraft:splash_potion\",count:1,components:{\"minecraft:potion_contents\":{potion:\"minecraft:mundane\"}}},Motion:[0.0,-0.6,0.0]}", CX + 3.0, GROUND + 3.0));
		context.waitTicks(20);
		server.runOnServer(s -> log("swarm splashed with water: health " + health(tagged(s, "sw")) + " (4 of 10); splashed with a plain potion: " + health(tagged(s, "sm")) + " (10)"));
		clearAll(server);
		server.runCommand("gamemode survival @a");

		// 6. a swarm on you: you hit it wherever you swing (looking a little up, away from its middle)
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d -6.5 0 -25", CX, GROUND));
		server.runCommand(String.format(Locale.ROOT, "summon nanotechbody:nanite_swarm %.1f %.1f -3.5 {Tags:[\"on\"],PersistenceRequired:1b}", CX, GROUND + 1.0));
		boolean swarming = false;
		for (int k = 0; k < 120 && !swarming; k++) {
			context.waitTick();
			swarming = server.computeOnServer(s -> tagged(s, "on") instanceof nanotechbody.mob.NaniteSwarm swarm && swarm.swarming());
		}
		// held right where it heads for on you (no AI: it stops moving and biting), so the check doesn't hang on where it
		// happened to be that tick; still swarming, since you're still its target and near
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d -6.5 0 -25", CX, GROUND)); // (back where you were, in case a bite pushed you)
		server.runOnServer(s -> {
			if (tagged(s, "on") instanceof nanotechbody.mob.NaniteSwarm swarm) {
				final net.minecraft.world.entity.player.Player you = s.getPlayerList().getPlayers().getFirst();
				you.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
				swarm.setNoAi(true);
				swarm.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
				swarm.teleportTo(you.getX(), you.getY() + you.getBbHeight() * 0.35, you.getZ());
			}
		});
		context.waitTicks(6);
		final int onId = server.computeOnServer(s -> tagged(s, "on") != null ? tagged(s, "on").getId() : -1);
		final boolean onYou = swarming && server.computeOnServer(s -> tagged(s, "on") instanceof nanotechbody.mob.NaniteSwarm swarm && swarm.swarming());
		context.runOnClient(client -> {
			final Entity swarm = client.level.getEntity(onId);
			final boolean hits = client.hitResult instanceof net.minecraft.world.phys.EntityHitResult entityHit && entityHit.getEntity().getId() == onId;
			log("swarm on you (" + onYou + "): looking 25 degrees up, your swing would hit it: " + hits + " (true); its hit area all round "
				+ (swarm != null ? String.format(Locale.ROOT, "%.1f", swarm.getPickRadius()) : "?") + " blocks wider; it's "
				+ (swarm != null ? String.format(Locale.ROOT, "%.2f", swarm.distanceTo(client.player)) : "?") + " blocks from you");
		});
		clearAll(server);

		// 7. fewer swarms in the deep dark: none where there's one within 48 blocks (a dark pocket underground, made deep dark)
		server.runCommand("fill " + (X - 1) + " " + (GROUND - 2) + " 20 " + (X + 1) + " " + (GROUND - 2) + " 22 minecraft:air");
		final String biomeBefore = server.computeOnServer(s -> s.overworld().getBiome(new BlockPos(X, GROUND - 2, 21)).unwrapKey().map(k -> k.identifier().toString()).orElse("minecraft:plains"));
		server.runCommand("fillbiome " + (X - 2) + " " + (GROUND - 4) + " 19 " + (X + 2) + " " + GROUND + " 23 minecraft:deep_dark");
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final net.minecraft.world.entity.EntityType<nanotechbody.mob.NaniteSwarm> type = nanotechbody.mob.Swarms.NANITE_SWARM;
			final BlockPos pocket = new BlockPos(X, GROUND - 2, 21);
			final boolean alone = nanotechbody.mob.NaniteSwarm.canSpawn(type, level, EntitySpawnReason.NATURAL, pocket, level.getRandom());
			final nanotechbody.mob.NaniteSwarm other = type.create(level, EntitySpawnReason.COMMAND);
			other.setNoAi(true);
			other.setPos(CX, GROUND - 2 + 40, 21.5);
			level.addFreshEntity(other);
			final boolean near = nanotechbody.mob.NaniteSwarm.canSpawn(type, level, EntitySpawnReason.NATURAL, pocket, level.getRandom());
			other.setPos(CX, GROUND - 2 + 56, 21.5);
			final boolean far = nanotechbody.mob.NaniteSwarm.canSpawn(type, level, EntitySpawnReason.NATURAL, pocket, level.getRandom());
			other.discard();
			log("swarm spawning in the deep dark (" + level.getBiome(pocket).unwrapKey().map(k -> k.identifier().getPath()).orElse("?") + "): alone " + alone
				+ " (true); one 40 blocks off " + near + " (false); one 56 blocks off " + far + " (true)");
		});
		server.runCommand("fillbiome " + (X - 2) + " " + (GROUND - 4) + " 19 " + (X + 2) + " " + GROUND + " 23 " + biomeBefore);
		server.runCommand("fill " + (X - 1) + " " + (GROUND - 2) + " 20 " + (X + 1) + " " + (GROUND - 2) + " 22 minecraft:dirt");

		// 8. a nanite villager: one nanite trade at each level, novice to master
		server.runCommand(String.format(Locale.ROOT, "summon minecraft:villager %.1f %d 8.5 {Tags:[\"vi\"],NoAI:1b,PersistenceRequired:1b,VillagerData:{profession:\"minecraft:librarian\",level:1,type:\"minecraft:plains\"}}", CX, GROUND));
		server.runCommand("nanoworld nanite @e[tag=vi] on");
		context.waitTicks(2);
		server.runOnServer(s -> {
			final net.minecraft.world.entity.npc.villager.Villager villager = (net.minecraft.world.entity.npc.villager.Villager) tagged(s, "vi");
			final StringBuilder out = new StringBuilder();
			try {
				final java.lang.reflect.Method career = net.minecraft.world.entity.npc.villager.Villager.class.getDeclaredMethod("increaseMerchantCareer", ServerLevel.class);
				career.setAccessible(true);
				for (int level = 1; level <= 5; level++) {
					if (level > 1) {
						career.invoke(villager, s.overworld());
					}
					int nanite = 0;
					String last = "";
					for (net.minecraft.world.item.trading.MerchantOffer offer : villager.getOffers()) {
						if (offer.getResult().getItem().getDescriptionId().contains("nanotechbody")) {
							nanite++;
							last = offer.getResult().getCount() + " " + offer.getResult().getHoverName().getString() + " for " + offer.getBaseCostA().getCount();
						}
					}
					out.append("level ").append(villager.getVillagerData().level()).append(": ").append(nanite).append(" (newest ").append(last).append("); ");
				}
			} catch (ReflectiveOperationException e) {
				out.append("could not level it up: ").append(e);
			}
			log("nanite villager (" + villager.getName().getString() + "): nanite trades " + out);
		});
		clearAll(server);
		server.runCommand("effect clear @a");
		server.runCommand("time set noon");
	}

	private static String health(final Entity entity) {
		return entity instanceof LivingEntity living ? String.format(Locale.ROOT, "%.1f", living.getHealth()) : "gone";
	}

	/**
	 * One hurt nanite zombie south of the room (at z -9.5), after you: where it goes down and comes up, and whether
	 * that's inside the room. With {@code cover}, a block is put over its hole while it's down.
	 */
	private static String digRun(final ClientGameTestContext context, final TestServerContext server, final String tag, final boolean cover) {
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d -20.5 0 0", CX, GROUND));
		context.waitTicks(5);
		server.runCommand(String.format(Locale.ROOT, "summon minecraft:zombie %.1f %d -9.5 {Tags:[\"%s\"],PersistenceRequired:1b}", CX, GROUND, tag));
		server.runCommand("nanoworld nanite @e[tag=" + tag + "] on");
		context.waitTicks(5);
		final String check = server.computeOnServer(s -> {
			final net.minecraft.world.entity.monster.zombie.Zombie z = (net.minecraft.world.entity.monster.zombie.Zombie) tagged(s, tag);
			final boolean in = nanotechbody.mob.NaniteMobTricks.couldComeUp(z, z.blockPosition(), new BlockPos(X, GROUND, -18));
			final boolean out = nanotechbody.mob.NaniteMobTricks.couldComeUp(z, z.blockPosition(), new BlockPos(X + 3, GROUND, -11));
			z.setHealth(6.0F);
			z.setTarget(s.getPlayerList().getPlayers().getFirst());
			return "could walk to a spot inside " + in + ", to a spot outside " + out;
		});
		final double[] down = {Double.NaN, Double.NaN};
		final double[] up = {Double.NaN, Double.NaN, Double.NaN};
		int last = -1;
		boolean covered = false;
		for (int k = 0; k < 400; k++) {
			context.waitTick();
			final int phase = server.computeOnServer(s -> tagged(s, tag) instanceof net.minecraft.world.entity.monster.zombie.Zombie z ? nanotechbody.mob.NaniteMobTricks.digging(z) : -1);
			if (phase == 1 && last != 1) {
				final net.minecraft.world.phys.Vec3 at = server.computeOnServer(s -> tagged(s, tag).position());
				down[0] = at.x;
				down[1] = at.z;
			}
			if (phase == 2 && cover && !covered) {
				covered = true;
				server.runCommand(String.format(Locale.ROOT, "setblock %d %d %d minecraft:cobblestone", (int) Math.floor(down[0]), GROUND, (int) Math.floor(down[1])));
			}
			if (phase == 3 && last != 3) {
				final net.minecraft.world.phys.Vec3 at = server.computeOnServer(s -> tagged(s, tag).position());
				up[0] = at.x;
				up[2] = at.z;
				if ("door".equals(tag)) {
					cameraAt(at.x + 2.6, GROUND + 1.4, at.z + 2.0, at.x, GROUND + 0.5, at.z);
				}
			}
			if (phase == 0 && last == 3) {
				up[1] = server.computeOnServer(s -> tagged(s, tag).getY() - GROUND);
				if ("door".equals(tag)) {
					ActionScreenshots.snap(context, "nanitefair-3-zombie-up-through-the-door");
					FixedCamera.active = false;
				}
				break;
			}
			last = phase;
		}
		if (cover) {
			server.runCommand(String.format(Locale.ROOT, "setblock %d %d %d minecraft:air", (int) Math.floor(down[0]), GROUND, (int) Math.floor(down[1])));
		}
		final boolean inside = up[0] > X - 6 && up[0] < X + 7 && up[2] > -27 && up[2] < -14;
		final double moved = Math.sqrt((up[0] - down[0]) * (up[0] - down[0]) + (up[2] - down[1]) * (up[2] - down[1]));
		final String you = server.computeOnServer(s -> tagged(s, tag) != null ? String.format(Locale.ROOT, "%.1f", tagged(s, tag).distanceTo(s.getPlayerList().getPlayers().getFirst())) : "?");
		server.runCommand("kill @e[tag=" + tag + "]");
		return check + "; came up inside the room " + inside + ", " + String.format(Locale.ROOT, "%.1f", moved) + " from where it went down, standing at height "
			+ String.format(Locale.ROOT, "%.2f", up[1]) + ", " + you + " from you";
	}

	/** A nanite spider 11 blocks off shoots its strand at you; hit it while it pulls (or have your shield up already). */
	private static String strandRun(final ClientGameTestContext context, final TestServerContext server, final String how) {
		server.runCommand(String.format(Locale.ROOT, "summon minecraft:spider %.1f %d 4.5 {Tags:[\"st\"],PersistenceRequired:1b,Rotation:[180f,0f]}", CX, GROUND));
		server.runCommand("nanoworld nanite @e[tag=st] on");
		context.waitTicks(2);
		final double from = server.computeOnServer(s -> {
			final net.minecraft.world.entity.Mob spider = (net.minecraft.world.entity.Mob) tagged(s, "st");
			nanotechbody.mob.NaniteMobTricks.strandSoon(spider);
			spider.setTarget(s.getPlayerList().getPlayers().getFirst());
			return s.getPlayerList().getPlayers().getFirst().getZ();
		});
		int shotAt = -1;
		int letGoAt = -1;
		for (int k = 0; k < 80; k++) {
			context.waitTick();
			final boolean out = server.computeOnServer(s -> tagged(s, "st") instanceof net.minecraft.world.entity.Mob spider && nanotechbody.mob.NaniteMobTricks.stranding(spider));
			if (out && shotAt < 0) {
				shotAt = k;
			}
			if (shotAt >= 0 && !out && letGoAt < 0) {
				letGoAt = k;
				break;
			}
			if ("hit".equals(how) && shotAt >= 0 && k == shotAt + nanotechbody.mob.NaniteMobTricks.STRAND_SHOOT + 6) {
				server.runOnServer(s -> {
					final net.minecraft.world.entity.player.Player you = s.getPlayerList().getPlayers().getFirst();
					((LivingEntity) tagged(s, "st")).hurtServer(s.overworld(), s.overworld().damageSources().playerAttack(you), 1.0F);
				});
			}
		}
		final int shot = shotAt;
		final int letGo = letGoAt;
		final String pulled = server.computeOnServer(s -> String.format(Locale.ROOT, "%.2f", s.getPlayerList().getPlayers().getFirst().getZ() - from));
		server.runCommand("kill @e[tag=st]");
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d -6.5 0 0", CX, GROUND));
		context.waitTicks(3);
		return "strand out at tick " + shot + ", let go " + (letGo - shot) + " ticks later (a full pull is " + (nanotechbody.mob.NaniteMobTricks.STRAND_SHOOT
			+ nanotechbody.mob.NaniteMobTricks.STRAND_PULL) + "), you were pulled " + pulled + " blocks";
	}

	private static String zombie(final MinecraftServer s, final String tag) {
		final Entity e = tagged(s, tag);
		if (!(e instanceof net.minecraft.world.entity.monster.zombie.Zombie z)) {
			return tag + " gone";
		}
		final net.minecraft.world.entity.player.Player p = s.getPlayerList().getPlayers().getFirst();
		return String.format(Locale.ROOT, "phase %d, health %.1f, y %.2f, invisible %s, %.1f from you", nanotechbody.mob.NaniteMobTricks.digging(z),
			z.getHealth(), z.getY() - GROUND, z.isInvisible(), Math.sqrt(z.distanceToSqr(p)));
	}

	/** The kinds' own tricks: zombies digging in and out, skeletons' nanite arrows, a creeper's goo. */
	private static void tricks(final ClientGameTestContext context, final TestServerContext server) {
		server.runCommand("gamemode survival @a");
		server.runCommand("effect give @a minecraft:resistance 600 4 true");
		server.runCommand("effect give @a minecraft:regeneration 600 4 true");
		server.runCommand("time set midnight");
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d -6.5 0 0", CX, GROUND));
		context.waitTicks(10);

		// 1. a nanite zombie, badly hurt: it sinks into the ground (3 s), heals out of sight, and climbs out near you
		server.runCommand(String.format(Locale.ROOT, "summon minecraft:zombie %.1f %d 2.5 {Tags:[\"dz\"],PersistenceRequired:1b}", CX, GROUND));
		server.runCommand("nanoworld nanite @e[tag=dz] on");
		context.waitTicks(5);
		server.runOnServer(s -> {
			final net.minecraft.world.entity.monster.zombie.Zombie z = (net.minecraft.world.entity.monster.zombie.Zombie) tagged(s, "dz");
			z.setHealth(6.0F);
			z.setTarget(s.getPlayerList().getPlayers().getFirst());
		});
		cameraAt(CX + 3.2, GROUND + 1.4, 0.0, CX, GROUND + 0.6, 2.5);
		int last = -1;
		for (int k = 0; k < 260; k++) {
			context.waitTick();
			final int phase = server.computeOnServer(s -> tagged(s, "dz") instanceof net.minecraft.world.entity.monster.zombie.Zombie z ? nanotechbody.mob.NaniteMobTricks.digging(z) : -1);
			if (phase != last) {
				final int at = k;
				server.runOnServer(s -> log("zombie at tick " + at + ": " + zombie(s, "dz")));
				last = phase;
			}
			if (k == 30) {
				ActionScreenshots.snap(context, "nanitemobs-4-zombie-sinking");
			}
			if (phase == 3) {
				// (looking at where it comes up)
				final net.minecraft.world.phys.Vec3 at = server.computeOnServer(s -> tagged(s, "dz").position());
				cameraAt(at.x + 2.8, GROUND + 1.3, at.z - 2.2, at.x, GROUND + 0.5, at.z);
			}
			if (phase == 0 && last == 0 && k > 100) {
				break;
			}
		}
		ActionScreenshots.snap(context, "nanitemobs-5-zombie-out");
		server.runOnServer(s -> log("zombie after: " + zombie(s, "dz")));
		FixedCamera.active = false;
		clearAll(server);

		// 1b. in the sun: it sets on fire, digs in to hide, and stays down until it's dark
		server.runCommand("time set noon");
		server.runCommand(String.format(Locale.ROOT, "summon minecraft:zombie %.1f %d 6.5 {Tags:[\"dz\"],PersistenceRequired:1b}", CX + 4.0, GROUND));
		server.runCommand("nanoworld nanite @e[tag=dz] on");
		context.waitTicks(100);
		server.runOnServer(s -> log("zombie in the sun, 5 s: " + zombie(s, "dz")));
		context.waitTicks(100);
		server.runOnServer(s -> log("zombie in the sun, 10 s (still down?): " + zombie(s, "dz")));
		server.runCommand("time set midnight");
		context.waitTicks(80);
		server.runOnServer(s -> log("zombie, 4 s after nightfall (out?): " + zombie(s, "dz")));
		clearAll(server);

		// 2. a nanite skeleton shoots Nanite Arrows: you get a coat of nanites (a plain one beside it shoots plain arrows)
		server.runCommand(String.format(Locale.ROOT, "summon minecraft:skeleton %.1f %d 6.5 {Tags:[\"sk\"],PersistenceRequired:1b}", CX - 2.0, GROUND));
		server.runCommand("nanoworld nanite @e[tag=sk] on");
		// (summoned with tags, it comes without its bow)
		server.runCommand("item replace entity @e[tag=sk] weapon.mainhand with minecraft:bow");
		context.waitTicks(2);
		server.runOnServer(s -> {
			final net.minecraft.world.entity.Mob sk = (net.minecraft.world.entity.Mob) tagged(s, "sk");
			sk.setTarget(s.getPlayerList().getPlayers().getFirst());
			log("skeleton holds " + sk.getMainHandItem().getItem().getDescriptionId() + ", target " + sk.getTarget());
		});
		final int[] seen = {0, 0};
		final int[] coatedFor = {0};
		for (int k = 0; k < 160; k++) {
			context.waitTick();
			server.runOnServer(s -> {
				for (net.minecraft.world.entity.projectile.arrow.AbstractArrow arrow : s.overworld().getEntitiesOfClass(net.minecraft.world.entity.projectile.arrow.AbstractArrow.class,
					new AABB(CX - 30, GROUND - 4, -30, CX + 30, GROUND + 20, 30))) {
					if (arrow.tickCount == 1) {
						seen[arrow instanceof nanotechbody.gadget.NaniteArrow ? 0 : 1]++;
					}
				}
				if (nanotechbody.gadget.NaniteEating.coatAge(s.getPlayerList().getPlayers().getFirst()) >= 0) {
					coatedFor[0]++;
				}
			});
		}
		server.runOnServer(s -> log("nanite skeleton, 8 s: shot " + seen[0] + " nanite arrows and " + seen[1] + " plain ones; you had nanites on you for "
			+ coatedFor[0] + " ticks"));
		clearAll(server);

		// 3. a nanite creeper goes off: a smaller blast, and goo drifting down for a couple of seconds, eating what it lands on
		server.runCommand("fill " + (X - 6) + " " + (GROUND - 1) + " 8 " + (X + 6) + " " + (GROUND - 1) + " 20 minecraft:stone");
		server.runCommand(String.format(Locale.ROOT, "summon minecraft:creeper %.1f %d 14.5 {Tags:[\"cr\"],NoAI:1b,PersistenceRequired:1b}", CX, GROUND));
		server.runCommand(String.format(Locale.ROOT, "summon minecraft:husk %.1f %d 17.5 {Tags:[\"hk\"],NoAI:1b,PersistenceRequired:1b}", CX + 2.5, GROUND));
		server.runCommand("nanoworld nanite @e[tag=cr] on");
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d 2.5 0 0", CX, GROUND));
		context.waitTicks(5);
		server.runOnServer(s -> ((net.minecraft.world.entity.monster.Creeper) tagged(s, "cr")).ignite());
		cameraAt(CX - 6.0, GROUND + 3.0, 9.0, CX, GROUND + 1.0, 14.5);
		final int[] most = {0, 0, 0};
		final float[] lowest = {99.0F};
		for (int k = 0; k < 240; k++) {
			context.waitTick();
			server.runOnServer(s -> {
				most[0] = Math.max(most[0], s.overworld().getEntities(nanotechbody.gadget.Gadgets.NANITE_GOO_ENTITY,
					new AABB(CX - 30, GROUND - 4, -10, CX + 30, GROUND + 30, 40), e -> true).size());
				most[1] = Math.max(most[1], nanotechbody.gadget.NaniteEating.eating());
				if (tagged(s, "hk") instanceof LivingEntity l) {
					lowest[0] = Math.min(lowest[0], l.getHealth());
					if (nanotechbody.gadget.NaniteEating.coatAge(l) >= 0) {
						most[2]++;
					}
				}
			});
			if (k == 42) {
				ActionScreenshots.snap(context, "nanitemobs-6-creeper-goo");
			}
			if (k == 110) {
				ActionScreenshots.snap(context, "nanitemobs-7-goo-eating");
			}
		}
		server.runOnServer(s -> {
			int holes = 0;
			for (int x = X - 14; x <= X + 14; x++) {
				for (int z = 0; z <= 30; z++) {
					if (s.overworld().getBlockState(new BlockPos(x, GROUND - 1, z)).isAir() || !s.overworld().getFluidState(new BlockPos(x, GROUND - 1, z)).isEmpty()) {
						holes++;
					}
				}
			}
			log("nanite creeper: most goo in the air at once " + most[0] + "; most blocks being eaten at once " + most[1] + "; holes eaten in the floor "
				+ holes + "; husk lowest health " + lowest[0] + ", had nanites on it " + most[2] + " ticks");
		});
		FixedCamera.active = false;
		server.runCommand("fill " + (X - 14) + " " + (GROUND - 1) + " 0 " + (X + 14) + " " + (GROUND - 1) + " 30 minecraft:grass_block");
		clearAll(server);

		// 4. a nanite spider shoots a strand and reels you in
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d -6.5 0 0", CX, GROUND));
		server.runCommand(String.format(Locale.ROOT, "summon minecraft:spider %.1f %d 4.5 {Tags:[\"sp\"],PersistenceRequired:1b,Rotation:[180f,0f]}", CX, GROUND));
		server.runCommand("nanoworld nanite @e[tag=sp] on");
		context.waitTicks(2);
		server.runOnServer(s -> ((net.minecraft.world.entity.Mob) tagged(s, "sp")).setTarget(s.getPlayerList().getPlayers().getFirst()));
		cameraAt(CX + 5.0, GROUND + 2.2, -1.5, CX, GROUND + 0.8, -1.0);
		final double[] start = {0, 0};
		final int[] strandAt = {-1};
		for (int k = 0; k < 120 && strandAt[0] < 0; k++) {
			context.waitTick();
			final int tick = k;
			server.runOnServer(s -> {
				if (nanotechbody.mob.NaniteMobTricks.stranding((net.minecraft.world.entity.Mob) tagged(s, "sp"))) {
					strandAt[0] = tick;
					start[0] = s.getPlayerList().getPlayers().getFirst().getZ();
				}
			});
		}
		context.waitTicks(10);
		ActionScreenshots.snap(context, "nanitemobs-8-spider-strand");
		context.waitTicks(10);
		server.runOnServer(s -> log("nanite spider: strand out at tick " + strandAt[0] + "; you were pulled from z " + String.format(Locale.ROOT, "%.2f", start[0])
			+ " to " + String.format(Locale.ROOT, "%.2f", s.getPlayerList().getPlayers().getFirst().getZ()) + " (the spider is at z 4.5)"));
		FixedCamera.active = false;
		clearAll(server);

		// 5. a nanite slime swallows what's lying about, and gives it back when it dies
		server.runCommand(String.format(Locale.ROOT, "summon minecraft:slime %.1f %d 6.5 {Tags:[\"sl\"],Size:2,NoAI:1b,PersistenceRequired:1b}", CX, GROUND));
		server.runCommand("nanoworld nanite @e[tag=sl] on");
		server.runCommand(String.format(Locale.ROOT, "summon minecraft:item %.1f %d 6.5 {Item:{id:\"minecraft:diamond\",count:3},PickupDelay:0}", CX, GROUND));
		server.runCommand(String.format(Locale.ROOT, "summon minecraft:item %.1f %d 6.5 {Item:{id:\"minecraft:apple\",count:1},PickupDelay:0}", CX + 0.3, GROUND));
		context.waitTicks(20);
		server.runOnServer(s -> {
			final Entity slime = tagged(s, "sl");
			log("nanite slime: swallowed " + slime.getAttached(nanotechbody.mob.NaniteMobTricks.SWALLOWED) + "; items left lying "
				+ s.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(CX - 4, GROUND - 1, 2, CX + 4, GROUND + 4, 10)).size());
		});
		server.runCommand("kill @e[tag=sl]");
		context.waitTicks(50); // (and its little ones have split off by now)
		server.runOnServer(s -> {
			final StringBuilder out = new StringBuilder();
			for (ItemEntity item : s.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(CX - 6, GROUND - 1, 0, CX + 6, GROUND + 6, 14))) {
				out.append(item.getItem().getCount()).append(' ').append(item.getItem().getItem().getDescriptionId()).append("; ");
			}
			log("nanite slime died, out came: " + out);
		});
		clearAll(server);

		// 6. trades: a nanite wandering trader sells nanite things
		server.runCommand(String.format(Locale.ROOT, "summon minecraft:wandering_trader %.1f %d 6.5 {Tags:[\"tr\"],NoAI:1b,PersistenceRequired:1b}", CX, GROUND));
		server.runCommand("nanoworld nanite @e[tag=tr] on");
		context.waitTicks(2);
		server.runOnServer(s -> {
			final net.minecraft.world.entity.npc.villager.AbstractVillager trader = (net.minecraft.world.entity.npc.villager.AbstractVillager) tagged(s, "tr");
			final StringBuilder out = new StringBuilder();
			for (net.minecraft.world.item.trading.MerchantOffer offer : trader.getOffers()) {
				final String item = offer.getResult().getItem().getDescriptionId();
				if (item.contains("nanotechbody")) {
					out.append(offer.getResult().getCount()).append(' ').append(item).append(" for ").append(offer.getBaseCostA().getCount()).append(" emeralds; ");
				}
			}
			log("nanite wandering trader (" + trader.getName().getString() + ") sells: " + out);
		});
		clearAll(server);

		// 7. loot: 300 nether fortress chests and 300 ancient city chests, how many have nanite things
		server.runOnServer(s -> {
			for (net.minecraft.resources.ResourceKey<net.minecraft.world.level.storage.loot.LootTable> key : java.util.List.of(
				net.minecraft.world.level.storage.loot.BuiltInLootTables.NETHER_BRIDGE, net.minecraft.world.level.storage.loot.BuiltInLootTables.ANCIENT_CITY,
				net.minecraft.world.level.storage.loot.BuiltInLootTables.SIMPLE_DUNGEON)) {
				final net.minecraft.world.level.storage.loot.LootTable table = s.reloadableRegistries().getLootTable(key);
				int with = 0;
				for (int i = 0; i < 300; i++) {
					final net.minecraft.world.level.storage.loot.LootParams params = new net.minecraft.world.level.storage.loot.LootParams.Builder(s.overworld())
						.withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, net.minecraft.world.phys.Vec3.ZERO)
						.create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);
					boolean found = false;
					for (net.minecraft.world.item.ItemStack stack : table.getRandomItems(params)) {
						found |= net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals("nanotechbody");
					}
					if (found) {
						with++;
					}
				}
				log("loot: " + key.identifier() + ": " + with + " of 300 chests have nanite things");
			}
		});
	}

	/** Of 200 of this kind coming into the world here on their own, how many are nanite mobs. */
	private static String rolls(final ServerLevel level, final EntityType<? extends Mob> type, final BlockPos at) {
		int nanite = 0;
		for (int i = 0; i < 200; i++) {
			final Mob mob = type.create(level, EntitySpawnReason.NATURAL);
			mob.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
			mob.finalizeSpawn(level, level.getCurrentDifficultyAt(at), EntitySpawnReason.NATURAL, null);
			if (NaniteMobs.is(mob)) {
				nanite++;
			}
			mob.discard();
		}
		return nanite + "/200";
	}

	private static String made(final ServerLevel level, final EntitySpawnReason reason) {
		final Mob mob = net.minecraft.world.entity.EntityTypes.ZOMBIE.create(level, reason);
		mob.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.ZERO), reason, null);
		final String said = String.valueOf(mob.getAttached(NaniteMobs.NANITE));
		mob.discard();
		return said;
	}
}
