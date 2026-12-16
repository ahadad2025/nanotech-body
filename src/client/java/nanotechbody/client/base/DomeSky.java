package nanotechbody.client.base;

import nanotechbody.base.Dome;
import net.minecraft.client.Minecraft;

/**
 * The sky inside a dome, as its owner set it: the real one, always day (noon), or a sunset. Only how it looks on this
 * game: the time the world keeps doesn't change. Walking in or out, the sky slides to the new time over a couple of
 * seconds instead of jumping.
 */
public final class DomeSky {
	private DomeSky() {
	}

	/** Ticks added to every time-of-day the game draws with (see mixin.DomeSkyMixin). */
	static volatile long shift;
	private static double shown;

	public static long shift() {
		return shift;
	}

	public static void tick(final Minecraft minecraft) {
		if (minecraft.level == null) {
			shift = 0L;
			shown = 0.0;
			return;
		}
		final Dome dome = ClientDomes.guardAt(minecraft.gameRenderer.mainCamera().position());
		double want = 0.0;
		if (dome != null && dome.sky != 0) {
			// (the world's own time: the clock the game keeps never has the shift in it; 1.16.0 took the shift off it
			// again, so the sky chased itself and never settled: the moon bobbing, the sky flashing)
			final long now = Math.floorMod(minecraft.level.getDefaultClockTime(), 24000L);
			final long target = dome.sky == 1 ? 6000L : 12600L;
			double delta = target - now;
			if (delta > 12000.0) {
				delta -= 24000.0;
			} else if (delta < -12000.0) {
				delta += 24000.0;
			}
			want = delta;
		}
		// ease towards it (about 2 seconds for a big change)
		final double step = Math.max(150.0, Math.abs(want - shown) * 0.12);
		if (Math.abs(want - shown) <= step) {
			shown = want;
		} else {
			shown += Math.signum(want - shown) * step;
		}
		shift = Math.round(shown);
	}
}
