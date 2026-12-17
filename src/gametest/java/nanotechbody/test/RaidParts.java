package nanotechbody.test;

import java.util.Locale;
import nanotechbody.form.Friendly;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.form.SwarmShotRules;
import nanotechbody.item.NanoItems;
import nanotechbody.mob.NaniteMobs;
import nanotechbody.net.NanoPayloads;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * (1.19.5, after Adam's raid) NANOTECH_ONLY=raid: the nanites' powers leave the village alone. The swarm, aimed at a
 * villager with a pillager just past it, goes for the pillager; aimed at a cow with nothing hostile near, the cow; never
 * a golem. Who's spared (a golem that's after you isn't). The kinetic blast, a villager and a pillager in front: the
 * villager neither hurt nor thrown. Then nanite mobs (1.19.5's numbers): how common out in the open, in the Bloom; and
 * what 60 nanite cows and 60 nanite zombies drop.
 */
final class RaidParts {
	private RaidParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -43200;

	private static void log(final String text) {
		System.out.println("[nanotech-test] raid: " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static <T extends Mob> T put(final ServerLevel level, final net.minecraft.world.entity.EntityType<T> type, final double x, final double z) {
		final T mob = type.create(level, EntitySpawnReason.COMMAND);
		mob.snapTo(x, GROUND, z, 180.0F, 0.0F);
		mob.setNoAi(true);
		mob.setPersistenceRequired();
		level.addFreshEntity(mob);
		return mob;
	}

	private static String name(final Entity entity) {
		return entity == null ? "nothing" : entity.getType().toShortString();
	}

	static void raid(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %d %.2f 0 0", X + 0.5, GROUND, 0.5));
		context.waitTicks(40);
		server.runCommand("fill " + (X - 20) + " " + GROUND + " -20 " + (X + 20) + " " + (GROUND + 12) + " 30 minecraft:air");
		server.runCommand("fill " + (X - 20) + " " + (GROUND - 2) + " -20 " + (X + 20) + " " + (GROUND - 1) + " 30 minecraft:stone");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("gamemode survival @a");
		server.runCommand("time set 6000");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			if (!NanoAttachments.get(p).absorbed()) {
				NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven());
			}
			p.getInventory().clearContent();
		});
		context.waitTicks(10);
		final int[] ids = new int[4];
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			ids[0] = put(level, EntityTypes.VILLAGER, X + 0.5, 5.5).getId();
			ids[1] = put(level, EntityTypes.PILLAGER, X + 1.5, 9.5).getId();
			ids[2] = put(level, EntityTypes.IRON_GOLEM, X - 3.5, 6.5).getId();
			ids[3] = put(level, EntityTypes.COW, X + 8.5, 6.5).getId();
		});
		context.waitTicks(10);
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final ServerPlayer p = player(s);
			final Entity villager = level.getEntity(ids[0]);
			final Entity pillager = level.getEntity(ids[1]);
			final Entity golem = level.getEntity(ids[2]);
			final Entity cow = level.getEntity(ids[3]);
			final Vec3 eye = p.getEyePosition();
			log("spared: villager " + Friendly.spared(villager, p) + ", iron golem " + Friendly.spared(golem, p) + ", cow " + Friendly.spared(cow, p)
				+ ", pillager " + Friendly.spared(pillager, p) + " (expect true, true, false, false)");
			((Mob) golem).setTarget(p);
			log("  a golem that's after you: spared " + Friendly.spared(golem, p) + " (expect false)");
			((Mob) golem).setTarget(null);
			log("the swarm aimed at the villager, a pillager just past it: " + name(SwarmShotRules.aim(p, eye,
				villager.getBoundingBox().getCenter().subtract(eye).normalize(), null, true)) + " (expect pillager)");
			log("the swarm aimed at the cow (no monster near that line): " + name(SwarmShotRules.aim(p, eye,
				cow.getBoundingBox().getCenter().subtract(eye).normalize(), null, true)) + " (expect cow)");
			log("the swarm aimed at the iron golem: " + name(SwarmShotRules.aim(p, eye, golem.getBoundingBox().getCenter().subtract(eye).normalize(), null, true))
				+ " (expect nothing)");
			// the cow with a monster near the same line: a zombie a little past it
			final Mob zombie = put(level, EntityTypes.ZOMBIE, X + 10.0, 8.5);
			log("the swarm aimed at the cow, a zombie just past it: " + name(SwarmShotRules.aim(p, eye, cow.getBoundingBox().getCenter().subtract(eye).normalize(),
				null, true)) + " (expect zombie)");
			zombie.discard();
		});
		// the kinetic blast: a villager and a pillager right in front
		final double[] before = new double[4];
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final Entity villager = level.getEntity(ids[0]);
			final Entity pillager = level.getEntity(ids[1]);
			villager.snapTo(X + 0.0, GROUND, 2.5, 180.0F, 0.0F);
			pillager.snapTo(X + 1.0, GROUND, 2.5, 180.0F, 0.0F);
			((Mob) villager).setNoAi(false);
			((Mob) pillager).setNoAi(false);
			before[0] = ((LivingEntity) villager).getHealth();
			before[1] = ((LivingEntity) pillager).getHealth();
			NanoAttachments.setCharge(player(s), nanotechbody.form.KineticRules.MAX);
		});
		context.waitTicks(5);
		server.runOnServer(s -> {
			before[2] = s.overworld().getEntity(ids[0]).getZ();
			before[3] = s.overworld().getEntity(ids[1]).getZ();
		});
		context.runOnClient(client -> ClientPlayNetworking.send(new NanoPayloads.Action(NanoPayloads.Action.KINETIC_KEY)));
		context.waitTicks(15);
		server.runOnServer(s -> {
			final LivingEntity villager = (LivingEntity) s.overworld().getEntity(ids[0]);
			final LivingEntity pillager = (LivingEntity) s.overworld().getEntity(ids[1]);
			log(String.format(Locale.ROOT, "the kinetic blast: the villager %.1f -> %.1f health, moved %.2f; the pillager %.1f -> %.1f, moved %.2f"
				+ " (expect the villager untouched, the pillager hurt and thrown)", before[0], villager.getHealth(), Math.abs(villager.getZ() - before[2]),
				before[1], pillager == null ? 0.0 : pillager.getHealth(), pillager == null ? 0.0 : Math.abs(pillager.getZ() - before[3])));
		});
		server.runCommand("kill @e[type=!player]");
		context.waitTicks(5);
		// nanite mobs: how common, and what they drop
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final Mob cow = put(level, EntityTypes.COW, X + 0.5, 4.5);
			final Mob zombie = put(level, EntityTypes.ZOMBIE, X + 2.5, 4.5);
			log(String.format(Locale.ROOT, "out in the open: a cow %.3f, a zombie %.3f (expect 0.333, 0.200)", NaniteMobs.chance(cow, level),
				NaniteMobs.chance(zombie, level)));
			cow.discard();
			zombie.discard();
		});
		server.runCommand("fillbiome " + (X - 6) + " " + (GROUND - 4) + " -6 " + (X + 6) + " " + (GROUND + 10) + " 6 nanotechbody:nanite_bloom");
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final Mob cow = put(level, EntityTypes.COW, X + 0.5, 0.5);
			log(String.format(Locale.ROOT, "in the Nanite Bloom: a cow %.3f (expect 0.700); a Tumbler can be one: %s (expect false)", NaniteMobs.chance(cow, level),
				NaniteMobs.canBe(nanotechbody.bloom.BloomMobs.TUMBLER.create(level, EntitySpawnReason.COMMAND))));
			cow.discard();
		});
		for (final boolean animals : new boolean[] {true, false}) {
			server.runOnServer(s -> {
				final ServerLevel level = s.overworld();
				final ServerPlayer p = player(s);
				for (int i = 0; i < 60; i++) {
					final double x = X + 0.5 + (i % 10) * 1.5;
					final double z = 12.5 + (i / 10) * 1.5;
					final Mob mob = animals ? put(level, EntityTypes.COW, x, z) : put(level, EntityTypes.ZOMBIE, x, z);
					NaniteMobs.set(mob, true);
					boolean hurt = mob.hurtServer(level, level.damageSources().playerAttack(p), 1000.0F);
					// (a nanite zombie pulls itself back together once: a second blow)
					hurt |= !mob.isDeadOrDying() && mob.hurtServer(level, level.damageSources().playerAttack(p), 3000.0F);
					if (i == 0) {
						log("  the first: nanite " + NaniteMobs.is(mob) + ", hurt " + hurt + ", dead " + mob.isDeadOrDying() + ", removed " + mob.isRemoved());
					}
				}
			});
			context.waitTicks(5);
			server.runOnServer(s -> {
				int seeds = 0;
				int nuggets = 0;
				for (ItemEntity item : s.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(X - 4, GROUND - 2, 8, X + 20, GROUND + 6, 26))) {
					if (item.getItem().is(NanoItems.SEED_NANITES)) {
						seeds++;
					} else if (item.getItem().is(Items.IRON_NUGGET)) {
						nuggets++;
					}
				}
				final java.util.Map<String, Integer> all = new java.util.TreeMap<>();
				for (ItemEntity item : s.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(X - 30, GROUND - 4, -10, X + 40, GROUND + 20, 40))) {
					all.merge(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item.getItem().getItem()).getPath(), item.getItem().getCount(), Integer::sum);
				}
				log("  everything lying about: " + all + "; mobs still there: " + s.overworld().getEntitiesOfClass(Mob.class, new AABB(X - 30, GROUND - 4, -10, X + 40,
					GROUND + 20, 40)).size());
				log("60 nanite " + (animals ? "cows" : "zombies") + " killed: " + seeds + " dropped Seed Nanites, " + nuggets + " iron nuggets"
					+ (animals ? " (expect about 4, about 28)" : " (expect about 9, and nuggets only as zombies drop them)"));
			});
			server.runCommand("kill @e[type=item]");
			server.runCommand("kill @e[type=!player]");
			context.waitTicks(5);
		}
		log("done");
	}
}
