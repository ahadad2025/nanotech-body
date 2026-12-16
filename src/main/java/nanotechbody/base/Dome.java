package nanotechbody.base;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * One dome's shape, worked out the same way on the server and on every game: what a rubber band around its rods holds
 * (their convex hull, half a block out past the rods so they're inside too), from 50 blocks under the lowest rod to 100
 * above the highest (25 more for each Nanite Beacon near it). The walls stand straight, then the roof rounds up to the
 * top over the middle. A rod inside the others doesn't shape it.
 */
public final class Dome {
	/** How far past the rods' middles the dome reaches (so the rods are inside it). */
	public static final double PAD = 0.5;
	/** Under the lowest rod, and over the highest. */
	public static final int BELOW = 50;
	public static final int ABOVE = 100;
	/** Added to the top for each Nanite Beacon within BEACON_REACH blocks of a rod. */
	public static final int PER_BEACON = 25;
	public static final int BEACON_REACH = 100;
	/** The roof's rise at most: the walls stand to (top - rise), and the middle reaches the top. */
	public static final double MAX_RISE = 24.0;

	public final UUID set;
	/**
	 * The sets of rods it stands on (1.16.1): just its own, or, when one owner's domes touch, all of theirs, merged into one
	 * dome (see merged); {@code set} is the first of them, whose looks it has.
	 */
	public final List<UUID> members;
	public final UUID owner;
	public final String ownerName;
	/** Switched on (protecting) or off (a plain area, shown as a faint outline). */
	public final boolean on;
	/** How it looks inside: the sky (0 the real one, 1 always day, 2 sunset) and how lit up (0 to 4). */
	public final int sky;
	public final int bright;
	/** The rods that shape it (the hull's corners), counter-clockwise from above, x and z of their middles. */
	public final double[] xs;
	public final double[] zs;
	/** Every rod of its set that's down, shaping or not. */
	public final List<BlockPos> rods;
	/** Its walls' outward directions (unit) and where they stand: a point is past wall i by nx*x + nz*z - c. */
	private final double[] nx;
	private final double[] nz;
	private final double[] c;
	public final int minY;
	public final double top;
	public final double rise;
	public final double wallTop;
	/** How far its middle is from its nearest wall (the roof's curve runs over this). */
	public final double depth;
	public final double cx;
	public final double cz;
	public final AABB box;
	public final int beacons;

	private Dome(final UUID set, final UUID owner, final String ownerName, final boolean on, final int sky, final int bright,
		final List<BlockPos> rods, final double[] xs, final double[] zs, final int beacons, final List<UUID> members) {
		this.set = set;
		this.members = List.copyOf(members);
		this.owner = owner;
		this.ownerName = ownerName;
		this.on = on;
		this.sky = sky;
		this.bright = bright;
		this.rods = List.copyOf(rods);
		this.xs = xs;
		this.zs = zs;
		this.beacons = beacons;
		final int n = xs.length;
		this.nx = new double[n];
		this.nz = new double[n];
		this.c = new double[n];
		double minX = Double.MAX_VALUE;
		double maxX = -Double.MAX_VALUE;
		double minZ = Double.MAX_VALUE;
		double maxZ = -Double.MAX_VALUE;
		for (int i = 0; i < n; i++) {
			final int j = (i + 1) % n;
			final double dx = xs[j] - xs[i];
			final double dz = zs[j] - zs[i];
			final double length = Math.sqrt(dx * dx + dz * dz);
			// counter-clockwise (x right, z up as on paper): the outside is to the right of each edge
			nx[i] = dz / length;
			nz[i] = -dx / length;
			c[i] = nx[i] * xs[i] + nz[i] * zs[i];
			minX = Math.min(minX, xs[i]);
			maxX = Math.max(maxX, xs[i]);
			minZ = Math.min(minZ, zs[i]);
			maxZ = Math.max(maxZ, zs[i]);
		}
		int lowest = Integer.MAX_VALUE;
		int highest = Integer.MIN_VALUE;
		for (BlockPos rod : rods) {
			lowest = Math.min(lowest, rod.getY());
			highest = Math.max(highest, rod.getY());
		}
		this.minY = lowest - BELOW;
		this.top = highest + ABOVE + PER_BEACON * beacons + 1.0;
		// the middle: the corners' average (inside, since the hull is convex)
		double sumX = 0.0;
		double sumZ = 0.0;
		for (int i = 0; i < n; i++) {
			sumX += xs[i];
			sumZ += zs[i];
		}
		this.cx = sumX / n;
		this.cz = sumZ / n;
		this.depth = Math.max(PAD, PAD - edge(cx, cz));
		this.rise = Math.min(MAX_RISE, depth * 0.8);
		this.wallTop = top - rise;
		this.box = new AABB(minX - PAD, minY, minZ - PAD, maxX + PAD, top, maxZ + PAD);
	}

	/**
	 * The dome these rods make, or null when they make none: fewer than 3 that aren't in a line, or less than 2 by 2
	 * blocks between them.
	 */
	public static Dome of(final UUID set, final UUID owner, final String ownerName, final boolean on, final int sky, final int bright,
		final List<BlockPos> rods, final int beacons) {
		final double[][] hull = hull(rods);
		if (hull == null || !bigEnough(hull[0], hull[1])) {
			return null;
		}
		return new Dome(set, owner, ownerName, on, sky, bright, rods, hull[0], hull[1], beacons, List.of(set));
	}

	/** Does it stand on this set of rods (its own, or one merged into it)? */
	public boolean has(final UUID rodSet) {
		return this.members.contains(rodSet);
	}

	/**
	 * One owner's domes that touch, all switched on or all off, become one dome (1.16.1: two domes side by side were two
	 * shells with a wall between them): the rubber band round all their rods, with the looks of the first set (by id, so
	 * it doesn't change), as high as the highest of them. The world and every player's game work it out the same way.
	 */
	public static List<Dome> merged(final List<Dome> domes) {
		final List<Dome> out = new ArrayList<>();
		final boolean[] used = new boolean[domes.size()];
		for (int i = 0; i < domes.size(); i++) {
			if (used[i]) {
				continue;
			}
			used[i] = true;
			final List<Dome> group = new ArrayList<>();
			group.add(domes.get(i));
			for (int g = 0; g < group.size(); g++) {
				final Dome one = group.get(g);
				for (int j = 0; j < domes.size(); j++) {
					final Dome other = domes.get(j);
					if (!used[j] && other.owner.equals(one.owner) && other.on == one.on && other.touches(one)) {
						used[j] = true;
						group.add(other);
					}
				}
			}
			if (group.size() == 1) {
				out.add(group.getFirst());
				continue;
			}
			group.sort(Comparator.comparing(d -> d.set.toString()));
			final Dome first = group.getFirst();
			final List<BlockPos> rods = new ArrayList<>();
			final List<UUID> members = new ArrayList<>();
			int beacons = 0;
			for (Dome one : group) {
				rods.addAll(one.rods);
				members.add(one.set);
				beacons = Math.max(beacons, one.beacons);
			}
			final double[][] hull = hull(rods);
			if (hull == null) {
				out.addAll(group);
				continue;
			}
			out.add(new Dome(first.set, first.owner, first.ownerName, first.on, first.sky, first.bright, rods, hull[0], hull[1], beacons, members));
		}
		return List.copyOf(out);
	}

	/** The rods' middles that make the rubber band (counter-clockwise), or null if they're all in a line (or fewer than 3). */
	static double[][] hull(final List<BlockPos> rods) {
		final List<double[]> points = new ArrayList<>();
		for (BlockPos rod : rods) {
			final double[] point = {rod.getX() + 0.5, rod.getZ() + 0.5};
			boolean seen = false;
			for (double[] other : points) {
				seen |= other[0] == point[0] && other[1] == point[1];
			}
			if (!seen) {
				points.add(point);
			}
		}
		if (points.size() < 3) {
			return null;
		}
		points.sort(Comparator.<double[]>comparingDouble(p -> p[0]).thenComparingDouble(p -> p[1]));
		// Andrew's monotone chain, dropping points on a straight edge
		final double[][] chain = new double[points.size() * 2][];
		int k = 0;
		for (double[] p : points) {
			while (k >= 2 && cross(chain[k - 2], chain[k - 1], p) <= 1.0E-9) {
				k--;
			}
			chain[k++] = p;
		}
		for (int i = points.size() - 2, low = k + 1; i >= 0; i--) {
			final double[] p = points.get(i);
			while (k >= low && cross(chain[k - 2], chain[k - 1], p) <= 1.0E-9) {
				k--;
			}
			chain[k++] = p;
		}
		final int n = k - 1;
		if (n < 3) {
			return null;
		}
		final double[] xs = new double[n];
		final double[] zs = new double[n];
		for (int i = 0; i < n; i++) {
			xs[i] = chain[i][0];
			zs[i] = chain[i][1];
		}
		return new double[][] {xs, zs};
	}

	private static double cross(final double[] o, final double[] a, final double[] b) {
		return (a[0] - o[0]) * (b[1] - o[1]) - (a[1] - o[1]) * (b[0] - o[0]);
	}

	/** At least 2 by 2: an area of 4 or more, and 2 or more across its narrowest way. */
	static boolean bigEnough(final double[] xs, final double[] zs) {
		return area(xs, zs) >= 4.0 - 1.0E-9 && width(xs, zs) >= 2.0 - 1.0E-9;
	}

	/** How much ground it covers, seen from above (square blocks). */
	public double area() {
		return area(xs, zs);
	}

	static double area(final double[] xs, final double[] zs) {
		double twice = 0.0;
		for (int i = 0; i < xs.length; i++) {
			final int j = (i + 1) % xs.length;
			twice += xs[i] * zs[j] - xs[j] * zs[i];
		}
		return Math.abs(twice) / 2.0;
	}

	/** The narrowest it is across: the least, over its edges, of how far its farthest corner is from that edge. */
	static double width(final double[] xs, final double[] zs) {
		double least = Double.MAX_VALUE;
		for (int i = 0; i < xs.length; i++) {
			final int j = (i + 1) % xs.length;
			final double dx = xs[j] - xs[i];
			final double dz = zs[j] - zs[i];
			final double length = Math.sqrt(dx * dx + dz * dz);
			double far = 0.0;
			for (int m = 0; m < xs.length; m++) {
				far = Math.max(far, Math.abs((xs[m] - xs[i]) * dz - (zs[m] - zs[i]) * dx) / length);
			}
			least = Math.min(least, far);
		}
		return least;
	}

	/** The widest it is: the greatest distance between two rods (one dome is 256 across at most, unless the world says otherwise). */
	public static double across(final List<BlockPos> rods) {
		double most = 0.0;
		for (int i = 0; i < rods.size(); i++) {
			for (int j = i + 1; j < rods.size(); j++) {
				final double dx = rods.get(i).getX() - rods.get(j).getX();
				final double dz = rods.get(i).getZ() - rods.get(j).getZ();
				most = Math.max(most, Math.sqrt(dx * dx + dz * dz));
			}
		}
		return most;
	}

	/** How far past its walls (x, z) is, seen from above: below 0 inside the rods' band, PAD at the dome's wall. */
	public double edge(final double x, final double z) {
		double most = -Double.MAX_VALUE;
		for (int i = 0; i < c.length; i++) {
			most = Math.max(most, nx[i] * x + nz[i] * z - c[i]);
		}
		return most;
	}

	/** Which wall is nearest from inside (the one it's least far inside of). */
	private int nearestWall(final double x, final double z) {
		int best = 0;
		double most = -Double.MAX_VALUE;
		for (int i = 0; i < c.length; i++) {
			final double d = nx[i] * x + nz[i] * z - c[i];
			if (d > most) {
				most = d;
				best = i;
			}
		}
		return best;
	}

	/** How high the dome reaches over (x, z) (inside its walls): the walls' top at the wall, the top in the middle. */
	public double roofY(final double x, final double z) {
		final double t = Math.max(0.0, Math.min(1.0, (PAD - edge(x, z)) / depth));
		return wallTop + rise * Math.sqrt(t * (2.0 - t));
	}

	public boolean contains(final double x, final double y, final double z) {
		if (x < box.minX || x > box.maxX || z < box.minZ || z > box.maxZ || y < minY || y > top) {
			return false;
		}
		return edge(x, z) <= PAD && y <= roofY(x, z);
	}

	public boolean contains(final BlockPos pos) {
		return contains(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
	}

	public boolean contains(final Vec3 at) {
		return contains(at.x, at.y, at.z);
	}

	/** Does any part of this box sit inside? (a few points: corners and middle) */
	public boolean touches(final AABB area) {
		if (!area.intersects(box)) {
			return false;
		}
		final double midX = (area.minX + area.maxX) / 2.0;
		final double midY = (area.minY + area.maxY) / 2.0;
		final double midZ = (area.minZ + area.maxZ) / 2.0;
		return contains(midX, midY, midZ) || contains(area.minX, area.minY, area.minZ) || contains(area.maxX, area.minY, area.maxZ)
			|| contains(area.minX, area.minY, area.maxZ) || contains(area.maxX, area.minY, area.minZ)
			|| contains(midX, area.maxY, midZ);
	}

	/**
	 * The nearest way out from inside at this spot: through the nearest wall (straight out, past it by `past`), or up
	 * through the roof when that's nearer (for things up in the air).
	 */
	public Vec3 wayOut(final Vec3 at, final double past) {
		final int wall = nearestWall(at.x, at.z);
		final double toWall = PAD - (nx[wall] * at.x + nz[wall] * at.z - c[wall]);
		final double toRoof = roofY(at.x, at.z) - at.y;
		if (toRoof < toWall && at.y > minY + 4) {
			return new Vec3(at.x, roofY(at.x, at.z) + past, at.z);
		}
		return new Vec3(at.x + nx[wall] * (toWall + past), at.y, at.z + nz[wall] * (toWall + past));
	}

	/** Which way is out (unit, flat) through the nearest wall. */
	public Vec3 outward(final Vec3 at) {
		final int wall = nearestWall(at.x, at.z);
		return new Vec3(nx[wall], 0.0, nz[wall]);
	}

	/** The outward way at a spot on (or just outside) the surface: the wall's, or up where the roof is nearer. */
	public Vec3 surfaceNormal(final Vec3 at) {
		final double toRoof = Math.abs(roofY(at.x, at.z) - at.y);
		final double past = edge(at.x, at.z) - PAD;
		if (toRoof < Math.abs(past) && edge(at.x, at.z) < PAD) {
			return new Vec3(0.0, 1.0, 0.0);
		}
		return outward(at);
	}

	/** Do these two domes touch or overlap, seen from above (they're then one base, if they're one owner's)? */
	public boolean touches(final Dome other) {
		if (!box.inflate(1.0).intersects(other.box)) {
			return false;
		}
		// convex outlines (grown by PAD + half a block) don't meet if some edge of either keeps all of the other outside
		final double grow = PAD + 0.5;
		return !separated(this, other, grow) && !separated(other, this, grow);
	}

	private static boolean separated(final Dome a, final Dome b, final double grow) {
		for (int i = 0; i < a.c.length; i++) {
			boolean allOut = true;
			for (int m = 0; m < b.xs.length && allOut; m++) {
				allOut = a.nx[i] * b.xs[m] + a.nz[i] * b.zs[m] - a.c[i] > grow + PAD;
			}
			if (allOut) {
				return true;
			}
		}
		return false;
	}

	/** The shortest way between the edges of two boxes, seen from above (0 if they overlap). */
	public static double gap(final AABB a, final AABB b) {
		final double dx = Math.max(0.0, Math.max(a.minX - b.maxX, b.minX - a.maxX));
		final double dz = Math.max(0.0, Math.max(a.minZ - b.maxZ, b.minZ - a.maxZ));
		return Math.sqrt(dx * dx + dz * dz);
	}

	/** Is this rod one of the corners that shape the dome (and not one inside the others)? */
	public boolean shapes(final BlockPos rod) {
		for (int i = 0; i < xs.length; i++) {
			if (xs[i] == rod.getX() + 0.5 && zs[i] == rod.getZ() + 0.5) {
				return true;
			}
		}
		return false;
	}

	public int size() {
		return (int) Math.round(Math.max(box.maxX - box.minX, box.maxZ - box.minZ));
	}

	/** The corners of its walls, seen from above (the rods' band moved out by PAD, corners mitered): {xs, zs}. */
	public double[][] walls() {
		final int n = xs.length;
		final double[] wx = new double[n];
		final double[] wz = new double[n];
		for (int i = 0; i < n; i++) {
			final int before = (i + n - 1) % n;
			final double sx = nx[before] + nx[i];
			final double sz = nz[before] + nz[i];
			final double scale = PAD / (1.0 + nx[before] * nx[i] + nz[before] * nz[i]);
			wx[i] = xs[i] + sx * scale;
			wz[i] = zs[i] + sz * scale;
		}
		return new double[][] {wx, wz};
	}

	/** Wall i's outward direction, seen from above. */
	public double wallNormalX(final int i) {
		return nx[i];
	}

	public double wallNormalZ(final int i) {
		return nz[i];
	}

	/** The lowest rod's height (where the dome stands on the ground, for its forming light). */
	public int rodY() {
		int lowest = Integer.MAX_VALUE;
		for (BlockPos rod : rods) {
			lowest = Math.min(lowest, rod.getY());
		}
		return lowest;
	}
}
