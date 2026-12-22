package nanotechbody.form;

/**
 * What whoever runs a world (an op, with /nanoworld) has set for everyone in it: powers switched off (nobody there can
 * use them, whatever their own switches say), whether powers cost energy (see EnergyRules; on unless switched off), and
 * whether new players get a handful of nanites the first time they join. The world keeps it (attachments on the
 * overworld); each player's game is told on joining and on every change.
 */
public final class WorldPowers {
	private WorldPowers() {
	}

	/** The power bits switched off here (on the server: this world's; in a player's game: the world they're playing in). */
	public static volatile long off = 0L;
	/** How far the grapple arm reaches (blocks; /nanoworld grapple, 1.16.1): 160 unless set (64 before 1.32.0), from 8 to 512. */
	public static final int GRAPPLE_DEFAULT = 160;
	public static final int GRAPPLE_MIN = 8;
	public static final int GRAPPLE_MAX = 512;
	public static volatile int grappleRange = GRAPPLE_DEFAULT;
	/** Costs switched off for everyone here: every power free, as in creative (/nanoworld costs off). */
	public static volatile boolean freePlay = false;
	/** No free nanites on a first join here: they have to be crafted (/nanoworld starter off). */
	public static volatile boolean noStarter = false;
	/** Cold doesn't chill nanites here (/nanoworld chill off; see ChillRules). */
	public static volatile boolean noChill = false;
	/** A mace smash leaves the ground whole here (/nanoworld craters off; see MaceSmash). */
	public static volatile boolean noCraters = false;

	/**
	 * (1.32.0) When the light of the Bloom's own glowing blocks keeps monsters away (/nanoworld bloomlight; see BloomLight):
	 * placed (the default: in the Bloom, only the ones someone placed), always, or never.
	 */
	public enum BloomGlow {
		PLACED, ALWAYS, NEVER
	}

	public static volatile BloomGlow bloomGlow = BloomGlow.PLACED;

	/** Flag bits for the world's settings, as kept and sent. */
	public static final int FREE_PLAY = 1;
	public static final int NO_STARTER = 2;
	// (4 is retired: worlds from before 1.8.0 may still have it set, so it stays unused)
	public static final int NO_CHILL = 8;
	public static final int NO_CRATERS = 16;
	public static final int BLOOM_GLOW_ALWAYS = 32;
	public static final int BLOOM_GLOW_NEVER = 64;

	/** Does this world let anyone use this power (and powers at all)? */
	public static boolean allows(final long bit) {
		return (off & NanoFeatures.MASTER) == 0 && (off & bit) == 0;
	}

	public static int flags() {
		return (freePlay ? FREE_PLAY : 0) | (noStarter ? NO_STARTER : 0) | (noChill ? NO_CHILL : 0) | (noCraters ? NO_CRATERS : 0)
			| (bloomGlow == BloomGlow.ALWAYS ? BLOOM_GLOW_ALWAYS : bloomGlow == BloomGlow.NEVER ? BLOOM_GLOW_NEVER : 0);
	}

	public static void setFlags(final int flags) {
		freePlay = (flags & FREE_PLAY) != 0;
		noStarter = (flags & NO_STARTER) != 0;
		noChill = (flags & NO_CHILL) != 0;
		noCraters = (flags & NO_CRATERS) != 0;
		bloomGlow = (flags & BLOOM_GLOW_ALWAYS) != 0 ? BloomGlow.ALWAYS : (flags & BLOOM_GLOW_NEVER) != 0 ? BloomGlow.NEVER : BloomGlow.PLACED;
	}
}
