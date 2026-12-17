package nanotechbody.client.cloud;

import nanotechbody.NanoMath;
import java.util.Arrays;
import nanotechbody.block.NanoBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The bridge: the body stretched across a gap as a walkway of its own cubes, laid out like a metal grate
 * with a rail along each side, held up by two arches that rise from under each end to meet the middle. Your head's cubes reach the far side first, your feet's stay at your end.
 * Wherever you are on it, the walkway swells up under you into a wave's crest: that's you, flowing across yourself
 * (riding its wave, see BridgeRide). Behind you it rolls up: what's gone of it gathers into the crest.
 *
 * The bridge goes where the world put its blocks (it follows them out from the end nearest your feet: straight, on a
 * slant, up or down a slope), as one smooth walkway.
 */
final class BridgeShape implements LiveShape {
	/** The share of cubes that make the two side rails, and the two arches under it (the rest make the walkway). */
	private static final float RAIL_SHARE = 0.14F;
	private static final float ARCH_SHARE = 0.16F;

	private final int n;
	private final boolean[] hidden;
	/** Each cube's spot along the bridge (0 at your end .. 1 at the far end), across it (0 .. 1), and how high above the walkway. */
	private final float[] along;
	private final float[] across;
	private final float[] lift;
	/** Cubes in the arches hang below the walkway, deepest at the ends (the arch's own height is worked out from the length). */
	private final boolean[] arch;
	private final float[] phase;
	/** Riptide in the rain (1.9.0): the wave is water. */
	private boolean rain;
	private int @org.jspecify.annotations.Nullable [] colors;
	private boolean @org.jspecify.annotations.Nullable [] colored;

	/** Is this bridge a wave of rain water (Riptide, in the rain)? */
	boolean rain() {
		return this.rain;
	}

	@Override
	public int @org.jspecify.annotations.Nullable [] colors() {
		return this.colors;
	}

	@Override
	public boolean @org.jspecify.annotations.Nullable [] colored() {
		return this.colored;
	}

	/** The way along the bridge: points on top of it from the near end to the far end, and how far along each one is (blocks). */
	private double[] pathX = new double[0];
	private double[] pathY = new double[0];
	private double[] pathZ = new double[0];
	private double[] pathAt = new double[0];
	/** How long the bridge is, end to end (blocks). */
	private float length;
	private boolean found;
	private int lookTries;
	/** How much of it has rolled up from your end (blocks along it), looked at every few frames. */
	private double rolled;
	private int rolledCheck;

	private BridgeShape(final int n) {
		this.n = n;
		this.hidden = new boolean[n];
		this.along = new float[n];
		this.across = new float[n];
		this.lift = new float[n];
		this.arch = new boolean[n];
		this.phase = new float[n];
	}

	static BridgeShape of(final int n, final float[] pos, final float[] phase, final byte[] priority, final PlayerFrame frame) {
		final BridgeShape shape = new BridgeShape(n);
		shape.rain = RainLook.rainy(frame, false) != null;
		int m = 0;
		for (int i = 0; i < n; i++) {
			shape.phase[i] = phase[i];
			shape.hidden[i] = priority[i] <= 0;
			if (!shape.hidden[i]) {
				m++;
			}
		}
		if (m == 0) {
			return shape;
		}
		// the spots: two rails, then the walkway as a grid, each sorted from the far end back
		final int railCount = Math.max(2, Math.round(m * RAIL_SHARE / 2.0F)) * 2;
		final int archCount = Math.max(2, Math.round(m * ARCH_SHARE / 2.0F)) * 2;
		final int walkCount = m - railCount - archCount;
		final float[][] spots = new float[m][];
		int k = 0;
		for (int r = 0; r < railCount; r++) {
			final int perRail = railCount / 2;
			final float a = ((r % perRail) + 0.5F) / perRail;
			spots[k++] = new float[] {a, r < perRail ? 0.04F : 0.96F, 0.07F, 0.0F};
		}
		for (int r = 0; r < archCount; r++) {
			final int perArch = archCount / 2;
			final float a = ((r % perArch) + 0.5F) / perArch;
			spots[k++] = new float[] {a, r < perArch ? 0.1F : 0.9F, 0.0F, 1.0F};
		}
		final int columns = Math.max(3, Math.round((float) Math.sqrt(walkCount / 4.0F)));
		final int rows = Math.max(1, (walkCount + columns - 1) / columns);
		for (int w = 0; w < walkCount; w++) {
			final int row = w / columns;
			final int column = w % columns;
			spots[k++] = new float[] {(row + 0.5F) / rows, (column + 0.5F) / columns, 0.0F, 0.0F};
		}
		Arrays.sort(spots, (a, b) -> Float.compare(b[0], a[0]));
		// the cubes, highest on the body first: the head reaches the far side
		final Integer[] order = new Integer[m];
		int c = 0;
		for (int i = 0; i < n; i++) {
			if (!shape.hidden[i]) {
				order[c++] = i;
			}
		}
		Arrays.sort(order, (a, b) -> Float.compare(pos[b * 3 + 1], pos[a * 3 + 1]));
		for (int j = 0; j < m; j++) {
			final int i = order[j];
			shape.along[i] = spots[j][0];
			shape.across[i] = spots[j][1];
			shape.lift[i] = spots[j][2];
			shape.arch[i] = spots[j][3] > 0.5F;
		}
		if (shape.rain) {
			// Riptide in the rain: a rolling wave of water
			shape.colors = RainLook.colors(n, shape.hidden, null, shape.phase);
			shape.colored = RainLook.all(n, shape.hidden);
		}
		return shape;
	}

	/**
	 * Finds the bridge: the nanite blocks joined to the one nearest the player's feet (on a slant they join side by side,
	 * on a slope a block up or down), and the way along them from the end nearest the player to the far end.
	 */
	private void find(final PlayerFrame frame) {
		final ClientLevel level = Minecraft.getInstance().level;
		if (level == null || this.found || this.lookTries++ > 200) {
			return;
		}
		final BlockPos feet = BlockPos.containing(frame.worldX, frame.worldY - 0.5, frame.worldZ);
		BlockPos first = null;
		double nearest = Double.MAX_VALUE;
		for (BlockPos pos : BlockPos.betweenClosed(feet.offset(-2, -1, -2), feet.offset(2, 1, 2))) {
			if (level.getBlockState(pos).is(NanoBlocks.NANITE)) {
				final double d = pos.distToCenterSqr(frame.worldX, frame.worldY - 0.5, frame.worldZ);
				if (d < nearest) {
					nearest = d;
					first = pos.immutable();
				}
			}
		}
		if (first == null) {
			return;
		}
		// every block joined to it, and how each was reached (to walk back from the far end)
		final java.util.Map<BlockPos, BlockPos> from = new java.util.HashMap<>();
		final java.util.ArrayDeque<BlockPos> queue = new java.util.ArrayDeque<>();
		from.put(first, first);
		queue.add(first);
		BlockPos far = first;
		while (!queue.isEmpty() && from.size() < MOST_BLOCKS) {
			final BlockPos at = queue.poll();
			far = at;
			for (int dy = -1; dy <= 1; dy++) {
				for (Direction dir : Direction.Plane.HORIZONTAL) {
					final BlockPos next = at.relative(dir).above(dy);
					if (!from.containsKey(next) && level.getBlockState(next).is(NanoBlocks.NANITE)) {
						from.put(next, at);
						queue.add(next);
					}
				}
			}
		}
		// the way from the near end to the far end, as points on top of the blocks
		final java.util.List<BlockPos> chain = new java.util.ArrayList<>();
		for (BlockPos at = far; ; at = from.get(at)) {
			chain.add(at);
			if (at.equals(first)) {
				break;
			}
		}
		java.util.Collections.reverse(chain);
		final int count = chain.size();
		this.pathX = new double[count + 1];
		this.pathY = new double[count + 1];
		this.pathZ = new double[count + 1];
		this.pathAt = new double[count + 1];
		// starting at the edge of the near block (where it meets your floor), then through the middle of each block
		final BlockPos second = count > 1 ? chain.get(1) : null;
		final double outX = second != null ? second.getX() - first.getX() : frame.worldX - (first.getX() + 0.5);
		final double outZ = second != null ? second.getZ() - first.getZ() : frame.worldZ - (first.getZ() + 0.5);
		final double out = Math.max(1.0E-3, Math.sqrt(outX * outX + outZ * outZ));
		this.pathX[0] = first.getX() + 0.5 - outX / out * 0.5;
		this.pathY[0] = first.getY() + 1.0 - 1.0 / 32.0;
		this.pathZ[0] = first.getZ() + 0.5 - outZ / out * 0.5;
		for (int k = 0; k < count; k++) {
			final BlockPos at = chain.get(k);
			this.pathX[k + 1] = at.getX() + 0.5;
			this.pathY[k + 1] = at.getY() + 1.0 - 1.0 / 32.0;
			this.pathZ[k + 1] = at.getZ() + 0.5;
		}
		// on a slant the blocks go in little steps (one across, one along): smooth the way out into the straight line
		// they make, so the walkway runs straight instead of zigzagging
		smooth(this.pathX, 2);
		smooth(this.pathZ, 2);
		smooth(this.pathY, 1);
		this.pathAt[0] = 0.0;
		for (int k = 1; k <= count; k++) {
			final double dx = this.pathX[k] - this.pathX[k - 1];
			final double dy = this.pathY[k] - this.pathY[k - 1];
			final double dz = this.pathZ[k] - this.pathZ[k - 1];
			this.pathAt[k] = this.pathAt[k - 1] + Math.sqrt(dx * dx + dy * dy + dz * dz);
		}
		this.length = (float) this.pathAt[count];
		this.found = this.length > 0.1F;
	}

	/** Each point (but the two ends) moved to the average of the points up to {@code reach} either side of it. */
	private static void smooth(final double[] values, final int reach) {
		final double[] was = values.clone();
		for (int k = 1; k < values.length - 1; k++) {
			final int from = Math.max(0, k - reach);
			final int to = Math.min(values.length - 1, k + reach);
			double sum = 0.0;
			for (int j = from; j <= to; j++) {
				sum += was[j];
			}
			values[k] = sum / (to - from + 1);
		}
	}

	/** The most blocks a bridge is looked for in. */
	private static final int MOST_BLOCKS = 96;

	/** Where along the bridge (blocks from the near end): the point there, and the way it runs (flat), into {@code out}. */
	private void at(final double s, final double[] out) {
		final int last = this.pathAt.length - 1;
		int k = 1;
		while (k < last && this.pathAt[k] < s) {
			k++;
		}
		final double span = Math.max(1.0E-4, this.pathAt[k] - this.pathAt[k - 1]);
		final double t = NanoMath.clamp((s - this.pathAt[k - 1]) / span, 0.0, 1.0);
		out[0] = Mth.lerp(t, this.pathX[k - 1], this.pathX[k]);
		out[1] = Mth.lerp(t, this.pathY[k - 1], this.pathY[k]);
		out[2] = Mth.lerp(t, this.pathZ[k - 1], this.pathZ[k]);
		// the way it runs, smoothed over about a block either side (so a slant doesn't zigzag)
		final double ahead = Math.min(this.length, s + 0.8);
		final double behind = Math.max(0.0, s - 0.8);
		final double[] a = this.point(ahead);
		final double[] b = this.point(behind);
		double fx = a[0] - b[0];
		double fz = a[2] - b[2];
		final double f = Math.sqrt(fx * fx + fz * fz);
		if (f < 1.0E-4) {
			fx = this.pathX[last] - this.pathX[0];
			fz = this.pathZ[last] - this.pathZ[0];
		}
		final double g = Math.max(1.0E-4, Math.sqrt(fx * fx + fz * fz));
		out[3] = fx / g;
		out[4] = fz / g;
	}

	private double[] point(final double s) {
		final int last = this.pathAt.length - 1;
		int k = 1;
		while (k < last && this.pathAt[k] < s) {
			k++;
		}
		final double span = Math.max(1.0E-4, this.pathAt[k] - this.pathAt[k - 1]);
		final double t = NanoMath.clamp((s - this.pathAt[k - 1]) / span, 0.0, 1.0);
		return new double[] {Mth.lerp(t, this.pathX[k - 1], this.pathX[k]), Mth.lerp(t, this.pathY[k - 1], this.pathY[k]),
			Mth.lerp(t, this.pathZ[k - 1], this.pathZ[k])};
	}

	@Override
	public void place(final PlayerFrame frame, final float time, final float half,
		final float[] targetPos, final float[] targetRot, final float[] targetSize) {
		this.find(frame);
		if (!this.found) {
			for (int i = 0; i < this.n; i++) {
				final int p = i * 3;
				targetPos[p] = 0.0F;
				targetPos[p + 1] = 0.3F;
				targetPos[p + 2] = 0.0F;
				targetRot[i * 4 + 3] = 1.0F;
				final float size = this.hidden[i] ? 0.0F : half;
				targetSize[p] = size;
				targetSize[p + 1] = size;
				targetSize[p + 2] = size;
			}
			return;
		}
		// how much of it has rolled up behind you: the walkway from your end with its blocks gone
		if (this.rolledCheck++ % 4 == 0) {
			final ClientLevel level = Minecraft.getInstance().level;
			final double[] here = new double[5];
			double gone = 0.0;
			for (double s = 0.25; level != null && s < this.length; s += 0.5) {
				this.at(s, here);
				if (level.getBlockState(BlockPos.containing(here[0], here[1] - 0.4, here[2])).is(NanoBlocks.NANITE)) {
					break;
				}
				gone = s + 0.25;
			}
			this.rolled = gone;
		}
		// where you are along it, if you're on it (the walkway swells up under you)
		double mine = -10.0;
		double mineGap = Double.MAX_VALUE;
		final double[] spot = new double[5];
		for (double s = 0.0; s <= this.length; s += 0.25) {
			this.at(s, spot);
			final double dx = spot[0] - frame.worldX;
			final double dz = spot[2] - frame.worldZ;
			final double gap = dx * dx + dz * dz;
			if (gap < mineGap) {
				mineGap = gap;
				mine = s;
			}
		}
		this.at(Math.max(0.0, mine), spot);
		final boolean onIt = mineGap < 0.8 * 0.8 && Math.abs(frame.worldY - (spot[1] + 1.0 / 32.0)) < 1.1;
		// riding your own wave in first person (1.9.0): the cubes right around your eyes thin out, so the bridge's own
		// see-through cubes don't wash the whole view cyan
		final Minecraft minecraft = Minecraft.getInstance();
		final boolean myView = minecraft.player != null && frame.entityId == minecraft.player.getId() && minecraft.options.getCameraType().isFirstPerson()
			&& nanotechbody.client.look.BridgeRide.riding(minecraft.player);
		final net.minecraft.world.phys.Vec3 eye = myView ? minecraft.gameRenderer.mainCamera().position() : null;
		// the arches hang from a straight line between the two ends
		final double endsDrop = this.pathY[this.pathY.length - 1] - this.pathY[0];
		final Quaternionf turn = new Quaternionf();
		final Vector3f up = new Vector3f(0.0F, 1.0F, 0.0F);
		for (int i = 0; i < this.n; i++) {
			final int p = i * 3;
			if (this.hidden[i]) {
				targetPos[p] = 0.0F;
				targetPos[p + 1] = 0.0F;
				targetPos[p + 2] = 0.0F;
				targetSize[p] = 0.0F;
				targetSize[p + 1] = 0.0F;
				targetSize[p + 2] = 0.0F;
				targetRot[i * 4 + 3] = 1.0F;
				continue;
			}
			double a = this.along[i] * this.length;
			// rolled up: gathered into the crest (or, with you off it, heaped at the end it's rolled up to)
			final boolean gathered = a < this.rolled;
			if (gathered) {
				a = onIt ? mine : this.rolled;
			}
			this.at(a, spot);
			final float b = gathered ? (this.across[i] - 0.5F) * 0.35F : this.across[i] - 0.5F;
			// across the walkway: to the right of the way it runs
			final double sideX = -spot[4];
			final double sideZ = spot[3];
			new Matrix3f(new Vector3f((float) sideX, 0.0F, (float) sideZ), up, new Vector3f((float) spot[3], 0.0F, (float) spot[4]))
				.getNormalizedRotation(turn);
			targetRot[i * 4] = turn.x;
			targetRot[i * 4 + 1] = turn.y;
			targetRot[i * 4 + 2] = turn.z;
			targetRot[i * 4 + 3] = turn.w;
			double y = spot[1] + this.lift[i] + 0.006F * Mth.sin(time * 2.3F + (float) a * 3.1F + this.phase[i] * 0.5F);
			if (this.arch[i]) {
				// an arch: from low down at each end, up to meet the walkway in the middle
				final float rise = Math.min(1.4F, 0.2F * this.length);
				final double line = this.pathY[0] + endsDrop * this.along[i];
				y = Math.min(y, line) - 0.07F - rise * (1.0F - Mth.sin(Mth.PI * this.along[i]));
			}
			if (onIt) {
				// the crest: you. A wave's shape: steep in front, a long tail behind, its cubes spraying up off the top
				final double d = (a - mine) / (a > mine ? 0.55 : 1.5);
				final double crest = Math.exp(-d * d);
				y += 0.85 * crest + 0.18 * crest * crest * (0.5 + 0.5 * Mth.sin(time * 9.0F + this.phase[i] * 11.0F));
			}
			if (gathered) {
				y += 0.12 + 0.4F * (Math.abs(this.phase[i] * 7.31F) % 1.0F) + 0.04 * Mth.sin(time * 6.0F + this.phase[i] * 9.0F);
			}
			targetPos[p] = (float) (spot[0] + sideX * b - frame.worldX);
			targetPos[p + 1] = (float) (y - frame.worldY);
			targetPos[p + 2] = (float) (spot[2] + sideZ * b - frame.worldZ);
			float size = half;
			if (eye != null) {
				final double ex = spot[0] + sideX * b - eye.x;
				final double ey = y - eye.y;
				final double ez = spot[2] + sideZ * b - eye.z;
				final double near = Math.sqrt(ex * ex + ey * ey + ez * ez);
				size = near < 1.2 ? 0.0F : near < 2.2 ? half * (float) ((near - 1.2) / 1.0) : half;
			}
			targetSize[p] = size;
			targetSize[p + 1] = size;
			targetSize[p + 2] = size;
		}
	}

	/** (1.20.0) Made of the suit: both edges are lines of light, with a beam across it every 2 blocks. */
	@Override
	public float lines(final int i, final float time) {
		if (this.hidden[i] || !this.found) {
			return 0.0F;
		}
		final float across = this.across[i];
		if (across < 0.1F || across > 0.9F) {
			return 0.28F + 0.06F * Mth.sin(time * 2.0F - this.along[i] * this.length * 0.9F);
		}
		final float a = this.along[i] * this.length;
		return a - 2.0F * (float) Math.floor(a / 2.0F) < 0.12F ? 0.18F : 0.0F;
	}

	/** Light runs along the bridge from your end to the far one, now and then. */
	@Override
	public float glow(final int i, final float time) {
		if (this.hidden[i] || !this.found) {
			return 0.0F;
		}
		final float a = this.along[i] * this.length;
		return Math.max(0.0F, Mth.sin(a * 1.4F - time * 5.0F) - 0.88F) * 2.5F;
	}
}
