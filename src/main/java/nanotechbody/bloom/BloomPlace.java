package nanotechbody.bloom;

import net.minecraft.world.level.biome.Climate;

/**
 * Where the Nanite Bloom grows (1.19.5, see BloomBiomeMixin): in place of the plains and forests (the game's "middle"
 * biomes) of some temperatures and humidities, in some stretches of the "weirdness" noise. Bits, so a test can try others.
 */
public final class BloomPlace {
	private BloomPlace() {
	}

	/** The weirdness stretches (both sides of 0): the middle ones (0.27 to 0.4), the low ones (0.05 to 0.27), the high ones (0.4 to 0.57, 0.77 to 0.93), the far middle ones (0.93 to 1). */
	public static final int MID = 1;
	public static final int LOW = 2;
	public static final int HIGH = 4;
	public static final int FAR = 8;

	/**
	 * Which temperatures (0 frozen to 4 hot) and humidities (0 dry to 4 wet) it takes, one bit each, and which stretches.
	 * Cool, temperate and warm; plains and forest (and the warm lands' savanna); the middle stretches. Measured over 60 worlds
	 * (test part bloomrare): about 9% of the land, the nearest usually 350 blocks off and nearly always within 1,000. (At
	 * first, temperate only: 4%, usually 660 blocks off.)
	 */
	public static volatile int temperatures = 1 << 1 | 1 << 2 | 1 << 3;
	public static volatile int humidities = 1 << 1 | 1 << 2;
	public static volatile int stretches = MID;

	/**
	 * (1.28.0) Is it the Deep Bloom here (see mixin.DeepBloomPlaceMixin)? Under the Bloom's own climate (the temperatures,
	 * humidities and weirdness stretches above, the same bits), at the depths of the game's other cave biomes (0.2 to 0.9),
	 * inland short of the far inland where dripstone caves are (continentalness -0.11 to 0.8), and not where the land is
	 * most worn down to peaks (erosion from -0.375). Exactly there and nowhere else: as an ordinary entry in the biome list,
	 * nearest wins, and it took the caves under more than half the world (under oceans, deserts and snow too).
	 */
	public static boolean deep(final Climate.TargetPoint at) {
		final long depth = at.depth();
		if (depth < 2000L || depth > 9000L) {
			return false;
		}
		final long continent = at.continentalness();
		if (continent < -1100L || continent > 8000L || at.erosion() < -3750L) {
			return false;
		}
		final long t = at.temperature();
		final int temperature = t < -4500L ? 0 : t < -1500L ? 1 : t < 2000L ? 2 : t < 5500L ? 3 : 4;
		final long h = at.humidity();
		final int humidity = h < -3500L ? 0 : h < -1000L ? 1 : h < 1000L ? 2 : h < 3000L ? 3 : 4;
		if ((temperatures >> temperature & 1) == 0 || (humidities >> humidity & 1) == 0) {
			return false;
		}
		final float w = Math.abs(Climate.unquantizeCoord(at.weirdness()));
		final int stretch = w < 0.05F ? 0 : w < 0.26666668F ? LOW : w < 0.4F ? MID : w < 0.56666666F ? HIGH : w < 0.76666665F ? 0 : w < 0.93333334F
			? HIGH : FAR;
		return (stretches & stretch) != 0;
	}

	/** Is it the Bloom here, instead of this middle biome? */
	public static boolean takes(final int temperature, final int humidity, final Climate.Parameter weirdness) {
		if ((temperatures >> temperature & 1) == 0 || (humidities >> humidity & 1) == 0) {
			return false;
		}
		final float middle = Math.abs(Climate.unquantizeCoord(weirdness.min() + weirdness.max()) * 0.5F);
		final int stretch = middle < 0.05F ? 0 : middle < 0.27F ? LOW : middle < 0.4F ? MID : middle < 0.57F ? HIGH : middle < 0.77F ? 0 : middle < 0.93F
			? HIGH : FAR;
		return (stretches & stretch) != 0;
	}
}
