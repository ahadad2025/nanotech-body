package nanotechbody.form;

/**
 * Cold on the nanites: a snowball (anyone's), a Frostbite's ice ball or freezing hit (26.4), a Stray's arrow, or being
 * in powder snow chills a nanite body for a moment, and cold nanites can't reshape in a big way: the powers in
 * {@link NanoFeatures#CHILL_STOPS} stop (disguises drop, the shield wall comes down, thrusters cut out to the glider,
 * the ball, the swarm, a giant or a tiny body go back to normal where there's room), steps up two blocks go back to one,
 * and the soft landing takes in only half a fall. Just being somewhere snowy does nothing: it takes a hit, or the snow.
 *
 * Chills right after another are shorter (so a stack of snowballs can't hold you forever), and warmth and a jolt end
 * one early: lava or catching fire, Medical Nanites, letting off a kinetic charge, a big fall; water leaves a little.
 */
public final class ChillRules {
	private ChillRules() {
	}

	/** How long a chill lasts (ticks): the first, then each one right after another (back to the first after a while unhit). */
	public static final int[] CHAIN = {50, 30, 20};
	/** How long without a chill before the next one is a full one again (ticks). */
	public static final int CHAIN_RESET = 200;
	/** In powder snow, the chill is kept at least this long (it lasts as long as you're in it, and this long after). */
	public static final int POWDER_SNOW = 20;
	/** Going into water leaves at most this much of a chill (ticks). */
	public static final int WATER_LEFT = 10;
	/** A fall at least this high warms you up altogether; one at least this high takes this much off (ticks). */
	public static final double FALL_CLEARS = 8.0;
	public static final double FALL_SHORTENS = 4.0;
	public static final int FALL_TAKES_OFF = 20;
	/** How much of a fall the soft landing takes in while you're chilled (all of it, otherwise). */
	public static final float CUSHION_SHARE = 0.5F;

	/**
	 * Is this player doing something the cold would stop (in a shape other than their own, other than the glider; a
	 * giant or tiny; in someone else's skin; blended in; with a decoy out)? Nanite mobs throw snowballs at that.
	 */
	public static boolean reshaped(final net.minecraft.world.entity.player.Player player) {
		final NanoState state = NanoAttachments.get(player);
		if (!state.absorbed()) {
			return false;
		}
		final NanoForm form = state.form();
		return form != NanoForm.HUMAN && form != NanoForm.GLIDER && form != NanoForm.BOAT && form != NanoForm.SAY
			|| SizeRules.size(player) != SizeRules.NORMAL || state.mimic().isPresent() || state.blending() || DecoyRules.out(player);
	}

	/** How long a chill lasts that comes {@code chain} chills into a run (0: the first). */
	public static int length(final int chain) {
		return CHAIN[Math.min(Math.max(chain, 0), CHAIN.length - 1)];
	}

	/** How much of a chill is left after a fall this high (ticks; 0: none). */
	public static int afterFall(final int left, final double fallDistance) {
		if (fallDistance >= FALL_CLEARS) {
			return 0;
		}
		if (fallDistance >= FALL_SHORTENS) {
			return Math.max(0, left - FALL_TAKES_OFF);
		}
		return left;
	}
}
