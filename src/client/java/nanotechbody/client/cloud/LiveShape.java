package nanotechbody.client.cloud;

/**
 * A form whose shape is worked out fresh every frame because it moves with you (the climber's limbs,
 * the rolling ball), instead of a fixed set of spots.
 */
interface LiveShape {
	/**
	 * Every cube's target for this moment: position (relative to the feet, world axes), turn, and half size.
	 * {@code half} is a normal cube's half size.
	 */
	void place(PlayerFrame frame, float time, float half, float[] targetPos, float[] targetRot, float[] targetSize);

	/** Extra nanite light on this cube right now (0 for none): sparkles, flashes where something hit. */
	default float glow(final int i, final float time) {
		return 0.0F;
	}

	/**
	 * (1.20.0) Made of the suit: the faint light in this cube's seams (0 for none): the shield wall's panel lines, the bridge's
	 * edges, the ball's band. Only drawn while the form is made of the suit, in its lights' color.
	 */
	default float lines(final int i, final float time) {
		return 0.0F;
	}

	/** Colors for the cubes that take one (6 sides per cube: a picture, a banner), or null if they all keep their own. */
	default int @org.jspecify.annotations.Nullable [] colors() {
		return null;
	}

	/** Which cubes take the colors of {@link #colors()} (null: none). */
	default boolean @org.jspecify.annotations.Nullable [] colored() {
		return null;
	}
}
