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
