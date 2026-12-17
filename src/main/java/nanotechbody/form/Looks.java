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

	// ------------------------------------------------------------------ (1.20.0) the chest light, the eyes, the wings, the trail

	/** The chest light: the usual little core, a ring, a triangle, a star, a bar, or none. */
	public static final int CHEST_CORE = 0;
	public static final int CHEST_RING = 1;
	public static final int CHEST_TRIANGLE = 2;
	public static final int CHEST_STAR = 3;
	public static final int CHEST_BAR = 4;
	public static final int CHEST_NONE = 5;
	public static final int CHESTS = 6;

	/** The mask's eyes: the usual slits, round eyes, one band across, angry slants, a T. */
	public static final int EYES_SLITS = 0;
	public static final int EYES_ROUND = 1;
	public static final int EYES_BAND = 2;
	public static final int EYES_ANGRY = 3;
	public static final int EYES_T = 4;
	public static final int EYESES = 5;

	/** The glider's wings (with no elytra inside: an elytra's own wings win): the usual swept wing, a bat's, a bird's, a jet's. */
	public static final int WINGS_SWEPT = 0;
	public static final int WINGS_BAT = 1;
	public static final int WINGS_BIRD = 2;
	public static final int WINGS_JET = 3;
	public static final int WINGSES = 4;

	/** What the glider and the thrusters leave behind: the usual wisps, ribbons of light, sparks, or nothing. */
	public static final int TRAIL_WISPS = 0;
	public static final int TRAIL_RIBBONS = 1;
	public static final int TRAIL_SPARKS = 2;
	public static final int TRAIL_NONE = 3;
	public static final int TRAILS = 4;

	/** (1.21.0) A cape of the suit's cubes down your back: none (the usual), short, long, or long and split up the middle. */
	public static final int CAPE_NONE = 0;
	public static final int CAPE_SHORT = 1;
	public static final int CAPE_LONG = 2;
	public static final int CAPE_SPLIT = 3;
	public static final int CAPES = 4;

	/** (1.22.0) Lines of the suit's light across its plates: none (the usual), circuits, stripes or chevrons. */
	public static final int PATTERN_NONE = 0;
	public static final int PATTERN_CIRCUITS = 1;
	public static final int PATTERN_STRIPES = 2;
	public static final int PATTERN_CHEVRONS = 3;
	public static final int PATTERNS = 4;

	/** (1.22.0) A little companion of the suit's cubes floating by your shoulder: none (the usual), an orb, a ring, or a cube. */
	public static final int COMPANION_NONE = 0;
	public static final int COMPANION_ORB = 1;
	public static final int COMPANION_RING = 2;
	public static final int COMPANION_CUBE = 3;
	public static final int COMPANIONS = 4;

	public static int chest(final int packed) {
		return valid((packed >> 15) & 0x7, CHESTS);
	}

	public static int eyes(final int packed) {
		return valid((packed >> 18) & 0x7, EYESES);
	}

	public static int wings(final int packed) {
		return valid((packed >> 21) & 0x3, WINGSES);
	}

	public static int trail(final int packed) {
		return valid((packed >> 23) & 0x3, TRAILS);
	}

	public static int cape(final int packed) {
		return valid((packed >> 25) & 0x3, CAPES);
	}

	public static int pattern(final int packed) {
		return valid((packed >> 27) & 0x3, PATTERNS);
	}

	public static int companion(final int packed) {
		return valid((packed >> 29) & 0x3, COMPANIONS);
	}

	/** The 1.20.0 parts of a packed set (each put right), 1.21.0's cape and 1.22.0's pattern and companion, kept when the older parts change. */
	private static int extras(final int packed) {
		return chest(packed) << 15 | eyes(packed) << 18 | wings(packed) << 21 | trail(packed) << 23 | cape(packed) << 25 | pattern(packed) << 27
			| companion(packed) << 29;
	}

	public static int withPattern(final int packed, final int pattern) {
		return clean(packed) & ~(0x3 << 27) | valid(pattern, PATTERNS) << 27;
	}

	public static int withCompanion(final int packed, final int companion) {
		return clean(packed) & ~(0x3 << 29) | valid(companion, COMPANIONS) << 29;
	}

	public static int withCape(final int packed, final int cape) {
		return clean(packed) & ~(0x3 << 25) | valid(cape, CAPES) << 25;
	}

	public static int withChest(final int packed, final int chest) {
		return clean(packed) & ~(0x7 << 15) | valid(chest, CHESTS) << 15;
	}

	public static int withEyes(final int packed, final int eyes) {
		return clean(packed) & ~(0x7 << 18) | valid(eyes, EYESES) << 18;
	}

	public static int withWings(final int packed, final int wings) {
		return clean(packed) & ~(0x3 << 21) | valid(wings, WINGSES) << 21;
	}

	public static int withTrail(final int packed, final int trail) {
		return clean(packed) & ~(0x3 << 23) | valid(trail, TRAILS) << 23;
	}

	// ------------------------------------------------------------------ packing: picture 3 bits, showing 3, style 2, mask 2, armor colors 1,
	// shape 2, night vision off 1, smooth plates 1; (1.20.0) chest light 3, eyes 3, wings 2, trail 2; (1.21.0) cape 2; (1.22.0) pattern 2, companion 2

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
			plates(packed)) | extras(packed);
	}

	// (changing one part)

	public static int withPicture(final int packed, final int picture) {
		return pack(picture, showing(packed), style(packed), mask(packed), suitColoredArmor(packed), shape(packed), nightVision(packed), plates(packed)) | extras(packed);
	}

	public static int withShowing(final int packed, final int showing) {
		return pack(picture(packed), showing, style(packed), mask(packed), suitColoredArmor(packed), shape(packed), nightVision(packed), plates(packed)) | extras(packed);
	}

	public static int withStyle(final int packed, final int style) {
		return pack(picture(packed), showing(packed), style, mask(packed), suitColoredArmor(packed), shape(packed), nightVision(packed), plates(packed)) | extras(packed);
	}

	public static int withMask(final int packed, final int mask) {
		return pack(picture(packed), showing(packed), style(packed), mask, suitColoredArmor(packed), shape(packed), nightVision(packed), plates(packed)) | extras(packed);
	}

	public static int withSuitColoredArmor(final int packed, final boolean suitColored) {
		return pack(picture(packed), showing(packed), style(packed), mask(packed), suitColored, shape(packed), nightVision(packed), plates(packed)) | extras(packed);
	}

	public static int withShape(final int packed, final int shape) {
		return pack(picture(packed), showing(packed), style(packed), mask(packed), suitColoredArmor(packed), shape, nightVision(packed), plates(packed)) | extras(packed);
	}

	public static int withNightVision(final int packed, final boolean on) {
		return pack(picture(packed), showing(packed), style(packed), mask(packed), suitColoredArmor(packed), shape(packed), on, plates(packed)) | extras(packed);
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
		return pack(picture(packed), showing(packed), style(packed), mask(packed), suitColoredArmor(packed), shape(packed), nightVision(packed), on) | extras(packed);
	}
}
