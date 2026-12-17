package nanotechbody.client.beacon;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/**
 * (1.19.5) Where Nanite Beacon beams meet a dome's roof this moment (told by their renderer every frame), so the dome
 * can light up from there: a bright spot, veins of light running out over the roof, and a ring of light spreading
 * across it with each signal (see DomeLook).
 */
public final class DomeBeams {
	private DomeBeams() {
	}

	/** A beam meeting a roof: where, its color (rgb), how long a signal takes to climb to it (seconds), when last told (System.nanoTime). */
	public record Hit(Vec3 at, int color, double delay, long nanos) {
	}

	private static final List<Hit> HITS = new ArrayList<>();
	/** How long a hit counts after its beacon last said so (its renderer draws every frame while it's seen). */
	private static final long KEEP = 400_000_000L;

	static void report(final Vec3 at, final int color, final double delay) {
		final long now = System.nanoTime();
		synchronized (HITS) {
			for (int i = 0; i < HITS.size(); i++) {
				if (HITS.get(i).at.distanceToSqr(at) < 0.25) {
					HITS.set(i, new Hit(at, color & 0xFFFFFF, delay, now));
					return;
				}
			}
			HITS.add(new Hit(at, color & 0xFFFFFF, delay, now));
		}
	}

	/** The beams meeting roofs now. */
	public static List<Hit> now() {
		final long now = System.nanoTime();
		synchronized (HITS) {
			HITS.removeIf(hit -> now - hit.nanos > KEEP);
			return HITS.isEmpty() ? List.of() : new ArrayList<>(HITS);
		}
	}

	public static void clear() {
		synchronized (HITS) {
			HITS.clear();
		}
	}
}
