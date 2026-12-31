package nanotechbody.form;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * (1.33.3) Your speed comes along from one power into the next: off a swing into the wings, off the wings onto the thrusters,
 * out of a dive, out of a rolling ball. Before, every shape pulled you down to its own speed within half a second (from 27 blocks
 * a second to 13), and your feet stopped you dead. What's over a shape's own speed runs out slowly now, and wings that catch a
 * fall turn a part of it into speed ahead.
 */
public final class Carry {
	/** What's left of the speed over a shape's own after a tick: flying on, and with the wings' nose up to slow down. */
	public static final double KEEP = 0.965;
	private static final double NOSE_UP = 0.9;
	/** How much of the fall they catch the wings turn into speed ahead. */
	private static final double SWOOP = 0.35;
	/** On your feet: what's left of it after a tick, from how fast on (blocks a tick), and how long after the last shape (ticks). */
	private static final double RUN = 0.9;
	private static final double FAST = 0.42;
	private static final int AFTER = 100;

	private static double pace;
	private static int shaped = -1000;
	private static int air;

	private Carry() {
	}

	/** How fast to aim for (blocks a tick): a shape's own speed, or more while you're faster. follow: the share of the gap it closes a tick. */
	public static double aim(final double own, final double had, final double follow, final double keep) {
		return had <= own ? own : own + (had - own) * Math.max(0.0, 1.0 - (1.0 - keep) / follow);
	}

	/** How fast you're going the way you want to go (over the ground, blocks a tick). */
	public static double ahead(final Vec3 now, final double x, final double z) {
		final double size = Math.sqrt(x * x + z * z);
		return size < 1.0E-4 ? 0.0 : Math.max(0.0, (now.x * x + now.z * z) / size);
	}

	/** How fast the wings aim for this tick (blocks a tick), from their own speed (blocks a second) and where your nose points. */
	public static double wings(final Vec3 now, final double headingX, final double headingZ, final double speed, final float pitch, final double follow) {
		final double up = Math.min(1.0, Math.max(0.0, -pitch / 30.0));
		return aim(speed / 20.0, ahead(now, headingX, headingZ), follow, KEEP + (NOSE_UP - KEEP) * up);
	}

	/** What catching a fall gives the wings ahead this tick (blocks a tick). */
	public static double swoop(final Vec3 now, final double sink, final double catches) {
		return Math.max(0.0, -sink / 20.0 - now.y) * catches * SWOOP;
	}

	/** Your own game, every tick: down on your feet out of a fast shape or off a swing, you run the speed out as long as forward's held. */
	public static void feet(final Player player) {
		final NanoState state = NanoAttachments.get(player);
		final Vec3 now = player.getDeltaMovement();
		final double speed = now.horizontalDistance();
		final boolean feet = state.form() == NanoForm.HUMAN && !player.isFallFlying();
		// (the first tick after a flight you're on the ground without the game saying so)
		air = player.onGround() ? 0 : air + 1;
		if (!feet) {
			shaped = player.tickCount;
		}
		if (air > 1 || now.y > 0.0) {
			pace = speed;
			return;
		}
		if (!feet) {
			pace = Math.max(speed, pace * KEEP); // (down, but not out of the wings yet)
			return;
		}
		final double own = player.getSpeed() * 2.16;
		final var keys = ClimbRules.input(player);
		if (!state.absorbed() || pace < FAST && pace <= own * 1.4 || pace <= own * 1.05 || Math.abs(player.tickCount - shaped) > AFTER || !keys.forward() || keys.shift()
			|| player.isInWater() || player.horizontalCollision || player.isPassenger() || player.getAbilities().flying) {
			pace = 0.0;
			return;
		}
		pace = own + (pace - own) * RUN;
		// the way you're going, turning toward where you push
		final double yaw = Math.toRadians(player.getYRot());
		final double side = (keys.left() ? 1.0 : 0.0) - (keys.right() ? 1.0 : 0.0);
		final double wishX = -Math.sin(yaw) + Math.cos(yaw) * side;
		final double wishZ = Math.cos(yaw) + Math.sin(yaw) * side;
		final double x = (speed < 1.0E-4 ? 0.0 : now.x / speed) * 0.8 + wishX * 0.2;
		final double z = (speed < 1.0E-4 ? 0.0 : now.z / speed) * 0.8 + wishZ * 0.2;
		final double size = Math.sqrt(x * x + z * z);
		final double goes = Math.max(speed, pace - player.getSpeed());
		if (size > 1.0E-4) {
			player.setDeltaMovement(x / size * goes, now.y, z / size * goes);
		}
	}
}
