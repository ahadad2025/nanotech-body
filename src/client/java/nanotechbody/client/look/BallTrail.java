package nanotechbody.client.look;

import java.util.HashMap;
import java.util.Map;
import java.util.SplittableRandom;
import nanotechbody.client.NanoSettings;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * A fast ball leaves a trail (1.15.0, design 40): a stream of its own cubes peels off behind it and fades in half a
 * second, the faster it goes the thicker, for everyone who can see it. (Thrusters on their boosters already spray their
 * cubes out of the jets: see ThrustJets.) "Ball trail" on the look settings, or /nano trail off, switches it off.
 */
public final class BallTrail {
	private BallTrail() {
	}

	/** Slower than this (blocks a tick), no trail; at this and up it thickens. */
	private static final double SLOWEST = 0.28;
	private static final double FASTEST = 0.8;

	private static final Map<Integer, Vec3> LAST = new HashMap<>();
	private static final SplittableRandom RANDOM = new SplittableRandom(4040L);
	private static final int[] DARK = {0xFF20252B, 0xFF2B3138, 0xFF363D46, 0xFF1A1E23};
	private static final int[] LIT = {0xFF8FEAFF, 0xFF5FD6F2, 0xFFC8F6FF};

	public static void tick(final Minecraft minecraft) {
		if (minecraft.level == null || minecraft.isPaused()) {
			return;
		}
		if (!NanoSettings.trail) {
			LAST.clear();
			return;
		}
		final Map<Integer, Vec3> seen = new HashMap<>();
		for (Player player : minecraft.level.players()) {
			final Vec3 now = player.position();
			final Vec3 before = LAST.get(player.getId());
			seen.put(player.getId(), now);
			if (before == null || player.isInvisible() || NanoAttachments.get(player).form() != NanoForm.BALL) {
				continue;
			}
			final Vec3 moved = now.subtract(before);
			final double speed = moved.horizontalDistance();
			if (speed < SLOWEST || speed > 4.0) {
				continue; // (too slow, or a teleport)
			}
			// 2 to 4 cubes a tick: about twenty in the air at once, more going flat out
			final int cubes = 2 + (int) Math.min(2.0, (speed - SLOWEST) / (FASTEST - SLOWEST) * 2.0 + RANDOM.nextDouble() * 0.6);
			final Vec3 way = moved.normalize();
			for (int i = 0; i < cubes; i++) {
				final double x = now.x - way.x * 0.35 + (RANDOM.nextDouble() - 0.5) * 0.4;
				final double y = now.y + 0.1 + RANDOM.nextDouble() * 0.45;
				final double z = now.z - way.z * 0.35 + (RANDOM.nextDouble() - 0.5) * 0.4;
				final boolean lit = RANDOM.nextInt(4) == 0;
				// behind it: they keep a little of the ball's way, the air stops them, they settle and fade
				Dust.nanite(x, y, z, (float) (way.x * speed * 6.0 + (RANDOM.nextDouble() - 0.5) * 0.6), 0.3F + (float) RANDOM.nextDouble() * 0.5F,
					(float) (way.z * speed * 6.0 + (RANDOM.nextDouble() - 0.5) * 0.6), 0.45F + (float) RANDOM.nextDouble() * 0.1F,
					lit ? LIT[RANDOM.nextInt(LIT.length)] : DARK[RANDOM.nextInt(DARK.length)], 0.5F / 16.0F * (0.85F + 0.35F * (float) RANDOM.nextDouble()),
					3.0F, 4.0F, now.y + 0.03, -1, 0.0F, lit);
			}
		}
		LAST.clear();
		LAST.putAll(seen);
	}
}
