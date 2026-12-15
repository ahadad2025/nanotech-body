package nanotechbody.water;

import java.util.ArrayList;
import java.util.List;
import nanotechbody.Txt;
import net.minecraft.core.BlockPos;

/**
 * The shapes gathered water can be held in (see HeldWater), each stretched or squashed a few steps: the blocks it
 * fills, around its middle block, turned the way its holder faces (a quarter turn at a time, so what you see held is
 * just what's set). Across: to the holder's left and right; along: away from them; up is up.
 */
public enum WaterShape {
	BALL("Ball"),
	FLOOR("Floor"),
	WALL("Wall"),
	PILLAR("Pillar");

	/** How far each way it can be stretched (taller, or longer) or squashed (flatter, or wider). */
	public static final int STRETCH_MOST = 2;

	private final String title;

	WaterShape(final String title) {
		this.title = title;
	}

	public String title() {
		return Txt.s("water.shape." + this.name().toLowerCase(java.util.Locale.ROOT), this.title);
	}

	/** The next shape (after the last, the first again). */
	public WaterShape next() {
		return byIndex(this.ordinal() + 1);
	}

	public static WaterShape byIndex(final int index) {
		final WaterShape[] all = values();
		return all[Math.floorMod(index, all.length)];
	}

	/** A box's sizes (across, up, along) for each stretch, from the most squashed to the most stretched. */
	private static final int[][] FLOOR_SIZES = {{9, 1, 3}, {7, 1, 4}, {5, 1, 5}, {4, 1, 7}, {3, 1, 9}};
	private static final int[][] WALL_SIZES = {{9, 3, 1}, {7, 4, 1}, {5, 5, 1}, {4, 7, 1}, {3, 9, 1}};
	private static final int[][] PILLAR_SIZES = {{3, 2, 3}, {3, 3, 3}, {2, 6, 2}, {2, 8, 2}, {1, 13, 1}};
	/** A ball's radii (across, up, along) for each stretch. */
	private static final double[][] BALL_RADII = {{2.3, 1.1, 2.3}, {2.0, 1.4, 2.0}, {1.7, 1.7, 1.7}, {1.4, 2.2, 1.4}, {1.2, 2.8, 1.2}};

	/**
	 * The blocks it fills (from its middle block), stretched this much, its "along" this way: 0 south (+Z), 1 west (-X),
	 * 2 north (-Z), 3 east (+X).
	 */
	public List<BlockPos> blocks(final int stretch, final int facing) {
		final int s = Math.max(-STRETCH_MOST, Math.min(STRETCH_MOST, stretch)) + STRETCH_MOST;
		final List<BlockPos> out = new ArrayList<>();
		if (this == BALL) {
			final double[] r = BALL_RADII[s];
			final int ra = (int) Math.floor(r[0]);
			final int rh = (int) Math.floor(r[1]);
			final int rd = (int) Math.floor(r[2]);
			for (int a = -ra; a <= ra; a++) {
				for (int h = -rh; h <= rh; h++) {
					for (int d = -rd; d <= rd; d++) {
						if (a * a / (r[0] * r[0]) + h * h / (r[1] * r[1]) + d * d / (r[2] * r[2]) <= 1.0) {
							out.add(turn(a, h, d, facing));
						}
					}
				}
			}
			return out;
		}
		final int[] size = (this == FLOOR ? FLOOR_SIZES : this == WALL ? WALL_SIZES : PILLAR_SIZES)[s];
		for (int a = 0; a < size[0]; a++) {
			for (int h = 0; h < size[1]; h++) {
				for (int d = 0; d < size[2]; d++) {
					out.add(turn(a - (size[0] - 1) / 2, h - (size[1] - 1) / 2, d - (size[2] - 1) / 2, facing));
				}
			}
		}
		return out;
	}

	/** Across, up, along, turned to the world's X, Y, Z for a holder facing this way. */
	private static BlockPos turn(final int across, final int up, final int along, final int facing) {
		return switch (facing & 3) {
			case 0 -> new BlockPos(-across, up, along); // facing south (+Z): their left is +X
			case 1 -> new BlockPos(-along, up, -across); // facing west (-X): their left is +Z... (mirrored consistently)
			case 2 -> new BlockPos(across, up, -along); // facing north (-Z)
			default -> new BlockPos(along, up, across); // facing east (+X)
		};
	}

	/** Which way (0 south, 1 west, 2 north, 3 east) someone looking this way (yaw, degrees) faces. */
	public static int facing(final float yaw) {
		return Math.floorMod(Math.round(yaw / 90.0F), 4);
	}
}
