package nanotechbody.test;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import nanotechbody.form.EnergyRules;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.form.NanoForm;
import nanotechbody.hive.HiveCube;
import nanotechbody.hive.HivePiece;
import nanotechbody.hive.HiveSwarm;
import nanotechbody.net.NanoPayloads;
import nanotechbody.server.ChillServer;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

/**
 * 1.30.1: The Unbound fights back. Its spear (it follows you, locks, strikes: armor, Protection and a shield don't stop
 * it, Resistance and a block do; a nanite body it hits is shaken loose), its harder hits, and how much it threatens a
 * player set up like a well-equipped one (the maxed nanites with only the suit's own armor, Saturation II, costs off) next to the Warden.
 */
final class Gallery1301Parts {
	private Gallery1301Parts() {
	}

	private static void log(final String part, final String text) {
		System.out.println("[nanotech-test] " + part + ": " + text);
	}

	private static ServerPlayer player(final MinecraftServer s) {
		return s.getPlayerList().getPlayers().getFirst();
	}

	private static void tp(final TestServerContext server, final double x, final double y, final double z, final float yaw, final float pitch) {
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f %.1f %.1f", x, y, z, yaw, pitch));
	}

	// ---------------------------------------------------------------- what hits you, and how hard

	/**
	 * Every hit on the main player since the last reset: by damage type, how many and how much it really took off (the health
	 * it lost that tick, shared out by what came in: the game's own after-damage count is from before armor).
	 */
	private static final Map<String, float[]> TAKEN = new HashMap<>();
	private static final Map<String, Float> PENDING = new HashMap<>();
	private static volatile boolean counting;
	/** A 20-health player's health, healing as the real one does (its health set high so it never dies), and its lowest. */
	private static float virtual = 20.0F;
	private static float lowest = 20.0F;
	private static float lastHealth = -1.0F;
	private static long diedAt = -1L;
	private static long countFrom;
	private static boolean registered;

	private static void register() {
		if (registered) {
			return;
		}
		registered = true;
		net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (counting && entity instanceof ServerPlayer && !entity.isRemoved()) {
				final String kind = source.typeHolder().unwrapKey().map(k -> k.identifier().getPath()).orElse("?");
				PENDING.merge(kind, Math.max(0.01F, base), Float::sum);
				TAKEN.computeIfAbsent(kind, k -> new float[3])[0]++;
			}
		});
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(s -> {
			if (!counting || s.getPlayerList().getPlayers().isEmpty()) {
				return;
			}
			final ServerPlayer p = player(s);
			final float health = p.getHealth();
			if (!PENDING.isEmpty()) {
				final float drop = lastHealth >= 0.0F ? Math.max(0.0F, lastHealth - health) : 0.0F;
				float all = 0.0F;
				for (float raw : PENDING.values()) {
					all += raw;
				}
				for (Map.Entry<String, Float> e : PENDING.entrySet()) {
					final float real = drop * e.getValue() / all;
					final float[] row = TAKEN.computeIfAbsent(e.getKey(), k -> new float[3]);
					row[1] += real;
					row[2] = Math.max(row[2], real);
				}
				PENDING.clear();
			}
			if (lastHealth >= 0.0F) {
				virtual = Math.min(20.0F, virtual + (health - lastHealth));
				lowest = Math.min(lowest, virtual);
				if (virtual <= 0.0F && diedAt < 0L) {
					diedAt = s.overworld().getGameTime() - countFrom;
				}
			}
			lastHealth = health;
		});
	}

	private static void startCounting(final MinecraftServer s) {
		TAKEN.clear();
		PENDING.clear();
		virtual = 20.0F;
		lowest = 20.0F;
		lastHealth = -1.0F;
		diedAt = -1L;
		countFrom = s.overworld().getGameTime();
		counting = true;
	}

	private static String report(final MinecraftServer s, final int seconds) {
		counting = false;
		final StringBuilder out = new StringBuilder();
		float total = 0.0F;
		for (Map.Entry<String, float[]> e : TAKEN.entrySet()) {
			total += e.getValue()[1];
			out.append(String.format(Locale.ROOT, " [%s: %d hits, %.1f in all, at most %.1f]", e.getKey(), (int) e.getValue()[0], e.getValue()[1],
				e.getValue()[2]));
		}
		final ServerPlayer p = player(s);
		return String.format(Locale.ROOT, "%.1f taken in %d s (%.2f a second);%s; a 20-health you would have gone down to %.1f%s (armor %d,"
			+ " toughness %.0f)", total, seconds, total / seconds, out, lowest, diedAt >= 0L ? String.format(Locale.ROOT, " (DOWN after %.1f s)",
				diedAt / 20.0) : " (still up)", p.getArmorValue(), p.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
	}

	// ---------------------------------------------------------------- set-ups

	private static ItemStack enchanted(final MinecraftServer s, final net.minecraft.world.item.Item item, final ResourceKey<Enchantment> what,
		final int level) {
		final ItemStack stack = new ItemStack(item);
		stack.enchant(s.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).getOrThrow(what), level);
		return stack;
	}

	/** Lots of health (so nothing ends the test early: see virtual), healed, fed, no effects. */
	private static void sturdy(final ServerPlayer p) {
		p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024.0);
		p.setHealth(p.getMaxHealth());
		p.getFoodData().setFoodLevel(20);
		p.getFoodData().setSaturation(5.0F);
		p.removeAllEffects();
	}

	private static void plainHealth(final ServerPlayer p) {
		p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20.0);
		p.setHealth(20.0F);
	}

	/**
	 * The maxed nanites (/nanoworld max) taken in, the suit on with only its own armor (like iron where powers are
	 * free, with the suit's Protection IV), Saturation II for good, powers free.
	 */
	private static void adams(final TestServerContext server, final String part) {
		server.runCommand("nanoworld costs off");
		server.runCommand("advancement grant @a only nanotechbody:nanotech/part_of_you");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			p.getInventory().clearContent();
			for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
				p.setItemSlot(slot, ItemStack.EMPTY);
			}
			NanoServer.setForm(p, NanoAttachments.get(p).withForm(NanoForm.HUMAN).withAbsorbed(false).withChill(0L));
			final ItemStack max = nanotechbody.server.MaxNanites.make(s.registryAccess());
			p.setItemInHand(InteractionHand.MAIN_HAND, max);
			max.use(p.level(), p, InteractionHand.MAIN_HAND);
			p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			final StringBuilder worn = new StringBuilder();
			for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
				if (!p.getItemBySlot(slot).isEmpty()) {
					worn.append(" ").append(slot.getName()).append("=").append(p.getItemBySlot(slot).getItem());
					p.setItemSlot(slot, ItemStack.EMPTY);
				}
			}
			log(part, "worn after taking the maxed nanites in (taken off: only the suit's own armor, as a player has it):" + worn);
			NanoServer.setForm(p, NanoAttachments.get(p).withForm(NanoForm.HUMAN).withFeatures(NanoFeatures.ALL).withSuited(true).withChill(0L));
			sturdy(p);
		});
		server.runCommand("effect give @a minecraft:saturation infinite 1 true");
		server.runCommand("effect give @a minecraft:night_vision infinite 0 true");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			log(part, String.format(Locale.ROOT, "set up like a well-equipped player: nanites in %s, the suit on %s, armor %d (expect 15: the suit's own, as iron, powers"
				+ " free), Protection on the suit %d (expect 4), toughness %.0f, powers free %s", NanoAttachments.get(p).absorbed(),
				NanoAttachments.get(p).suited(), p.getArmorValue(), nanotechbody.form.SuitEnchants.level(p, nanotechbody.form.SuitEnchants.Part.ARMOR,
					Enchantments.PROTECTION), p.getAttributeValue(Attributes.ARMOR_TOUGHNESS), !EnergyRules.fair(p)));
		});
	}

	/** A plain survival player: no nanites, plain diamond armor, a full hunger bar, nothing else. */
	private static void plainDiamond(final TestServerContext server) {
		server.runCommand("nanoworld costs on");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			p.getInventory().clearContent();
			NanoServer.setForm(p, NanoAttachments.get(p).withForm(NanoForm.HUMAN).withAbsorbed(false).withSuited(false).withChill(0L));
			p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
			p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
			p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
			p.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
			sturdy(p);
		});
		server.runCommand("effect give @a minecraft:night_vision infinite 0 true");
	}

	/** The nearest Hive, its chunks loaded (from its north-east doorway, as a spectator), you in survival there. */
	private static BoundingBox arena(final ClientGameTestContext context, final TestServerContext server, final String part) {
		server.runCommand("gamemode spectator @a");
		server.runCommand("gamerule advance_time false");
		server.runCommand("time set noon");
		server.runCommand("difficulty normal");
		final BoundingBox box = Gallery129Parts.nearestHive(server, part);
		if (box == null) {
			return null;
		}
		final BlockPos middle = HivePiece.middle(box);
		tp(server, middle.getX() + 10.5, middle.getY(), middle.getZ() - 10.5, 45.0F, 0.0F);
		context.waitTicks(260);
		server.runCommand("kill @e[type=minecraft:warden]");
		server.runCommand("gamemode survival @a");
		return box;
	}

	private static void wake(final ClientGameTestContext context, final TestServerContext server, final BoundingBox box) {
		final BlockPos middle = HivePiece.middle(box);
		quiet(server, middle);
		tp(server, middle.getX() + 3.3, middle.getY(), middle.getZ() - 3.3, 45.0F, -12.0F);
		context.waitTicks(10);
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			// (an earlier test may have used this Hive's jars: four jars on the pedestals again, and it rises)
			if (Gallery129Parts.boss(level, middle) == null) {
				for (int k = 0; k < 4; k++) {
					level.setBlockAndUpdate(HivePiece.jar(box, k), nanotechbody.bloom.Bloom.GLIMMER_JAR.defaultBlockState());
				}
				nanotechbody.hive.HiveRules.rise(level, box);
			}
		});
		context.waitTicks(HiveSwarm.RISE + 20);
		quiet(server, middle);
		server.runOnServer(s -> {
			final HiveSwarm boss = Gallery129Parts.boss(s.overworld(), middle);
			log("wake", boss == null ? "NO BOSS" : String.format(Locale.ROOT, "risen: %s, %.0f of %.0f, its target you: %s",
				Gallery129Parts.modeName(boss.mode()), boss.getHealth(), boss.getMaxHealth(), boss.getTarget() == player(s)));
		});
	}

	/** Nothing but you and its boss near the arena (its guards, a Nanite Swarm or a Sentry, would muddle what hits you). */
	private static void quiet(final TestServerContext server, final BlockPos middle) {
		server.runCommand(String.format(Locale.ROOT, "execute positioned %d %d %d run kill @e[type=!minecraft:player,type=!nanotechbody:hive_swarm,distance=..48]",
			middle.getX(), middle.getY(), middle.getZ()));
	}

	/** Stand still four blocks from the middle, looking at it, for this long (back there now and then, if knocked away). */
	private static void standFor(final ClientGameTestContext context, final TestServerContext server, final BlockPos middle, final int ticks) {
		for (int t = 0; t < ticks; t += 20) {
			context.waitTicks(20);
			if (t % 200 == 0) {
				quiet(server, middle);
			}
			tp(server, middle.getX() + 3.3, middle.getY(), middle.getZ() - 3.3, 45.0F, -12.0F);
			server.runOnServer(s -> {
				final HiveSwarm boss = Gallery129Parts.boss(s.overworld(), middle);
				if (boss != null) {
					player(s).lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, boss.getBoundingBox().getCenter());
				}
			});
		}
	}

	/** Keep moving round the middle (a sprint, four blocks out), the way round turning back now and then. */
	private static void circleFor(final ClientGameTestContext context, final TestServerContext server, final BlockPos middle, final int ticks) {
		final double[] a = {0.0};
		final double[] way = {1.0};
		for (int t = 0; t < ticks; t += 2) {
			context.waitTicks(2);
			if (t % 200 == 0) {
				quiet(server, middle);
			}
			if (t % 100 == 0 && t > 0) {
				way[0] = -way[0];
			}
			a[0] += way[0] * 2 * 0.28 / 4.0;
			tp(server, middle.getX() + 0.5 + Math.cos(a[0]) * 4.0, middle.getY(), middle.getZ() + 0.5 + Math.sin(a[0]) * 4.0,
				(float) Math.toDegrees(a[0]) + (way[0] > 0 ? 0.0F : 180.0F), -10.0F);
		}
	}

	// ---------------------------------------------------------------- the spear

	/**
	 * (NANOTECH_WORLD=normal NANOTECH_ONLY=spear1301) The spear in a real Hive, on Normal: how long it follows you and how
	 * long it's locked; what it takes off a player in netherite with Protection IV (12: armor and Protection don't count), with
	 * Resistance II (7.2), behind a raised shield (12); stepping aside once it's locked, and a block in the way (no hit);
	 * shaken loose (the shield wall comes down, thrusters cut out to the glider; it holds whatever the world's chill setting,
	 * water and fire don't end it; 2.5 seconds); and the harder hits (a dive, the cubes).
	 */
	static void spear(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "spear1301";
		register();
		final BoundingBox box = arena(context, server, part);
		if (box == null) {
			log(part, "done");
			return;
		}
		final BlockPos middle = HivePiece.middle(box);
		final double mx = middle.getX() + 0.5;
		final double mz = middle.getZ() + 0.5;
		final double y = middle.getY();
		server.runCommand("nanoworld costs on");
		server.runCommand("nanoworld chill on");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			p.getInventory().clearContent();
			p.setItemSlot(EquipmentSlot.HEAD, enchanted(s, Items.NETHERITE_HELMET, Enchantments.PROTECTION, 4));
			p.setItemSlot(EquipmentSlot.CHEST, enchanted(s, Items.NETHERITE_CHESTPLATE, Enchantments.PROTECTION, 4));
			p.setItemSlot(EquipmentSlot.LEGS, enchanted(s, Items.NETHERITE_LEGGINGS, Enchantments.PROTECTION, 4));
			p.setItemSlot(EquipmentSlot.FEET, enchanted(s, Items.NETHERITE_BOOTS, Enchantments.PROTECTION, 4));
			NanoServer.setForm(p, NanoAttachments.get(p).withForm(NanoForm.HUMAN).withAbsorbed(true).withStarterGiven().withFeatures(NanoFeatures.ALL)
				.withSuited(false).withChill(0L));
			NanoAttachments.setEnergy(p, EnergyRules.MAX);
			sturdy(p);
		});
		server.runCommand("effect give @a minecraft:night_vision infinite 0 true");
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, true);
			client.options.setCameraType(CameraType.FIRST_PERSON);
		});
		wake(context, server, box);
		server.runOnServer(s -> {
			final HiveSwarm boss = Gallery129Parts.boss(s.overworld(), middle);
			log(part, boss == null ? "NO BOSS" : String.format(Locale.ROOT, "risen: %s, %.0f of %.0f health (expect 400), armor %.0f (expect 6)",
				Gallery129Parts.modeName(boss.mode()), boss.getHealth(), boss.getMaxHealth(), boss.getAttributeValue(Attributes.ARMOR)));
		});

		// 1. standing still in netherite with Protection IV: the whole spear lands
		spearAt(context, server, middle, part, "netherite, Protection IV everywhere, nothing else (expect 12.0: armor and Protection don't count)", 0);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final long now = s.overworld().getGameTime();
			log(part, String.format(Locale.ROOT, "shaken loose: %s, chilled %s, for %d ticks more (expect about 50 less what's gone by)",
				NanoAttachments.loose(p), NanoAttachments.get(p).chilled(), NanoAttachments.get(p).chillEnds() - now));
		});
		context.waitTicks(4);
		context.takeScreenshot("spear1301-shaken-loose-hud");
		context.waitTicks(60);
		server.runOnServer(s -> log(part, "60 ticks on: shaken loose " + NanoAttachments.loose(player(s)) + ", chilled "
			+ NanoAttachments.get(player(s)).chilled() + " (expect false, false)"));

		// 2. with Resistance II: 40% off, as with the Warden's sonic boom
		server.runCommand("effect give @a minecraft:resistance 60 1 true");
		spearAt(context, server, middle, part, "the same, with Resistance II (expect 7.2)", 0);
		server.runCommand("effect clear @a minecraft:resistance");
		context.waitTicks(60);

		// 3. behind a raised shield: it goes through
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
			p.startUsingItem(InteractionHand.OFF_HAND);
		});
		spearAt(context, server, middle, part, "the same, a shield raised (expect 12.0: a shield doesn't stop it)", 1);
		server.runOnServer(s -> {
			player(s).stopUsingItem();
			player(s).setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
		});
		context.waitTicks(60);

		// 4. stepping aside once it's locked
		spearAt(context, server, middle, part, "stepping 3 blocks aside once it's locked (expect no hit)", 2);
		context.waitTicks(60);

		// 5. a block in the way
		spearAt(context, server, middle, part, "a wall of stone between, once it's locked (expect no hit, and it stops at the stone)", 3);
		context.waitTicks(60);

		// 6. shaken loose out of the shield wall (powers free; and with the world's chill off: it isn't the cold)
		server.runCommand("nanoworld costs off");
		server.runCommand("nanoworld chill off");
		tp(server, mx + 3.3, y, mz - 3.3, 45.0F, 0.0F);
		context.waitTicks(5);
		context.runOnClient(client -> ClientPlayNetworking.send(new NanoPayloads.Action(NanoPayloads.Action.WALL)));
		context.waitTicks(10);
		server.runOnServer(s -> log(part, "the shield wall up: " + NanoAttachments.get(player(s)).form()));
		spearAt(context, server, middle, part, "in the shield wall, powers free, the chill off for the world (expect 0.0 taken: the wall soaks it)", 4);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			log(part, "after it: " + NanoAttachments.get(p).form() + " (expect HUMAN: the wall came down), shaken loose " + NanoAttachments.loose(p)
				+ " (expect true, with the chill off), chilled " + NanoAttachments.get(p).chilled());
		});
		context.runOnClient(client -> ClientPlayNetworking.send(new NanoPayloads.Action(NanoPayloads.Action.WALL)));
		context.waitTicks(5);
		server.runOnServer(s -> log(part, "the wall again at once: " + NanoAttachments.get(player(s)).form() + " (expect HUMAN: still shaken loose)"));
		// water and fire don't end it (they would a chill)
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			p.setRemainingFireTicks(40);
			ChillServer.tick(p);
			log(part, "on fire: still shaken loose " + NanoAttachments.loose(p) + " (expect true)");
			p.clearFire();
		});
		context.waitTicks(60);
		context.runOnClient(client -> ClientPlayNetworking.send(new NanoPayloads.Action(NanoPayloads.Action.WALL)));
		context.waitTicks(10);
		server.runOnServer(s -> log(part, "60 ticks on, the wall again: " + NanoAttachments.get(player(s)).form() + " (expect WALL)"));
		context.runOnClient(client -> ClientPlayNetworking.send(new NanoPayloads.Action(NanoPayloads.Action.WALL)));
		server.runCommand("nanoworld chill on");
		server.runCommand("nanoworld costs on");
		context.waitTicks(10);

		// 7. on thrusters in the air: they cut out to the glider
		tp(server, mx + 3.3, y + 4.0, mz - 3.3, 45.0F, 0.0F);
		server.runOnServer(s -> NanoServer.setForm(player(s), NanoAttachments.get(player(s)).withForm(NanoForm.THRUST)));
		spearAt(context, server, middle, part, "on thrusters, 4 blocks up (expect 12.0)", 5);
		server.runOnServer(s -> log(part, "after it: " + NanoAttachments.get(player(s)).form() + " (expect GLIDER), fall flying "
			+ player(s).isFallFlying()));
		context.waitTicks(40);
		server.runOnServer(s -> NanoServer.setForm(player(s), NanoAttachments.get(player(s)).withForm(NanoForm.HUMAN)));

		// 8. the harder hits: a dive and the cubes, on the same netherite with Protection IV, for 20 seconds (no spear)
		server.runOnServer(s -> {
			final HiveSwarm boss = Gallery129Parts.boss(s.overworld(), middle);
			if (boss != null) {
				boss.spearLater();
			}
			startCounting(s);
		});
		final int dives = HiveSwarm.dives;
		final int diveHits = HiveSwarm.diveHits;
		final int cubes = HiveCube.hits;
		standFor(context, server, middle, 400);
		server.runOnServer(s -> log(part, String.format(Locale.ROOT, "20 seconds, no spear: dives %d (hit %d), cubes that hit %d; %s",
			HiveSwarm.dives - dives, HiveSwarm.diveHits - diveHits, HiveCube.hits - cubes, report(s, 20))));
		server.runOnServer(s -> {
			plainHealth(player(s));
			for (HiveSwarm swarm : Gallery129Parts.swarms(s.overworld(), middle)) {
				swarm.discard();
			}
		});
		server.runCommand("effect clear @a");
		context.runOnClient(client -> ActionScreenshots.setHud(client, false));
		log(part, "done");
	}

	/**
	 * One spear at the player, watched tick by tick: when it starts, when it locks, when it strikes, what it took off.
	 * How: 0 stand still, 1 the same (a shield up), 2 step 3 blocks aside once it's locked, 3 a stone wall put between once
	 * it's locked, 4 stand still (in the shield wall), 5 hold still in the air (on thrusters).
	 */
	private static void spearAt(final ClientGameTestContext context, final TestServerContext server, final BlockPos middle, final String part,
		final String what, final int how) {
		final double mx = middle.getX() + 0.5;
		final double mz = middle.getZ() + 0.5;
		final double y = middle.getY();
		final int lances = HiveSwarm.lances;
		final int hits = HiveSwarm.lanceHits;
		final int[] seen = {-1, -1, 0};
		final float[] health = new float[1];
		final Vec3[] at = new Vec3[1];
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final HiveSwarm boss = Gallery129Parts.boss(s.overworld(), middle);
			at[0] = p.position();
			if (boss != null) {
				boss.setTarget(p);
				boss.spearNow();
			}
			HiveSwarm.lanceTook = -1.0F;
		});
		for (int t = 0; t < 140 && HiveSwarm.lances == lances; t++) {
			context.waitTicks(1);
			final int tick = t;
			server.runOnServer(s -> {
				final ServerPlayer p = player(s);
				final HiveSwarm boss = Gallery129Parts.boss(s.overworld(), middle);
				if (how == 5) {
					p.setDeltaMovement(Vec3.ZERO);
				}
				p.setInvulnerableTime(0); // (an earlier cube's hit mustn't take the edge off the spear's)
				if (boss == null) {
					return;
				}
				if (boss.mode() == HiveSwarm.CHARGING) {
					if (seen[0] < 0) {
						seen[0] = tick;
						health[0] = p.getHealth();
					}
					if (boss.shownTicks() >= 0 && tick - seen[0] == HiveSwarm.LANCE_AIM + 2 && seen[2] == 0) {
						seen[2] = 1;
						final Vec3 c = boss.getBoundingBox().getCenter();
						final Vec3 to = p.getBoundingBox().getCenter().subtract(c);
						final Vec3 side = new Vec3(-to.z, 0.0, to.x).normalize();
						if (how == 2) {
							p.teleportTo(p.getX() + side.x * 3.0, p.getY(), p.getZ() + side.z * 3.0);
						} else if (how == 3) {
							final Vec3 half = c.add(to.scale(0.6));
							final BlockPos wall = BlockPos.containing(half);
							for (int dx = -1; dx <= 1; dx++) {
								for (int dy = -1; dy <= 1; dy++) {
									for (int dz = -1; dz <= 1; dz++) {
										if (s.overworld().getBlockState(wall.offset(dx, dy, dz)).isAir()) {
											s.overworld().setBlockAndUpdate(wall.offset(dx, dy, dz), Blocks.STONE.defaultBlockState());
										}
									}
								}
							}
							at[0] = Vec3.atCenterOf(wall);
						}
					}
				}
			});
		}
		context.waitTicks(1);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			log(part, String.format(Locale.ROOT, "spear, %s: it started aiming at tick %d, struck %s, hit %d, took %.1f off you (health %.1f -> %.1f); %s",
				what, seen[0], HiveSwarm.lances > lances ? "yes" : "NO", HiveSwarm.lanceHits - hits, Math.max(0.0F, HiveSwarm.lanceTook),
				health[0], p.getHealth(), HiveSwarm.lanceTrace));
			if (how == 3 && at[0] != null) {
				// (the stone taken away again)
				final BlockPos wall = BlockPos.containing(at[0]);
				for (BlockPos b : BlockPos.betweenClosed(wall.offset(-1, -1, -1), wall.offset(1, 1, 1))) {
					if (s.overworld().getBlockState(b).is(Blocks.STONE)) {
						s.overworld().setBlockAndUpdate(b, Blocks.AIR.defaultBlockState());
					}
				}
			}
			p.setHealth(p.getMaxHealth());
		});
		if (how != 5) {
			tp(server, mx + 3.3, y, mz - 3.3, 45.0F, -12.0F);
		}
	}

	// ---------------------------------------------------------------- how much it threatens you

	/**
	 * (NANOTECH_WORLD=normal NANOTECH_ONLY=threat1301) On Normal: a minute in The Unbound's arena set up like a well-equipped player (standing
	 * still; then moving), the same against the pieces it splits into; and a plain player in diamond armor, standing still and
	 * moving. What hit you and how hard, and how low a 20-health you would have got.
	 */
	static void threat(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "threat1301";
		register();
		final BoundingBox box = arena(context, server, part);
		if (box == null) {
			log(part, "done");
			return;
		}
		final BlockPos middle = HivePiece.middle(box);
		adams(server, part);
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, false);
			client.options.setCameraType(CameraType.FIRST_PERSON);
		});
		wake(context, server, box);
		// standing still, a minute
		server.runOnServer(Gallery1301Parts::startCounting);
		final int lances = HiveSwarm.lances;
		final int dives = HiveSwarm.dives;
		standFor(context, server, middle, 1200);
		server.runOnServer(s -> log(part, String.format(Locale.ROOT, "a well-equipped player, standing still, The Unbound whole (spears %d, dives %d): %s",
			HiveSwarm.lances - lances, HiveSwarm.dives - dives, report(s, 60))));
		server.runOnServer(s -> player(s).setHealth(player(s).getMaxHealth()));
		// moving, a minute
		server.runOnServer(Gallery1301Parts::startCounting);
		final int lances2 = HiveSwarm.lances;
		final int dives2 = HiveSwarm.dives;
		circleFor(context, server, middle, 1200);
		server.runOnServer(s -> log(part, String.format(Locale.ROOT, "a well-equipped player, moving round, The Unbound whole (spears %d, dives %d): %s",
			HiveSwarm.lances - lances2, HiveSwarm.dives - dives2, report(s, 60))));
		server.runOnServer(s -> player(s).setHealth(player(s).getMaxHealth()));
		// its three pieces, 30 seconds standing still
		server.runOnServer(s -> {
			final HiveSwarm boss = Gallery129Parts.boss(s.overworld(), middle);
			if (boss != null) {
				boss.setHealth(HiveSwarm.WHOLE * 0.5F + 2.0F);
				boss.setInvulnerableTime(0);
				boss.hurtServer(s.overworld(), s.overworld().damageSources().magic(), 4.0F);
			}
		});
		context.waitTicks(30);
		server.runOnServer(Gallery1301Parts::startCounting);
		standFor(context, server, middle, 600);
		server.runOnServer(s -> log(part, String.format(Locale.ROOT, "a well-equipped player, standing still among its %d pieces: %s",
			Gallery129Parts.swarms(s.overworld(), middle).size(), report(s, 30))));
		server.runOnServer(s -> {
			for (HiveSwarm swarm : Gallery129Parts.swarms(s.overworld(), middle)) {
				swarm.discard();
			}
			player(s).setHealth(player(s).getMaxHealth());
		});
		// a plain player in diamond armor, standing still, a minute (its boss back first)
		server.runOnServer(s -> player(s).setHealth(player(s).getMaxHealth()));
		plainDiamond(server);
		wake(context, server, box);
		server.runOnServer(Gallery1301Parts::startCounting);
		standFor(context, server, middle, 1200);
		server.runOnServer(s -> log(part, "plain diamond armor, no nanites, nothing else, standing still, The Unbound whole: " + report(s, 60)));
		server.runOnServer(s -> player(s).setHealth(player(s).getMaxHealth()));
		server.runOnServer(Gallery1301Parts::startCounting);
		circleFor(context, server, middle, 1200);
		server.runOnServer(s -> log(part, "plain diamond armor, no nanites, nothing else, moving round, The Unbound whole: " + report(s, 60)));
		server.runOnServer(s -> {
			for (HiveSwarm swarm : Gallery129Parts.swarms(s.overworld(), middle)) {
				swarm.discard();
			}
			plainHealth(player(s));
		});
		server.runCommand("effect clear @a");
		server.runCommand("nanoworld costs on");
		log(part, String.format(Locale.ROOT, "(1.31.0) heals The Unbound stopped (shaken loose) %d, halved (near it) %d",
			nanotechbody.hive.HiveRules.healsStopped, nanotechbody.hive.HiveRules.healsHalved));
		log(part, "done");
	}

	// ---------------------------------------------------------------- pictures

	/** A fixed camera at (x, y, z) looking at (tx, ty, tz). */
	private static void lookFrom(final double x, final double y, final double z, final Vec3 at) {
		final double dx = at.x - x;
		final double dy = at.y - y;
		final double dz = at.z - z;
		final float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
		final float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
		FixedCamera.set(x, y, z, yaw, pitch);
	}

	/**
	 * (NANOTECH_WORLD=normal NANOTECH_ONLY=pics1301) The spear, from the side: The Unbound pulled in tight with the thin line
	 * following you, the bright line once it's locked, the strike; and your screen shaken loose (the scattered cubes under the
	 * energy bar).
	 */
	static void pictures(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "pics1301";
		final BoundingBox box = arena(context, server, part);
		if (box == null) {
			log(part, "done");
			return;
		}
		final BlockPos middle = HivePiece.middle(box);
		server.runCommand("nanoworld costs on");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			p.getInventory().clearContent();
			p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
			p.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
			p.setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);
			p.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
			NanoServer.setForm(p, NanoAttachments.get(p).withForm(NanoForm.HUMAN).withAbsorbed(true).withStarterGiven().withFeatures(NanoFeatures.ALL)
				.withSuited(true).withChill(0L));
			NanoAttachments.setEnergy(p, EnergyRules.MAX);
			plainHealth(p);
		});
		server.runCommand("effect give @a minecraft:resistance infinite 4 true");
		server.runCommand("effect give @a minecraft:night_vision infinite 0 true");
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, false);
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			nanotechbody.client.NanoSettings.hints = false;
			nanotechbody.client.NanoSettings.firstSteps |= nanotechbody.client.look.FirstSteps.FINISHED;
		});
		wake(context, server, box);
		final String[] names = {"pics1301-1-aiming", "pics1301-2-locked", "pics1301-3-strike"};
		for (int round = 0; round < 2; round++) {
			final int r = round;
			final int lances = HiveSwarm.lances;
			final int[] at = {-1};
			server.runOnServer(s -> {
				final HiveSwarm boss = Gallery129Parts.boss(s.overworld(), middle);
				if (boss != null) {
					boss.setTarget(player(s));
					boss.spearNow();
				}
			});
			for (int t = 0; t < 160; t++) {
				context.waitTicks(1);
				final int[] mode = new int[2];
				final Vec3[] spot = new Vec3[2];
				server.runOnServer(s -> {
					final HiveSwarm boss = Gallery129Parts.boss(s.overworld(), middle);
					if (boss != null) {
						mode[0] = boss.mode();
						mode[1] = boss.mode() == HiveSwarm.CHARGING ? boss.shownTicks() : -1;
						spot[0] = boss.getBoundingBox().getCenter();
						spot[1] = player(s).getBoundingBox().getCenter();
					}
				});
				if (mode[0] == HiveSwarm.CHARGING && at[0] < 0) {
					at[0] = t;
					// (the camera off to one side of the line between it and you, a little above, looking at the middle of it, and
					// inside the arena's dome: of the two sides, the one nearer the arena's middle, no more than 7 blocks out from it)
					final Vec3 mid = spot[0].add(spot[1]).scale(0.5);
					final Vec3 way = spot[1].subtract(spot[0]);
					Vec3 side = new Vec3(-way.z, 0.0, way.x).normalize();
					final Vec3 home = Vec3.atBottomCenterOf(middle);
					if (mid.add(side.scale(6.0)).distanceTo(home) > mid.add(side.scale(-6.0)).distanceTo(home)) {
						side = side.scale(-1.0);
					}
					Vec3 cam = mid.add(side.scale(r == 0 ? 6.0 : 5.0));
					final Vec3 out = new Vec3(cam.x - home.x, 0.0, cam.z - home.z);
					if (out.length() > 7.0) {
						cam = home.add(out.normalize().scale(7.0));
					}
					cam = new Vec3(cam.x, home.y + 2.2, cam.z);
					lookFrom(cam.x, cam.y, cam.z, mid);
				}
				if (at[0] >= 0) {
					final int in = t - at[0];
					if (in == 12 && r == 0) {
						context.takeScreenshot(names[0]);
					}
					if (in == HiveSwarm.LANCE_AIM + 6) {
						context.takeScreenshot(r == 0 ? names[1] : names[1] + "-b");
					}
				}
				if (HiveSwarm.lances > lances) {
					context.waitTicks(1);
					context.takeScreenshot(r == 0 ? names[2] : names[2] + "-b");
					break;
				}
			}
			FixedCamera.active = false;
			context.waitTicks(80);
		}
		// your screen, shaken loose (first person, the screen as you'd see it; chat out of the way)
		server.runCommand("effect clear @a minecraft:resistance");
		server.runCommand("effect give @a minecraft:resistance infinite 2 true");
		context.runOnClient(client -> {
			client.options.setCameraType(CameraType.FIRST_PERSON);
			ActionScreenshots.setHud(client, true);
			client.gui.hud.getChat().clearMessages(false);
		});
		final int lances = HiveSwarm.lances;
		server.runOnServer(s -> {
			final HiveSwarm boss = Gallery129Parts.boss(s.overworld(), middle);
			if (boss != null) {
				boss.setTarget(player(s));
				boss.spearNow();
			}
		});
		for (int t = 0; t < 160 && HiveSwarm.lances == lances; t++) {
			context.waitTicks(1);
		}
		context.waitTicks(5);
		context.runOnClient(client -> client.gui.hud.getChat().clearMessages(false));
		context.waitTicks(1);
		context.takeScreenshot("pics1301-4-shaken-loose");
		context.runOnClient(client -> ActionScreenshots.setHud(client, false));
		server.runOnServer(s -> {
			for (HiveSwarm swarm : Gallery129Parts.swarms(s.overworld(), middle)) {
				swarm.discard();
			}
			plainHealth(player(s));
		});
		server.runCommand("effect clear @a");
		log(part, "done");
	}

	// ---------------------------------------------------------------- (1.31.0) the Warden, in survival

	/**
	 * (NANOTECH_ONLY=warden131) The Warden in survival: survival on Normal, well-equipped (the maxed nanites, the
	 * suit's own armor, Saturation II, powers free), /summon it and hit it once; then a minute standing still near it, and a
	 * minute keeping away. What it did to you, to set beside The Unbound's (threat1301).
	 */
	static void warden(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "warden131";
		register();
		final int x = -70000;
		final int y = ActionScreenshots.GROUND;
		server.runCommand(String.format(Locale.ROOT, "tp @a %d.5 %d 0.5 0 0", x, y));
		context.waitTicks(30);
		server.runCommand("fill " + (x - 24) + " " + (y - 1) + " -24 " + (x + 24) + " " + (y - 1) + " 24 minecraft:deepslate");
		server.runCommand("fill " + (x - 24) + " " + y + " -24 " + (x + 24) + " " + (y + 12) + " 24 minecraft:air");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("difficulty normal");
		server.runCommand("gamemode survival @a");
		server.runCommand("time set midnight");
		adams(server, part);
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, false);
			client.options.setCameraType(CameraType.FIRST_PERSON);
		});
		server.runCommand(String.format(Locale.ROOT, "summon minecraft:warden %d.5 %d 4.5", x, y));
		context.waitTicks(20);
		final int[] id = {-1};
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final java.util.List<net.minecraft.world.entity.monster.warden.Warden> found = s.overworld().getEntitiesOfClass(
				net.minecraft.world.entity.monster.warden.Warden.class, p.getBoundingBox().inflate(24.0));
			if (found.isEmpty()) {
				log(part, "no Warden came");
				return;
			}
			final net.minecraft.world.entity.monster.warden.Warden warden = found.getFirst();
			id[0] = warden.getId();
			p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, warden.getEyePosition());
			p.attack(warden);
			log(part, String.format(Locale.ROOT, "hit it once (%s): its health %.0f of %.0f, angry at you %s", p.gameMode.getGameModeForPlayer(),
				warden.getHealth(), warden.getMaxHealth(), warden.getTarget() == p || warden.getAngerManagement().getActiveEntity().orElse(null) == p));
		});
		if (id[0] < 0) {
			log(part, "done");
			return;
		}
		// a minute standing still where you hit it
		server.runOnServer(Gallery1301Parts::startCounting);
		for (int t = 0; t < 1200; t += 20) {
			context.waitTicks(20);
			tp(server, x + 0.5, y, 0.5, 0.0F, 0.0F);
		}
		server.runOnServer(s -> log(part, "a well-equipped player, standing still by the Warden: " + report(s, 60)));
		server.runOnServer(s -> player(s).setHealth(player(s).getMaxHealth()));
		// a minute keeping 12 blocks away from it (its sonic boom reaches)
		server.runOnServer(Gallery1301Parts::startCounting);
		for (int t = 0; t < 1200; t += 20) {
			context.waitTicks(20);
			server.runOnServer(s -> {
				final net.minecraft.world.entity.Entity w = s.overworld().getEntity(id[0]);
				final ServerPlayer p = player(s);
				if (w != null) {
					final net.minecraft.world.phys.Vec3 away = p.position().subtract(w.position()).multiply(1.0, 0.0, 1.0);
					final net.minecraft.world.phys.Vec3 to = w.position().add(away.lengthSqr() < 1.0E-4 ? new net.minecraft.world.phys.Vec3(12.0, 0.0, 0.0)
						: away.normalize().scale(12.0));
					p.teleportTo(Math.max(x - 22, Math.min(x + 22, to.x)), y, Math.max(-22, Math.min(22, to.z)));
				}
			});
		}
		server.runOnServer(s -> log(part, "a well-equipped player, keeping 12 blocks from the Warden: " + report(s, 60)));
		server.runOnServer(s -> {
			plainHealth(player(s));
			final net.minecraft.world.entity.Entity w = s.overworld().getEntity(id[0]);
			if (w != null) {
				w.discard();
			}
		});
		server.runCommand("effect clear @a");
		server.runCommand("nanoworld costs on");
		server.runCommand("time set noon");
		log(part, "done");
	}
}
