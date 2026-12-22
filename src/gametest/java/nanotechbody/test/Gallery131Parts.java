package nanotechbody.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import nanotechbody.form.EnergyRules;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.form.NanoForm;
import nanotechbody.form.SuitEnchants;
import nanotechbody.form.SwarmShotRules;
import nanotechbody.server.NanoServer;
import nanotechbody.server.SwarmShotServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.phys.Vec3;

/**
 * 1.31.0: the bow's enchantments on the swarm shot (Power, Punch, Flame, Channeling, Multishot, Piercing, Quick Charge,
 * Loyalty, and the hand's Impaling).
 */
final class Gallery131Parts {
	private Gallery131Parts() {
	}

	private static final int X = -69000;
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
		server.runCommand("fill " + (x - 16) + " " + GROUND + " -16 " + (x + 16) + " " + (GROUND + 14) + " 32 minecraft:air");
		server.runCommand("fill " + (x - 16) + " " + (GROUND - 1) + " -16 " + (x + 16) + " " + (GROUND - 1) + " 32 minecraft:grass_block");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("effect clear @a");
		server.runCommand("clear @a");
		server.runCommand("gamemode survival @a");
		server.runCommand("difficulty normal");
		server.runCommand("time set noon");
		server.runCommand("weather clear");
		server.runCommand("gamerule advance_time false");
		server.runCommand("nanoworld costs on");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			NanoServer.setForm(p, NanoAttachments.get(p).withForm(NanoForm.HUMAN).withAbsorbed(true).withStarterGiven()
				.withFeatures(NanoFeatures.ALL).withSuited(false).withChill(0L));
			p.getFoodData().setFoodLevel(20);
			NanoAttachments.setEnergy(p, EnergyRules.MAX);
			SuitEnchants.set(p, ItemEnchantments.EMPTY);
			SwarmShotServer.clear();
		});
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		context.waitTicks(10);
	}

	/** The suit's enchantments: these, and nothing else. */
	private static void enchant(final TestServerContext server, final Object... levels) {
		server.runOnServer(s -> {
			final ItemEnchantments.Mutable all = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
			for (int i = 0; i < levels.length; i += 2) {
				@SuppressWarnings("unchecked")
				final ResourceKey<Enchantment> key = (ResourceKey<Enchantment>) levels[i];
				final Holder<Enchantment> holder = s.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
				all.set(holder, (Integer) levels[i + 1]);
			}
			SuitEnchants.set(player(s), all.toImmutable());
			NanoAttachments.setEnergy(player(s), EnergyRules.MAX);
		});
	}

	/** A still mob (no AI) with this much health, at (x, z) on the ground, its id. */
	private static int still(final MinecraftServer s, final EntityType<? extends Mob> type, final double x, final double z, final float health,
		final boolean ai) {
		final ServerLevel level = s.overworld();
		final Mob mob = type.create(level, EntitySpawnReason.COMMAND);
		if (mob == null) {
			return -1;
		}
		mob.snapTo(x, GROUND, z, 180.0F, 0.0F);
		mob.setNoAi(!ai);
		mob.setPersistenceRequired();
		mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
		mob.setHealth(health);
		level.addFreshEntity(mob);
		return mob.getId();
	}

	private static float health(final MinecraftServer s, final int id) {
		return s.overworld().getEntity(id) instanceof Mob mob ? mob.getHealth() : -1.0F;
	}

	/** Throw at this mob (the world's own throw, as your right-click sends it), and wait until every swarm is back. */
	private static int throwAndWait(final ClientGameTestContext context, final TestServerContext server, final int id) {
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			if (s.overworld().getEntity(id) != null) {
				p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, s.overworld().getEntity(id).getBoundingBox().getCenter());
			}
			SwarmShotServer.throwAt(p, id);
		});
		int t = 0;
		for (; t < 200; t += 2) {
			context.waitTicks(2);
			final boolean[] out = new boolean[1];
			server.runOnServer(s -> out[0] = SwarmShotServer.out(player(s)) > 0);
			if (!out[0]) {
				break;
			}
		}
		return t;
	}

	/**
	 * (NANOTECH_ONLY=swarm132; 1.32.0) What a swarm picks for itself: with Multishot or Piercing, a throw at a monster among cows
	 * (and an enderman minding its own business) never touches them; other monsters it does go for; a cow only when it's the one
	 * you aimed at, and then only that one.
	 */
	static void picks(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "swarm132";
		final double px = X + 600.5;
		final double pz = 0.5;
		setup(context, server, X + 600);
		final Object[][] runs = {
			// name, enchantment, level, aimed at the husk (or the cow), another husk about, swarms and hops expected
			{"Multishot at a husk between two cows and an enderman", Enchantments.MULTISHOT, 1, true, false, 1, 0},
			{"Multishot at a husk, another husk about", Enchantments.MULTISHOT, 1, true, true, 2, 0},
			{"Piercing III at a husk between two cows", Enchantments.PIERCING, 3, true, false, 1, 0},
			{"Piercing III at a husk, another husk about", Enchantments.PIERCING, 3, true, true, 1, 1},
			{"Multishot at a cow, another cow about", Enchantments.MULTISHOT, 1, false, false, 1, 0},
			{"Piercing III at a cow, another cow about", Enchantments.PIERCING, 3, false, false, 1, 0}};
		for (Object[] run : runs) {
			enchant(server, run[1], run[2]);
			final int[] id = new int[5];
			final int hops = SwarmShotServer.hops;
			final int[] out = new int[1];
			server.runOnServer(s -> {
				id[0] = still(s, EntityTypes.HUSK, px, pz + 12.0, 100.0F, false);
				id[1] = still(s, EntityTypes.COW, px - 2.5, pz + 11.5, 100.0F, false);
				id[2] = still(s, EntityTypes.COW, px + 2.5, pz + 11.5, 100.0F, false);
				id[3] = still(s, EntityTypes.ENDERMAN, px + 4.5, pz + 13.0, 100.0F, false);
				id[4] = (Boolean) run[4] ? still(s, EntityTypes.HUSK, px - 5.0, pz + 13.0, 100.0F, false) : -1;
				if (!((Boolean) run[3])) {
					s.overworld().getEntity(id[0]).discard();
				}
			});
			context.waitTicks(5);
			final int aim = (Boolean) run[3] ? 0 : 1;
			server.runOnServer(s -> {
				final ServerPlayer p = player(s);
				p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, s.overworld().getEntity(id[aim]).getBoundingBox().getCenter());
				SwarmShotServer.throwAt(p, id[aim]);
				out[0] = SwarmShotServer.out(p);
			});
			context.waitTicks(110);
			server.runOnServer(s -> {
				final StringBuilder took = new StringBuilder();
				final String[] who = {"husk", "cow", "cow", "enderman", "other husk"};
				boolean ok = out[0] == (Integer) run[5] && SwarmShotServer.hops - hops == (Integer) run[6];
				for (int i = 0; i < 5; i++) {
					if (id[i] < 0 || i == 0 && !((Boolean) run[3])) {
						continue;
					}
					final float lost = 100.0F - health(s, id[i]);
					took.append(String.format(Locale.ROOT, "%s %.1f, ", who[i], lost));
					ok &= (lost > 0.0F) == (i == aim || i == 4);
				}
				log(part, (ok ? "PASS " : "FAIL ") + run[0] + ": " + out[0] + " swarms out, went on " + (SwarmShotServer.hops - hops) + " times; hurt: " + took);
			});
			server.runCommand("kill @e[type=!player]");
			context.waitTicks(25);
		}
		// what it locks on to: a cow, though an enderman stands near your aim; but the husk near it, as before
		final int[] id = new int[3];
		server.runOnServer(s -> {
			id[0] = still(s, EntityTypes.COW, px, pz + 12.0, 100.0F, false);
			id[1] = still(s, EntityTypes.ENDERMAN, px + 1.5, pz + 12.0, 100.0F, false);
		});
		context.waitTicks(5);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final net.minecraft.world.phys.Vec3 eye = p.getEyePosition();
			final net.minecraft.world.phys.Vec3 look = s.overworld().getEntity(id[0]).getBoundingBox().getCenter().subtract(eye).normalize();
			final var first = SwarmShotRules.aim(p, eye, look, null, false);
			id[2] = still(s, EntityTypes.HUSK, px - 1.6, pz + 12.0, 100.0F, false);
			final var second = SwarmShotRules.aim(p, eye, look, null, false);
			log(part, (first != null && first.getId() == id[0] && second != null && second.getId() == id[2] ? "PASS" : "FAIL") + " aimed at a cow beside an enderman: "
				+ (first == null ? "nothing" : first.getType().getDescription().getString()) + "; with a husk there too: "
				+ (second == null ? "nothing" : second.getType().getDescription().getString()) + " (expect Cow, Husk)");
		});
		server.runCommand("kill @e[type=!player]");
		log(part, "done");
	}

	/**
	 * (NANOTECH_ONLY=swarm131) The swarm shot at still husks of 100 health: plain (4 in all), Power V (14), Punch II (the
	 * last sting throws a pig), Flame (on fire), Channeling in a thunderstorm (lightning), Multishot (three husks in your
	 * aim, three swarms, one throw's energy), Piercing III (four husks, one swarm), Quick Charge III (back sooner), Loyalty
	 * III (what a chicken drops goes straight into your inventory), and the hand's Impaling V on a squid.
	 */
	static void swarm(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "swarm131";
		final int x = X;
		setup(context, server, x);
		final double px = x + 0.5;
		final double pz = 0.5;
		tp(server, px, GROUND, pz, 0.0F, 0.0F);
		context.waitTicks(10);

		// plain, then Power V
		final int[] husk = new int[1];
		server.runOnServer(s -> husk[0] = still(s, EntityTypes.HUSK, px, pz + 10.0, 100.0F, false));
		context.waitTicks(5);
		final int plainTicks = throwAndWait(context, server, husk[0]);
		final float[] took = new float[2];
		server.runOnServer(s -> took[0] = 100.0F - health(s, husk[0]));
		enchant(server, Enchantments.POWER, 5);
		server.runOnServer(s -> ((Mob) s.overworld().getEntity(husk[0])).setHealth(100.0F));
		throwAndWait(context, server, husk[0]);
		server.runOnServer(s -> took[1] = 100.0F - health(s, husk[0]));
		log(part, String.format(Locale.ROOT, "a husk stung: plain %.1f (expect 4.0), Power V %.1f (expect 14.0); the last sting %.2f; back in %d ticks",
			took[0], took[1], SwarmShotServer.lastSting, plainTicks));

		// Quick Charge III: back sooner
		enchant(server, Enchantments.QUICK_CHARGE, 3);
		server.runOnServer(s -> ((Mob) s.overworld().getEntity(husk[0])).setHealth(100.0F));
		final int quickTicks = throwAndWait(context, server, husk[0]);
		server.runOnServer(s -> log(part, String.format(Locale.ROOT, "Quick Charge III: back in %d ticks (plain %d: sooner), took %.1f (expect 4.0)",
			quickTicks, plainTicks, 100.0F - health(s, husk[0]))));

		// Flame
		enchant(server, Enchantments.FLAME, 1);
		server.runOnServer(s -> ((Mob) s.overworld().getEntity(husk[0])).setHealth(100.0F));
		server.runOnServer(s -> SwarmShotServer.throwAt(player(s), husk[0]));
		context.waitTicks(16);
		server.runOnServer(s -> log(part, "Flame: the husk on fire " + s.overworld().getEntity(husk[0]).isOnFire() + " (expect true)"));
		context.waitTicks(60);
		server.runOnServer(s -> s.overworld().getEntity(husk[0]).clearFire());

		// Channeling, in a thunderstorm (out under the sky, far enough off)
		enchant(server, Enchantments.CHANNELING, 1);
		server.runCommand("weather thunder");
		context.waitTicks(120); // (the storm takes a few seconds to build: the game counts it a thunderstorm from 90% of the way)
		final int bolts = SwarmShotServer.bolts;
		throwAndWait(context, server, husk[0]);
		server.runOnServer(s -> log(part, "Channeling in a thunderstorm: lightning " + (SwarmShotServer.bolts - bolts) + " (expect 1)"));
		server.runCommand("weather clear");
		server.runCommand("kill @e[type=!player]");
		context.waitTicks(5);

		// Punch II: a pig thrown back by the last sting
		final double[] moved = new double[2];
		for (int round = 0; round < 2; round++) {
			final int r = round;
			enchant(server, Enchantments.PUNCH, r == 0 ? 0 : 2);
			final int[] pig = new int[1];
			final Vec3[] from = new Vec3[1];
			server.runOnServer(s -> {
				pig[0] = still(s, EntityTypes.PIG, px + (r == 0 ? -3.0 : 3.0), pz + 9.0, 100.0F, true);
				from[0] = s.overworld().getEntity(pig[0]).position();
			});
			context.waitTicks(3);
			server.runOnServer(s -> {
				from[0] = s.overworld().getEntity(pig[0]).position();
				SwarmShotServer.throwAt(player(s), pig[0]);
			});
			context.waitTicks(34);
			server.runOnServer(s -> moved[r] = s.overworld().getEntity(pig[0]).position().subtract(from[0]).horizontalDistance());
		}
		log(part, String.format(Locale.ROOT, "Punch: a pig moved %.1f blocks plain, %.1f with Punch II (expect more)", moved[0], moved[1]));
		server.runCommand("kill @e[type=!player]");
		context.waitTicks(5);

		// Multishot: three husks in your aim, three swarms for one throw
		enchant(server, Enchantments.MULTISHOT, 1);
		final int[] three = new int[3];
		server.runOnServer(s -> {
			three[0] = still(s, EntityTypes.HUSK, px, pz + 12.0, 100.0F, false);
			three[1] = still(s, EntityTypes.HUSK, px - 3.0, pz + 11.0, 100.0F, false);
			three[2] = still(s, EntityTypes.HUSK, px + 3.0, pz + 11.0, 100.0F, false);
		});
		context.waitTicks(5);
		final int multi = SwarmShotServer.multishots;
		final float[] energy = new float[2];
		server.runOnServer(s -> energy[0] = NanoAttachments.energy(player(s)));
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, s.overworld().getEntity(three[0]).getBoundingBox().getCenter());
			SwarmShotServer.throwAt(p, three[0]);
			energy[1] = NanoAttachments.energy(p);
			log(part, "Multishot: swarms out " + SwarmShotServer.out(p) + " (expect 3)");
		});
		context.waitTicks(12);
		context.runOnClient(client -> ActionScreenshots.setHud(client, false));
		context.takeScreenshot("swarm131-multishot");
		context.waitTicks(60);
		server.runOnServer(s -> log(part, String.format(Locale.ROOT, "Multishot: extra swarms %d (expect 2), the husks took %.1f %.1f %.1f (expect 4.0 each),"
			+ " the throw cost %.1f energy (expect %.1f: one throw's)", SwarmShotServer.multishots - multi, 100.0F - health(s, three[0]),
			100.0F - health(s, three[1]), 100.0F - health(s, three[2]), energy[0] - energy[1], EnergyRules.SWARM_SHOT)));
		server.runCommand("kill @e[type=!player]");
		context.waitTicks(5);

		// Piercing III: four husks a few blocks apart, one swarm stings them all
		enchant(server, Enchantments.PIERCING, 3);
		final int[] four = new int[4];
		server.runOnServer(s -> {
			four[0] = still(s, EntityTypes.HUSK, px, pz + 10.0, 100.0F, false);
			four[1] = still(s, EntityTypes.HUSK, px + 3.0, pz + 12.0, 100.0F, false);
			four[2] = still(s, EntityTypes.HUSK, px - 3.0, pz + 14.0, 100.0F, false);
			four[3] = still(s, EntityTypes.HUSK, px + 1.0, pz + 17.0, 100.0F, false);
		});
		context.waitTicks(5);
		final int hopsBefore = SwarmShotServer.hops;
		throwAndWait(context, server, four[0]);
		server.runOnServer(s -> log(part, String.format(Locale.ROOT, "Piercing III: it went on %d times (expect 3), the husks took %.1f %.1f %.1f %.1f"
			+ " (expect 4.0 each)", SwarmShotServer.hops - hopsBefore, 100.0F - health(s, four[0]), 100.0F - health(s, four[1]),
			100.0F - health(s, four[2]), 100.0F - health(s, four[3]))));
		server.runCommand("kill @e[type=!player]");
		context.waitTicks(5);

		// Loyalty III with Power V: a chicken's drops straight into your inventory
		enchant(server, Enchantments.POWER, 5, Enchantments.LOYALTY, 3);
		server.runCommand("clear @a");
		final int[] chicken = new int[1];
		server.runOnServer(s -> chicken[0] = still(s, EntityTypes.CHICKEN, px, pz + 8.0, 4.0F, false));
		context.waitTicks(5);
		throwAndWait(context, server, chicken[0]);
		context.waitTicks(4);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			int carried = 0;
			for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
				final ItemStack stack = p.getInventory().getItem(i);
				if (stack.is(Items.CHICKEN) || stack.is(Items.FEATHER)) {
					carried += stack.getCount();
				}
			}
			final StringBuilder lying = new StringBuilder();
			for (net.minecraft.world.entity.item.ItemEntity item : s.overworld().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
				p.getBoundingBox().inflate(20.0))) {
				lying.append(" ").append(item.getItem()).append(String.format(Locale.ROOT, " %.1f from you", item.distanceTo(p)));
			}
			log(part, "Loyalty III: the chicken's drops in your inventory " + carried + " (expect 1 or more), lying about:" + lying + " (expect none)");
		});
		server.runCommand("kill @e[type=!player]");
		server.runCommand("clear @a");
		context.waitTicks(5);

		// the hand's Impaling V on a squid in water
		server.runCommand("fill " + (x - 3) + " " + (GROUND - 3) + " 3 " + (x + 3) + " " + (GROUND - 1) + " 12 minecraft:water");
		enchant(server, Enchantments.IMPALING, 5);
		final int[] squid = new int[1];
		server.runOnServer(s -> {
			squid[0] = still(s, EntityTypes.SQUID, px, pz + 8.0, 100.0F, false);
			s.overworld().getEntity(squid[0]).snapTo(px, GROUND - 1.2, pz + 8.0, 0.0F, 0.0F);
		});
		context.waitTicks(5);
		throwAndWait(context, server, squid[0]);
		server.runOnServer(s -> log(part, String.format(Locale.ROOT, "Impaling V: a squid took %.1f (expect 16.5: 4 and 2.5 a level)", 100.0F - health(s, squid[0]))));
		server.runCommand("kill @e[type=!player]");
		server.runCommand("fill " + (x - 3) + " " + (GROUND - 3) + " 3 " + (x + 3) + " " + (GROUND - 1) + " 12 minecraft:grass_block");

		// a picture: a burning swarm (Flame) stinging a husk, from the side
		enchant(server, Enchantments.FLAME, 1, Enchantments.POWER, 2);
		server.runOnServer(s -> husk[0] = still(s, EntityTypes.HUSK, px, pz + 7.0, 100.0F, false));
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		FixedCamera.set(px + 5.0, GROUND + 1.8, pz + 4.0, 120.0F, 8.0F);
		context.waitTicks(10);
		server.runOnServer(s -> SwarmShotServer.throwAt(player(s), husk[0]));
		context.waitTicks(14);
		context.takeScreenshot("swarm131-flame");
		FixedCamera.active = false;
		context.waitTicks(60);
		server.runCommand("kill @e[type=!player]");
		server.runOnServer(s -> SuitEnchants.set(player(s), ItemEnchantments.EMPTY));
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		log(part, "done");
	}

	// ---------------------------------------------------------------- (1.31.0) the extras

	/** A 3 by 3 of stone bricks, seeded, at (x, z) to x + 2, z + 2 on the ground. */
	private static void slab(final TestServerContext server, final int x, final int z) {
		server.runCommand("fill " + x + " " + GROUND + " " + z + " " + (x + 2) + " " + GROUND + " " + (z + 2) + " minecraft:stone_bricks");
		server.runOnServer(s -> {
			for (int dx = 0; dx <= 2; dx++) {
				for (int dz = 0; dz <= 2; dz++) {
					nanotechbody.seed.SeedServer.seedBlock(player(s), new net.minecraft.core.BlockPos(x + dx, GROUND, z + dz), net.minecraft.core.Direction.UP,
						new ItemStack(nanotechbody.item.NanoItems.SEED_NANITES, 16));
				}
			}
		});
	}

	/** Looks at a point (the player's own look, as the mouse would turn it). */
	private static void lookAt(final ClientGameTestContext context, final double x, final double y, final double z) {
		final float[] angles = new float[2];
		context.runOnClient(client -> {
			final net.minecraft.world.phys.Vec3 eye = client.player.getEyePosition();
			angles[0] = (float) Math.toDegrees(Math.atan2(-(x - eye.x), z - eye.z));
			angles[1] = (float) -Math.toDegrees(Math.atan2(y - eye.y, Math.sqrt((x - eye.x) * (x - eye.x) + (z - eye.z) * (z - eye.z))));
		});
		context.getInput().lookAt(angles[0], angles[1]);
		context.waitTicks(3);
	}

	/**
	 * Lifts a seeded 3 by 3 in front of you and throws it at a still mob of 100 health 9 blocks off: how much it took, how far
	 * it moved, and whether it's on fire.
	 */
	private static String throwSlabAt(final ClientGameTestContext context, final TestServerContext server, final int x,
		final EntityType<? extends Mob> type) {
		server.runCommand("fill " + (x - 6) + " " + GROUND + " -2 " + (x + 6) + " " + (GROUND + 8) + " 20 minecraft:air");
		server.runCommand("kill @e[type=!player]");
		tp(server, x + 0.5, GROUND, -1.5, 0.0F, 30.0F);
		context.waitTicks(10);
		slab(server, x - 1, 1);
		final int[] id = new int[1];
		final net.minecraft.world.phys.Vec3[] from = new net.minecraft.world.phys.Vec3[1];
		server.runOnServer(s -> {
			id[0] = still(s, type, x + 0.5, 11.5, 100.0F, type == EntityTypes.PIG);
			from[0] = s.overworld().getEntity(id[0]).position();
			NanoAttachments.setEnergy(player(s), EnergyRules.MAX);
		});
		lookAt(context, x + 0.5, GROUND + 0.5, 2.5);
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(14);
		lookAt(context, x + 0.5, GROUND + 2.2, 11.5);
		context.waitTicks(6);
		context.getInput().pressKey(options -> options.keyAttack);
		context.waitTicks(50);
		final String[] out = new String[1];
		server.runOnServer(s -> {
			final net.minecraft.world.entity.Entity mob = s.overworld().getEntity(id[0]);
			out[0] = mob instanceof Mob m ? String.format(Locale.ROOT, "took %.1f, moved %.1f blocks, on fire %s", 100.0F - m.getHealth(),
				m.position().subtract(from[0]).horizontalDistance(), m.isOnFire() || m.getRemainingFireTicks() > 0) : "(gone)";
		});
		return out[0];
	}

	/**
	 * (NANOTECH_ONLY=extras131) The extras: blocks you throw with the Blast's Power V (2.5 times as hard), Punch II (thrown
	 * farther) and Flame (on fire); the shield wall with Projectile Protection IV and Blast Protection IV on the suit (a shot
	 * and a blast cost it 40%), and Thorns III (what hits it up close gets hurt back, 9 times in 10); Mending on the hands
	 * (experience tops up your energy, half of it at most, 2 a point).
	 */
	static void extras(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "extras131";
		final int x = X + 48;
		setup(context, server, x);
		context.runOnClient(client -> ActionScreenshots.setHud(client, false));
		// thrown blocks: plain, Power V, Punch II (a pig), Flame
		enchant(server);
		final String plain = throwSlabAt(context, server, x, EntityTypes.HUSK);
		enchant(server, Enchantments.POWER, 5);
		final String power = throwSlabAt(context, server, x, EntityTypes.HUSK);
		log(part, "a thrown 3 by 3 at a husk: plain " + plain + "; Power V " + power + " (expect about 2.5 times as much)");
		enchant(server);
		final String pigPlain = throwSlabAt(context, server, x, EntityTypes.PIG);
		enchant(server, Enchantments.PUNCH, 2);
		final String pigPunch = throwSlabAt(context, server, x, EntityTypes.PIG);
		log(part, "a thrown 3 by 3 at a pig: plain " + pigPlain + "; Punch II " + pigPunch + " (expect it moved farther)");
		enchant(server, Enchantments.FLAME, 1);
		log(part, "a thrown 3 by 3 at a husk with Flame: " + throwSlabAt(context, server, x, EntityTypes.HUSK) + " (expect on fire true)");
		log(part, String.format(Locale.ROOT, "Piercing knocks a raised shield aside for %.1f / %.1f / %.1f / %.1f s (levels 1-4)",
			nanotechbody.seed.SeedRules.guardDown(1), nanotechbody.seed.SeedRules.guardDown(2), nanotechbody.seed.SeedRules.guardDown(3),
			nanotechbody.seed.SeedRules.guardDown(4)));
		server.runCommand("fill " + (x - 6) + " " + GROUND + " -2 " + (x + 6) + " " + (GROUND + 8) + " 20 minecraft:air");
		server.runCommand("kill @e[type=!player]");

		// the shield wall: what a shot, a blast and a blow cost it, without and with the suit's armor enchantments
		tp(server, x + 0.5, GROUND, 0.5, 0.0F, 0.0F);
		context.waitTicks(10);
		final int[] foe = new int[1];
		server.runOnServer(s -> foe[0] = still(s, EntityTypes.SKELETON, x + 0.5, 6.5, 100.0F, false));
		for (int round = 0; round < 2; round++) {
			if (round == 0) {
				enchant(server);
			} else {
				enchant(server, Enchantments.PROJECTILE_PROTECTION, 4, Enchantments.BLAST_PROTECTION, 4, Enchantments.THORNS, 3);
			}
			context.runOnClient(client -> net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(
				new nanotechbody.net.NanoPayloads.Action(nanotechbody.net.NanoPayloads.Action.WALL)));
			context.waitTicks(10);
			final String label = round == 0 ? "plain" : "Projectile Protection IV, Blast Protection IV, Thorns III";
			final float[] cost = new float[3];
			final int thorned = NanoServer.wallThorned;
			server.runOnServer(s -> {
				final ServerPlayer p = player(s);
				final ServerLevel level = s.overworld();
				final Mob skeleton = (Mob) level.getEntity(foe[0]);
				final net.minecraft.world.entity.projectile.arrow.Arrow arrow = new net.minecraft.world.entity.projectile.arrow.Arrow(level, skeleton,
					new ItemStack(Items.ARROW), null);
				final net.minecraft.world.damagesource.DamageSource[] sources = {level.damageSources().arrow(arrow, skeleton),
					level.damageSources().explosion(null, null), level.damageSources().mobAttack(skeleton)};
				for (int k = 0; k < 3; k++) {
					NanoAttachments.setEnergy(p, EnergyRules.MAX);
					p.setInvulnerableTime(0);
					p.hurtServer(level, sources[k], 6.0F);
					cost[k] = EnergyRules.MAX - NanoAttachments.energy(p);
				}
				// a blow up close, 20 times over (for Thorns)
				final float before = skeleton.getHealth();
				for (int k = 0; k < 20; k++) {
					NanoAttachments.setEnergy(p, EnergyRules.MAX);
					p.setInvulnerableTime(0);
					p.hurtServer(level, level.damageSources().mobAttack(skeleton), 2.0F);
				}
				log(part, String.format(Locale.ROOT, "the shield wall (%s), in the wall %s: a 6 shot cost %.1f, a 6 blast %.1f, a 6 blow %.1f;"
					+ " 20 blows up close: hurt back %d times, the skeleton lost %.1f", label, NanoAttachments.get(p).form(), cost[0], cost[1], cost[2],
					NanoServer.wallThorned - thorned, before - skeleton.getHealth()));
			});
			context.runOnClient(client -> net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(
				new nanotechbody.net.NanoPayloads.Action(nanotechbody.net.NanoPayloads.Action.WALL)));
			context.waitTicks(10);
		}
		log(part, "(expect: with the enchantments a shot and a blast cost 40% of plain, a blow the same; hurt back about 18 of 20, plain 0)");
		server.runCommand("kill @e[type=!player]");

		// Mending: experience tops up your energy
		for (int round = 0; round < 2; round++) {
			if (round == 0) {
				enchant(server);
			} else {
				enchant(server, Enchantments.MENDING, 1);
			}
			final float given = nanotechbody.server.SuitEnchanting.mendedEnergy;
			final int[] xp = new int[1];
			server.runOnServer(s -> {
				final ServerPlayer p = player(s);
				NanoAttachments.setEnergy(p, 40.0F);
				xp[0] = p.totalExperience;
				net.minecraft.world.entity.ExperienceOrb.award(s.overworld(), p.position(), 10);
			});
			context.waitTicks(30);
			final String label = round == 0 ? "no Mending" : "Mending on the hands";
			server.runOnServer(s -> {
				final ServerPlayer p = player(s);
				log(part, String.format(Locale.ROOT, "%s: 10 experience picked up with energy at 40: Mending gave %.1f energy, you got %d experience",
					label, nanotechbody.server.SuitEnchanting.mendedEnergy - given, p.totalExperience - xp[0]));
			});
		}
		log(part, "(expect: no Mending 0.0 and 10; Mending 10.0 and 5)");
		log(part, "done");
	}

	// ---------------------------------------------------------------- (1.31.0) the Nanite Tag on pets

	/**
	 * (NANOTECH_ONLY=tag131) A Nanite Tag right-clicked onto a tamed dog (it used to sit down instead), a tamed cat, a
	 * villager (it used to open its trades) and a zombie (it always worked): each tagged, the dog not sitting, no trades open.
	 */
	static void tags(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "tag131";
		final int x = X + 96;
		setup(context, server, x);
		final EntityType<?>[] kinds = {EntityTypes.WOLF, EntityTypes.CAT, EntityTypes.VILLAGER, EntityTypes.ZOMBIE};
		for (EntityType<?> kind : kinds) {
			// (gone at once: a killed mob lies there dying for a second, and a click at its spot would land on it)
			server.runOnServer(s -> s.overworld().getEntitiesOfClass(Mob.class, new net.minecraft.world.phys.AABB(x - 16, GROUND - 4, -16, x + 16,
				GROUND + 12, 32)).forEach(net.minecraft.world.entity.Entity::discard));
			tp(server, x + 0.5, GROUND, 0.5, 0.0F, 0.0F);
			context.waitTicks(5);
			final int[] id = new int[1];
			server.runOnServer(s -> {
				final ServerPlayer p = player(s);
				@SuppressWarnings("unchecked")
				final Mob mob = (Mob) ((EntityType<? extends Mob>) kind).create(s.overworld(), EntitySpawnReason.COMMAND);
				mob.snapTo(x + 0.5, GROUND, 2.5, 180.0F, 0.0F);
				mob.setNoAi(true);
				mob.setPersistenceRequired();
				if (mob instanceof net.minecraft.world.entity.TamableAnimal pet) {
					pet.tame(p);
				}
				s.overworld().addFreshEntity(mob);
				id[0] = mob.getId();
				p.getInventory().setItem(0, new ItemStack(nanotechbody.gadget.Gadgets.NANITE_TAG, 4));
				p.getInventory().setSelectedSlot(0);
			});
			context.runOnClient(client -> client.player.getInventory().setSelectedSlot(0));
			lookAt(context, x + 0.5, GROUND + 0.4, 2.5);
			context.getInput().pressKey(options -> options.keyUse);
			context.waitTicks(10);
			final boolean[] screen = new boolean[1];
			context.runOnClient(client -> screen[0] = client.gui.screen() != null);
			server.runOnServer(s -> {
				final ServerPlayer p = player(s);
				final net.minecraft.world.entity.Entity mob = s.overworld().getEntity(id[0]);
				final boolean tagged = mob != null && nanotechbody.gadget.Trackers.until(mob, p.getUUID()) == nanotechbody.gadget.Trackers.FOREVER;
				final String sat = mob instanceof net.minecraft.world.entity.TamableAnimal pet ? ", sitting " + pet.isOrderedToSit() : "";
				log(part, String.format(Locale.ROOT, "%s: tagged %s%s, a screen open %s, tags left %d (expect tagged true, not sitting,"
					+ " no screen, 3 left)", kind.getDescription().getString(), tagged, sat, screen[0], p.getInventory().getItem(0).getCount()));
			});
			context.runOnClient(client -> {
				if (client.gui.screen() != null) {
					client.player.closeContainer();
				}
			});
			context.waitTicks(5);
		}
		server.runCommand("kill @e[type=!player]");
		server.runCommand("clear @a");
		log(part, "done");
	}

	// ---------------------------------------------------------------- (1.31.0) a mob copy with Fresh Animations

	/**
	 * (NANOTECH_ONLY=emf131, with Entity Model Features and Entity Texture Features in the game, and Fresh Animations at
	 * NANOTECH_PACK) A villager copy seen from the front in third person, beside a real villager, a picture every 5 ticks
	 * for 3 seconds; then walking.
	 */
	static void emf(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "emf131";
		final int x = X + 144;
		setup(context, server, x);
		log(part, "Entity Model Features loaded " + net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("entity_model_features")
			+ ", Entity Texture Features " + net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("entity_texture_features"));
		final java.nio.file.Path pack = java.nio.file.Path.of(System.getenv().getOrDefault("NANOTECH_PACK", "/home/claude/review/fa/FreshAnimations.zip"));
		if (java.nio.file.Files.exists(pack)) {
			context.runOnClient(client -> {
				try {
					java.nio.file.Files.createDirectories(client.getResourcePackDirectory());
					java.nio.file.Files.copy(pack, client.getResourcePackDirectory().resolve("FreshAnimations.zip"),
						java.nio.file.StandardCopyOption.REPLACE_EXISTING);
				} catch (java.io.IOException e) {
					log(part, "couldn't copy the pack: " + e);
				}
				final net.minecraft.server.packs.repository.PackRepository repo = client.getResourcePackRepository();
				repo.reload();
				final List<String> on = new ArrayList<>(repo.getSelectedIds());
				on.add("file/FreshAnimations.zip");
				repo.setSelected(on);
				log(part, "packs on: " + repo.getSelectedIds());
				client.options.updateResourcePacks(repo);
			});
			context.waitTicks(60);
			for (int i = 0; i < 60; i++) {
				final boolean[] loading = new boolean[1];
				context.runOnClient(client -> loading[0] = client.gui.overlay() != null);
				if (!loading[0]) {
					break;
				}
				context.waitTicks(20);
			}
		} else {
			log(part, "no pack at " + pack);
		}
		server.runCommand("gamemode creative @a");
		final int[] ids = new int[2];
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final ServerLevel level = s.overworld();
			final Mob real = EntityTypes.VILLAGER.create(level, EntitySpawnReason.COMMAND);
			real.snapTo(x - 1.0, GROUND, 4.5, 0.0F, 0.0F);
			real.setYHeadRot(0.0F);
			real.setYBodyRot(0.0F);
			real.setNoAi(true);
			level.addFreshEntity(real);
			ids[0] = real.getId();
			final Mob source = EntityTypes.VILLAGER.create(level, EntitySpawnReason.COMMAND);
			source.snapTo(x + 1.5, GROUND, 6.5, 180.0F, 0.0F);
			source.setNoAi(true);
			level.addFreshEntity(source);
			ids[1] = source.getId();
		});
		tp(server, x + 1.5, GROUND, 4.5, 0.0F, 0.0F);
		context.waitTicks(10);
		server.runOnServer(s -> {
			NanoServer.copyMob(player(s), ids[1]);
			final net.minecraft.world.entity.Entity source = s.overworld().getEntity(ids[1]);
			if (source != null) {
				source.discard();
			}
		});
		context.waitTicks(60);
		server.runOnServer(s -> log(part, "copying: " + nanotechbody.form.MobCopyRules.copying(player(s))));
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, false);
			client.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
		});
		tp(server, x + 1.5, GROUND, 4.5, 0.0F, 5.0F);
		// (a second real villager on the other side, to see how much real ones move their faces)
		server.runOnServer(s -> {
			final Mob other = EntityTypes.VILLAGER.create(s.overworld(), EntitySpawnReason.COMMAND);
			other.snapTo(x + 4.0, GROUND, 4.5, 0.0F, 0.0F);
			other.setYHeadRot(0.0F);
			other.setYBodyRot(0.0F);
			other.setNoAi(true);
			s.overworld().addFreshEntity(other);
		});
		context.waitTicks(10);
		context.runOnClient(client -> {
			final Mob standIn = nanotechbody.form.MobCopyRules.standIn(client.player);
			log(part, "the stand-in: id " + (standIn == null ? "none" : standIn.getId() + ", uuid " + standIn.getUUID()
				+ (standIn instanceof net.minecraft.world.entity.npc.villager.AbstractVillager v ? ", unhappy " + v.getUnhappyCounter() : "")));
		});
		for (int i = 0; i < 12; i++) {
			context.takeScreenshot(String.format(Locale.ROOT, "emf131-still-%02d", i));
			context.waitTicks(5);
		}
		// the same, with the stand-in numbered like a real entity (a positive number)
		context.runOnClient(client -> {
			final Mob standIn = nanotechbody.form.MobCopyRules.standIn(client.player);
			if (standIn != null) {
				standIn.setId(900001);
			}
		});
		for (int i = 0; i < 12; i++) {
			context.takeScreenshot(String.format(Locale.ROOT, "emf131-pos-%02d", i));
			context.waitTicks(5);
		}
		// walking toward the camera, then turning the head
		for (int i = 0; i < 8; i++) {
			context.getInput().holdKeyFor(options -> options.keyUp, 5);
			context.takeScreenshot(String.format(Locale.ROOT, "emf131-walk-%02d", i));
		}
		context.getInput().lookAt(40.0F, 0.0F);
		context.waitTicks(5);
		context.takeScreenshot("emf131-turn");
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		server.runOnServer(s -> {
			for (int id : ids) {
				final net.minecraft.world.entity.Entity e = s.overworld().getEntity(id);
				if (e != null) {
					e.discard();
				}
			}
		});
		log(part, "done");
	}
}
