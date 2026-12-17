package nanotechbody.form;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;

/**
 * The suit's colors, picked on the powers screen and seen by everyone: one for the plates (the armor pieces, the mask
 * and the gauntlets) and one for the lights (the light lines, the eye slits and the glow). Each is 0 for the suit's
 * own (graphite plates, nanite-cyan lights) or 1 to 16 for one of the game's sixteen dye colors, in the dyes' own
 * order (white, orange, magenta... black). Both travel together as one number: plates in the low byte, lights in the
 * next.
 */
public final class SuitColors {
	private SuitColors() {
	}

	/** The suit's own colors, then the sixteen dyes. */
	public static final int COUNT = 1 + DyeColor.values().length;
	/**
	 * The lights have four more (1.11.0): copper for anyone, and silver, gold and a slow rainbow shimmer, each earned with a
	 * challenge in the Nanotech Body advancements (see LOCKED and Advance).
	 */
	public static final int COPPER = COUNT;
	public static final int SILVER = COUNT + 1;
	public static final int GOLD = COUNT + 2;
	public static final int RAINBOW = COUNT + 3;
	/** 1.14.0: electric lights, white-blue and crackling, earned by being struck by lightning with a rod inside you. */
	public static final int ELECTRIC = COUNT + 4;
	public static final int LIGHTS_COUNT = COUNT + 5;
	/** Which challenge earns each special light (index - SILVER). */
	public static final String[] EARNED_BY = {"three_point_landing", "frequent_flyer", "all_of_it", "struck"};
	/**
	 * (1.23.0) Any color: 216 more, for the plates and the lights alike (PALETTE to PALETTE + 215): 18 hues (every 20 degrees,
	 * red first) by 3 strengths (soft, rich, full) by 4 brightnesses (dark to bright), picked on the Any color screen.
	 */
	public static final int PALETTE = 32;
	public static final int HUES = 18;
	public static final int SHADES = 12;
	public static final int PALETTE_COUNT = HUES * SHADES;

	public static boolean palette(final int index) {
		return index >= PALETTE && index < PALETTE + PALETTE_COUNT;
	}

	/** A palette color's number, from its hue (0 to 17) and shade (0 to 11: strength by brightness, soft and dark first). */
	public static int paletteIndex(final int hue, final int shade) {
		return PALETTE + Math.floorMod(hue, HUES) * SHADES + Math.floorMod(shade, SHADES);
	}

	/** A palette color (RGB). */
	public static int paletteRgb(final int index) {
		final int k = index - PALETTE;
		final int hue = k / SHADES;
		final int shade = k % SHADES;
		final float saturation = new float[] {0.4F, 0.72F, 1.0F}[shade / 4];
		final float value = new float[] {0.38F, 0.58F, 0.8F, 1.0F}[shade % 4];
		return net.minecraft.util.Mth.hsvToRgb(hue / (float) HUES, saturation, value) & 0xFFFFFF;
	}

	/** The suit's own plates (the brightest shade of the graphite plating) and its own light. */
	public static final int OWN_PLATES = 0x626C7A;
	public static final int OWN_LIGHTS = 0x3FE6FF;

	public static int plates(final int packed) {
		return valid(packed & 0xFF);
	}

	public static int lights(final int packed) {
		return validLights((packed >> 8) & 0xFF);
	}

	public static int pack(final int plates, final int lights) {
		return valid(plates) | validLights(lights) << 8;
	}

	public static int validLights(final int index) {
		return index >= 0 && index < LIGHTS_COUNT || palette(index) ? index : 0;
	}

	/** The challenge a light has to be earned with (null: anyone can pick it). */
	public static @org.jspecify.annotations.Nullable String earnedBy(final int lights) {
		return lights >= SILVER && lights <= ELECTRIC ? EARNED_BY[lights - SILVER] : null;
	}

	/** Anything out of range (an older or a tampered message) is the suit's own color. */
	public static int valid(final int index) {
		return index >= 0 && index < COUNT || palette(index) ? index : 0;
	}

	/** A packed pair with every out-of-range part put right. */
	public static int clean(final int packed) {
		return pack(packed & 0xFF, (packed >> 8) & 0xFF);
	}

	/** The dye for a color number (1 to 16), or null for the suit's own. */
	public static DyeColor dye(final int index) {
		final int i = valid(index);
		return i == 0 || palette(i) ? null : DyeColor.byId(i - 1);
	}

	/**
	 * The tint the plates are painted with (RGB). The plates' picture is shades of gray (its brightest edges white),
	 * so a dye's own color is brightened a little to land on the main plating about where the dye is.
	 */
	public static int plateTint(final int index) {
		if (palette(index)) {
			// (like a dye: brightened a little, so the main plating lands about on the color picked)
			return scale(paletteRgb(index), 1.45F);
		}
		final DyeColor dye = dye(index);
		if (dye == null) {
			return OWN_PLATES;
		}
		final int rgb = dye.getTextureDiffuseColor() & 0xFFFFFF;
		return scale(rgb, 1.45F);
	}

	/**
	 * The color the lights shine in (RGB): a dye's bright sign-text color (black lights don't shine at all), or copper,
	 * silver, gold, or the rainbow's colour this moment (it goes round once every 12 seconds).
	 */
	public static int lightColor(final int index) {
		final int light = validLights(index);
		if (palette(light)) {
			return paletteRgb(light);
		}
		if (light == COPPER) {
			return 0xF0905C;
		}
		if (light == SILVER) {
			return 0xDCE6F0;
		}
		if (light == GOLD) {
			return 0xFFCF3A;
		}
		if (light == RAINBOW) {
			return net.minecraft.util.Mth.hsvToRgb((System.currentTimeMillis() % 12000L) / 12000.0F, 0.55F, 1.0F) & 0xFFFFFF;
		}
		if (light == ELECTRIC) {
			// white-blue, with a quick crackle now and then
			final long now = System.currentTimeMillis();
			final boolean crackle = (now / 70L * 2654435761L >>> 7 & 15L) == 0L;
			return crackle ? 0xFFFFFF : 0xB8E4FF;
		}
		final DyeColor dye = dye(index);
		return dye == null ? OWN_LIGHTS : dye.getTextColor() & 0xFFFFFF;
	}

	/**
	 * What the suit's armor pieces are painted with (RGB) in a style (Looks.SLEEK, HEAVY, SCALES, SYMBIOTE): the plates'
	 * tint, a little darker for a heavy suit, and near black for a symbiote (with only a hint of a picked color).
	 */
	public static int platePaint(final int packed, final int style) {
		final int index = plates(packed);
		if (style == Looks.SYMBIOTE) {
			return index == 0 ? 0x2A2D34 : scale(plateTint(index), 0.32F);
		}
		return style == Looks.HEAVY ? scale(plateTint(index), 0.84F) : plateTint(index);
	}

	/** What the suit's lights are painted with (RGB) in a style: their color (a symbiote's, unless picked: a soft white). */
	public static int lightPaint(final int packed, final int style) {
		final int index = lights(packed);
		return style == Looks.SYMBIOTE && index == 0 ? 0xE6E9EE : lightColor(index);
	}

	/** This player's colors (packed), as the world last heard them; 0 is the suit's own. */
	public static int of(final Player player) {
		final Integer packed = player.getAttached(NanoAttachments.SUIT_COLORS);
		return packed != null ? clean(packed) : 0;
	}

	private static int scale(final int rgb, final float by) {
		final int r = Math.min(255, Math.round(((rgb >> 16) & 0xFF) * by));
		final int g = Math.min(255, Math.round(((rgb >> 8) & 0xFF) * by));
		final int b = Math.min(255, Math.round((rgb & 0xFF) * by));
		return r << 16 | g << 8 | b;
	}
}
