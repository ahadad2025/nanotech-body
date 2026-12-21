package nanotechbody.form;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The grapple arm on a mob: right-click a far mob with an empty hand and your arm shoots out, grabs it and reels it
 * in to you, the way it reels you in to a block. Big, heavy mobs (an iron golem, a warden) don't budge: the hand
 * grabs, tugs and lets go. Some mobs can't be grabbed at all: bosses, someone else's pets, a mob on a lead, a mob
 * someone is riding or that is riding something. A hostile mob takes a little damage the whole time the hand holds it.
 */
public final class YankRules {
	private YankRules() {
	}

	/** How far the arm reaches (as far as for a block). */
	public static double range() {
		return GrappleRules.range();
	}
	/** How long the arm takes to reach out and grab (ticks), as for a block. */
	public static final int SHOOT = GrappleRules.SHOOT;
	/** Top reeling speed (blocks per tick): 18 blocks a second. */
	public static final double REEL = 0.9;
	/** It lets go on its own after this long (ticks), in case something got in the way (longer for a longer reach). */
	public static int timeout() {
		return 50 + (int) Math.ceil(Math.max(0.0, range() - 32.0) / REEL);
	}
	/** Where the mob is brought: this far in front of you (blocks). */
	public static final double IN_FRONT = 1.7;
	/** Close enough to that spot: it's arrived (blocks). */
	public static final double ARRIVE = 0.6;
	/** How long the hand holds on to a mob too heavy to move before it lets go (ticks after it grabs). */
	public static final int TUG = 8;
	/** Wider or taller than this (blocks), a mob is too heavy to move. */
	private static final double MAX_WIDTH = 2.0;
	private static final double MAX_HEIGHT = 3.2;
	/** How much bigger than a mob's own box the arm's aim is (blocks): a small mob far away is still easy to hit. */
	public static final double AIM_SLACK = 0.3;
	/** The hand squeezes a hostile mob it holds: this much damage (half a heart)... */
	public static final float SQUEEZE_DAMAGE = 1.0F;
	/** ...this often (ticks), from the moment it grabs until it lets go. (Half a second: a mob can't be hurt again sooner.) */
	public static final int SQUEEZE_EVERY = 10;

	/**
	 * Does the hand hurt this mob while it holds it? Hostile mobs (zombies, skeletons, creepers, slimes and so on), and
	 * any mob that's after you right now (an angry wolf, a golem you've hit).
	 */
	public static boolean hostile(final Entity entity, final Player by) {
		return entity instanceof Enemy || entity instanceof Mob mob && mob.getTarget() == by;
	}

	/** Does the hand squeeze on this tick of a pull (counted from when the arm went out)? */
	public static boolean squeezes(final int ticks) {
		return ticks >= SHOOT && (ticks - SHOOT) % SQUEEZE_EVERY == 0;
	}

	/** Can this player's arm grab this? */
	public static boolean grabbable(final Entity entity, final Player by) {
		if (!(entity instanceof Mob mob) || !mob.isAlive() || mob.isRemoved() || entity instanceof EnderDragon || entity instanceof WitherBoss
			|| entity instanceof nanotechbody.hive.HiveSwarm) {
			return false;
		}
		if (mob.isPassenger() || mob.hasPassenger(rider -> rider instanceof Player) || mob.isLeashed()) {
			return false;
		}
		if (mob instanceof OwnableEntity pet) {
			final EntityReference<LivingEntity> owner = pet.getOwnerReference();
			if (owner != null && !owner.getUUID().equals(by.getUUID())) {
				return false;
			}
		}
		return true;
	}

	/**
	 * How much of the pull moves it: 1 for most mobs, less for sturdy ones, 0 for ones too big or too heavy to move (and
	 * for a mob a map maker has set to stand still: the game doesn't move those at all).
	 */
	public static double give(final Entity entity) {
		if (entity.getBbWidth() > MAX_WIDTH || entity.getBbHeight() > MAX_HEIGHT || entity instanceof Mob mob && mob.isNoAi()) {
			return 0.0;
		}
		if (entity instanceof LivingEntity living) {
			return Math.clamp(1.0 - living.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0.0, 1.0);
		}
		return 1.0;
	}

	/** Where a grabbed mob is reeled in to: just in front of you, at your feet. */
	public static Vec3 spot(final Player player) {
		final double yaw = Math.toRadians(player.getYRot());
		return new Vec3(player.getX() - Math.sin(yaw) * IN_FRONT, player.getY(), player.getZ() + Math.cos(yaw) * IN_FRONT);
	}

	/**
	 * (1.23.0) The arm locks on to a hostile mob near where you aim, not only one right under the crosshair: one whose middle is
	 * within this much of your aim per block away (about 4 degrees), plus half its width and the usual slack, in plain sight.
	 */
	public static final double LOCK_SLOPE = 0.07;

	/**
	 * The mob the arm would grab, aiming from {@code eye} along {@code look} (within reach, and nearer than
	 * {@code blocked}, the first block in the way, if there is one), or null. (1.23.0) A hostile mob near your aim (see
	 * LOCK_SLOPE) is locked on to: the nearest to your aim wins, and it wins over a peaceful mob right under the crosshair,
	 * the way the swarm shot goes for the monster in a raid. A peaceful mob still needs aiming right at it.
	 */
	public static @Nullable Entity aim(final Player player, final Vec3 eye, final Vec3 look, final @Nullable Vec3 blocked) {
		final Vec3 end = blocked != null ? blocked : eye.add(look.scale(range()));
		final AABB area = new AABB(eye, eye.add(look.scale(range()))).inflate(1.5 + AIM_SLACK + LOCK_SLOPE * range());
		Entity best = null;
		double bestDistance = Double.MAX_VALUE;
		Entity locked = null;
		double lockedAngle = Double.MAX_VALUE;
		// (1.9.0: nothing within reach of your hand: a right-click there is for it, a villager to trade with, say, even
		// when the crosshair just misses it, never a yank)
		final double reach = player.entityInteractionRange() + 1.0;
		for (Entity entity : player.level().getEntities(player, area, e -> !e.isSpectator() && grabbable(e, player))) {
			if (entity.getBoundingBox().distanceToSqr(eye) <= reach * reach) {
				continue;
			}
			final java.util.Optional<Vec3> hit = entity.getBoundingBox().inflate(AIM_SLACK).clip(eye, end);
			if (hit.isPresent()) {
				final double distance = eye.distanceToSqr(hit.get());
				if (distance < bestDistance) {
					best = entity;
					bestDistance = distance;
				}
			}
			if (hostile(entity, player) && !nanotechbody.bloom.Lurker.disguised(entity)) {
				final Vec3 to = entity.getBoundingBox().getCenter().subtract(eye);
				final double along = to.dot(look);
				if (along <= 0.0 || along > range()) {
					continue;
				}
				final double off = to.subtract(look.scale(along)).length();
				final double allowed = AIM_SLACK + entity.getBbWidth() / 2.0 + LOCK_SLOPE * along;
				if (off <= allowed && off / along < lockedAngle && player.hasLineOfSight(entity)) {
					locked = entity;
					lockedAngle = off / along;
				}
			}
		}
		if (best != null && hostile(best, player)) {
			return best;
		}
		return locked != null ? locked : best;
	}
}
