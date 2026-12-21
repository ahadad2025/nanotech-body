package nanotechbody.form;

import java.util.Optional;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The swarm shot: you throw a ball of your nanites at what you're aiming at. It locks on and follows it; when it gets
 * there it bursts into a tiny swarm, like bees, that goes at it for a second (four little stings, half a heart each),
 * then flies back into you. No cooldown: it only takes energy, and you can have a few swarms out at once. Aimed at
 * things lying on the ground (or anything a swarm kills), the swarm brings them back with it.
 *
 * The math here is shared: the world moves the real swarm, and players' games move the one they draw the same way.
 */
public final class SwarmShotRules {
	private SwarmShotRules() {
	}

	/** How far you can throw it, and how far it locks on (blocks). */
	public static final double RANGE = 32.0;
	/** The ball's speed on the way out (blocks a tick: 30 a second, a fast snowball). */
	public static final double FLY_SPEED = 1.5;
	/** The swarm's speed on the way back (blocks a tick). */
	public static final double BACK_SPEED = 1.1;
	/** How hard it turns toward where it's going, each tick (0 to 1): it homes in on a moving target. */
	public static final double HOMING = 0.4;
	/** How long the swarm goes at its target (ticks): a second. */
	public static final int STING_TICKS = 20;
	/** The stings in that second, and each one's damage (half a heart). */
	public static final int STINGS = 4;
	public static final float STING_DAMAGE = 1.0F;
	/** It gives up flying out after this long (ticks), and flying back after this long. */
	public static final int FLY_TIMEOUT = 40;
	public static final int BACK_TIMEOUT = 100;
	/** How many swarms one player can have out at once. */
	public static final int MAX_OUT = 5;
	/** This close to where it's going (blocks), it's there. */
	public static final double ARRIVE = 0.7;
	/** This close to you on the way back (blocks), it's back in you. */
	public static final double HOME = 0.9;
	/** Things lying this close to where the swarm was (blocks) come back with it, this many at most. */
	public static final double FETCH_RADIUS = 2.5;
	public static final int FETCH_MAX = 16;
	/** How much bigger than a mob's own box the aim is (blocks): a small mob far away is still easy to hit. */
	public static final double AIM_SLACK = 0.5;
	/** Nothing right under the crosshair: it still locks on to something this close to it (degrees off where you look). */
	public static final double AIM_CONE = 4.0;
	/**
	 * (1.19.5) Aimed at an animal (or nothing that fights), a monster this close to the crosshair (degrees) is what it goes
	 * for instead: in a raid, aiming past a villager's cow at a pillager gets the pillager.
	 */
	public static final double HOSTILE_CONE = 10.0;
	/** The world takes your game's word for what you aimed at if it's no farther off than this (degrees: you may have turned since). */
	public static final double AIM_TRUST = 25.0;

	/** What a swarm is doing (sent to players' games as it changes). */
	public static final byte FLY = 0;
	public static final byte STING = 1;
	public static final byte BACK = 2;
	public static final byte GONE = 3;

	/** Can you throw it from this form (your own shape, or flying on thrusters, gliding or on a wall)? */
	public static boolean throwsFrom(final NanoForm form) {
		return form == NanoForm.HUMAN || form == NanoForm.THRUST || form == NanoForm.GLIDER || form == NanoForm.CLIMB;
	}

	/**
	 * Would the swarm go at this, to sting it? (Not you, not an armor stand, not someone you can't hurt; from 1.19.5 not a
	 * villager, a trader, a golem, an allay, a happy ghast or anyone's pet either: see Friendly.)
	 */
	public static boolean stings(final Entity entity, final Player by) {
		if (!(entity instanceof LivingEntity living) || entity == by || !living.isAlive() || living.isRemoved() || living.isSpectator()
			|| entity instanceof ArmorStand || living.isInvisible() && !living.isCurrentlyGlowing()) {
			return false;
		}
		if (Friendly.spared(entity, by) || entity instanceof net.minecraft.world.entity.animal.golem.AbstractGolem
			&& !(entity instanceof net.minecraft.world.entity.monster.Enemy)) {
			return false;
		}
		if (entity instanceof Player other) {
			return !other.isCreative() && by.canHarmPlayer(other);
		}
		return true;
	}

	/** Would the swarm pick this up and bring it back (something lying on the ground, or experience)? */
	public static boolean fetches(final Entity entity) {
		return (entity instanceof ItemEntity || entity instanceof ExperienceOrb) && entity.isAlive() && !entity.isRemoved();
	}

	/**
	 * Can the swarm lock on to this? A creature it stings, something it hits the way an arrow would (an end crystal, a
	 * shulker bullet, a ghast's fireball, a wind charge: see ShotHits), or something lying around it brings back.
	 */
	public static boolean target(final Entity entity, final Player by) {
		return stings(entity, by) || ShotHits.hittable(entity) || fetches(entity);
	}

	/**
	 * What it locks on to, aiming from {@code eye} along {@code look} (within range, and nearer than {@code blocked}, the
	 * first block in the way, if there is one): whatever's under the crosshair first, else the thing closest to it within
	 * a few degrees. A mob wins over something lying on the ground. Null if there's nothing. (1.19.5) Something that
	 * doesn't fight (an animal) gives way to a monster near the crosshair (HOSTILE_CONE) that it can see.
	 */
	public static @Nullable Entity aim(final Player player, final Vec3 eye, final Vec3 look, final @Nullable Vec3 blocked, final boolean mobsOnly) {
		final Vec3 end = blocked != null ? blocked : eye.add(look.scale(RANGE));
		final double reach = eye.distanceTo(end);
		final AABB area = new AABB(eye, end).inflate(2.5);
		Entity under = null;
		double underDistance = Double.MAX_VALUE;
		Entity near = null;
		double nearScore = Double.MAX_VALUE;
		final double cone = Math.cos(Math.toRadians(AIM_CONE));
		for (Entity entity : player.level().getEntities(player, area, e -> mobsOnly ? stings(e, player) : target(e, player))) {
			final AABB box = entity.getBoundingBox().inflate(AIM_SLACK);
			final Optional<Vec3> hit = box.clip(eye, end);
			// (things lying on the ground count as a little farther: a mob in front of them wins; an end crystal or a
			// fireball, a little: a mob right in front of one wins)
			final double rank = stings(entity, player) ? 0.0 : ShotHits.hittable(entity) ? 0.5 : 3.0;
			if (hit.isPresent()) {
				final double distance = eye.distanceTo(hit.get()) + rank;
				if (distance < underDistance) {
					under = entity;
					underDistance = distance;
				}
				continue;
			}
			final Vec3 to = box.getCenter().subtract(eye);
			final double distance = to.length();
			if (distance < 1.0E-3 || distance > reach + 1.0) {
				continue;
			}
			final double dot = to.scale(1.0 / distance).dot(look);
			if (dot < cone || nanotechbody.bloom.Lurker.disguised(entity)) {
				continue;
			}
			// the nearer the crosshair the better (and a mob before something lying on the ground)
			final double score = (1.0 - dot) * 1000.0 + rank;
			if (score < nearScore && player.hasLineOfSight(entity)) {
				near = entity;
				nearScore = score;
			}
		}
		final Entity picked = under != null ? under : near;
		if (picked != null && !(picked instanceof LivingEntity) || picked != null && Friendly.hostile(picked, player)) {
			return picked;
		}
		// an animal, or nothing: a monster near where you aim, if there is one (the nearest the crosshair)
		final double wide = Math.cos(Math.toRadians(HOSTILE_CONE));
		Entity hostile = null;
		double best = Double.MAX_VALUE;
		for (Entity entity : player.level().getEntities(player, new AABB(eye, eye.add(look.scale(reach))).inflate(reach * 0.2 + 2.5),
			e -> Friendly.hostile(e, player) && stings(e, player) && !nanotechbody.bloom.Lurker.disguised(e))) {
			final Vec3 to = entity.getBoundingBox().getCenter().subtract(eye);
			final double distance = to.length();
			if (distance < 1.0E-3 || distance > reach + 1.0) {
				continue;
			}
			final double dot = to.scale(1.0 / distance).dot(look);
			if (dot >= wide && 1.0 - dot < best && player.hasLineOfSight(entity)) {
				hostile = entity;
				best = 1.0 - dot;
			}
		}
		return hostile != null ? hostile : picked;
	}

	/** Is this aim close enough to where you're looking (degrees) to believe it? */
	public static boolean believable(final Vec3 eye, final Vec3 look, final Entity entity) {
		final Vec3 to = middle(entity).subtract(eye);
		final double distance = to.length();
		return distance < 1.0E-3 || to.scale(1.0 / distance).dot(look) >= Math.cos(Math.toRadians(AIM_TRUST));
	}

	/** Where the ball comes out: your right hand, about (a bit in front of you, below your eyes). */
	public static Vec3 hand(final Player player) {
		final double yaw = Math.toRadians(player.getYRot());
		final double scale = player.getScale();
		final double ahead = 0.45 * scale;
		final double right = 0.35 * scale;
		// (the way you face is -sin, cos; your right is -cos, -sin)
		return new Vec3(player.getX() - Math.sin(yaw) * ahead - Math.cos(yaw) * right,
			player.getEyeY() - 0.35 * scale,
			player.getZ() + Math.cos(yaw) * ahead - Math.sin(yaw) * right);
	}

	/** Where the swarm goes on a target (the middle of it). */
	public static Vec3 middle(final Entity entity) {
		return entity.getBoundingBox().getCenter();
	}

	/** Where the swarm comes back to: your chest. */
	public static Vec3 home(final Player player) {
		return new Vec3(player.getX(), player.getY() + player.getBbHeight() * 0.62, player.getZ());
	}

	/**
	 * The new speed for one tick toward {@code goal} at {@code speed}: it turns that way a share at a time (so a moving
	 * target is followed in a curve) and never overshoots the goal.
	 */
	public static Vec3 steer(final Vec3 pos, final Vec3 velocity, final Vec3 goal, final double speed) {
		final Vec3 to = goal.subtract(pos);
		final double distance = to.length();
		if (distance < 1.0E-4) {
			return Vec3.ZERO;
		}
		final Vec3 want = to.scale(Math.min(speed, distance) / distance);
		final Vec3 turned = velocity.add(want.subtract(velocity).scale(HOMING));
		final double length = turned.length();
		final double go = Math.min(speed, distance);
		// full speed along the turned way (never faster, never past the goal)
		return length < 1.0E-4 ? want : turned.scale(go / length);
	}

	/** Which ticks of the sting second the stings land on (counted from the start of it). */
	public static boolean stingsOn(final int tick) {
		final int every = STING_TICKS / STINGS;
		return tick % every == 2 && tick / every < STINGS;
	}
}
