package nanotechbody.form;

import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jspecify.annotations.Nullable;

/**
 * (1.34.0) Swinging along on the grapple arm: you travel where you look. You needn't look at anything to hold on to: the strand
 * finds itself a hold beside you, ahead or above you (a wall, a cliff, a treetop), and that only holds you up. Your way goes
 * straight on through the valley or down the street, whichever side of it the strand is on.
 *
 * It's a smooth arc: it lets you drop, catches you above the ground, and throws you up again. What you lose in height you get in
 * speed. With the forward key held it lets go by itself at the top of the far side, so the next strand can take over; without it
 * you stay on the strand, and it's the plain old rope swing from there (see GrappleRules, which has all the other ways of
 * hanging on something and being pulled to it).
 *
 * Everything here runs in the player's own game, for their own player.
 */
public final class SwingRules {
	private SwingRules() {
	}

	/** Gravity (blocks a tick, each tick), and how much more of it there is on the way down on the strand: a swing has some weight. */
	private static final double GRAVITY = 0.08;
	private static final double HEAVY = 0.045;
	/** How far off it looks for a hold (blocks). */
	private static final double REACH = 64.0;
	/** Your feet stay this far off the ground (blocks). */
	private static final double CLEAR = 1.3;
	/** How wide the arc is: this (blocks), and this much more for every block a tick you're fast; no wider, and no tighter than these. */
	private static final double ROUND = 11.0;
	private static final double ROUND_FAST = 6.0;
	private static final double ROUND_MOST = 24.0;
	private static final double ROUND_LEAST = 6.0;
	/** How far down it lets you drop (blocks), how much further for every degree you look down, and how far at most. */
	private static final double DIP = 8.5;
	private static final double DIP_LOOK = 0.14;
	private static final double DIP_MOST = 13.0;
	/** How fast it brings you to (blocks a tick, as high up as you're going), by how much a tick, and the fastest it ever gets. */
	private static final double CRUISE = 0.92;
	private static final double PUMP = 0.03;
	private static final double FASTEST = 2.1;
	private static final double BRAKE = 0.05;
	/** How quickly your way turns to where you look: the share of the difference a tick, and at most so many degrees (on the strand, and in between). */
	private static final double EASE = 0.28;
	private static final double TURN = 8.0;
	private static final double TURN_FLYING = 4.5;
	/** The left and right keys turn your way off where you look by this much (degrees). */
	private static final double KEYS = 35.0;
	/** How high it takes you: this share of the way up to its holds (blocks over the ground, at least and at most), and looking up, this much more a degree. */
	private static final double HIGH = 0.5;
	private static final double HIGH_LEAST = 7.0;
	private static final double HIGH_MOST = 20.0;
	private static final double HIGH_LOOK = 0.16;
	/** It lets go once you're going up this steeply (degrees), or fast enough to get as high as it wants you. */
	private static final double STEEP = 44.0;
	private static final double STEEPEST = 62.0;
	/** The next strand goes out once you're going up no faster than this (blocks a tick). */
	public static final double NEXT = 0.4;
	/** How far down it looks for the ground (blocks). */
	private static final double DEEP = 40.0;
	private static final double RAD = Math.PI / 180.0;

	// ------------------------------------------------------------------ what to hold on to

	/** Where it looks for a hold: so many degrees to each side of where you look, and up from level. */
	private static final int[] SIDES = {0, -9, 9, -18, 18, -28, 28, -39, 39, -51, 51, -64, 64, -78, 78};
	private static final int[] UPS = {9, 17, 25, 34, 43, 52, 62, 73};
	/** A narrow tower or a thin tree can stand between two of those: with nothing found, the next look is shifted by this much (to the side, up). */
	private static final int[][] SHIFTS = {{0, 0}, {4, 4}, {-4, -4}};
	private static int shift;
	/** A hold no higher than this over your eyes (blocks) is no use, and there's no more use in one higher up than that. */
	private static final double UP_LEAST = 2.2;
	private static final double UP_GOOD = 11.0;
	private static final double UP_MUCH = 20.0;

	/** A hold for a swing: what the arm would grab, where that is from you (degrees to the side, and up), and how good it is. */
	public record Spot(BlockHitResult hit, int side, int up, double worth) {
	}

	/** Which side of you the last strand held on to (1 left, -1 right, 0 neither): the next one likes the other side. */
	private static int lastSide;

	/**
	 * The best hold for a swing the way you look, or null if there's none: high enough to hang from, some way ahead, not too far
	 * off to the side, near where you look, and the other side from last time. And about where the last look found one ({@code
	 * had}), so it moves along with you instead of jumping about. {@code sure}: it's now that it matters, so it looks between the
	 * usual places, too, before it says there's nothing.
	 */
	public static @Nullable Spot find(final Player player, final @Nullable Spot had, final boolean sure) {
		for (int k = 0; k < (sure ? SHIFTS.length : 1); k++) {
			final Spot spot = look(player, had);
			if (spot != null) {
				return spot;
			}
			shift = (shift + 1) % SHIFTS.length;
		}
		return null;
	}

	private static @Nullable Spot look(final Player player, final @Nullable Spot had) {
		final Vec3 eye = player.getEyePosition();
		final Vec3 way = way(player.getYRot());
		// (from the ground it pulls you up first, and you've gone a way by then)
		final double want = Math.clamp(5.0 + 8.0 * player.getDeltaMovement().horizontalDistance(), 7.0, 17.0) + (player.onGround() ? 5.0 : 0.0);
		final double reach = Math.min(REACH, GrappleRules.range());
		Spot best = null;
		for (int level : UPS) {
			final int up = level + SHIFTS[shift][1];
			for (int aside : SIDES) {
				final int side = aside + SHIFTS[shift][0];
				final Vec3 to = Vec3.directionFromRotation(-up, player.getYRot() + side).scale(reach);
				final BlockHitResult hit = player.level().clip(
					new ClipContext(eye, eye.add(to), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
				if (hit.getType() != HitResult.Type.BLOCK || hit.isInside()) {
					continue;
				}
				final double rise = hit.getLocation().y - eye.y;
				final double dx = hit.getLocation().x - eye.x;
				final double dz = hit.getLocation().z - eye.z;
				final double ahead = dx * way.x + dz * way.z;
				final double beside = dx * way.z - dz * way.x;
				if (rise < UP_LEAST || ahead < -1.0 || Math.hypot(ahead, beside) < 1.5 && rise < 4.0) {
					continue;
				}
				final double off = Math.toDegrees(Math.acos(Math.clamp(Math.cos((up + player.getXRot()) * RAD) * Math.cos(side * RAD), -1.0, 1.0)));
				double worth = 6.0 * Math.min(rise, UP_GOOD) / UP_GOOD - 0.1 * Math.max(0.0, rise - UP_MUCH) - 0.11 * Math.abs(ahead - want)
					- 0.06 * Math.abs(beside) - 0.012 * off;
				if (lastSide != 0 && Math.abs(beside) > 1.5 && Math.signum(beside) == lastSide) {
					worth -= 0.8;
				}
				if (had != null) {
					worth -= Math.min(1.4, 0.05 * (Math.abs(side - had.side) + Math.abs(up - had.up)));
				}
				if ((best == null || worth > best.worth) && !lava(player, eye, hit.getLocation())) {
					best = new Spot(hit, side, up, worth);
				}
			}
		}
		return best;
	}

	/** Is there lava between here and there, and you're not in it yourself? The strand would pull you in after it. */
	public static boolean lava(final Player player, final Vec3 from, final Vec3 to) {
		if (player.isInLava()) {
			return false;
		}
		final BlockHitResult wet = player.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, CollisionContext.empty()));
		return wet.getType() == HitResult.Type.BLOCK && player.level().getFluidState(wet.getBlockPos()).is(FluidTags.LAVA)
			&& wet.getLocation().distanceToSqr(from) < to.distanceToSqr(from) - 0.01;
	}

	/** Is there room to swing, the way you look (or round what's in the way)? Right in front of a wall there isn't: you go up that. */
	public static boolean room(final Player player) {
		final double fast = player.getDeltaMovement().horizontalDistance();
		final double far = Math.clamp(4.0 + fast * 7.0, 5.0, 14.0);
		final double[] heights = {0.35, 1.5};
		for (int off : GAPS) {
			if (Math.abs(off) <= 27 && open(player, player.getYRot() + off, far, heights) >= far - 0.01) {
				return true;
			}
		}
		return false;
	}

	// ------------------------------------------------------------------ the way ahead

	/** Something in the way: it looks for a gap this far to each side (degrees), and right up against it, further round. */
	private static final int[] GAPS = {0, -6, 6, -12, 12, -19, 19, -27, 27, -36, 36, -46, 46};
	private static final int[] CLOSE = {0, -6, 6, -12, 12, -19, 19, -27, 27, -36, 36, -46, 46, -60, 60, -78, 78};

	private static Vec3 way(final double yaw) {
		return new Vec3(-Math.sin(yaw * RAD), 0.0, Math.cos(yaw * RAD));
	}

	/** How far you could go this way before you'd bump into something (blocks, no more than {@code far}), at these heights over your feet. */
	private static double open(final Player player, final double yaw, final double far, final double[] heights) {
		final Vec3 way = way(yaw);
		final double half = player.getBbWidth() * 0.5 + 0.06;
		double least = far;
		for (double high : heights) {
			for (int side = -1; side <= 1; side += 2) {
				final Vec3 from = player.position().add(way.z * half * side, high, -way.x * half * side);
				final BlockHitResult hit = player.level().clip(
					new ClipContext(from, from.add(way.scale(least)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
				if (hit.getType() == HitResult.Type.BLOCK) {
					least = Math.min(least, hit.getLocation().distanceTo(from));
				}
			}
		}
		return least;
	}

	/** The highest ground (or water) under the way ahead, from so many blocks on to so many, or minus infinity if it's far down. */
	private static double lands(final Player player, final Vec3 way, final double from, final double to, final double step) {
		double top = Double.NEGATIVE_INFINITY;
		for (double k = from; k <= to + 1.0E-6; k += step) {
			final Vec3 over = player.position().add(way.x * k, 1.2 + Math.min(4.0, k * 0.3), way.z * k);
			final BlockHitResult hit = player.level().clip(
				new ClipContext(over, over.add(0.0, -DEEP, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, player));
			if (hit.getType() == HitResult.Type.BLOCK) {
				top = Math.max(top, hit.getLocation().y);
			}
		}
		return top;
	}

	// ------------------------------------------------------------------ the swing

	/** The swing you're on, or the flight after it: which way it's going (degrees, like a player's own turn), how fast along it and up. */
	private static double yaw;
	private static double fast;
	private static double rise;
	/** Being pulled up off the ground first, up to here; for so many ticks now. */
	private static boolean lifts;
	private static double to;
	private static int ticks;
	/** The arc: how far down it goes, how high it's meant to take you; the strand's caught you (how much of it, yet), and you're past the lowest point; how it bends. */
	private static double low;
	private static double goal;
	private static boolean caught;
	private static boolean past;
	private static double taut;
	private static double bend;
	/** The gap it's steering for (degrees off where you look), and where you were. */
	private static double gap;
	private static Vec3 was = Vec3.ZERO;
	private static Vec3 moved = Vec3.ZERO;

	/** It's time to let go: you're on the way up again, and holding on would only slow you down. */
	public static boolean done;
	/** Up against a wall you're looking at. */
	public static boolean atWall;
	/** You've stopped going anywhere: it's a plain rope from here. */
	static boolean hangs;
	/** The button's been down long enough to mean it (see NanoInput): on your feet, a quick click doesn't pull you off them. */
	public static boolean gripped;
	/** Swinging along, the button still down: between two strands. */
	public static boolean between;

	/**
	 * Is this player swinging along (on a strand, or between two)? Then treetops don't hold them up (see SlipRules). For the world, which
	 * only goes along with what your own game does: on a strand, or flying fast.
	 */
	public static boolean sweeps(final Player player) {
		if (player.level().isClientSide()) {
			return player.isLocalPlayer() && (between || GrappleRules.rides());
		}
		return GrappleRules.grappling(player) || !player.onGround() && player.getKnownMovement().horizontalDistance() > 0.4;
	}

	/** The strand's got hold: a swing begins with the speed you have. */
	static void begin(final Player player, final GrappleHold hold) {
		final Vec3 v = player.getDeltaMovement();
		fast = v.horizontalDistance();
		rise = v.y;
		yaw = fast > 0.2 ? Math.toDegrees(Math.atan2(-v.x, v.z)) : player.getYRot();
		gap = 0.0;
		done = false;
		atWall = false;
		hangs = false;
		ticks = 0;
		was = player.position();
		moved = Vec3.ZERO;
		final Vec3 way = way(yaw);
		final Vec3 at = hold.point().subtract(player.position());
		final double beside = at.x * way.z - at.z * way.x;
		lastSide = Math.abs(beside) > 1.5 ? (int) Math.signum(beside) : 0;
		final double ground = lands(player, way, 0.0, 14.0, 3.5);
		if (player.getY() - ground - CLEAR < 2.6) {
			lift(player, ground + CLEAR + Math.clamp((at.y - GrappleRules.HANDS) * 0.45, 3.2, 8.0));
		} else {
			arc(player, hold);
		}
	}

	/** Up first, to where there's room for an arc (as far as there's nothing over your head). */
	private static void lift(final Player player, final double high) {
		lifts = true;
		ticks = 0;
		final Vec3 eye = player.getEyePosition();
		final BlockHitResult over = player.level().clip(
			new ClipContext(eye, eye.add(0.0, 7.0, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		to = over.getType() == HitResult.Type.BLOCK ? Math.min(high, player.getY() + over.getLocation().y - eye.y - 0.4) : high;
	}

	/** The arc from here on: how far down it lets you drop, and how high it's meant to take you again. */
	private static void arc(final Player player, final GrappleHold hold) {
		lifts = false;
		ticks = 0;
		caught = false;
		past = false;
		taut = 0.0;
		bend = 0.0;
		final double down = player.getXRot();
		final double ground = lands(player, way(yaw), 0.0, 20.0, 4.0);
		final double deep = Math.clamp(DIP + Math.clamp(down * DIP_LOOK, -3.0, 8.0), 2.5, DIP_MOST);
		low = player.getY() - Math.clamp(Math.min(player.getY() - ground - CLEAR, deep), 0.6, DIP_MOST);
		final double over = ground == Double.NEGATIVE_INFINITY ? HIGH_MOST : player.getY() - ground;
		final double high = ground == Double.NEGATIVE_INFINITY ? HIGH_MOST : Math.clamp(HIGH * (hold.point().y - ground), HIGH_LEAST, HIGH_MOST);
		goal = Math.max(ground + 5.5, Math.min(player.getY() + Math.clamp((high - over) * 0.5, -2.5, 5.0), hold.point().y + 4.0))
			+ Math.clamp(-down, -30.0, 50.0) * HIGH_LOOK;
	}

	/** Your way turns to where you look (and the left and right keys a little off that), round what's in the way, and keeps off the walls beside it. */
	private static void steer(final Player player, final Vec3 input, final double most, final boolean minds) {
		double want = player.getYRot() - Math.clamp(input.x, -1.0, 1.0) * KEYS;
		if (Math.abs(Mth.wrapDegrees(want - yaw)) > 110.0) {
			return; // (looking back over your shoulder)
		}
		double aside = 0.0;
		if (minds && fast > 0.2) {
			final double far = Math.clamp(fast * 13.0, 6.0, 20.0);
			final double[] heights = {0.35, 1.6 + Math.clamp(rise * 5.0, -1.0, 3.0)};
			final double free = open(player, want, far, heights);
			if (free >= far - 0.01) {
				gap = 0.0;
			} else {
				double best = -9.0;
				double at = 0.0;
				for (int off : free < 2.5 ? CLOSE : GAPS) {
					final double worth = (off == 0 ? free : open(player, want + off, far, heights)) / far - Math.abs(off) / 80.0 - Math.abs(off - gap) / 220.0;
					if (worth > best) {
						best = worth;
						at = off;
					}
				}
				gap = at;
				want += at;
			}
			if (Math.abs(Mth.wrapDegrees(want - yaw)) < 30.0) {
				final double look = Math.clamp(fast * 9.0, 5.0, 15.0);
				final double[] middle = {1.0};
				final double right = open(player, yaw + 17.0, look, middle);
				final double left = open(player, yaw - 17.0, look, middle);
				final double near = 1.0 - Math.min(left, right) / look;
				if (near > 0.0 && Math.abs(left - right) > 0.4) {
					aside = Math.signum(right - left) * Math.min(3.5, near * 6.0);
				}
			}
		}
		yaw = Mth.wrapDegrees(yaw + Math.clamp(Mth.wrapDegrees(want - yaw) * EASE, -most, most) + aside);
	}

	/**
	 * One tick of the swing: how you move. {@code input} is the movement keys (strafe, up, forward). The left and right keys turn your
	 * way a little, back slows you down, crouch lets you down. See {@link #done}, {@link #hangs} and {@link #atWall} for how it ends.
	 */
	static @Nullable Vec3 ride(final Player player, final GrappleHold hold, final Vec3 input, final boolean lower) {
		final Vec3 gone = player.position().subtract(was);
		if (player.horizontalCollision && moved.lengthSqr() > 0.0) {
			// (into something: you've only the speed you got away with)
			final Vec3 way = way(yaw);
			fast = Math.min(fast, Math.max(0.0, gone.x * way.x + gone.z * way.z));
			atWall = Math.abs(Mth.wrapDegrees(player.getYRot() - yaw)) < 50.0 && open(player, player.getYRot(), 1.2, new double[] {0.35, 1.5}) < 0.8;
		} else {
			atWall = false;
		}
		if (player.verticalCollision && moved.y > 0.0 && gone.y < moved.y - 0.01) {
			rise = Math.min(rise, 0.0);
		}
		was = player.position();
		final boolean forward = input.z > 0.1;
		final boolean back = input.z < -0.1;
		steer(player, input, TURN, true);
		ticks++;
		if (lower && player.onGround()) {
			// crouching, you stay on your feet, and it holds on
			lift(player, player.getY() + Math.clamp((hold.point().y - player.getY() - GrappleRules.HANDS) * 0.45, 3.2, 8.0));
			moved = Vec3.ZERO;
			fast = player.getDeltaMovement().horizontalDistance();
			rise = 0.0;
			return null;
		}
		if (lifts) {
			if (player.onGround() && !gripped && ticks <= 1) {
				ticks = 0;
				moved = Vec3.ZERO;
				final Vec3 v = player.getDeltaMovement();
				fast = v.horizontalDistance();
				return null; // (still on your feet: you walk as usual till you hold on)
			}
			final double need = to - player.getY();
			if ((rise > 0.0 ? rise * rise / (2.0 * GRAVITY) : 0.0) < need && ticks < 14) {
				rise = Math.min(1.05, rise + 0.21);
			}
			rise -= GRAVITY;
			fast = Math.min(Math.max(fast, 0.72), fast + 0.07);
			if (ticks > 3 && rise < 0.02) {
				arc(player, hold);
			}
		} else {
			if (player.onGround() && ticks > 2) {
				// touched down: up again, if what it has is high enough
				if (hold.point().y - player.getY() > 3.5 && !back) {
					rise = Math.max(rise, 0.1);
					lift(player, player.getY() + Math.clamp((hold.point().y - player.getY()) * 0.4, 2.2, 5.0));
				} else {
					done = true;
				}
			} else {
				swings(player, hold, forward, back, lower);
			}
		}
		moved = way(yaw).scale(fast).add(0.0, rise, 0.0);
		return moved;
	}

	/** One tick on the arc. */
	private static void swings(final Player player, final GrappleHold hold, final boolean forward, final boolean back, final boolean lower) {
		final Vec3 way = way(yaw);
		if (lower) {
			low -= 0.3;
			goal -= 0.3;
		}
		low = Math.max(low, lands(player, way, 2.0, Math.clamp(fast * 9.0, 5.0, 16.0), 3.0) + CLEAR);
		// speed: what you lose in height you get in speed, and a little more as long as you're slower than you should be
		final double had = Math.max(0.01, Math.hypot(fast, rise));
		double angle = Math.atan2(rise, fast);
		final boolean down = angle < 0.0;
		double speed = had - (GRAVITY + (down ? HEAVY : 0.0)) * Math.sin(angle);
		if (back) {
			speed = Math.max(0.05, speed - BRAKE);
		} else if (forward) {
			final double want = Math.sqrt(Math.max(0.2, CRUISE * CRUISE + 2.0 * GRAVITY * (goal - player.getY())));
			if (speed < want) {
				speed = Math.min(want, speed + PUMP);
			}
		}
		speed = Math.min(speed, FASTEST);
		// the arc: just so wide that it ends right over the ground (or as far down as it lets you drop)
		final double round = Math.clamp(ROUND + ROUND_FAST * speed, 8.0, ROUND_MOST);
		final double left = player.getY() - low;
		final double falls = -(GRAVITY + HEAVY) * Math.cos(angle) / (speed * speed);
		if (!past && down) {
			final double need = left > 0.0 ? left / Math.max(1.0E-4, 1.0 - Math.cos(angle)) : 0.0;
			if (need <= round * 1.3 || caught) {
				caught = true;
				taut = Math.min(1.0, taut + 0.34);
				bend = taut / Math.clamp(need, ROUND_LEAST, round * 1.3);
			} else {
				bend += (falls - bend) * 0.6;
			}
		} else if (!past && !caught && left > 1.2) {
			bend += (falls - bend) * 0.6;
		} else {
			past = true;
			bend = Math.max(bend > 0.0 ? bend : 1.0 / round, 0.8 / round);
		}
		final Vec3 at = hold.point().subtract(player.position());
		final double ahead = at.x * way.x + at.z * way.z;
		final double above = at.y - GrappleRules.HANDS;
		// (the way a rope this long would have you go from here)
		final double turns = Math.atan2(-ahead, above) + speed / Math.max(3.0, Math.hypot(ahead, above));
		final boolean under = !forward && ahead < 2.0 && above > 1.0;
		if (under && angle < turns) {
			// under it, with no key held: the strand catches you, softly, and it's a rope to swing to and fro on from there
			angle += Math.min(turns - angle, (turns - angle) * 0.4 + 0.02);
		} else {
			angle = Math.clamp(angle + bend * speed, -70.0 * RAD, STEEPEST * RAD);
		}
		fast = speed * Math.cos(angle);
		rise = speed * Math.sin(angle);
		// and the end of it: let go on the way up, or hang on
		final boolean flat = ahead < -(at.y - GrappleRules.HANDS) * 2.6 - 5.0;
		if (forward) {
			final double top = player.getY() + (rise > 0.0 ? rise * rise / (2.0 * GRAVITY) * 0.9 : 0.0);
			done |= past && rise > 0.1 && (top >= goal || angle > STEEP * RAD) || flat;
		} else {
			hangs |= flat || under && turns - angle < 0.07 || past && (speed < 0.45 || angle > 56.0 * RAD) || speed < 0.15;
		}
	}

	/** Let go, and flying on: your way still turns to where you look, and back slows you down. {@code chain}: the next strand's coming, so it minds what's in the way. */
	static Vec3 fly(final Player player, final Vec3 v, final Vec3 input, final boolean chain) {
		fast = v.horizontalDistance();
		rise = v.y;
		yaw = fast > 0.05 ? Math.toDegrees(Math.atan2(-v.x, v.z)) : player.getYRot();
		steer(player, input, TURN_FLYING, chain);
		fast *= input.z < -0.1 ? 0.95 : 0.992;
		rise = (rise - GRAVITY) * 0.985;
		return way(yaw).scale(fast).add(0.0, rise, 0.0);
	}

	/** The speed the swing leaves you with. */
	static Vec3 speed() {
		return way(yaw).scale(fast).add(0.0, rise, 0.0);
	}

	// ------------------------------------------------------------------ being taken to what you look at

	/**
	 * Is there any point in the arm taking you to this block you're looking at? A wall, a ceiling, a treetop or a ledge: yes,
	 * however far off it is. The ground you could walk over to, or a step of a hillside that you'd be dragged along the ground to: no,
	 * it leaves you where you are.
	 */
	public static boolean worthGoing(final Player player, final BlockHitResult hit) {
		final Vec3 at = hit.getLocation();
		final Vec3 to = at.subtract(player.position());
		final double level = to.horizontalDistance();
		final boolean top = hit.getDirection() == Direction.UP;
		if (to.y >= 2.5 && (level < 32.0 || to.y > level * 0.14)) {
			return true;
		}
		if (!top && (wall(player, hit) || level < 28.0 && !player.onGround())) {
			return true;
		}
		// over there, with a drop in between that you can't walk across
		if (player.onGround() && to.y > -6.0 && level < 64.0) {
			for (double k = 0.3; k < 0.8; k += 0.2) {
				final Vec3 over = player.position().add(to.x * k, Math.max(0.0, to.y * k) + 1.0, to.z * k);
				final BlockHitResult below = player.level().clip(
					new ClipContext(over, over.add(0.0, -5.0, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
				if (below.getType() != HitResult.Type.BLOCK) {
					return true;
				}
			}
		}
		return false;
	}

	/** Is what it hit a wall, and not just a step: two blocks more of it above? */
	private static boolean wall(final Player player, final BlockHitResult hit) {
		for (int k = 1; k <= 2; k++) {
			final net.minecraft.core.BlockPos over = hit.getBlockPos().above(k);
			if (player.level().getBlockState(over).getCollisionShape(player.level(), over).isEmpty()) {
				return false;
			}
		}
		return true;
	}

	/** For the tests: what the swing's doing now. */
	public static String now() {
		return String.format(java.util.Locale.ROOT, "%s yaw %.0f fast %.2f rise %.2f low %.1f goal %.1f%s%s%s gap %.0f", lifts ? "lift" : caught ? past ? "up" : "caught" : "drop", yaw, fast,
			rise, low, goal, done ? " done" : "", hangs ? " hangs" : "", atWall ? " wall" : "", gap);
	}
}
