package nanotechbody.form;

import net.minecraft.util.RandomSource;

/**
 * The slow upgrades, both ways. What's inside your nanites (and the armor you wear with them): once a minute of play,
 * each thing has a chance to grow one of its own enchantments a level, never past the nanites' own level of it (from
 * books, not lent by another thing inside) nor the game's most. And the nanites themselves, with a luck of their own:
 * a chance to grow one of their own enchantments a level, never past the level of the thing inside (or worn) that has
 * the most of it, nor the game's most. Only enchantments already there grow, on either side.
 *
 * Each thing's chance is its own, and it wanders: hot and cold spells of an hour or two that drift back to the middle
 * (a mean-reverting walk, kept as how many minutes "one in" it is, on a log scale). In the middle it's 1 in 150 a minute;
 * most of the time between about 1 in 20 and 1 in 1,100; never past 1 in 5 or 1 in 15,000. Simulated over long play:
 * about an hour and a half a level on average, half of them under about 40 minutes, about 1 in 5 under 10 minutes and
 * 1 in 40 over 8 hours; and after an upgrade the next comes within 15 minutes about 28% of the time (14% with a chance
 * that never changes), so hot streaks feel like hot streaks. (Its average works out at about 1 in 88 a minute: a chance
 * drawn fresh every minute would have that same average, and feel flat, with no streaks.)
 */
public final class UpgradeRules {
	private UpgradeRules() {
	}

	/** One minute of play (ticks). */
	public static final int MINUTE = 1200;
	/** The middle: 1 in 150 a minute (log10). */
	public static final float MID = (float) Math.log10(150.0);
	/** How far it wanders: most of the time within about twice this either way (log10). */
	public static final float SPREAD = 0.45F;
	/** How fast it drifts back to the middle each minute (a spell lasts about 1 / this minutes: an hour and a half). */
	public static final float PULL = 0.011F;
	/** The minute-by-minute nudge that keeps it wandering by SPREAD. */
	public static final float NUDGE = (float) (SPREAD * Math.sqrt(2.0 * PULL - PULL * PULL));
	/** Never hotter than 1 in 5, nor colder than 1 in 15,000 (log10). */
	public static final float HOTTEST = (float) Math.log10(5.0);
	public static final float COLDEST = (float) Math.log10(15000.0);

	/** A new thing's starting luck: somewhere in the cloud. */
	public static float start(final RandomSource random) {
		return clamp(MID + SPREAD * (float) random.nextGaussian());
	}

	/** Its luck a minute later. */
	public static float next(final float luck, final RandomSource random) {
		return clamp(luck + PULL * (MID - luck) + NUDGE * (float) random.nextGaussian());
	}

	/** Its chance this minute (0 to 1). */
	public static float chance(final float luck) {
		return (float) Math.pow(10.0, -luck);
	}

	/** How hot it is right now (-1: as cold as it gets, 0: the middle, 1: as hot), for its shimmer. */
	public static float heat(final float luck) {
		return luck <= MID ? (MID - luck) / (MID - HOTTEST) : -(luck - MID) / (COLDEST - MID);
	}

	private static float clamp(final float luck) {
		return Math.max(HOTTEST, Math.min(COLDEST, luck));
	}
}
