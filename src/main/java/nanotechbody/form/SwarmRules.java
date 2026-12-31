package nanotechbody.form;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The scout swarm: how it flies. These rules run wherever the player's movement is worked out (your own
 * game, for your own player), through {@code PlayerMixin}.
 *
 * Forward flies where you look (up and down too), left and right strafe, jump rises, crouch sinks, and
 * sprint flies faster. Let go of the keys and it slows to a hover. It never falls.
 */
public final class SwarmRules {
	private SwarmRules() {
	}

	/**
	 * Flying speed (blocks per tick): about 6.5 blocks a second; on its boost (1.9.0: sprint held, going forward) 12,
	 * costing more (see EnergyRules.SWARM_BOOST).
	 */
	public static final double SPEED = 0.33;
	public static final double FAST = 0.6;
	/** Rising and sinking speed (blocks per tick). */
	public static final double CLIMB = 0.26;
	/** How quickly it changes speed: the share of the difference made up each tick. */
	public static final double FOLLOW = 0.14;

	/**
	 * (1.27.0) Set by the client: your own game moving you along the Lattice this tick (see LatticeRideRules and the
	 * client's LatticeRide). True when it moved you (the swarm's own flying is skipped then).
	 */
	public static java.util.function.Predicate<Player> clientLatticeRide = player -> false;

	/** Is this player flying as a swarm right now? */
	public static boolean flying(final Player player) {
		final NanoState state = NanoAttachments.get(player);
		return state.form() == NanoForm.SWARM && state.feature(NanoFeatures.SWARM) && !player.isSpectator() && !player.isPassenger();
	}

	/** On the swarm's boost (1.9.0): sprint held, going forward. */
	public static boolean boosting(final Input input) {
		return input.sprint() && input.forward();
	}

	/** One tick of flight: the speed the keys ask for, eased toward from the speed it has ({@code now}). */
	public static Vec3 motion(final Player player, final Input input, final Vec3 now) {
		return motion(player, input, now, false);
	}

	/** (1.33.3) Still faster than this flies by itself, with speed from before it began, and forward held? */
	public static boolean faster(final Player player, final Input input, final Vec3 now) {
		return input.forward() && now.horizontalDistance() > (boosting(input) ? FAST : SPEED);
	}

	/** One tick of it; with speed brought along from another shape, what's over its own runs out slowly (see Carry). */
	public static Vec3 motion(final Player player, final Input input, final Vec3 now, final boolean brought) {
		final float yaw = player.getYRot() * Mth.DEG_TO_RAD;
		final float pitch = player.getXRot() * Mth.DEG_TO_RAD;
		final Vec3 look = new Vec3(-Mth.sin(yaw) * Mth.cos(pitch), -Mth.sin(pitch), Mth.cos(yaw) * Mth.cos(pitch));
		final Vec3 left = new Vec3(Mth.cos(yaw), 0.0, Mth.sin(yaw));
		final double forward = (input.forward() ? 1.0 : 0.0) - (input.backward() ? 1.0 : 0.0);
		final double sideways = (input.left() ? 1.0 : 0.0) - (input.right() ? 1.0 : 0.0);
		final double up = (input.jump() ? 1.0 : 0.0) - (input.shift() ? 1.0 : 0.0);
		Vec3 wish = look.scale(forward).add(left.scale(sideways));
		if (wish.lengthSqr() > 1.0) {
			wish = wish.normalize();
		}
		double speed = boosting(input) ? FAST : SPEED;
		if (brought && forward > 0.0) {
			speed = Carry.aim(speed, Carry.ahead(now, wish.x, wish.z), FOLLOW, Carry.KEEP);
		}
		final Vec3 target = wish.scale(speed).add(0.0, up * CLIMB, 0.0);
		return now.add(target.subtract(now).scale(FOLLOW));
	}
}
