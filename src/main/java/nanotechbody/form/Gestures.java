package nanotechbody.form;

/**
 * The gestures that start powers with the game's own keys (double-tap crouch, crouch while sprinting...). Each one
 * can be switched off on the powers screen, for players who set them off by accident; the power then still works
 * from its own key (Controls, under Nanotech Body; unbound until you set one). These are the player's own choices:
 * the client keeps them and tells the world the two it checks itself (the bridge and the wall climber).
 */
public final class Gestures {
	private Gestures() {
	}

	/** Double-tap crouch: copy or disguise as what you look at. */
	public static final int TAPS = 1;
	/** Crouch while sprinting: the ball. */
	public static final int BALL = 1 << 1;
	/** Crouch + jump: the scout swarm. */
	public static final int SWARM = 1 << 2;
	/** Jump twice in the air: thrusters. */
	public static final int THRUST = 1 << 3;
	/** Jump while falling: the glider. */
	public static final int GLIDE = 1 << 4;
	/** Crouch + punch: the kinetic blast. */
	public static final int BLAST = 1 << 5;
	/** Crouch at an edge and keep pushing forward: the bridge (checked by the world). */
	public static final int BRIDGE = 1 << 6;
	/** Jump at a wall while holding forward: the wall climber (checked by the world). */
	public static final int CLIMB = 1 << 7;
	/** Punch at a mob out of reach, with an empty hand: a swarm shot at it. */
	public static final int SWARM_SHOT = 1 << 8;

	public static final int ALL = TAPS | BALL | SWARM | THRUST | GLIDE | BLAST | BRIDGE | CLIMB | SWARM_SHOT;
	/**
	 * Not a gesture: Simple controls are on (1.9.0, for trackpads), sent with the gestures. The combos (double-tap crouch,
	 * crouch + jump, sprint + crouch) are off, taking things in needs no crouch, and superhero landings happen by themselves.
	 */
	public static final int SIMPLE = 1 << 20;
	/** Simple controls: a fall at least this far lands as a superhero landing with no crouch held (blocks). */
	public static final double SIMPLE_LANDING = 8.0;
	/** The combos Simple controls switch off (their powers go on the power wheel, and a quick tap of its key repeats one). */
	public static final int COMBOS = TAPS | BALL | SWARM;
	/**
	 * Switched on to begin with (1.16.0): all but the combos, whose powers have their own keys now (copying, the ball, the
	 * swarm: one press each). Each one can still be switched back on on the powers screen.
	 */
	public static final int DEFAULTS = ALL & ~COMBOS;
	/** All of them from before the swarm shot's (settings saved then get it switched on, like every gesture starts). */
	public static final int ALL_BEFORE_SWARM_SHOT = TAPS | BALL | SWARM | THRUST | GLIDE | BLAST | BRIDGE | CLIMB;

	/**
	 * Is the glider gesture switched on, for the player on this computer? Set by the client from its settings, and only
	 * read on the client's side (a world never reads it: it goes by what the client sends).
	 */
	public static volatile boolean clientGlide = true;
}
