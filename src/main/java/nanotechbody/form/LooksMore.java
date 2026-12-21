package nanotechbody.form;

import net.minecraft.world.entity.player.Player;

/**
 * (1.23.0) More of how you look to everyone, beside Looks (whose int was full), packed in one int: what your footsteps
 * leave behind, suited up (bits 0-1), (1.30.0) team colors (bit 2), and room for more. Picked on Your look's Extras page, synced to everyone
 * (NanoAttachments.LOOKS_MORE).
 */
public final class LooksMore {
	private LooksMore() {
	}

	/** Suited up, walking on the ground (not crouching): nothing (the usual), glowing prints, sparks or ripples of light. */
	public static final int STEPS_NONE = 0;
	public static final int STEPS_PRINTS = 1;
	public static final int STEPS_SPARKS = 2;
	public static final int STEPS_RIPPLES = 3;
	public static final int STEPSES = 4;

	public static int steps(final int packed) {
		return valid(packed & 0x3, STEPSES);
	}

	public static int withSteps(final int packed, final int steps) {
		return clean(packed) & ~0x3 | valid(steps, STEPSES);
	}

	/**
	 * (1.30.0) Team colors (bit 2): on a scoreboard team (/team) with a color, the suit's lights shine in the team's color
	 * (see SuitColors.of); off a team, or a team with none, your own lights as picked.
	 */
	public static final int TEAM_LIGHTS = 1 << 2;

	public static boolean teamLights(final int packed) {
		return (packed & TEAM_LIGHTS) != 0;
	}

	public static int withTeamLights(final int packed, final boolean on) {
		return clean(packed) & ~TEAM_LIGHTS | (on ? TEAM_LIGHTS : 0);
	}

	/** A packed set with every part put right (and nothing in the bits not used yet). */
	public static int clean(final int packed) {
		return steps(packed) | packed & TEAM_LIGHTS;
	}

	public static int of(final Player player) {
		final Integer packed = player.getAttached(NanoAttachments.LOOKS_MORE);
		return packed != null ? clean(packed) : 0;
	}

	private static int valid(final int value, final int count) {
		return value >= 0 && value < count ? value : 0;
	}
}
