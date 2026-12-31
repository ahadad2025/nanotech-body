package nanotechbody.form;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Function;
import net.minecraft.core.Direction.Axis;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * The wall climber: strands of nanites hold you on a wall. Forward climbs up, back climbs down,
 * left and right move along the wall, jump leaps off it, crouch lets go. Reaching the top pulls
 * you up over the edge. Both sides (your game and the world) work this out the same way.
 */
public final class ClimbRules {
	private ClimbRules() {
	}

	private static Map<Player, ClimbRules.Climb> climbs(final Player player) {
		return player.level().isClientSide() ? CLIMBS : WORLDS;
	}

	private static ClimbRules.Climb climb(final Player player) {
		return climbs(player).computeIfAbsent(player, p -> new ClimbRules.Climb());
	}

	/** How close (blocks) a wall has to be to hold on to it. */
	private static final double REACH = 0.12;
	/** Speeds, in blocks per tick (20 ticks a second). */
	private static final double UP = 0.2;
	private static final double DOWN = 0.24;
	private static final double SIDEWAYS = 0.16;
	/** A slight pull into the wall, so you stay touching it. */
	private static final double STICK = 0.04;
	public static final double PUSHES = 0.5;
	private static final double STAYS = 0.3;
	private static final int ROUND = 40;
	private static final double ALONG = 1.25;
	private static final double OUT = 2.3;
	private static final double CLEAR = 0.04;
	private static final double HOLDS = 0.3;
	private static final int CAUGHT = 10;

	/**
	 * A wall next to the player: which way it is ({@code dx}, {@code dz}: one of the four flat directions)
	 * and where its face is (the world x for an east or west wall, the world z for a north or south one).
	 */
	public record Wall(int dx, int dz, double surface) {
	}

	/** The keys a player is holding. Your game fills this in for you; the world uses what your game last sent. */
	private static final Map<Player, ClimbRules.Climb> CLIMBS = Collections.synchronizedMap(new WeakHashMap<>());
	private static final Map<Player, ClimbRules.Climb> WORLDS = Collections.synchronizedMap(new WeakHashMap<>());
	public static Function<Player, Input> clientInput = player -> Input.EMPTY;

	public static Input input(final Player player) {
		if (player instanceof ServerPlayer serverPlayer) {
			return serverPlayer.getLastClientInput();
		}
		return clientInput.apply(player);
	}

	/** Is this player clinging to a wall right now (in the climber form, with a wall to hold)? */
	public static boolean climbing(final Player player) {
		final NanoState state = NanoAttachments.get(player);
		return state.form() == NanoForm.CLIMB && state.feature(NanoFeatures.CLIMB) && canHold(player);
	}

	/** Things that rule out holding a wall at all. */
	public static boolean canHold(final Player player) {
		return !player.isSpectator() && !player.isPassenger() && !player.isFallFlying() && !player.isInWater()
			&& !player.getAbilities().flying;
	}

	/** The wall to hold on to: of the walls touching the player, the one they face most. Null if there's none. */
	public static ClimbRules.@Nullable Wall wall(final Player player) {
		float yaw = player.getYRot() * (float) (Math.PI / 180.0);
		ClimbRules.Climb climb = NanoAttachments.get(player).form() == NanoForm.CLIMB ? climbs(player).get(player) : null;
		ClimbRules.Wall best = wall(player, -Mth.sin(yaw), Mth.cos(yaw), climb != null ? climb.wall : null);
		if (climb != null && best != null) {
			climb.wall = best;
		}

		return best;
	}

	public static ClimbRules.@Nullable Wall shown(final Player player) {
		ClimbRules.Wall wall = wall(player);
		if (wall == null) {
			ClimbRules.Climb climb = climbs(player).get(player);
			return climb != null ? climb.wall : null;
		} else {
			climb(player).wall = wall;
			return wall;
		}
	}

	public static ClimbRules.@Nullable Wall wall(final Player player, final double toX, final double toZ, final ClimbRules.@Nullable Wall held) {
		AABB box = player.getBoundingBox();
		if (!player.level().noCollision(player, box.deflate(0.001))) {
			return null;
		}

		ClimbRules.Wall best = null;
		double bestFacing = -2.0;

		for (int i = 0; i < 4; i++) {
			int dx = i == 0 ? 1 : (i == 1 ? -1 : 0);
			int dz = i == 2 ? 1 : (i == 3 ? -1 : 0);
			AABB reach = box.expandTowards(dx * 0.12, 0.0, dz * 0.12).deflate(0.0, 0.01, 0.0);
			if (!player.level().noCollision(player, reach)) {
				double facing = dx * toX + dz * toZ + (held != null && held.dx() == dx && held.dz() == dz ? 0.3 : 0.0);
				if (facing > bestFacing) {
					bestFacing = facing;
					double surface = dx > 0
						? Math.floor(box.maxX + 0.12)
						: (dx < 0 ? Math.ceil(box.minX - 0.12) : (dz > 0 ? Math.floor(box.maxZ + 0.12) : Math.ceil(box.minZ - 0.12)));
					best = new ClimbRules.Wall(dx, dz, surface);
				}
			}
		}

		return best;
	}

	/** How much the player faces the wall (1 = straight at it). */
	public static double facing(final Player player, final Wall wall) {
		final float yaw = player.getYRot() * Mth.DEG_TO_RAD;
		return wall.dx() * -Mth.sin(yaw) + wall.dz() * Mth.cos(yaw);
	}

	/**
	 * Is this a wall worth climbing: does it go on above your head (at least 2 blocks tall where you are), so it
	 * isn't a step or a bump you could just jump up onto? (Running up hills and through caves shouldn't grab on.)
	 */
	public static boolean tallWall(final Player player, final Wall wall) {
		// a thin slice just in front of you (not above you: a cave ceiling over your head isn't a wall), which has to be
		// solid both at chest height and at head height
		final AABB box = player.getBoundingBox();
		final double minX = wall.dx() > 0 ? box.maxX : wall.dx() < 0 ? box.minX - REACH : box.minX;
		final double maxX = wall.dx() > 0 ? box.maxX + REACH : wall.dx() < 0 ? box.minX : box.maxX;
		final double minZ = wall.dz() > 0 ? box.maxZ : wall.dz() < 0 ? box.minZ - REACH : box.minZ;
		final double maxZ = wall.dz() > 0 ? box.maxZ + REACH : wall.dz() < 0 ? box.minZ : box.maxZ;
		final AABB chest = new AABB(minX, box.minY + 0.9, minZ, maxX, box.minY + 1.3, maxZ);
		final AABB head = new AABB(minX, box.minY + 1.5, minZ, maxX, box.minY + 2.0, maxZ);
		return !player.level().noCollision(player, chest) && !player.level().noCollision(player, head);
	}

	/**
	 * Is this wall taller than a ledge the body could just pour up (see FlowRules), measured from the ground under you?
	 * Jumping at a short ledge shouldn't grab it: you flow up those. (With flowing switched off, every wall counts.)
	 */
	public static boolean beyondFlow(final Player player, final Wall wall) {
		if (!NanoAttachments.get(player).feature(NanoFeatures.FLOW)) {
			return true;
		}
		final AABB box = player.getBoundingBox();
		double floor = box.minY - 3.0;
		for (net.minecraft.world.phys.shapes.VoxelShape shape : player.level().getBlockCollisions(player,
			new AABB(box.minX, box.minY - 3.0, box.minZ, box.maxX, box.minY + 1.0E-3, box.maxZ))) {
			final double top = shape.max(net.minecraft.core.Direction.Axis.Y);
			if (top <= box.minY + 1.0E-3) {
				floor = Math.max(floor, top);
			}
		}
		final double minX = wall.dx() > 0 ? box.maxX : wall.dx() < 0 ? box.minX - REACH : box.minX;
		final double maxX = wall.dx() > 0 ? box.maxX + REACH : wall.dx() < 0 ? box.minX : box.maxX;
		final double minZ = wall.dz() > 0 ? box.maxZ : wall.dz() < 0 ? box.minZ - REACH : box.minZ;
		final double maxZ = wall.dz() > 0 ? box.maxZ + REACH : wall.dz() < 0 ? box.minZ : box.maxZ;
		final double above = FlowRules.SPRINT_STEP * player.getScale() + 0.2;
		return !player.level().noCollision(player, new AABB(minX, floor + above, minZ, maxX, floor + above + 0.4, maxZ));
	}

	/**
	 * (1.33.3) Is there a way in under this wall, right in front of you: a doorway, a gate, a cave's mouth? Running and jumping
	 * into a house, your head meets the wall above the door; that isn't a wall to climb, you're on your way in.
	 */
	public static boolean wayIn(final Player player, final Wall wall) {
		final AABB box = player.getBoundingBox();
		double floor = Double.NaN;
		for (VoxelShape shape : player.level().getBlockCollisions(player, new AABB(box.minX, box.minY - 1.6, box.minZ, box.maxX, box.minY + 1.0E-3, box.maxZ))) {
			final double top = shape.max(Axis.Y);
			if (top <= box.minY + 1.0E-3 && !(top <= floor)) {
				floor = top;
			}
		}
		if (Double.isNaN(floor)) {
			return false; // (no ground a jump below you: you came from somewhere else)
		}
		// as wide and as high as you are, from the ground up, and a good step deep; a little to the side is fine too
		final double half = (wall.dx() == 0 ? box.getXsize() : box.getZsize()) * 0.5 - 0.02;
		final double middle = wall.dx() == 0 ? (box.minX + box.maxX) * 0.5 : (box.minZ + box.maxZ) * 0.5;
		final double near = wall.surface() + (wall.dx() + wall.dz()) * 0.02;
		final double far = wall.surface() + (wall.dx() + wall.dz()) * 0.7;
		for (int side = -1; side <= 1; side++) {
			final double at = middle + side * 0.35;
			final AABB in = wall.dx() == 0
				? new AABB(at - half, floor + 0.02, Math.min(near, far), at + half, floor + box.getYsize() - 0.05, Math.max(near, far))
				: new AABB(Math.min(near, far), floor + 0.02, at - half, Math.max(near, far), floor + box.getYsize() - 0.05, at + half);
			if (player.level().noCollision(player, in)) {
				return true;
			}
		}
		return false;
	}

	/** Is the wall still there at the player's upper body? (If not, they're at the top and can pull themselves over.) */
	public static boolean wallAtChest(final Player player, final Wall wall) {
		final AABB box = player.getBoundingBox();
		final AABB upper = new AABB(box.minX, box.minY + box.getYsize() * 0.45, box.minZ, box.maxX, box.maxY, box.maxZ)
			.expandTowards(wall.dx() * REACH, 0.0, wall.dz() * REACH);
		return !player.level().noCollision(player, upper);
	}

	public static boolean wallAbove(final Player player, final ClimbRules.Wall wall) {
		AABB box = player.getBoundingBox();
		return !player.level()
			.noCollision(
				player,
				new AABB(
						box.minX + (wall.dx() == 0 ? 0.01 : 0.0),
						box.maxY,
						box.minZ + (wall.dz() == 0 ? 0.01 : 0.0),
						box.maxX - (wall.dx() == 0 ? 0.01 : 0.0),
						box.maxY + 1.3,
						box.maxZ - (wall.dz() == 0 ? 0.01 : 0.0)
					)
					.expandTowards(wall.dx() * 0.12, 0.0, wall.dz() * 0.12)
			);
	}

	public static Vec3 push(final Player player, final Input input) {
		int forward = (input.forward() ? 1 : 0) - (input.backward() ? 1 : 0);
		int left = (input.left() ? 1 : 0) - (input.right() ? 1 : 0);
		if (forward == 0 && left == 0) {
			return Vec3.ZERO;
		}

		float yaw = player.getYRot() * (float) (Math.PI / 180.0);
		return new Vec3(-Mth.sin(yaw) * forward + Mth.cos(yaw) * left, 0.0, Mth.cos(yaw) * forward + Mth.sin(yaw) * left).normalize();
	}

	public static boolean near(final Player player) {
		AABB box = player.getBoundingBox();
		return !player.level().noCollision(player, new AABB(box.minX - 2.3, box.minY, box.minZ - 2.3, box.maxX + 2.3, box.maxY + 1.3, box.maxZ + 2.3));
	}

	public static boolean lost(final Player player) {
		ClimbRules.Climb climb = climbs(player).get(player);
		return climb != null && climb.noWall > 3 && player.tickCount - climb.seen <= 1;
	}

	public static ClimbRules.@Nullable Wall leapFrom(final Player player, final ClimbRules.@Nullable Wall wall) {
		ClimbRules.Climb climb = climb(player);
		int now = player.tickCount;
		if (now < Math.max((now - climb.seen > 3 ? now : climb.from) + 10, climb.caughtTill)) {
			climb.caughtTill = now + 10;
			return null;
		} else {
			ClimbRules.Wall off = wall != null ? wall : (climb.round ? climb.wall : null);
			climb.leapt = off != null ? now : climb.leapt;
			return off;
		}
	}

	public static boolean justCaught(final Player player) {
		ClimbRules.Climb climb = climbs(player).get(player);
		return climb == null || player.tickCount - climb.seen > 3 || player.tickCount < Math.max(climb.from + 10, climb.caughtTill);
	}

	public static boolean pushesAt(final Player player, final Input input) {
		Vec3 push = push(player, input);
		if (!player.onGround() && !(push.lengthSqr() <= 0.0) && canHold(player)) {
			ClimbRules.Wall wall = wall(player, push.x, push.z, null);
			double at = wall == null ? 0.0 : push.x * wall.dx() + push.z * wall.dz();
			return wall != null && (at > 0.5 || at > 0.0 && facing(player, wall) > 0.7) && tallWall(player, wall) && beyondFlow(player, wall);
		} else {
			return false;
		}
	}

	public static boolean leapt(final Player player) {
		ClimbRules.Climb climb = climbs(player).get(player);
		return climb != null && player.tickCount - climb.leapt <= 1;
	}

	public static @Nullable Vec3 step(final Player player, final ClimbRules.@Nullable Wall wall, final Input input) {
		ClimbRules.Climb climb = climb(player);
		int now = player.tickCount;
		if (now - climb.seen > 3) {
			climb.from = now;
			climb.noWall = 0;
			climb.stuck = 0;
			climb.round = false;
			climb.wall = wall;
		}

		climb.seen = now;
		int forward = (input.forward() ? 1 : 0) - (input.backward() ? 1 : 0);
		int left = (input.left() ? 1 : 0) - (input.right() ? 1 : 0);
		AABB box = player.getBoundingBox();
		double half = box.getXsize() * 0.5;
		ClimbRules.Wall last = climb.wall;
		if (wall == null && !climb.round && climb.noWall == 0 && last != null && left != 0 && now - climb.from > 6) {
			float yaw = player.getYRot() * (float) (Math.PI / 180.0);
			double alongX = -last.dz();
			double alongZ = last.dx();
			if (alongX * Mth.cos(yaw) + alongZ * Mth.sin(yaw) < 0.0) {
				alongX = -alongX;
				alongZ = -alongZ;
			}

			double off = last.dx() != 0 ? Math.abs(last.surface() - player.getX()) : Math.abs(last.surface() - player.getZ());
			double past = Math.min(off, half + 0.12) + half + 0.04;
			climb.go(player.getX() + last.dx() * past - alongX * left * 0.1, player.getZ() + last.dz() * past - alongZ * left * 0.1, false, false, now + 20);
		}

		if (climb.round && (now >= climb.until || forward < 0)) {
			climb.round = false;
		}

		climb.noWall = wall == null && !climb.round ? climb.noWall + 1 : 0;
		if (wall != null) {
			climb.wall = wall;
		}

		if (climb.round) {
			double dx = climb.toX - player.getX();
			double dz = climb.toZ - player.getZ();
			double far = Math.hypot(dx, dz);
			if (!climb.there && far > 0.06) {
				double go = Math.min(far, 0.2);
				return new Vec3(dx / far * go, 0.0, dz / far * go);
			}

			climb.there = true;
			if (wall == null || forward > 0 && !wallAtChest(player, wall)) {
				if (forward > 0) {
					return new Vec3(0.0, 0.2, 0.0);
				}

				if (wall == null && climb.over) {
					climb.until = now + 40;
					return Vec3.ZERO;
				}

				if (wall == null) {
					climb.round = false;
				}
			} else {
				climb.round = false;
			}
		}

		if (wall == null) {
			return null;
		}

		if (forward > 0 && now - climb.from > 6 && !player.level().noCollision(player, box.deflate(0.001).move(0.0, 0.25, 0.0))) {
			if (climb.stuck++ % 4 == 0) {
				Vec3 way = wayRound(player, wall);
				if (way != null) {
					climb.go(player.getX() + way.x, player.getZ() + way.z, false, true, now + 40);
					climb.stuck = 0;
				}
			}
		} else {
			climb.stuck = 0;
		}

		if (forward > 0 && !wallAtChest(player, wall) && wallAbove(player, wall)) {
			climb.go(player.getX(), player.getZ(), true, false, now + 20);
		}

		return climbMotion(player, wall, input);
	}

	private static @Nullable Vec3 wayRound(final Player player, final ClimbRules.Wall wall) {
		double alongX = -wall.dz();
		double alongZ = wall.dx();
		double bestA = 0.0;
		double bestO = 0.0;
		double cost = Double.MAX_VALUE;

		for (int out = 0; out <= 23; out++) {
			double o = out * 0.1;
			if (o > 2.3 || o >= cost) {
				break;
			}

			double from = 0.0;
			if (out > 0 && !free(player, wall, 0.0, o, 0.0)) {
				if (free(player, wall, 0.125, o, 0.0)) {
					from = 0.125;
				} else {
					if (!free(player, wall, -0.125, o, 0.0)) {
						if (!(o <= 0.15)) {
							break;
						}
						continue;
					}

					from = -0.125;
				}
			}

			for (int sign = 1; sign >= -1; sign -= 2) {
				for (int k = 0; k * 0.125 <= 1.25; k++) {
					double a = from + sign * k * 0.125;
					double far = Math.abs(a) <= 0.45 ? Math.abs(a) : 0.45 + (Math.abs(a) - 0.45) * 2.0;
					if (far + o >= cost || k > 0 && !free(player, wall, a, o, 0.0)) {
						break;
					}

					if (free(player, wall, a, o, 0.7) && holds(player, wall, a, o)) {
						bestA = a;
						bestO = o;
						cost = far + o;
						break;
					}
				}
			}
		}

		return cost == Double.MAX_VALUE ? null : new Vec3(alongX * bestA - wall.dx() * bestO, 0.0, alongZ * bestA - wall.dz() * bestO);
	}

	private static boolean free(final Player player, final ClimbRules.Wall wall, final double a, final double o, final double up) {
		AABB box = player.getBoundingBox();
		double clear = a == 0.0 && !(o > 0.0) ? -0.02 : 0.04;
		double toward = o > 0.0 ? 0.04 : -0.02;
		AABB there = new AABB(
			box.minX - (wall.dx() < 0 ? toward : (wall.dx() > 0 ? 0.04 : clear)),
			box.minY + 0.02,
			box.minZ - (wall.dz() < 0 ? toward : (wall.dz() > 0 ? 0.04 : clear)),
			box.maxX + (wall.dx() > 0 ? toward : (wall.dx() < 0 ? 0.04 : clear)),
			box.maxY + up,
			box.maxZ + (wall.dz() > 0 ? toward : (wall.dz() < 0 ? 0.04 : clear))
		);
		return player.level().noCollision(player, there.move(-wall.dz() * a - wall.dx() * o, 0.0, wall.dx() * a - wall.dz() * o));
	}

	private static boolean holds(final Player player, final ClimbRules.Wall wall, final double a, final double o) {
		AABB box = player.getBoundingBox();
		AABB there = new AABB(
				box.minX + (wall.dx() == 0 ? 0.05 : 0.0),
				box.minY + 0.3,
				box.minZ + (wall.dz() == 0 ? 0.05 : 0.0),
				box.maxX - (wall.dx() == 0 ? 0.05 : 0.0),
				box.maxY + 1.3,
				box.maxZ - (wall.dz() == 0 ? 0.05 : 0.0)
			)
			.expandTowards(wall.dx() * 0.3, 0.0, wall.dz() * 0.3);
		return !player.level().noCollision(player, there.move(-wall.dz() * a - wall.dx() * o, 0.0, wall.dx() * a - wall.dz() * o));
	}

	/** One tick of movement while holding a wall. */
	public static Vec3 climbMotion(final Player player, final Wall wall, final Input input) {
		final int up = (input.forward() ? 1 : 0) - (input.backward() ? 1 : 0);
		final int side = (input.left() ? 1 : 0) - (input.right() ? 1 : 0);
		final float yaw = player.getYRot() * Mth.DEG_TO_RAD;
		// "left" on screen, turned into a direction along the wall
		final double leftX = Mth.cos(yaw);
		final double leftZ = Mth.sin(yaw);
		double alongX = -wall.dz();
		double alongZ = wall.dx();
		if (alongX * leftX + alongZ * leftZ < 0.0) {
			alongX = -alongX;
			alongZ = -alongZ;
		}
		double vy = up > 0 ? UP : up < 0 ? -DOWN : 0.0;
		double push = STICK;
		if (up > 0 && !wallAtChest(player, wall) && !wallAbove(player, wall)) {
			// at the top: pull up and over the edge
			vy = 0.34;
			push = 0.12;
		}
		return new Vec3(alongX * side * SIDEWAYS + wall.dx() * push, vy, alongZ * side * SIDEWAYS + wall.dz() * push);
	}

	/** Jumping off: away from the wall and up. */
	public static Vec3 leap(final Wall wall) {
		return new Vec3(-wall.dx() * 0.42, 0.48, -wall.dz() * 0.42);
	}

	private static final class Climb {
		private ClimbRules.@Nullable Wall wall;
		private int from;
		private int seen = -100;
		private int caughtTill = -100;
		private int leapt = -100;
		private int noWall;
		private int stuck;
		private boolean round;
		private double toX;
		private double toZ;
		private boolean there;
		private boolean over;
		private int until;

		private void go(double x, double z, boolean already, boolean overhead, int till) {
			this.round = true;
			this.toX = x;
			this.toZ = z;
			this.there = already;
			this.over = overhead;
			this.until = till;
		}
	}
}
