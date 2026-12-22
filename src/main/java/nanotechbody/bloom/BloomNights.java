package nanotechbody.bloom;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * (1.32.0) The Bloom's nights. The game's own spawning shares some 70 monsters out over everything within 128 blocks of you,
 * caves and all, and a Bloom is a small part of that: a couple of monsters at a time came on its ground, hardly ever one of
 * its own, and as good as never a Lurker, which doesn't come to you but waits, a block of moss, for you to come within four
 * blocks of it. So, as the game does for its cats, its patrols and its phantoms, the Bloom has a spawner of its own: while
 * you're in it (or in the Deep Bloom), in the dark, Lurkers settle on the moss round you, each with a patch to itself, and its
 * Shardlings and Sentries (in the Deep Bloom, Nanite Swarms) come one after another, a few at a time. In all else they're
 * monsters like any: none by day, by torchlight, in a dome or on Peaceful, nor where the world's rules say no monsters.
 */
public final class BloomNights {
	private BloomNights() {
	}

	/** How often Lurkers look for a place to settle (ticks), how many spots they try for each player, and how many may settle at a time. */
	static final int SETTLE_EVERY = 20;
	static final int TRIES = 8;
	static final int AT_ONCE = 2;
	/** Never two Lurkers within this of each other (blocks): walking through the Bloom, about one every hundred blocks. */
	public static final double APART = 16.0;
	/** How often another of the Bloom's hunters may come (ticks); not while there are this many of them within ROUND of you (one more on Hard, one fewer on Easy). */
	static final int COME_EVERY = 80;
	static final int HUNTERS = 4;
	static final double ROUND = 48.0;
	/** How far from you they appear (blocks): no nearer than any monster, nor where you'd see it happen unless it's this far. */
	static final double NEAREST = 24.0;
	static final double SEEN_FROM = 32.0;
	static final double FARTHEST = 44.0;
	/** Never this much higher or lower than you (blocks). */
	static final int LEVEL = 20;
	/** (Tests: how many have come this way: Lurkers, hunters.) */
	public static int settled;
	public static int came;

	static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerLevel level : server.getAllLevels()) {
				tick(level);
			}
		});
	}

	/** (Every tick, for each of the world's levels.) */
	public static void tick(final ServerLevel level) {
		final boolean settle = level.getGameTime() % SETTLE_EVERY == 0;
		final boolean come = level.getGameTime() % COME_EVERY == 10;
		if (!settle && !come || level.getDifficulty() == Difficulty.PEACEFUL || !level.getGameRules().get(GameRules.SPAWN_MOBS)
			|| !level.getGameRules().get(GameRules.SPAWN_MONSTERS)) {
			return;
		}
		for (ServerPlayer player : level.players()) {
			if (player.isSpectator() || !player.isAlive()) {
				continue;
			}
			if (settle) {
				int now = 0;
				for (int i = 0; i < TRIES && now < AT_ONCE; i++) {
					final BlockPos at = spot(level, player);
					if (at != null && level.getEntitiesOfClass(Lurker.class, new AABB(at).inflate(APART), Lurker::isAlive).isEmpty()
						&& appear(level, BloomMobs.LURKER, at, NEAREST) != null) {
						now++;
						settled++;
					}
				}
			}
			if (come) {
				hunters(level, player);
			}
		}
	}

	/** One more of the Bloom's hunters for this player, unless there are enough of them about. */
	private static void hunters(final ServerLevel level, final ServerPlayer player) {
		final int most = HUNTERS + (level.getDifficulty() == Difficulty.HARD ? 1 : level.getDifficulty() == Difficulty.EASY ? -1 : 0);
		if (level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(ROUND), mob -> mob.isAlive() && (mob instanceof Shardling || mob instanceof Sentry
			|| mob instanceof nanotechbody.mob.NaniteSwarm)).size() >= most) {
			return;
		}
		for (int i = 0; i < TRIES; i++) {
			final BlockPos at = spot(level, player);
			if (at == null) {
				continue;
			}
			final RandomSource random = level.getRandom();
			final EntityType<? extends Mob> kind = level.getBiome(at).is(BloomKeys.DEEP)
				? random.nextInt(5) < 3 ? BloomMobs.SHARDLING : nanotechbody.mob.Swarms.NANITE_SWARM
				: random.nextInt(5) < 3 ? BloomMobs.SHARDLING : BloomMobs.SENTRY;
			if (appear(level, kind, at, NEAREST) != null) {
				came++;
				return;
			}
		}
	}

	/** A spot on the Bloom's moss somewhere round this player, or null (the place it happened to look was no good). */
	private static @Nullable BlockPos spot(final ServerLevel level, final ServerPlayer player) {
		final RandomSource random = level.getRandom();
		final double turn = random.nextDouble() * Math.PI * 2.0;
		// (evenly over the ring round you, not bunched up near you)
		final double far = Math.sqrt(NEAREST * NEAREST + random.nextDouble() * (FARTHEST * FARTHEST - NEAREST * NEAREST));
		final int x = (int) Math.floor(player.getX() + Math.cos(turn) * far);
		final int z = (int) Math.floor(player.getZ() + Math.sin(turn) * far);
		if (!level.isPositionEntityTicking(new BlockPos(x, player.getBlockY(), z))) {
			return null;
		}
		final BlockPos top = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
		if (Math.abs(top.getY() - player.getY()) <= LEVEL) {
			if (level.getBiome(top).is(BloomKeys.BIOME)) {
				return level.getBlockState(top.below()).is(Bloom.BLOOM_MOSS) && unseen(level, player, top, far) ? top : null;
			}
		}
		// under the ground, in the Deep Bloom: a floor of moss at about your height, looking down from somewhere over it
		final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(x, Math.min(top.getY() - 2, player.getBlockY() + random.nextInt(LEVEL)), z);
		if (!level.getBiome(at).is(BloomKeys.DEEP)) {
			return null;
		}
		for (int i = 0; i < LEVEL && at.getY() > level.getMinY() + 1; i++, at.move(0, -1, 0)) {
			if (level.getBlockState(at).isAir() && level.getBlockState(at.below()).is(Bloom.BLOOM_MOSS)) {
				return unseen(level, player, at, far) ? at.immutable() : null;
			}
		}
		return null;
	}

	/** Would this player not see something appear here: far enough off, behind them, or out of sight? */
	public static boolean unseen(final ServerLevel level, final ServerPlayer player, final BlockPos at, final double far) {
		if (far >= SEEN_FROM) {
			return true;
		}
		final Vec3 middle = Vec3.atCenterOf(at);
		final Vec3 eye = player.getEyePosition();
		if (middle.subtract(eye).normalize().dot(player.getViewVector(1.0F)) < 0.4) {
			return true;
		}
		return level.clip(new net.minecraft.world.level.ClipContext(eye, middle, net.minecraft.world.level.ClipContext.Block.COLLIDER,
			net.minecraft.world.level.ClipContext.Fluid.NONE, player)).getType() != net.minecraft.world.phys.HitResult.Type.MISS;
	}

	/** One appears here, with nobody nearer than this, if the game's rules for a monster let it (or null). */
	public static @Nullable Mob appear(final ServerLevel level, final EntityType<? extends Mob> kind, final BlockPos at, final double nearest) {
		final double x = at.getX() + 0.5;
		final double z = at.getZ() + 0.5;
		if (level.getNearestPlayer(x, at.getY(), z, nearest, false) != null || !SpawnPlacements.isSpawnPositionOk(kind, level, at)
			|| !SpawnPlacements.checkSpawnRules(kind, level, EntitySpawnReason.NATURAL, at, level.getRandom())
			|| !level.noCollision(kind.getSpawnAABB(x, at.getY(), z)) || nanotechbody.base.Domes.guardAt(level, at) != null) {
			return null;
		}
		final Mob mob = kind.create(level, EntitySpawnReason.NATURAL);
		if (mob == null) {
			return null;
		}
		mob.snapTo(x, at.getY(), z, level.getRandom().nextFloat() * 360.0F, 0.0F);
		mob.finalizeSpawn(level, level.getCurrentDifficultyAt(at), EntitySpawnReason.NATURAL, null);
		return level.addFreshEntity(mob) ? mob : null;
	}
}
