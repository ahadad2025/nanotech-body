package nanotechbody;

/**
 * Small number helpers the game used to have. Minecraft 26.4 took {@code Mth.clamp} away (Java's own
 * {@code Math.clamp} throws when the bounds are the wrong way round, which the old one never did), so these keep
 * the old behaviour: below the bottom gives the bottom, above the top gives the top.
 */
public final class NanoMath {
	private NanoMath() {
	}

	public static int clamp(final int value, final int min, final int max) {
		return value < min ? min : Math.min(value, max);
	}

	public static long clamp(final long value, final long min, final long max) {
		return value < min ? min : Math.min(value, max);
	}

	public static float clamp(final float value, final float min, final float max) {
		return value < min ? min : Math.min(value, max);
	}

	public static double clamp(final double value, final double min, final double max) {
		return value < min ? min : Math.min(value, max);
	}
}
