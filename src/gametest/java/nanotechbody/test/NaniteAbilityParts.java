package nanotechbody.test;

import java.util.List;
import java.util.function.Supplier;
import nanotechbody.form.NanoForm;
import nanotechbody.item.NanoItems;
import nanotechbody.mob.NaniteAbilities;
import nanotechbody.mob.NaniteEggs;
import nanotechbody.mob.NaniteMobs;
import nanotechbody.mob.NaniteSwarm;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import net.minecraft.world.entity.projectile.throwableitemprojectile.AbstractThrownPotion;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Every nanite mob ability (NANOTECH_ONLY=abilities), checked on the server: each one is set up, made to happen, and
 * what came of it printed with OK or FAIL. Chances are switched to always (NaniteAbilities.always) so nothing waits on luck.
 */
final class NaniteAbilityParts {
	private NaniteAbilityParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -19600;
	private static int failures;

	private static void check(final String what, final boolean ok, final String detail) {
		if (!ok) {
			failures++;
		}
		System.out.println("[nanotech-test] abilities: " + (ok ? "OK   " : "FAIL ") + what + " (" + detail + ")");
	}

	private static <T extends Mob> T mob(final ServerLevel level, final EntityType<T> type, final double x, final double y, final double z,
		final boolean nanite, final boolean ai) {
		final T mob = type.create(level, EntitySpawnReason.COMMAND);
		mob.snapTo(x, y, z, 0.0F, 0.0F);
		mob.setNoAi(!ai);
		mob.setPersistenceRequired();
		mob.addTag("abilities");
		level.addFreshEntity(mob);
		if (nanite) {
			NaniteMobs.set(mob, true);
		}
		return mob;
	}

	private static <T extends Entity> List<T> near(final ServerLevel level, final Class<T> type, final Vec3 at, final double reach) {
		return level.getEntitiesOfClass(type, new AABB(at, at).inflate(reach));
	}

	private static void clear(final MinecraftServer s) {
		for (Entity e : s.overworld().getEntitiesOfClass(Entity.class, new AABB(X - 40, GROUND - 10, -40, X + 40, GROUND + 30, 40),
			e -> !(e instanceof ServerPlayer))) {
			e.discard();
		}
	}

	/** One check that needs a few ticks: set up on the server, wait, then look. */
	private static void step(final ClientGameTestContext context, final TestServerContext server, final java.util.function.Consumer<MinecraftServer> setUp,
		final int ticks, final java.util.function.Consumer<MinecraftServer> look) {
		server.runOnServer(setUp::accept);
		context.waitTicks(ticks);
		server.runOnServer(look::accept);
	}

	static void abilities(final ClientGameTestContext context, final TestServerContext server) {
		failures = 0;
		server.runCommand("tp @a " + (X + 0.5) + " " + GROUND + " 0.5 0 0");
		context.waitTicks(20);
		server.runCommand("fill " + (X - 30) + " " + GROUND + " -30 " + (X + 30) + " " + (GROUND + 20) + " 30 minecraft:air");
		server.runCommand("fill " + (X - 30) + " " + (GROUND - 1) + " -30 " + (X + 30) + " " + (GROUND - 1) + " 30 minecraft:grass_block");
		server.runCommand("time set noon");
		server.runCommand("difficulty normal");
		server.runCommand("gamerule mob_drops true");
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runOnServer(s -> {
			NaniteAbilities.always = true;
			clear(s);
			s.getPlayerList().getPlayers().get(0).setGameMode(GameType.SURVIVAL);
		});
		final double cx = X + 0.5;
		final double gy = GROUND;

		// --- Seed Nanites make a cow a nanite cow; a bucket on it gives Nanite Milk, which keeps good effects
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final ServerPlayer player = s.getPlayerList().getPlayers().get(0);
			final var cow = mob(level, EntityTypes.COW, cx + 2, gy, 0.5, false, false);
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(NanoItems.SEED_NANITES, 3));
			UseEntityCallback.EVENT.invoker().interact(player, level, InteractionHand.MAIN_HAND, cow, null);
			check("Seed Nanites on a cow", NaniteMobs.is(cow) && player.getMainHandItem().getCount() == 2,
				"nanite " + NaniteMobs.is(cow) + ", seeds left " + player.getMainHandItem().getCount());
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
			UseEntityCallback.EVENT.invoker().interact(player, level, InteractionHand.MAIN_HAND, cow, null);
			final ItemStack milk = player.getMainHandItem();
			check("Nanite Milk from a nanite cow", NaniteAbilities.isNaniteMilk(milk), milk.toString());
			player.addEffect(new MobEffectInstance(MobEffects.SPEED, 600, 1));
			player.addEffect(new MobEffectInstance(MobEffects.POISON, 600, 0));
			milk.finishUsingItem(level, player);
			check("Nanite Milk takes poison, keeps speed", player.hasEffect(MobEffects.SPEED) && !player.hasEffect(MobEffects.POISON),
				"speed " + player.hasEffect(MobEffects.SPEED) + ", poison " + player.hasEffect(MobEffects.POISON));
			final var boss = mob(level, EntityTypes.WARDEN, cx - 6, gy, 6.5, false, false);
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(NanoItems.SEED_NANITES, 1));
			UseEntityCallback.EVENT.invoker().interact(player, level, InteractionHand.MAIN_HAND, boss, null);
			check("Seed Nanites don't take on a warden", !NaniteMobs.is(boss) && player.getMainHandItem().getCount() == 1, "nanite " + NaniteMobs.is(boss));
			boss.discard();
		});

		// --- nanite spawn egg; two nanite parents have a nanite baby
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final ItemStack egg = NaniteEggs.of(new ItemStack(Items.PIG_SPAWN_EGG));
			final Entity hatched = EntityTypes.PIG.spawn(level, egg, null, BlockPos.containing(cx - 3, gy, -3.5), EntitySpawnReason.SPAWN_ITEM_USE, true, false);
			check("Nanite spawn egg hatches a nanite pig", hatched != null && NaniteMobs.is(hatched) && NaniteEggs.isNanite(egg), String.valueOf(hatched));
			final ItemStack plain = new ItemStack(Items.PIG_SPAWN_EGG);
			final Entity plainPig = EntityTypes.PIG.spawn(level, plain, null, BlockPos.containing(cx - 5, gy, -3.5), EntitySpawnReason.SPAWN_ITEM_USE, true, false);
			check("A plain spawn egg hatches a plain pig", plainPig != null && !NaniteMobs.is(plainPig), String.valueOf(plainPig));
			check("Nanite spawn eggs for many mobs", NaniteEggs.all().size() > 50, NaniteEggs.all().size() + " eggs");
			final var a = mob(level, EntityTypes.SHEEP, cx + 6, gy, 6.5, true, false);
			final var b = mob(level, EntityTypes.SHEEP, cx + 7, gy, 6.5, true, false);
			final int before = near(level, net.minecraft.world.entity.animal.sheep.Sheep.class, a.position(), 4.0).size();
			a.spawnChildFromBreeding(level, b);
			final var lambs = near(level, net.minecraft.world.entity.animal.sheep.Sheep.class, a.position(), 4.0).stream().filter(e -> e.isBaby()).toList();
			check("Two nanite sheep have a nanite lamb", !lambs.isEmpty() && NaniteMobs.is(lambs.get(0)), "sheep " + before + " -> lambs " + lambs.size());
		});

		// --- sheep: wool grows back, and turns the color of what it stands on
		final Entity[] sheep = new Entity[1];
		step(context, server, s -> {
			final ServerLevel level = s.overworld();
			level.setBlockAndUpdate(BlockPos.containing(cx + 10, gy - 1, -6.5), Blocks.WOOL.blue().defaultBlockState());
			final var one = mob(level, EntityTypes.SHEEP, cx + 10, gy, -6.5, true, false);
			one.setColor(net.minecraft.world.item.DyeColor.WHITE);
			one.setSheared(true);
			sheep[0] = one;
		}, 110, s -> {
			final var one = (net.minecraft.world.entity.animal.sheep.Sheep) sheep[0];
			check("Sheep wool grows back", !one.isSheared(), "sheared " + one.isSheared());
			check("Sheep wool matches the ground", one.getColor() == net.minecraft.world.item.DyeColor.BLUE, "color " + one.getColor());
		});

		// --- pig roots something up; a hen lays an iron nugget; a turtle and an armadillo shed scutes
		final Entity[] farm = new Entity[4];
		step(context, server, s -> {
			final ServerLevel level = s.overworld();
			farm[0] = mob(level, EntityTypes.PIG, cx - 10, gy, 10.5, true, false);
			final var hen = mob(level, EntityTypes.CHICKEN, cx - 14, gy, 10.5, true, false);
			hen.eggTime = 1;
			farm[1] = hen;
			farm[2] = mob(level, EntityTypes.TURTLE, cx - 18, gy, 10.5, true, false);
			farm[3] = mob(level, EntityTypes.ARMADILLO, cx - 22, gy, 10.5, true, false);
		}, 25, s -> {
			final ServerLevel level = s.overworld();
			final var pigFinds = near(level, ItemEntity.class, farm[0].position(), 1.5);
			check("Pig roots something up", !pigFinds.isEmpty(), pigFinds.isEmpty() ? "nothing" : pigFinds.get(0).getItem().toString());
			final boolean nugget = near(level, ItemEntity.class, farm[1].position(), 1.5).stream().anyMatch(i -> i.getItem().is(Items.IRON_NUGGET));
			check("Hen lays an iron nugget", nugget, "nugget " + nugget);
			final boolean scute = near(level, ItemEntity.class, farm[2].position(), 1.5).stream().anyMatch(i -> i.getItem().is(Items.TURTLE_SCUTE));
			check("Turtle sheds a scute", scute, "scute " + scute);
			final boolean aScute = near(level, ItemEntity.class, farm[3].position(), 1.5).stream().anyMatch(i -> i.getItem().is(Items.ARMADILLO_SCUTE));
			check("Armadillo sheds a scute", aScute, "scute " + aScute);
			clear(s);
		});

		// --- nine lives, won't stay down, spring legs, turtle shell, blaze rods
		final Entity[] later = new Entity[3];
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final var cat = mob(level, EntityTypes.CAT, cx + 3, gy, 3.5, true, false);
			cat.hurtServer(level, level.damageSources().generic(), 1000.0F);
			check("Cat's nine lives: comes back", cat.isAlive() && cat.getAttachedOrElse(NaniteAbilities.LIVES, 8) == 7,
				"alive " + cat.isAlive() + ", lives " + cat.getAttachedOrElse(NaniteAbilities.LIVES, 8));
			cat.kill(level);
			check("Cat: /kill still works", !cat.isAlive(), "alive " + cat.isAlive());
			final var zombie = mob(level, EntityTypes.ZOMBIE, cx + 5, gy, 3.5, true, false);
			zombie.hurtServer(level, level.damageSources().generic(), 1000.0F);
			final float half = zombie.getHealth();
			check("Zombie won't stay down (once)", zombie.isAlive() && Math.abs(half - zombie.getMaxHealth() / 2.0F) < 0.01F, "health " + half);
			later[0] = zombie;
			final var burning = mob(level, EntityTypes.ZOMBIE, cx + 7, gy, 3.5, true, false);
			burning.hurtServer(level, level.damageSources().inFire(), 1000.0F);
			check("Zombie killed by fire stays down", !burning.isAlive(), "alive " + burning.isAlive());
			final var horse = mob(level, EntityTypes.HORSE, cx + 9, gy, 3.5, true, false);
			final float horseBefore = horse.getHealth();
			horse.hurtServer(level, level.damageSources().fall(), 6.0F);
			check("Horse takes no fall damage", horse.getHealth() == horseBefore, horseBefore + " -> " + horse.getHealth());
			check("Horse jumps higher", horse.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.JUMP_STRENGTH)
				> horse.getAttributeBaseValue(net.minecraft.world.entity.ai.attributes.Attributes.JUMP_STRENGTH), "jump strength");
			final var turtle = mob(level, EntityTypes.TURTLE, cx + 11, gy, 3.5, true, false);
			final var shooter = mob(level, EntityTypes.SKELETON, cx + 11, gy, 9.5, false, false);
			final var arrow = new net.minecraft.world.entity.projectile.arrow.Arrow(level, shooter, new ItemStack(Items.ARROW), null);
			arrow.snapTo(cx + 11, gy + 0.5, 4.5, 0.0F, 0.0F);
			final float turtleBefore = turtle.getHealth();
			turtle.hurtServer(level, level.damageSources().arrow(arrow, shooter), 4.0F);
			check("Arrows bounce off a turtle", turtle.getHealth() == turtleBefore, turtleBefore + " -> " + turtle.getHealth());
			final var blaze = mob(level, EntityTypes.BLAZE, cx + 13, gy, 3.5, true, false);
			blaze.setYHeadRot(0.0F);
			final var front = new net.minecraft.world.entity.projectile.arrow.Arrow(level, shooter, new ItemStack(Items.ARROW), null);
			front.snapTo(cx + 13, gy + 1.0, 5.5, 0.0F, 0.0F);
			final float blazeBefore = blaze.getHealth();
			blaze.hurtServer(level, level.damageSources().arrow(front, shooter), 4.0F);
			check("Blaze rods block an arrow from the front", blaze.getHealth() == blazeBefore, blazeBefore + " -> " + blaze.getHealth());
			later[1] = blaze;
			later[2] = shooter;
		});
		context.waitTicks(12);
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final var zombie = (Mob) later[0];
			zombie.hurtServer(level, level.damageSources().generic(), 1000.0F);
			check("Zombie stays down the second time", !zombie.isAlive(), "alive " + zombie.isAlive());
			final var blaze = (Mob) later[1];
			final var shooter = (net.minecraft.world.entity.LivingEntity) later[2];
			final float blazeBefore = blaze.getHealth();
			final var back = new net.minecraft.world.entity.projectile.arrow.Arrow(level, shooter, new ItemStack(Items.ARROW), null);
			back.snapTo(cx + 13, gy + 1.0, 1.5, 0.0F, 0.0F);
			blaze.hurtServer(level, level.damageSources().arrow(back, shooter), 4.0F);
			check("...but not from behind", blaze.getHealth() < blazeBefore, blazeBefore + " -> " + blaze.getHealth());
			clear(s);
		});

		// --- enderman: throws its block, then a Naniteball; pulls you down off a pillar
		final Entity[] ender = new Entity[1];
		step(context, server, s -> {
			final ServerLevel level = s.overworld();
			final ServerPlayer player = s.getPlayerList().getPlayers().get(0);
			player.teleportTo(cx, gy, 0.5);
			final var e = mob(level, EntityTypes.ENDERMAN, cx, gy, 10.5, true, false);
			e.setCarriedBlock(Blocks.DIRT.defaultBlockState());
			NaniteAbilities.throwAt(level, e, player);
			ender[0] = e;
			check("Enderman throws the block it carries", e.getCarriedBlock() == null && !near(level, FallingBlockEntity.class, e.position(), 4.0).isEmpty(),
				"carrying " + e.getCarriedBlock());
			NaniteAbilities.throwAt(level, e, player);
			check("...and then a Naniteball", !near(level, nanotechbody.gadget.Naniteball.class, e.position(), 4.0).isEmpty(), "naniteball");
		}, 40, s -> {
			final ServerLevel level = s.overworld();
			final ServerPlayer player = s.getPlayerList().getPlayers().get(0);
			for (int y = 0; y < 6; y++) {
				level.setBlockAndUpdate(BlockPos.containing(cx + 6, gy + y, -8.5), Blocks.COBBLESTONE.defaultBlockState());
			}
			player.teleportTo(cx + 6, gy + 6, -8.5);
			final var e = (net.minecraft.world.entity.monster.Enderman) ender[0];
			e.teleportTo(cx + 9, gy, -8.5);
			final boolean pulled = NaniteAbilities.pullDown(level, e, player);
			check("Enderman pulls you down off a pillar", pulled && player.getY() < gy + 2, "pulled " + pulled + ", you at y " + (player.getY() - gy));
			clear(s);
		});

		// --- rabbit burrows away; fox leaves a decoy that falls apart
		final Entity[] fox = new Entity[1];
		step(context, server, s -> {
			final ServerLevel level = s.overworld();
			final var rabbit = mob(level, EntityTypes.RABBIT, cx - 8, gy, -8.5, true, false);
			final Vec3 from = rabbit.position();
			final boolean went = NaniteAbilities.burrow(level, rabbit);
			final double far = rabbit.position().distanceTo(from);
			check("Rabbit burrows away", went && far >= 7.0 && far <= 13.0, String.format(java.util.Locale.ROOT, "%.1f blocks", far));
			final var f = mob(level, EntityTypes.FOX, cx - 14, gy, -8.5, true, true);
			fox[0] = f;
			NaniteAbilities.decoy(level, f, s.getPlayerList().getPlayers().get(0));
		}, 5, s -> {
			final ServerLevel level = s.overworld();
			final long decoys = near(level, net.minecraft.world.entity.animal.fox.Fox.class, fox[0].position(), 8.0).stream()
				.filter(e -> e.entityTags().contains(NaniteAbilities.TEMPORARY)).count();
			check("Fox leaves a decoy", decoys == 1 && ((Mob) fox[0]).hasEffect(MobEffects.INVISIBILITY), decoys + " decoys");
		});
		context.waitTicks(NaniteAbilities.DECOY_TICKS + 10);
		server.runOnServer(s -> {
			final long left = near(s.overworld(), net.minecraft.world.entity.animal.fox.Fox.class, fox[0].position(), 30.0).stream()
				.filter(e -> e.entityTags().contains(NaniteAbilities.TEMPORARY)).count();
			check("The decoy falls apart after a while", left == 0, left + " left");
			clear(s);
		});

		// --- witch potions and ghast fireballs split in three; an evoker's vexes are swarms
		step(context, server, s -> {
			final ServerLevel level = s.overworld();
			final var witch = mob(level, EntityTypes.WITCH, cx + 12, gy, 12.5, true, false);
			final var potion = new ThrownSplashPotion(level, witch, net.minecraft.world.item.alchemy.PotionContents.createItemStack(Items.SPLASH_POTION,
				net.minecraft.world.item.alchemy.Potions.SLOWNESS));
			potion.snapTo(cx + 12, gy + 12, 12.5, 0.0F, 0.0F);
			potion.setDeltaMovement(0.0, 0.6, 0.6);
			level.addFreshEntity(potion);
			final var ghast = mob(level, EntityTypes.GHAST, cx - 12, gy + 6, 12.5, true, false);
			final var fireball = new LargeFireball(level, ghast, new Vec3(0.0, 1.0, 0.0), 1);
			fireball.snapTo(cx - 12, gy + 12, 12.5, 0.0F, 0.0F);
			fireball.setDeltaMovement(0.0, 0.5, 0.0);
			level.addFreshEntity(fireball);
			final var evoker = mob(level, EntityTypes.EVOKER, cx, gy, 16.5, true, false);
			final var vex = EntityTypes.VEX.create(level, EntitySpawnReason.MOB_SUMMONED);
			vex.snapTo(cx, gy + 1, 15.5, 0.0F, 0.0F);
			vex.setOwner(evoker);
			level.addFreshEntity(vex);
		}, 3, s -> {
			final ServerLevel level = s.overworld();
			final int potions = level.getEntitiesOfClass(AbstractThrownPotion.class, new AABB(X - 30, GROUND, -30, X + 30, GROUND + 40, 30)).size();
			check("Witch's potion splits into three", potions == 3, potions + " potions");
			final int fireballs = level.getEntitiesOfClass(LargeFireball.class, new AABB(X - 30, GROUND, -30, X + 30, GROUND + 40, 30)).size();
			check("Ghast's fireball splits into three", fireballs == 3, fireballs + " fireballs");
			final int vexes = level.getEntitiesOfClass(net.minecraft.world.entity.monster.Vex.class, new AABB(X - 30, GROUND, -30, X + 30, GROUND + 40, 30)).size();
			final int swarms = level.getEntitiesOfClass(NaniteSwarm.class, new AABB(X - 30, GROUND, -30, X + 30, GROUND + 40, 30),
				e -> e.entityTags().contains(NaniteAbilities.TEMPORARY)).size();
			check("Evoker calls a swarm instead of a vex", vexes == 0 && swarms == 1, vexes + " vexes, " + swarms + " swarms");
			for (Entity e : level.getEntitiesOfClass(Entity.class, new AABB(X - 30, GROUND, -30, X + 30, GROUND + 40, 30), e -> !(e instanceof ServerPlayer))) {
				e.discard();
			}
		});

		// --- slimes crawl back together; a skeleton's arrow curves toward its target
		final Entity[] parts = new Entity[4];
		step(context, server, s -> {
			final ServerLevel level = s.overworld();
			final var a = mob(level, EntityTypes.SLIME, cx + 4, gy, -14.5, true, false);
			final var b = mob(level, EntityTypes.SLIME, cx + 4.6, gy, -14.5, true, false);
			a.setSize(1, true);
			b.setSize(1, true);
			a.tickCount = 400;
			b.tickCount = 400;
			parts[0] = a;
			parts[1] = b;
			final var skeleton = mob(level, EntityTypes.SKELETON, cx - 6, gy, -20.5, true, false);
			final var target = mob(level, EntityTypes.PIG, cx - 6, gy, -6.5, false, false);
			skeleton.setTarget(target);
			final var arrow = new net.minecraft.world.entity.projectile.arrow.Arrow(level, skeleton, new ItemStack(Items.ARROW), null);
			arrow.snapTo(cx - 6, gy + 1.5, -19.5, 0.0F, 0.0F);
			arrow.setDeltaMovement(new Vec3(0.35, 0.05, 1.0).normalize().scale(1.6)); // aimed off to the side
			arrow.setNoGravity(true);
			level.addFreshEntity(arrow);
			parts[2] = arrow;
			parts[3] = target;
		}, 30, s -> {
			final ServerLevel level = s.overworld();
			final var slimes = near(level, net.minecraft.world.entity.monster.cubemob.Slime.class, parts[0].position(), 3.0);
			check("Two little nanite slimes join into one", slimes.size() == 1 && slimes.get(0).getSize() == 2,
				slimes.size() + " slimes" + (slimes.isEmpty() ? "" : ", size " + slimes.get(0).getSize()));
			final Vec3 where = parts[2].position();
			final double off = Math.abs(where.x - parts[3].getX());
			check("Skeleton's arrow curves toward its target", off < 0.5 * 0.35 / 1.05 * (where.z + 19.5), String.format(java.util.Locale.ROOT, "%.2f blocks off to the side (unguided: %.1f)",
				off, 0.35 / 1.05 * (where.z + 19.5)));
			clear(s);
		});

		// --- the helpers: parrot and bat light monsters up; dolphin shares air; strider rider; axolotl; golem mends
		final Entity[] help = new Entity[6];
		step(context, server, s -> {
			final ServerLevel level = s.overworld();
			final ServerPlayer player = s.getPlayerList().getPlayers().get(0);
			player.teleportTo(cx, gy, 0.5);
			help[0] = mob(level, EntityTypes.PARROT, cx + 1, gy, 1.5, true, false);
			final var zombie = mob(level, EntityTypes.ZOMBIE, cx + 6, gy, 6.5, false, true);
			zombie.setTarget(player);
			help[1] = zombie;
			help[2] = mob(level, EntityTypes.BAT, cx - 4, gy + 2, -4.5, true, false);
			final var husk = mob(level, EntityTypes.HUSK, cx - 8, gy, -8.5, false, false);
			help[3] = husk;
			final var golem = mob(level, EntityTypes.IRON_GOLEM, cx + 12, gy, -12.5, true, false);
			golem.setHealth(golem.getMaxHealth() - 10.0F);
			help[4] = golem;
			final var axolotl = mob(level, EntityTypes.AXOLOTL, cx + 1, gy, -1.5, true, false);
			axolotl.applySupportingEffects(player);
			final MobEffectInstance regen = player.getEffect(MobEffects.REGENERATION);
			check("Axolotl gives stronger healing", regen != null && regen.getAmplifier() == 1, String.valueOf(regen));
		}, 60, s -> {
			check("Parrot lights up a monster going for you", ((Mob) help[1]).hasEffect(MobEffects.GLOWING), "glowing " + ((Mob) help[1]).hasEffect(MobEffects.GLOWING));
			check("Bat's echo lights up a monster", ((Mob) help[3]).hasEffect(MobEffects.GLOWING), "glowing " + ((Mob) help[3]).hasEffect(MobEffects.GLOWING)
				+ ", bat alive " + help[2].isAlive() + " at " + help[2].blockPosition() + ", nanite " + NaniteMobs.is(help[2]) + ", husk alive " + help[3].isAlive());
			final var golem = (Mob) help[4];
			check("Iron golem mends itself", golem.getHealth() > golem.getMaxHealth() - 10.0F, "health " + golem.getHealth());
			clear(s);
			s.getPlayerList().getPlayers().get(0).removeAllEffects();
		});
		server.runCommand("fill " + (X - 4) + " " + (GROUND - 3) + " 20 " + (X + 4) + " " + (GROUND - 1) + " 26 minecraft:water");
		step(context, server, s -> {
			final ServerLevel level = s.overworld();
			final ServerPlayer player = s.getPlayerList().getPlayers().get(0);
			player.teleportTo(cx, gy - 2, 23.5);
			help[0] = mob(level, EntityTypes.DOLPHIN, cx + 1.5, gy - 2, 23.5, true, false);
			final var strider = mob(level, EntityTypes.STRIDER, cx - 10, gy, 23.5, true, false);
			final var rider = mob(level, EntityTypes.ZOMBIE, cx - 10, gy + 1, 23.5, false, false);
			rider.startRiding(strider, true, true);
			help[1] = rider;
			final var bear = mob(level, EntityTypes.POLAR_BEAR, cx + 3, gy, 27.5, true, false);
			final int frozen = NaniteAbilities.freezeAround(level, BlockPos.containing(cx + 1, gy, 23.5), 2);
			check("Polar bear's frost paws freeze water", frozen > 0, frozen + " blocks of ice");
			bear.discard();
		}, 25, s -> {
			final ServerPlayer player = s.getPlayerList().getPlayers().get(0);
			check("Dolphin shares its air", player.hasEffect(MobEffects.WATER_BREATHING) && player.hasEffect(MobEffects.DOLPHINS_GRACE),
				"water breathing " + player.hasEffect(MobEffects.WATER_BREATHING));
			check("Strider's rider can't burn", ((Mob) help[1]).hasEffect(MobEffects.FIRE_RESISTANCE), "fire resistance");
			clear(s);
			player.removeAllEffects();
			player.teleportTo(cx, gy, 0.5);
		});

		// --- squid ink, glow ink, wither rust, goat climbing, creeper and phantom fading, froglights
		step(context, server, s -> {
			final ServerLevel level = s.overworld();
			final ServerPlayer player = s.getPlayerList().getPlayers().get(0);
			final var squid = mob(level, EntityTypes.SQUID, cx + 1.5, gy, 0.5, true, false);
			squid.hurtServer(level, level.damageSources().playerAttack(player), 1.0F);
			check("Squid's ink blinds you", player.hasEffect(MobEffects.BLINDNESS), "blind " + player.hasEffect(MobEffects.BLINDNESS));
			final var glow = mob(level, EntityTypes.GLOW_SQUID, cx - 1.5, gy, 0.5, true, false);
			glow.hurtServer(level, level.damageSources().playerAttack(player), 1.0F);
			check("Glow squid's ink makes things glow", player.hasEffect(MobEffects.GLOWING), "glowing " + player.hasEffect(MobEffects.GLOWING));
			player.removeAllEffects();
			player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
			final var wither = mob(level, EntityTypes.WITHER_SKELETON, cx, gy, 2.5, true, false);
			player.hurtServer(level, level.damageSources().mobAttack(wither), 2.0F);
			final int wear = player.getItemBySlot(EquipmentSlot.CHEST).getDamageValue();
			check("Wither skeleton rusts your armor faster", wear >= 4, "chestplate damage " + wear);
			player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
			final var goat = mob(level, EntityTypes.GOAT, cx + 8, gy, -4.5, true, false);
			goat.horizontalCollision = true;
			check("Goat climbs a wall it's against", goat.onClimbable(), "climbing " + goat.onClimbable());
			mob(level, EntityTypes.CREEPER, cx - 12, gy, -12.5, true, false);
			mob(level, EntityTypes.PHANTOM, cx + 12, gy + 10, -12.5, true, false);
			final var frog = mob(level, EntityTypes.FROG, cx - 12, gy, 12.5, true, false);
			final var cube = mob(level, EntityTypes.MAGMA_CUBE, cx - 12, gy, 13.5, false, false);
			cube.setSize(1, true);
			cube.hurtServer(level, level.damageSources().mobAttack(frog), 1000.0F);
		}, 25, s -> {
			final ServerLevel level = s.overworld();
			final var creeper = level.getEntitiesOfClass(net.minecraft.world.entity.monster.Creeper.class, new AABB(X - 30, GROUND, -30, X + 30, GROUND + 30, 30)).getFirst();
			check("Still creeper fades out", creeper.hasEffect(MobEffects.INVISIBILITY), "invisible " + creeper.hasEffect(MobEffects.INVISIBILITY));
			final var phantom = level.getEntitiesOfClass(net.minecraft.world.entity.monster.Phantom.class, new AABB(X - 30, GROUND, -30, X + 30, GROUND + 30, 30)).getFirst();
			check("Phantom is cloaked until it dives", phantom.hasEffect(MobEffects.INVISIBILITY), "invisible " + phantom.hasEffect(MobEffects.INVISIBILITY));
			final int froglights = level.getEntitiesOfClass(ItemEntity.class, new AABB(X - 30, GROUND - 2, -30, X + 30, GROUND + 30, 30),
				i -> i.getItem().is(Items.OCHRE_FROGLIGHT) || i.getItem().is(Items.VERDANT_FROGLIGHT) || i.getItem().is(Items.PEARLESCENT_FROGLIGHT))
				.stream().mapToInt(i -> i.getItem().getCount()).sum();
			check("Frog gets two froglights", froglights >= 2, froglights + " froglights");
			clear(s);
		});

		// --- the wolf pounces
		final Entity[] wolf = new Entity[2];
		step(context, server, s -> {
			final ServerLevel level = s.overworld();
			final var w = mob(level, EntityTypes.WOLF, cx, gy, 6.5, true, true);
			final var prey = mob(level, EntityTypes.SKELETON, cx, gy, 13.5, false, false);
			w.setTarget(prey);
			wolf[0] = w;
			wolf[1] = prey;
		}, 12, s -> {
			final double gap = wolf[0].distanceTo(wolf[1]);
			check("Wolf pounces", gap < 4.5, String.format(java.util.Locale.ROOT, "%.1f blocks from its prey (started 7)", gap));
			clear(s);
		});

		server.runOnServer(s -> NaniteAbilities.always = false);
		System.out.println("[nanotech-test] abilities: " + (failures == 0 ? "ALL PASSED" : failures + " FAILED"));
	}

	/** A camera here, looking at that spot. */
	private static void camera(final double x, final double y, final double z, final double tx, final double ty, final double tz) {
		final double dx = tx - x;
		final double dy = ty - y;
		final double dz = tz - z;
		FixedCamera.set(x, y, z, (float) Math.toDegrees(Math.atan2(-dx, dz)), (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz))));
		FixedCamera.active = true;
	}

	/** Pictures of the abilities (NANOTECH_ONLY=abilitypics): for the gallery and for checking how they look. */
	static void pictures(final ClientGameTestContext context, final TestServerContext server) {
		final double cx = X + 0.5;
		final double gy = GROUND;
		server.runCommand("tp @a " + cx + " " + GROUND + " 0.5 0 0");
		context.waitTicks(20);
		server.runCommand("fill " + (X - 30) + " " + GROUND + " -30 " + (X + 30) + " " + (GROUND + 20) + " 30 minecraft:air");
		server.runCommand("fill " + (X - 30) + " " + (GROUND - 1) + " -30 " + (X + 30) + " " + (GROUND - 1) + " 30 minecraft:grass_block");
		server.runCommand("time set noon");
		server.runCommand("gamemode spectator @a");
		server.runCommand("gamerule mob_drops true");
		context.runOnClient(client -> ActionScreenshots.setHud(client, false));
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runOnServer(s -> {
			NaniteAbilities.always = true;
			clear(s);
		});
		// 1. chameleon sheep: each takes on what it stands on
		final String[] grounds = {"minecraft:blue_wool", "minecraft:red_terracotta", "minecraft:yellow_concrete", "minecraft:grass_block", "minecraft:snow_block",
			"minecraft:purple_wool"};
		for (int i = 0; i < grounds.length; i++) {
			final int x = X - 5 + i * 2;
			server.runCommand("fill " + x + " " + (GROUND - 1) + " 6 " + x + " " + (GROUND - 1) + " 6 " + grounds[i]);
		}
		server.runOnServer(s -> {
			for (int i = 0; i < 6; i++) {
				final var sheep = mob(s.overworld(), EntityTypes.SHEEP, X - 4.5 + i * 2, gy, 6.5, true, false);
				sheep.setColor(net.minecraft.world.item.DyeColor.WHITE);
			}
		});
		context.waitTicks(110);
		camera(cx, gy + 1.7, 2.2, cx, gy + 0.5, 6.5);
		context.waitTicks(4);
		ActionScreenshots.snap(context, "abilities-1-chameleon-sheep");
		server.runOnServer(NaniteAbilityParts::clear);
		// (the coloured ground back to grass: it'd be in the other pictures)
		server.runCommand("fill " + (X - 6) + " " + (GROUND - 1) + " 6 " + (X + 8) + " " + (GROUND - 1) + " 6 minecraft:grass_block");
		// 2. the pig's finds
		server.runOnServer(s -> mob(s.overworld(), EntityTypes.PIG, cx, gy, 6.5, true, false));
		context.waitTicks(130);
		camera(cx + 2.0, gy + 1.8, 3.5, cx, gy + 0.4, 6.5);
		context.waitTicks(4);
		ActionScreenshots.snap(context, "abilities-2-pig-finds");
		server.runOnServer(NaniteAbilityParts::clear);
		// 3. an enderman throwing its block, a witch's potion splitting, a ghast's fireball splitting
		server.runCommand("gamemode survival @a");
		server.runCommand("tp @a " + cx + " " + GROUND + " 0.5 0 0");
		final Entity[] e = new Entity[1];
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final var ender = mob(level, EntityTypes.ENDERMAN, cx, gy, 12.5, true, false);
			ender.setYRot(180.0F);
			ender.setYHeadRot(180.0F);
			ender.setCarriedBlock(Blocks.GRASS_BLOCK.defaultBlockState());
			e[0] = ender;
		});
		context.waitTicks(10);
		camera(cx + 5.0, gy + 2.5, 5.0, cx, gy + 2.0, 9.5);
		server.runOnServer(s -> NaniteAbilities.throwAt(s.overworld(), (net.minecraft.world.entity.monster.Enderman) e[0], s.getPlayerList().getPlayers().get(0)));
		context.waitTicks(4);
		ActionScreenshots.snap(context, "abilities-3-enderman-throw");
		context.waitTicks(30);
		server.runOnServer(NaniteAbilityParts::clear);
		server.runCommand("gamemode spectator @a");
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final var witch = mob(level, EntityTypes.WITCH, cx, gy, 10.5, true, false);
			final var potion = new ThrownSplashPotion(level, witch, net.minecraft.world.item.alchemy.PotionContents.createItemStack(Items.SPLASH_POTION,
				net.minecraft.world.item.alchemy.Potions.POISON));
			potion.snapTo(cx, gy + 2.0, 9.5, 0.0F, 0.0F);
			potion.setDeltaMovement(0.0, 0.45, -0.45);
			level.addFreshEntity(potion);
		});
		camera(cx + 4.2, gy + 2.6, 6.2, cx, gy + 2.6, 8.6);
		context.waitTicks(9);
		ActionScreenshots.snap(context, "abilities-4-witch-potions");
		context.waitTicks(30);
		server.runOnServer(NaniteAbilityParts::clear);
		// 5. a fox and its decoy running apart; a creeper fading out
		final Entity[] f = new Entity[1];
		server.runOnServer(s -> f[0] = mob(s.overworld(), EntityTypes.FOX, cx, gy, 8.5, true, true));
		context.waitTicks(5);
		server.runOnServer(s -> NaniteAbilities.decoy(s.overworld(), (net.minecraft.world.entity.animal.fox.Fox) f[0], s.getPlayerList().getPlayers().get(0)));
		camera(cx + 1.5, gy + 2.2, 4.2, cx, gy + 0.3, 8.5);
		context.waitTicks(9);
		ActionScreenshots.snap(context, "abilities-5-fox-decoy");
		server.runOnServer(NaniteAbilityParts::clear);
		server.runOnServer(s -> mob(s.overworld(), EntityTypes.CREEPER, cx, gy, 4.5, true, false));
		server.runCommand("tp @a " + cx + " " + (GROUND + 40) + " 0.5 0 0");
		context.waitTicks(30);
		camera(cx + 2.0, gy + 1.6, 2.0, cx, gy + 0.9, 4.5);
		context.waitTicks(4);
		ActionScreenshots.snap(context, "abilities-6-creeper-shimmer");
		server.runOnServer(NaniteAbilityParts::clear);
		// 7. the nanite things in your hands: a spawn egg's name, Nanite Milk
		FixedCamera.active = false;
		server.runCommand("gamemode survival @a");
		server.runCommand("tp @a " + cx + " " + GROUND + " 0.5 0 0");
		context.runOnClient(client -> client.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
		server.runOnServer(s -> {
			final ServerPlayer player = s.getPlayerList().getPlayers().get(0);
			player.getInventory().clearContent();
			player.getInventory().setItem(0, NaniteEggs.of(new ItemStack(Items.FOX_SPAWN_EGG)));
			player.getInventory().setItem(1, NaniteEggs.of(new ItemStack(Items.ENDERMAN_SPAWN_EGG)));
			player.getInventory().setItem(2, NaniteEggs.of(new ItemStack(Items.SHEEP_SPAWN_EGG)));
			player.getInventory().setItem(3, NaniteAbilities.naniteMilk());
			player.getInventory().setItem(4, new ItemStack(NanoItems.SEED_NANITES, 16));
		});
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, true);
			nanotechbody.client.NanoSettings.hints = false;
			client.gui.hud.getChat().clearMessages(false);
			client.player.getInventory().setSelectedSlot(1);
		});
		context.waitTicks(5);
		context.runOnClient(client -> {
			client.gui.hud.getChat().clearMessages(false);
			client.gui.toastManager().clear(); // (no "new recipes" pop-up in the picture)
			client.player.getInventory().setSelectedSlot(0);
		});
		context.waitTicks(6);
		ActionScreenshots.snap(context, "abilities-7-nanite-egg-in-hand");
		context.runOnClient(client -> {
			client.gui.hud.getChat().clearMessages(false);
			client.gui.toastManager().clear();
			client.player.getInventory().setSelectedSlot(3);
		});
		context.waitTicks(6);
		ActionScreenshots.snap(context, "abilities-8-nanite-milk-in-hand");
		context.runOnClient(client -> ActionScreenshots.setHud(client, false));
		server.runOnServer(s -> {
			NaniteAbilities.always = false;
			s.getPlayerList().getPlayers().get(0).getInventory().clearContent();
		});
	}
}
