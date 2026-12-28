package nanotechbody.form;

import nanotechbody.NanoMath;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import nanotechbody.NanoSounds;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The ball: how it rolls and bounces. These rules run wherever the player's movement is worked out
 * (your own game, for your own player), through {@code LivingEntityMixin} and {@code EntityMixin}.
 *
 * It picks up speed quickly (to about 13 blocks a second), keeps it, steers well on the ground and a fair bit in the
 * air, and bounces off the ground and off walls. Hold jump as it lands and each bounce goes higher, up to about 22
 * blocks after four or five. Holding crouch is the brake: no bounces, and it won't roll off edges.
 */
public final class BallRules {
	private BallRules() {
	}

	private static BallRules.Roll roll(final Player player) {
		return (player.level().isClientSide() ? ROLLS : WORLDS).computeIfAbsent(player, p -> new BallRules.Roll());
	}

	public static BallRules.Going going(final Player player, final double wishX, final double wishZ) {
		BallRules.Roll roll = roll(player);
		Vec3 motion = player.getDeltaMovement();
		if (player.onGround()) {
			roll.from = player.getY();
			roll.flung = false;
			roll.air = 0;
		} else if (++roll.air == 1 && motion.y > 0.25) {
			roll.flung = true;
		}

		double speed = Math.hypot(motion.x, motion.z);
		double wish = Math.hypot(wishX, wishZ);
		double along = motion.x * wishX + motion.z * wishZ;
		if (wish > 0.05 && along < 0.0 && player.tickCount - roll.wallAt < 14) {
			return BallRules.Going.FREE;
		} else {
			return player.onGround() && wish > 0.05 && along >= 0.2 * speed * wish && speed > 0.065 / (1.0 - rollKeep(0.6F)) * Math.min(1.0, wish) * 1.02
				? BallRules.Going.FAST
				: BallRules.Going.KEYS;
		}
	}

	public static double offWall(final Player player, final double speed) {
		double fast = Math.abs(speed);
		Input keys = ClimbRules.input(player);
		boolean push = keys.forward() || keys.backward() || keys.left() || keys.right() || keys.jump();
		double after = push ? Math.min(Math.max(fast, 1.6), fast + 0.11) : fast * 0.85;
		return speed > 0.0 ? -after : after;
	}

	public static double hitWall(final Player player, final double wall, final double up) {
		roll(player).wallAt = player.tickCount;
		roll(player).spedAt = player.tickCount;
		return pumping(player) ? Math.max(up, 0.46 + wall * 0.12) : up;
	}

	public static boolean rolledDown(final Player player) {
		BallRules.Roll roll = roll(player);
		double drop = roll.from - player.getY();
		return roll.air > 0 && !roll.flung && !pumping(player) && drop > 0.05 && drop <= 1.3;
	}

	public static double downhill(final Player player, final double speed) {
		roll(player).spedAt = player.tickCount;
		return speed <= 0.15 ? 1.0 : Math.max(1.0, Math.min(1.3, Math.sqrt(speed * speed + 0.05 * (roll(player).from - player.getY()))) / speed);
	}

	public static boolean sped(final Player player) {
		return roll(player).spedAt == player.tickCount;
	}

	/** Push from the keys on ordinary ground (blocks per tick, each tick). With {@link #rollKeep} it tops out near 13 blocks a second. */
	public static final double ROLL_PUSH = 0.065;
	/** Push from the keys in the air: enough to steer a long bounce where you want it to land. */
	public static final double AIR_PUSH = 0.02;
	/** Speed kept each tick in the air: a ball keeps flying the way it was going. */
	public static final double AIR_KEEP = 0.99;
	/** Up and down speed kept each tick in the air (a little more than a player keeps, so big bounces stay big). */
	public static final double AIR_FALL_KEEP = 0.99;
	/** How far the keys turn the way it's rolling each tick (radians): on the ground, and in the air. */
	public static final double TURN = 0.12;
	public static final double AIR_TURN = 0.05;
	/** Bounce off the ground: the share of the falling speed that comes back up. */
	public static final double BOUNCE = 0.7;
	/** Slower than this (blocks per tick) and it just lands: short drops don't set off a string of little hops. */
	public static final double BOUNCE_MIN = 0.25;
	/**
	 * Holding jump as it lands pushes off the ground too: the bounce comes back with all of its speed and this much more,
	 * so each one goes higher (about 4, 9, 16, 21 blocks), up to {@link #PUMP_TOP}.
	 */
	public static final double PUMP = 0.4;
	/** The fastest a pumped bounce leaves the ground (blocks per tick): about 22 blocks high. */
	public static final double PUMP_TOP = 2.0;
	/** Bounce off a wall, and how fast you have to hit it for that (slower and it just stops). */
	public static final double WALL_BOUNCE = 0.85;
	public static final double WALL_MORE = 0.11;
	public static final double WALL_TOP = 1.6;
	public static final double WALL_KICK = 0.46;
	public static final double WALL_MIN = 0.18;
	/** Bounce off a ceiling. */
	public static final double CEILING_BOUNCE = 0.4;
	public static final double FAST_KEEP = 0.993;
	public static final int OFF_WALL = 14;
	public static final double DOWN = 1.3;
	private static final double DOWNHILL = 0.05;
	private static final double DOWNHILL_TOP = 1.3;
	private static final Map<Player, BallRules.Roll> ROLLS = Collections.synchronizedMap(new WeakHashMap<>());
	private static final Map<Player, BallRules.Roll> WORLDS = Collections.synchronizedMap(new WeakHashMap<>());

	/** Is this player a ball right now (and not flying, riding or gliding)? */
	public static boolean rolling(final Player player) {
		final NanoState state = NanoAttachments.get(player);
		return state.form() == NanoForm.BALL && state.feature(NanoFeatures.BALL) && !player.isSpectator() && !player.isPassenger()
			&& !player.getAbilities().flying && !player.isFallFlying();
	}

	/** How much of the keys' push the ground lets through: 1 on ordinary ground, much less on ice. */
	public static double grip(final float blockFriction) {
		return NanoMath.clamp(slip(blockFriction) / slip(0.6F), 0.15, 1.2);
	}

	/** Speed kept each tick rolling on this ground: most of it on ordinary ground, nearly all on ice. */
	public static double rollKeep(final float blockFriction) {
		return 1.0 - slip(blockFriction) * 0.2;
	}

	/**
	 * Steering: turns the way the ball is rolling ({@code motion}) toward where the keys point ({@code wishX}, {@code wishZ}:
	 * a direction in the world) by up to {@code most} radians, keeping its speed. Keys pointing back against the roll
	 * don't turn it (they brake, through the push).
	 */
	public static net.minecraft.world.phys.Vec3 steer(final net.minecraft.world.phys.Vec3 motion, final double wishX, final double wishZ, final double most) {
		final double speed = Math.sqrt(motion.x * motion.x + motion.z * motion.z);
		final double wish = Math.sqrt(wishX * wishX + wishZ * wishZ);
		if (speed < 0.02 || wish < 1.0E-3) {
			return motion;
		}
		final double from = Math.atan2(motion.z, motion.x);
		final double to = Math.atan2(wishZ, wishX);
		final double gap = Mth.wrapDegrees((to - from) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
		if (Math.abs(gap) > 1.75) {
			return motion;
		}
		final double turned = from + NanoMath.clamp(gap, -most, most);
		return new net.minecraft.world.phys.Vec3(Math.cos(turned) * speed, motion.y, Math.sin(turned) * speed);
	}

	private static double slip(final float blockFriction) {
		return 1.0 - blockFriction * 0.91;
	}

	/** Is jump held (pushing off as the ball lands)? */
	public static boolean pumping(final Player player) {
		return ClimbRules.input(player).jump();
	}

	/**
	 * The ball just bounced ({@code ground} and {@code wall}: how fast it hit, blocks per tick). Your own game plays
	 * the sound for you right away; everyone else hears the world's copy of ground bounces (see NanoServer).
	 */
	public static void bounced(final Player player, final double ground, final double wall) {
		if (!player.level().isClientSide()) {
			return;
		}
		final double hit = Math.max(ground, wall);
		final float volume = (float) NanoMath.clamp(hit * 0.9, 0.18, 0.9);
		final float pitch = (float) NanoMath.clamp(1.35 - hit * 0.45, 0.75, 1.3) + player.getRandom().nextFloat() * 0.08F;
		// played "except" this player: on your own game that means it plays only for you
		player.level().playSound(player, player.getX(), player.getY(), player.getZ(), NanoSounds.BOUNCE, SoundSource.PLAYERS, volume, pitch);
	}

	/** The world's copy of a ground bounce, for everyone near the ball except its player (who already heard it). */
	public static float landingVolume(final double fallDistance) {
		return (float) NanoMath.clamp(fallDistance / 5.0, 0.18, 0.9);
	}

	public enum Going {
		KEYS,
		FAST,
		FREE;
	}

	private static final class Roll {
		private int wallAt = -100;
		private double from;
		private boolean flung;
		private int air;
		private int spedAt = -100;
	}
}
