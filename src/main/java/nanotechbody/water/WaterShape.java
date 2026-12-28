package nanotechbody.water;

import java.util.Locale;
import nanotechbody.Txt;
import net.minecraft.core.BlockPos;

/**
 * The shapes gathered water can be held in (see HeldWater), each stretched or squashed a few steps: the blocks it
 * fills, around its middle block, turned the way its holder faces (a quarter turn at a time, so what you see held is
 * just what's set). Across: to the holder's left and right; along: away from them; up is up.
 */
public enum WaterShape {
	BALL("Ball", 0.0F, 0.0F, 0.0F),
	FLOOR("Floor", 0.55F, -1.1F, 0.55F),
	WALL("Wall", 0.55F, 0.55F, -1.1F),
	PILLAR("Pillar", -0.405F, 0.81F, -0.405F),
	BEAM("Beam", -0.405F, -0.405F, 0.81F);
	private static final int PICKED = 4;

	private final String title;
	private final float[] pulled;

	WaterShape(final String title, final float across, final float up, final float along) {
		this.title = title;
		this.pulled = new float[]{across, up, along};
	}

	public String title() {
		return Txt.s("water.shape." + this.name().toLowerCase(java.util.Locale.ROOT), this.title);
	}

	public float[] pulled() {
		return (float[])this.pulled.clone();
	}

	/** The next shape (after the last, the first again). */
	public WaterShape next() {
		return this.ordinal() >= 4 ? BALL : byIndex(this.ordinal() + 1);
	}

	public static WaterShape byIndex(final int index) {
		return values()[Math.floorMod(index, 4)];
	}

	public static WaterShape of(final float[] pulled) {
		WaterShape best = BALL;
		float least = Float.MAX_VALUE;

		for (WaterShape one : values()) {
			float off = Math.min(off(one.pulled, pulled, 0, 2), one != WALL && one != BEAM ? Float.MAX_VALUE : off(one.pulled, pulled, 2, 0));
			if (off < least) {
				least = off;
				best = one;
			}
		}

		return best;
	}

	private static float off(final float[] one, final float[] pulled, final int across, final int along) {
		float a = one[across] - pulled[0];
		float h = one[1] - pulled[1];
		float d = one[along] - pulled[2];
		return a * a + h * h + d * d;
	}

	/** Across, up, along, turned to the world's X, Y, Z for a holder facing this way. */
	static BlockPos turn(int across, int up, int along, int facing) {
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
