package nanotechbody.form;

import net.minecraft.world.item.DyeColor;

/**
 * The colors of the 16 dyes (RGB), as the game used to keep them on each dye: the color things are dyed in, and the
 * bright color sign text glows in. Minecraft 26.4 moved these elsewhere (and the text colors to the client only), so
 * the mod keeps its own copy; they're the same values.
 */
public final class DyeRgb {
	private DyeRgb() {
	}

	/** What a dyed thing looks like (wool, glass, leather): by dye id, white to black. */
	private static final int[] DYED = {
		0xF9FFFE, 0xF9801D, 0xC74EBD, 0x3AB3DA, 0xFED83D, 0x80C71F, 0xF38BAA, 0x474F52,
		0x9D9D97, 0x169C9C, 0x8932B8, 0x3C44AA, 0x835432, 0x5E7C16, 0xB02E26, 0x1D1D21
	};
	/** The bright color glowing sign text has: by dye id, white to black. */
	private static final int[] TEXT = {
		0xFFFFFF, 0xFF681F, 0xFF00FF, 0x9AC0CD, 0xFFFF00, 0xBFFF00, 0xFF69B4, 0x808080,
		0xD3D3D3, 0x00FFFF, 0xA020F0, 0x0000FF, 0x8B4513, 0x00FF00, 0xFF0000, 0x000000
	};

	/** The color this dye dyes things (RGB, no alpha). */
	public static int dyed(final DyeColor dye) {
		return DYED[dye.getId()];
	}

	/** The bright text color of this dye (RGB, no alpha). */
	public static int text(final DyeColor dye) {
		return TEXT[dye.getId()];
	}
}
