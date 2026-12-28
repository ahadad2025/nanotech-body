package nanotechbody.water;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;

public final class WaterBody {
	public static final float USUAL = 27.0F;
	public static final float MOST = 64.0F;
	public static final int GATHER = 50;
	public static final int FIRST = 14;
	public static final float MORE = 0.55F;
	public static final float PULL = 0.045F;
	private static final float LEAST = 1.0F;
	private static final float LONGEST = 13.0F;
	public static final float LOOSE_STEP = 0.1F;
	public static final float LOOSE_MOST = 0.3F;

	private WaterBody() {
	}

	private static float side(final float amount, final float loose) {
		return (float)(Math.cbrt(Math.max(0.1F, amount)) * Math.exp(loose));
	}

	public static float[] lengths(final float amount, final float loose, final float[] pulled) {
		float side = side(amount, loose);
		return new float[]{side * (float)Math.exp(pulled[0]), side * (float)Math.exp(pulled[1]), side * (float)Math.exp(pulled[2])};
	}

	public static float[] pull(final float amount, final float loose, final float[] pulled, final int across, final int up, final int along) {
		float side = side(amount, loose);
		float[] go = new float[]{across * 0.045F, up * 0.045F, along * 0.045F};
		boolean[] done = new boolean[3];

		for (int round = 0; round < 3; round++) {
			float sum = 0.0F;
			int free = 0;

			for (int i = 0; i < 3; i++) {
				if (!done[i]) {
					sum += go[i];
					free++;
				}
			}

			if (free < 2) {
				return pulled;
			}

			float[] next = (float[])pulled.clone();
			boolean stuck = false;

			for (int i = 0; i < 3; i++) {
				if (!done[i]) {
					next[i] += go[i] - sum / free;
					float length = side * (float)Math.exp(next[i]);
					if (length < 1.0F && next[i] < pulled[i] || length > 13.0F && next[i] > pulled[i]) {
						done[i] = true;
						stuck = true;
					}
				}
			}

			if (!stuck) {
				return next;
			}
		}

		return pulled;
	}

	public static List<BlockPos> blocks(final float[] lengths, final int facing) {
		float much = lengths[0] * lengths[1] * lengths[2];
		int[] best = new int[]{1, 1, 1};
		double least = Double.MAX_VALUE;

		for (int k = 0; k < 8; k++) {
			int[] n = new int[3];
			double off = 0.0;
			int all = 1;

			for (int i = 0; i < 3; i++) {
				n[i] = Math.max(1, (int)Math.floor(lengths[i] + 0.001F) + (k >> i & 1));
				off += Math.abs(n[i] - lengths[i]);
				all *= n[i];
			}

			off = off * 0.5 + 2.0 * Math.abs(Math.log(all / Math.max(1.0, much)));
			if (off < least - 1.0E-6) {
				least = off;
				best = n;
			}
		}

		boolean round = Math.min(best[0], Math.min(best[1], best[2])) >= 3;
		List<BlockPos> out = new ArrayList<>();

		for (int a = 0; a < best[0]; a++) {
			for (int h = 0; h < best[1]; h++) {
				for (int d = 0; d < best[2]; d++) {
					if (!round || off(a, best[0]) + off(h, best[1]) + off(d, best[2]) <= 1.0) {
						out.add(WaterShape.turn(a - (best[0] - 1) / 2, h - (best[1] - 1) / 2, d - (best[2] - 1) / 2, facing));
					}
				}
			}
		}

		return out;
	}

	private static double off(final int at, final int n) {
		return Math.pow(Math.abs(at - (n - 1) * 0.5) / (n * 0.5), 2.4);
	}
}
