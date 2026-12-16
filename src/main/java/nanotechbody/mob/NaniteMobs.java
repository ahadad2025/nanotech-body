package nanotechbody.mob;

import nanotechbody.NanotechBody;
import nanotechbody.item.NanoItems;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.gamerules.GameRules;
import org.jspecify.annotations.Nullable;

/**
 * Nanite-touched mobs: now and then a mob comes into the world partly made of nanites. It's the same mob, but some of
 * it is loose cubes (with a few cyan glints), its name says so ("Nanite Cow"), it has a trick or two of its own (see
 * NaniteMobTricks), and it may drop Seed Nanites. They're rare where the sun shines and common deep down: in the deep
 * dark, a quarter of what's there. Whoever runs the world can change how common they are, or switch them off
 * (/nanoworld nanitemobs). Whether a mob is one is saved with it, and copied to what it turns into (a cured zombie
 * villager, a zombie that drowns...). When one dies (1.19.0), a third of the time its nanites leave it and fly into
 * another mob nearby, which is a nanite mob from then on.
 */
public final class NaniteMobs {
	private NaniteMobs() {
	}

	/** Is this mob nanite-touched (no value: not decided)? Saved with it, and everyone's game knows (they draw it). */
	public static final AttachmentType<Boolean> NANITE = AttachmentRegistry.create(
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "nanite_mob"),
		builder -> builder
			.persistent(com.mojang.serialization.Codec.BOOL)
			.copyOnDeath()
			.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all())
	);
	/** How common nanite mobs are in this world, percent of the usual (0: none). Kept on the overworld. */
	public static final AttachmentType<Integer> RATE = AttachmentRegistry.create(
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "nanite_mob_rate"),
		builder -> builder.persistent(com.mojang.serialization.Codec.INT)
	);

	/** The usual chances: under the sky (animals and the like, monsters), under cover (shallow, deep), the deep dark, the Nether, the End. */
	public static final double SURFACE_CREATURE = 0.03;
	public static final double SURFACE_MONSTER = 0.05;
	public static final double SHALLOW = 0.07;
	public static final double CAVES = 0.12;
	public static final double DEEP_DARK = 0.25;
	public static final double NETHER = 0.06;
	public static final double END = 0.08;
	/** Under cover below this height (overworld), it counts as caves; under cover above it, shallow caves. */
	public static final int CAVES_BELOW = 0;
	/** The chance one drops Seed Nanites when it dies, and how much more each level of Looting adds. */
	public static final double DROP_CHANCE = 0.35;
	public static final double DROP_PER_LOOTING = 0.1;
	/** Nanite animals run faster (a fifth faster: they get away a little better). */
	public static final double ANIMAL_SPEED = 0.2;
	/**
	 * (1.19.0) When one dies, its nanites leave it and fly into another mob nearby this often (a third of the time), from
	 * this far at most (blocks), at this speed (blocks a tick). Not settable in a world; tests set the chance to be sure.
	 */
	public static double JUMP_CHANCE = 1.0 / 3.0;
	public static final double JUMP_RANGE = 8.0;
	public static final double JUMP_SPEED = 0.5;
	/** The cubes' colors on the way: the nanites' cyan glints and their grey. */
	private static final int CYAN = 0x5CF2E8;
	private static final int GREY = 0x8E9BA3;

	/** Nanites on their way from a mob that died to another (a nanite mob once they're in it). */
	private record Jump(ServerLevel level, net.minecraft.world.phys.Vec3 from, Mob host, long start, int ticks) {
	}

	private static final java.util.List<Jump> JUMPS = new java.util.ArrayList<>();
	private static final Identifier ANIMAL_SPEED_ID = Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "nanite_speed");

	/** The world's rate, percent (set from the overworld when it starts; 100 by default). */
	private static volatile int rate = 100;

	public static void init() {
		ServerLivingEntityEvents.AFTER_DEATH.register(NaniteMobs::died);
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> jumping());
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			final Integer saved = server.overworld().getAttached(RATE);
			rate = saved != null ? saved : 100;
		});
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			rate = 100;
			JUMPS.clear();
		});
		NaniteMobTricks.init();
		NaniteAbilities.init();
		NaniteEggs.init();
		NaniteLoot.init();
		Swarms.init();
	}

	public static int rate() {
		return rate;
	}

	/** Sets how common they are in this world (percent of the usual; 0 switches them off). */
	public static void setRate(final ServerLevel overworld, final int percent) {
		rate = Math.max(0, Math.min(400, percent));
		overworld.setAttached(RATE, rate);
	}

	/** Is this a nanite mob? */
	public static boolean is(final @Nullable Entity entity) {
		return entity != null && Boolean.TRUE.equals(entity.getAttached(NANITE));
	}

	/** Makes it a nanite mob (or not), with what goes with it. */
	public static void set(final Mob mob, final boolean nanite) {
		mob.setAttached(NANITE, nanite);
		traits(mob);
	}

	/** The numbers a nanite mob's abilities change (all taken off again if it isn't one). */
	private static final Identifier TRAIT_ID = Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "nanite_trait");

	/** Puts a mob's nanite numbers right: added if it's a nanite mob and they're missing, taken off if it isn't. */
	public static void traits(final Mob mob) {
		final boolean nanite = is(mob);
		final var speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed != null) {
			final boolean wants = nanite && (mob instanceof Animal || mob instanceof net.minecraft.world.entity.monster.zombie.Drowned);
			if (wants != speed.hasModifier(ANIMAL_SPEED_ID)) {
				speed.removeModifier(ANIMAL_SPEED_ID);
				if (wants) {
					// (animals get away better; a drowned swims faster)
					speed.addPermanentModifier(new AttributeModifier(ANIMAL_SPEED_ID, ANIMAL_SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
				}
			}
		}
		// spring legs; a pig that steps up whole blocks; a faster vindicator; a tougher brute; harder-hitting hoglins;
		// quicker flyers
		trait(mob, Attributes.JUMP_STRENGTH, nanite && mob instanceof net.minecraft.world.entity.animal.equine.AbstractHorse, 0.35,
			AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
		trait(mob, Attributes.STEP_HEIGHT, nanite && mob instanceof net.minecraft.world.entity.animal.pig.Pig, 0.5, AttributeModifier.Operation.ADD_VALUE);
		trait(mob, Attributes.MOVEMENT_SPEED, nanite && mob instanceof net.minecraft.world.entity.monster.illager.Vindicator, 0.3,
			AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
		trait(mob, Attributes.ARMOR, nanite && mob instanceof net.minecraft.world.entity.monster.piglin.PiglinBrute, 6.0, AttributeModifier.Operation.ADD_VALUE);
		final boolean hoglin = mob instanceof net.minecraft.world.entity.monster.hoglin.Hoglin || mob instanceof net.minecraft.world.entity.monster.Zoglin;
		trait(mob, Attributes.ATTACK_KNOCKBACK, nanite && hoglin, 0.8, AttributeModifier.Operation.ADD_VALUE);
		trait(mob, Attributes.ATTACK_DAMAGE, nanite && hoglin, 2.0, AttributeModifier.Operation.ADD_VALUE);
		final boolean flyer = mob instanceof net.minecraft.world.entity.animal.allay.Allay || mob instanceof net.minecraft.world.entity.animal.happyghast.HappyGhast;
		trait(mob, Attributes.FLYING_SPEED, nanite && flyer, 0.5, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
	}

	private static void trait(final Mob mob, final net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute, final boolean wants,
		final double amount, final AttributeModifier.Operation operation) {
		final var instance = mob.getAttribute(attribute);
		if (instance == null || wants == instance.hasModifier(TRAIT_ID)) {
			return;
		}
		instance.removeModifier(TRAIT_ID);
		if (wants) {
			instance.addPermanentModifier(new AttributeModifier(TRAIT_ID, amount, operation));
		}
	}

	/** Can this kind of mob be one? (Not bosses, nor the warden: they're meant to be what they are; nor a swarm, all nanites already.) */
	public static boolean canBe(final Mob mob) {
		return !(mob instanceof EnderDragon || mob instanceof WitherBoss || mob instanceof Warden || mob instanceof NaniteSwarm);
	}

	/** A mob just came into the world: is it a nanite mob? (Decided once, for mobs that come about on their own.) */
	public static void spawned(final Mob mob, final ServerLevelAccessor accessor, final EntitySpawnReason reason) {
		if (mob.getAttached(NANITE) != null) {
			return;
		}
		if (!rolls(reason) || !canBe(mob) || rate <= 0) {
			return; // (no value: a mob made some other way stays undecided, and plain)
		}
		final double chance = chance(mob, accessor) * rate / 100.0;
		set(mob, mob.getRandom().nextDouble() < chance);
	}

	/** Spawns that might make a nanite mob: the world's own (not eggs, commands, breeding or buckets). */
	private static boolean rolls(final EntitySpawnReason reason) {
		return switch (reason) {
			case NATURAL, CHUNK_GENERATION, SPAWNER, STRUCTURE, PATROL, REINFORCEMENT, JOCKEY, EVENT, TRIAL_SPAWNER, MOB_SUMMONED -> true;
			default -> false;
		};
	}

	/** The usual chance for a mob coming into the world here. */
	public static double chance(final Mob mob, final ServerLevelAccessor accessor) {
		final ServerLevel level = accessor.getLevel();
		if (level.dimension() == Level.NETHER) {
			return NETHER;
		}
		if (level.dimension() == Level.END) {
			return END;
		}
		final BlockPos pos = mob.blockPosition();
		if (level.getBiome(pos).is(Biomes.DEEP_DARK)) {
			return DEEP_DARK;
		}
		if (!level.canSeeSky(pos)) {
			return pos.getY() < CAVES_BELOW ? CAVES : SHALLOW;
		}
		return mob.getType().getCategory() == MobCategory.MONSTER ? SURFACE_MONSTER : SURFACE_CREATURE;
	}

	/** One died: a nanite mob may drop Seed Nanites (more likely with Looting), if the world lets mobs drop things. */
	private static void died(final LivingEntity entity, final net.minecraft.world.damagesource.DamageSource source) {
		if (!is(entity) || !(entity.level() instanceof ServerLevel level)) {
			return;
		}
		if (source.getEntity() instanceof net.minecraft.server.level.ServerPlayer killer) {
			// (1.9.0) whoever kills one learns the Seed Nanites recipe, drop or not: the way in to the mod
			killer.awardRecipesByKey(java.util.List.of(net.minecraft.resources.ResourceKey.create(Registries.RECIPE,
				net.minecraft.resources.Identifier.fromNamespaceAndPath(nanotechbody.NanotechBody.MOD_ID, "seed_nanites"))));
		}
		// (1.19.0) a third of the time its nanites leave it for another mob nearby (drops or not)
		if (rate > 0 && entity.getRandom().nextDouble() < JUMP_CHANCE) {
			jump(level, entity);
		}
		if (!level.getGameRules().get(GameRules.MOB_DROPS)) {
			return;
		}
		int looting = 0;
		if (source.getEntity() instanceof LivingEntity killer) {
			looting = EnchantmentHelper.getEnchantmentLevel(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.LOOTING), killer);
		}
		if (entity.getRandom().nextDouble() < DROP_CHANCE + DROP_PER_LOOTING * looting) {
			entity.spawnAtLocation(level, new ItemStack(NanoItems.SEED_NANITES, 1 + entity.getRandom().nextInt(2 + looting)));
			// (1.9.0) unlike any other drop: a little burst of cyan cubes and a soft chime, so you notice something odd fell
			level.sendParticles(new net.minecraft.core.particles.DustParticleOptions(0x5CF2E8, 1.1F), entity.getX(), entity.getY() + 0.4, entity.getZ(),
				16, 0.3, 0.25, 0.3, 0.02);
			level.playSound(null, entity.getX(), entity.getY(), entity.getZ(), net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME,
				net.minecraft.sounds.SoundSource.NEUTRAL, 0.9F, 1.7F);
		}
	}

	/**
	 * Its nanites leave it: a puff of cubes where it died, and they're on their way to the nearest mob within reach that
	 * could take them (the same mobs a swarm can sink into: plain, alive, not a boss, not someone's pet). None near: they
	 * just scatter.
	 */
	private static void jump(final ServerLevel level, final LivingEntity dead) {
		final net.minecraft.world.phys.Vec3 from = dead.getBoundingBox().getCenter();
		Mob host = null;
		double nearest = JUMP_RANGE * JUMP_RANGE;
		for (Mob mob : level.getEntitiesOfClass(Mob.class, dead.getBoundingBox().inflate(JUMP_RANGE), mob -> mob != dead && NaniteSwarm.hostFor(mob))) {
			final double distance = mob.getBoundingBox().getCenter().distanceToSqr(from);
			if (distance <= nearest) {
				host = mob;
				nearest = distance;
			}
		}
		if (host == null) {
			return;
		}
		final int ticks = Math.max(8, Math.min(20, (int) Math.round(Math.sqrt(nearest) / JUMP_SPEED)));
		JUMPS.add(new Jump(level, from, host, level.getGameTime(), ticks));
		level.sendParticles(new net.minecraft.core.particles.DustParticleOptions(CYAN, 1.0F), from.x, from.y, from.z, 14, 0.25, 0.3, 0.25, 0.02);
		level.sendParticles(new net.minecraft.core.particles.DustParticleOptions(GREY, 1.0F), from.x, from.y, from.z, 10, 0.25, 0.3, 0.25, 0.02);
		level.playSound(null, from.x, from.y, from.z, nanotechbody.NanoSounds.SCATTER, net.minecraft.sounds.SoundSource.NEUTRAL, 0.7F, 1.3F);
	}

	/** Every tick: the nanites on their way fly on, in a low arc, and go into their mob when they get there. */
	private static void jumping() {
		if (JUMPS.isEmpty()) {
			return;
		}
		for (java.util.Iterator<Jump> it = JUMPS.iterator(); it.hasNext(); ) {
			final Jump jump = it.next();
			final Mob host = jump.host;
			if (!host.isAlive() || host.isRemoved() || host.level() != jump.level) {
				it.remove(); // (it died or went somewhere else first: they scatter)
				continue;
			}
			final long age = jump.level.getGameTime() - jump.start;
			final net.minecraft.world.phys.Vec3 to = host.getBoundingBox().getCenter();
			final double t = Math.min(1.0, (double) age / jump.ticks);
			final net.minecraft.world.phys.Vec3 at = jump.from.lerp(to, t).add(0.0, Math.sin(Math.PI * t) * 1.2, 0.0);
			jump.level.sendParticles(new net.minecraft.core.particles.DustParticleOptions(CYAN, 0.9F), at.x, at.y, at.z, 5, 0.12, 0.12, 0.12, 0.0);
			jump.level.sendParticles(new net.minecraft.core.particles.DustParticleOptions(GREY, 0.8F), at.x, at.y, at.z, 3, 0.16, 0.16, 0.16, 0.0);
			if (age < jump.ticks) {
				continue;
			}
			it.remove();
			if (rate > 0 && NaniteSwarm.hostFor(host)) {
				set(host, true);
				nanotechbody.seed.SeedServer.effect(jump.level, BlockPos.containing(to), nanotechbody.seed.SeedPayloads.Effect.NANITEBALL_HIT, 0);
				jump.level.playSound(null, host.getX(), host.getY(), host.getZ(), nanotechbody.NanoSounds.GATHER, net.minecraft.sounds.SoundSource.NEUTRAL, 0.8F, 1.0F);
			}
		}
	}
}
