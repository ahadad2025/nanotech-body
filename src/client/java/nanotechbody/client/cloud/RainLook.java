package nanotechbody.client.cloud;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/**
 * Riptide in the rain (1.9.0): the bridge's wave and the shield wall are drawn as water (a rolling wave of rain, a
 * curtain of falling rain) instead of your cubes' own colors. Decided as the shape goes up.
 */
final class RainLook {
	private RainLook() {
	}

	/**
	 * The player this frame is of, if Riptide is on in their nanites and it's raining on them (for the shield wall, on
	 * its top: they stand inside it).
	 */
	static @Nullable Player rainy(final PlayerFrame frame, final boolean wall) {
		final Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.level == null || !(minecraft.level.getEntity(frame.entityId) instanceof Player player)) {
			return null;
		}
		return nanotechbody.form.RiptideRules.on(player)
			&& (wall ? nanotechbody.form.RiptideRules.inRainOverWall(player) : nanotechbody.form.RiptideRules.inRain(player)) ? player : null;
	}

	/**
	 * Water colors for every shown cube (6 sides each): deep blue to bright blue, a little different cube to cube, and
	 * the top ones (high = 1) foamy white-blue.
	 */
	static int[] colors(final int n, final boolean[] hidden, final float @Nullable [] high, final float[] phase) {
		final int[] colors = new int[n * 6];
		for (int i = 0; i < n; i++) {
			if (hidden[i]) {
				continue;
			}
			final float noise = (float) Math.abs(Math.sin(phase[i] * 12.9898 + i * 0.37));
			final float top = high != null ? high[i] : 0.0F;
			int r = (int) (38 + 30 * noise);
			int g = (int) (104 + 50 * noise);
			int b = (int) (210 + 40 * noise);
			if (top > 0.85F && noise > 0.45F) {
				// foam on the crest (or the top of the curtain)
				r = 190;
				g = 228;
				b = 250;
			}
			final int color = 0xFF000000 | Math.min(255, r) << 16 | Math.min(255, g) << 8 | Math.min(255, b);
			java.util.Arrays.fill(colors, i * 6, i * 6 + 6, color);
		}
		return colors;
	}

	static boolean[] all(final int n, final boolean[] hidden) {
		final boolean[] colored = new boolean[n];
		for (int i = 0; i < n; i++) {
			colored[i] = !hidden[i];
		}
		return colored;
	}
}
