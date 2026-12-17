package nanotechbody.client;

import nanotechbody.client.seed.SeedClient;
import nanotechbody.client.water.WaterClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ScrollWheelHandler;

/**
 * The mouse wheel the game's own way, for the mod's wheel controls (1.9.0): its Scroll Sensitivity and Discrete
 * Scrolling settings, and a trackpad's many small nudges added up into whole steps, one for each notch's worth, the way
 * the hotbar does it. (Before, every nudge was a step: one swipe on a trackpad sent what you held to its farthest.)
 */
public final class NanoScroll {
	private NanoScroll() {
	}

	/** What's been scrolled in the world so far that hasn't made a whole step yet. */
	private static final ScrollWheelHandler WORLD = new ScrollWheelHandler();

	/** One scroll event in the world, as the game counts it: whole steps (positive: scrolled up), the rest kept for next time. */
	public static int worldSteps(final Minecraft minecraft, final double xoffset, final double yoffset) {
		final boolean discrete = minecraft.options.discreteMouseScroll().get();
		final double sensitivity = minecraft.options.mouseWheelSensitivity().get();
		final double dx = (discrete ? Math.signum(xoffset) : xoffset) * sensitivity;
		final double dy = (discrete ? Math.signum(yoffset) : yoffset) * sensitivity;
		final org.joml.Vector2i steps = WORLD.onMouseScroll(dx, dy);
		return steps.y != 0 ? steps.y : -steps.x;
	}

	/**
	 * A scroll in the world while you hold gathered water or carry Seed Nanites' blocks (or look at your own seeded water):
	 * theirs, a step for each notch's worth. False if it's not theirs (then it scrolls the hotbar, as usual).
	 */
	public static boolean onWorldScroll(final Minecraft minecraft, final double xoffset, final double yoffset) {
		if (nanotechbody.client.look.VisorZoom.held()) {
			// (1.21.0) the visor's zoom held: the wheel picks how far it closes in
			nanotechbody.client.look.VisorZoom.scroll(minecraft, worldSteps(minecraft, xoffset, yoffset));
			return true;
		}
		final boolean water = WaterClient.holding(minecraft) != null;
		if (!water && !SeedClient.scrollable(minecraft)) {
			return false;
		}
		final int steps = worldSteps(minecraft, xoffset, yoffset);
		for (int i = 0; i < Math.abs(steps); i++) {
			final double one = Math.signum(steps);
			if (water) {
				WaterClient.scroll(minecraft, one);
			} else {
				SeedClient.scroll(minecraft, one);
			}
		}
		return true;
	}
}
