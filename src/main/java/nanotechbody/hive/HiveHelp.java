package nanotechbody.hive;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import nanotechbody.bloom.BloomMobs;
import nanotechbody.bloom.BloomNights;
import nanotechbody.mob.NaniteMobs;
import nanotechbody.mob.Swarms;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * (1.32.0) The Hive's company.
 * <ul>
 * <li>Its guards: as long as the four Glimmer Jars stand on their pedestals, others come to its halls in place of the ones
 * you kill, one every few seconds, out of your sight: Shardlings, Nanite Swarms, Sentries, nanite zombies, skeletons and
 * spiders. (The game's own spawning has the same ones for it, but hardly gets round to one floor out of a hundred and
 * fifty.) Once The Unbound has risen no more come, and once it's beaten the Hive is quiet, until four new jars stand there.</li>
 * <li>What The Unbound calls to its side: at three quarters, at half and at a quarter of its health, a mob climbs out of each
 * of the arena's pools that isn't frozen (of two of them on Easy, three on Normal, all four on Hard). It and they never hurt
 * each other, and once it's beaten they fall apart with it.</li>
 * </ul>
 */
public final class HiveHelp {
	private HiveHelp() {
	}

	/** Marks a mob it called. */
	public static final String CALLED = "nanotech_hive_called";
	/** How many times it calls in one fight, and how long at least between two calls (ticks). */
	static final int CALLS = 3;
	static final int AGAIN = 100;
	/** No more than this many of them about at once. */
	static final int MOST = 8;
	/** Another guard comes this often (seconds), while there are fewer than this many (two more on Hard, two fewer on Easy)... */
	static final int GUARD_EVERY = 6;
	static final int GUARDS = 8;
	/** ...no nearer to anyone than this (blocks). */
	static final double GUARD_NEAREST = 12.0;
	/** (Tests: how many it has called; how many guards have come.) */
	public static int called;
	public static int guards;

	/** Did The Unbound call this one up? */
	public static boolean called(final Entity entity) {
		return entity.entityTags().contains(CALLED);
	}

	/** How many pools send one, at most. */
	private static int pools(final Difficulty difficulty) {
		return switch (difficulty) {
			case PEACEFUL -> 0;
			case EASY -> 2;
			case NORMAL -> 3;
			case HARD -> 4;
		};
	}

	/** Those it called that are still about, in this Hive. */
	public static List<Mob> about(final ServerLevel level, final BlockPos home) {
		return level.getEntitiesOfClass(Mob.class, new AABB(home).inflate(48.0), mob -> mob.isAlive() && called(mob));
	}

	private static EntityType<? extends Mob> kind(final RandomSource random) {
		final int pick = random.nextInt(12);
		return pick < 3 ? EntityTypes.ZOMBIE : pick < 6 ? EntityTypes.SKELETON : pick < 8 ? EntityTypes.SPIDER : pick < 10 ? BloomMobs.SHARDLING
			: Swarms.NANITE_SWARM;
	}

	/** One more guard in this Hive's halls for this player who's in it, if there's room for one, out of sight. */
	static @Nullable Mob guard(final ServerLevel level, final BoundingBox box, final ServerPlayer player) {
		final int most = GUARDS + (level.getDifficulty() == Difficulty.HARD ? 2 : level.getDifficulty() == Difficulty.EASY ? -2 : 0);
		final BlockPos middle = HivePiece.middle(box);
		if (!level.getGameRules().get(GameRules.SPAWN_MOBS) || !level.getGameRules().get(GameRules.SPAWN_MONSTERS)
			|| level.getEntitiesOfClass(Mob.class, new AABB(middle).inflate(HivePiece.SHELL, 8.0, HivePiece.SHELL), mob -> mob instanceof Enemy && mob.isAlive()
				&& !(mob instanceof HiveSwarm)).size() >= most) {
			return null;
		}
		final RandomSource random = level.getRandom();
		for (int i = 0; i < 16; i++) {
			// somewhere in the halls, all the way round
			final double turn = random.nextDouble() * Math.PI * 2.0;
			final double out = HivePiece.ARENA_WALL + 1.0 + random.nextDouble() * (HivePiece.OUTER - HivePiece.ARENA_WALL - 2.0);
			final BlockPos at = BlockPos.containing(middle.getX() + 0.5 + Math.cos(turn) * out, middle.getY(), middle.getZ() + 0.5 + Math.sin(turn) * out);
			if (!level.getBlockState(at).isAir() || !HiveRules.inHive(level, at)
				|| !BloomNights.unseen(level, player, at, Math.min(20.0, Math.sqrt(player.distanceToSqr(Vec3.atCenterOf(at)))))) {
				continue;
			}
			final int pick = random.nextInt(17);
			final Mob mob = BloomNights.appear(level, pick < 4 ? BloomMobs.SHARDLING : pick < 7 ? Swarms.NANITE_SWARM : pick < 9 ? BloomMobs.SENTRY
				: pick < 12 ? EntityTypes.ZOMBIE : pick < 15 ? EntityTypes.SKELETON : EntityTypes.SPIDER, at, GUARD_NEAREST);
			if (mob != null) {
				guards++;
				return mob;
			}
		}
		return null;
	}

	/** It calls: one mob out of each of its pools that isn't frozen (as many as this difficulty has). Returns how many came. */
	static int call(final ServerLevel level, final HiveSwarm swarm) {
		final BlockPos home = swarm.home();
		if (home == null) {
			return 0;
		}
		final int most = Math.min(pools(level.getDifficulty()), MOST - about(level, home).size());
		final List<Integer> from = new ArrayList<>(List.of(0, 1, 2, 3));
		Collections.shuffle(from, new java.util.Random(level.getRandom().nextLong()));
		int came = 0;
		for (int k : from) {
			if (came < most && swarm.poolUsable(level, k) && climbOut(level, home, k, swarm.getTarget())) {
				came++;
			}
		}
		called += came;
		return came;
	}

	private static boolean climbOut(final ServerLevel level, final BlockPos home, final int k, final @Nullable LivingEntity target) {
		final RandomSource random = level.getRandom();
		final Mob mob = kind(random).create(level, EntitySpawnReason.EVENT);
		if (mob == null) {
			return false;
		}
		final double x = home.getX() + 0.5 + HivePiece.DX[k] * HivePiece.POOL_OUT;
		final double z = home.getZ() + 0.5 + HivePiece.DZ[k] * HivePiece.POOL_OUT;
		// up out of the pool and in toward the arena, past one side or the other of the pedestal in front of it
		final double way = Math.atan2(-HivePiece.DZ[k], -HivePiece.DX[k]) + (random.nextBoolean() ? 0.75 : -0.75);
		mob.snapTo(x, home.getY() - 0.9, z, (float) Math.toDegrees(way) - 90.0F, 0.0F);
		if (NaniteMobs.canBe(mob)) {
			NaniteMobs.set(mob, NaniteMobs.rate() > 0);
		}
		mob.finalizeSpawn(level, level.getCurrentDifficultyAt(home), EntitySpawnReason.EVENT, null);
		mob.getSelfAndPassengers().forEach(one -> one.addTag(CALLED));
		mob.setDeltaMovement(Math.cos(way) * 0.3, 0.52, Math.sin(way) * 0.3);
		if (target != null && target.isAlive()) {
			mob.setTarget(target);
		}
		level.addFreshEntityWithPassengers(mob);
		level.sendParticles(ParticleTypes.GLOW, x, home.getY() + 0.3, z, 24, 0.8, 0.4, 0.8, 0.08);
		level.sendParticles(new DustParticleOptions(0x5CF2E8, 1.2F), x, home.getY() + 0.4, z, 24, 0.6, 0.6, 0.6, 0.05);
		level.playSound(null, x, home.getY(), z, HiveContent.SWARM_POUR, SoundSource.HOSTILE, 1.5F, 1.35F);
		return true;
	}

	/** It's beaten: whatever it called falls apart into loose cubes with it. */
	static void fallApart(final ServerLevel level, final BlockPos home) {
		for (Mob mob : about(level, home)) {
			final AABB box = mob.getBoundingBox();
			final net.minecraft.world.phys.Vec3 middle = box.getCenter();
			level.sendParticles(new DustParticleOptions(0x5CF2E8, 1.0F), middle.x, middle.y, middle.z, 24, box.getXsize() * 0.3, box.getYsize() * 0.3,
				box.getZsize() * 0.3, 0.05);
			level.playSound(null, middle.x, middle.y, middle.z, nanotechbody.NanoSounds.NANITE_SWARM_DEATH, SoundSource.HOSTILE, 0.8F, 1.0F);
			mob.discard();
		}
	}
}
