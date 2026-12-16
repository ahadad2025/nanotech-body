package nanotechbody.form;

import net.minecraft.world.entity.player.Player;

/**
 * How you look to everyone (1.8.0), as picked on the Look page: the digital firework's picture, where what's inside you
 * shows, the suit's armor style and mask, and the colors of armor you've taken in. They travel together as one number
 * (see NanoAttachments.LOOKS), each part checked so that an older or a tampered message only ever gives a look that
 * exists. 0 in every part is the usual look.
 */
public final class Looks {
	private Looks() {
	}

	// ------------------------------------------------------------------ the digital firework's picture (an elytra's boost)

	public static final int STAR = 0;
	public static final int RING = 1;
	public static final int HEART = 2;
	/** The banner on a shield inside you (with none, a star). */
	public static final int BANNER = 3;
	/** Your face, in pixels. */
	public static final int FACE = 4;
	public static final int PICTURES = 5;

	// ------------------------------------------------------------------ where what's inside you shows

	/** On your back (tools on your forearms): the usual. */
	public static final int SHEATHED = 0;
	public static final int HIDDEN = 1;
	public static final int SHOULDERS = 2;
	public static final int SPIKES = 3;
	/** Their outlines etched into you, like circuit tattoos. */
	public static final int ETCHED = 4;
	/** Little copies circling you. */
	public static final int ORBIT = 5;
	public static final int SHOWINGS = 6;

	// ------------------------------------------------------------------ the suit

	public static final int SLEEK = 0;
	public static final int HEAVY = 1;
	public static final int SCALES = 2;
	public static final int SYMBIOTE = 3;
	public static final int STYLES = 4;

	public static final int MASK_SHOWN = 0;
	/** Hidden, though it still works (air under water, the heads-up display). */
	public static final int MASK_HIDDEN = 1;
	public static final int MASK_EYES = 2;
	public static final int MASKS = 3;

	// ------------------------------------------------------------------ the nanites' shape (how every one of your cubes looks)

	public static final int CUBES = 0;
	/** Cubes with their corners rounded off. */
	public static final int ROUNDED = 1;
	/** Flat tiles with a little gap between them, like a mosaic. */
	public static final int TILES = 2;
	/** Round beads. */
	public static final int BEADS = 3;
	public static final int SHAPES = 4;

	// ------------------------------------------------------------------ packing: picture 3 bits, showing 3, style 2, mask 2, armor colors 1,
	// shape 2, night vision off 1, smooth plates 1

	public static int picture(final int packed) {
		return valid(packed & 0x7, PICTURES);
	}

	public static int showing(final int packed) {
		return valid((packed >> 3) & 0x7, SHOWINGS);
	}

	public static int style(final int packed) {
		return valid((packed >> 6) & 0x3, STYLES);
	}

	public static int mask(final int packed) {
		return valid((packed >> 8) & 0x3, MASKS);
	}

	/** Armor you've taken in: in the suit's colors (true), or its own (false, the usual). */
	public static boolean suitColoredArmor(final int packed) {
		return (packed >> 10 & 0x1) != 0;
	}

	public static int shape(final int packed) {
		return valid((packed >> 11) & 0x3, SHAPES);
	}

	/** The suit's night vision (on unless switched off on the Look page). */
	public static boolean nightVision(final int packed) {
		return (packed >> 13 & 0x1) == 0;
	}

	/**
	 * (1.19.0) Once it's formed, the suit closes up into smooth plates (1.17.0's look), or stays a grid of nanite cubes
	 * (false, the usual again: the cubes were liked better).
	 */
	public static boolean plates(final int packed) {
		return (packed >> 14 & 0x1) != 0;
	}

	public static int pack(final int picture, final int showing, final int style, final int mask, final boolean suitColoredArmor) {
		return pack(picture, showing, style, mask, suitColoredArmor, CUBES, true);
	}

	public static int pack(final int picture, final int showing, final int style, final int mask, final boolean suitColoredArmor, final int shape,
		final boolean nightVision) {
		return pack(picture, showing, style, mask, suitColoredArmor, shape, nightVision, false);
	}

	public static int pack(final int picture, final int showing, final int style, final int mask, final boolean suitColoredArmor, final int shape,
		final boolean nightVision, final boolean plates) {
		return valid(picture, PICTURES) | valid(showing, SHOWINGS) << 3 | valid(style, STYLES) << 6 | valid(mask, MASKS) << 8
			| (suitColoredArmor ? 1 << 10 : 0) | valid(shape, SHAPES) << 11 | (nightVision ? 0 : 1 << 13) | (plates ? 1 << 14 : 0);
	}

	/** A packed set with every out-of-range part put right. */
	public static int clean(final int packed) {
		return pack(picture(packed), showing(packed), style(packed), mask(packed), suitColoredArmor(packed), shape(packed), nightVision(packed),
			plates(packed));
	}

	// (changing one part)

	public static int withPicture(final int packed, final int picture) {
		return pack(picture, showing(packed), style(packed), mask(packed), suitColoredArmor(packed), shape(packed), nightVision(packed), plates(packed));
	}

	public static int withShowing(final int packed, final int showing) {
		return pack(picture(packed), showing, style(packed), mask(packed), suitColoredArmor(packed), shape(packed), nightVision(packed), plates(packed));
	}

	public static int withStyle(final int packed, final int style) {
		return pack(picture(packed), showing(packed), style, mask(packed), suitColoredArmor(packed), shape(packed), nightVision(packed), plates(packed));
	}

	public static int withMask(final int packed, final int mask) {
		return pack(picture(packed), showing(packed), style(packed), mask, suitColoredArmor(packed), shape(packed), nightVision(packed), plates(packed));
	}

	public static int withSuitColoredArmor(final int packed, final boolean suitColored) {
		return pack(picture(packed), showing(packed), style(packed), mask(packed), suitColored, shape(packed), nightVision(packed), plates(packed));
	}

	public static int withShape(final int packed, final int shape) {
		return pack(picture(packed), showing(packed), style(packed), mask(packed), suitColoredArmor(packed), shape, nightVision(packed), plates(packed));
	}

	public static int withNightVision(final int packed, final boolean on) {
		return pack(picture(packed), showing(packed), style(packed), mask(packed), suitColoredArmor(packed), shape(packed), on, plates(packed));
	}

	private static int valid(final int value, final int count) {
		return value >= 0 && value < count ? value : 0;
	}

	/** This player's looks (anyone's: they're sent to everyone). */
	public static int of(final Player player) {
		final Integer packed = player.getAttached(NanoAttachments.LOOKS);
		return packed != null ? clean(packed) : 0;
	}

	public static int withPlates(final int packed, final boolean on) {
		return pack(picture(packed), showing(packed), style(packed), mask(packed), suitColoredArmor(packed), shape(packed), nightVision(packed), on);
	}
}
