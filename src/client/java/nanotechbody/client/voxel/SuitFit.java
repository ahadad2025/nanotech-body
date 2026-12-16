package nanotechbody.client.voxel;

import nanotechbody.form.Looks;

/**
 * (1.17.0) How armor sits on you in the suit, by the suit's style. Before, every piece puffed out the way the game shapes
 * armor, a block's pixel past you all round, so the shoulders and head stood out in a ring of cubes. Now each style has
 * its own shape: how much of that puff it keeps (Sleek and Symbiote lie close over you, Scales a little proud, Heavy
 * stands out in thick plates), and how close its cubes come together once the suit has formed (they close up into
 * plates; Scales keep small gaps between their scales, and a Symbiote is one smooth skin). And each has its own
 * silhouette (see shape): Heavy's sleeves flare into broad pauldrons at the shoulder, Scales lie in overlapping rows,
 * and Sleek and Symbiote stay smooth and close (they close up into one surface, see TileTextures.plate).
 */
public final class SuitFit {
	private SuitFit() {
	}

	/** How much of the game's puff a piece keeps (1: all of it). */
	public static float press(final int style) {
		return switch (style) {
			case Looks.HEAVY -> 0.6F;
			case Looks.SCALES -> 0.3F;
			case Looks.SYMBIOTE -> 0.1F;
			default -> 0.15F;
		};
	}

	/** How much of its slot each cube fills once the suit has formed (the look setting's size while it forms). */
	public static float fill(final int style) {
		return switch (style) {
			case Looks.HEAVY -> 0.97F;
			case Looks.SCALES -> 0.92F;
			case Looks.SYMBIOTE -> 1.0F;
			default -> 0.985F;
		};
	}

	/** Heavy: how far down the sleeve (pixels) its pauldron reaches, how much it flares, how far it stands out and rises. */
	private static final float PAULDRON_DEPTH = 5.0F;
	private static final float PAULDRON_FLARE = 0.4F;
	private static final float PAULDRON_OUT = 0.6F;
	private static final float PAULDRON_RISE = 0.5F;
	/** Scales: how tall a row is (pixels), and how far its lower edge stands proud of the next. */
	private static final float SCALE_ROW = 2.0F;
	private static final float SCALE_LIFT = 0.35F;

	/**
	 * Where a worn piece's cube goes in this style, and how big it is: {@code out} gets its middle (x, y, z, in the
	 * part's pixels) and how much to stretch its size on each axis.
	 *
	 * @param arm which sleeve this is on: -1 the right (its outside is toward -x), 1 the left, 0 not a sleeve
	 * @param box the piece's box: its middle (x, y, z) and half sizes (pixels)
	 */
	static void shape(final int style, final int arm, final float[] box, final float[] data, final int o, final float[] out) {
		float cx = data[o];
		float cy = data[o + 1];
		float cz = data[o + 2];
		float sx = 1.0F;
		float sy = 1.0F;
		float sz = 1.0F;
		switch (style) {
			case Looks.HEAVY -> {
				if (arm != 0) {
					// a pauldron: the top of the sleeve flares out round the shoulder, a little higher and further out
					final float top = box[1] - box[4];
					final float t = 1.0F - Math.clamp((cy - top) / PAULDRON_DEPTH, 0.0F, 1.0F);
					if (t > 0.0F) {
						final float flare = 1.0F + PAULDRON_FLARE * t * t;
						cx = box[0] + (cx - box[0]) * flare + arm * PAULDRON_OUT * t;
						cz = box[2] + (cz - box[2]) * flare;
						cy -= PAULDRON_RISE * t;
						sx = flare;
						sz = flare;
					}
				}
			}
			case Looks.SCALES -> {
				// each row's lower edge stands a little proud, over the top of the row below, like scales
				final float row = (cy - (box[1] - box[4])) / SCALE_ROW;
				final float lift = SCALE_LIFT * (row - (float) Math.floor(row));
				cx += data[o + VoxelCube.OUTWARD] * lift;
				cz += data[o + VoxelCube.OUTWARD + 2] * lift;
			}
			default -> {
			}
		}
		out[0] = cx;
		out[1] = cy;
		out[2] = cz;
		out[3] = sx;
		out[4] = sy;
		out[5] = sz;
	}
}
