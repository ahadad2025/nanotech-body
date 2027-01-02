package nanotechbody.client.look;

import nanotechbody.client.NanoSettings;
import nanotechbody.form.ClimbRules;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.form.NanoForm;
import nanotechbody.form.NanoState;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Climbing in first person: your eyes sit right up against the wall, so the view slides back off it a
 * little (straight out from the wall, whichever way you look), the way you'd stand on a ladder. It stays
 * first person: nothing of you is drawn, like climbing invisible vines. It slides back in when you let go.
 */
public final class ClimbView {
	private ClimbView() {
	}

	/** How far the view slides back from the wall (blocks); less if something's behind you. */
	public static final double DISTANCE = 0.35;
	/** Room kept between the view and anything behind it. */
	private static final double CLEARANCE = 0.12;

	private static float pull;
	private static long lastNanos;
	/** The way out from the last wall held (kept while the view slides back in). */
	private static int awayX;
	private static int awayY;
	private static int awayZ;
	private static double slideX;
	private static double slideY;
	private static double slideZ;

	/**
	 * Is this your own player as a bridge or body text (shapes you need to see, even in first person)? (Not a shield
	 * wall: you're in that one, seeing out through it, see WallView.)
	 */
	public static boolean showOwnShape(final @Nullable Entity entity) {
		if (!(entity instanceof LocalPlayer player) || !NanoSettings.enabled) {
			return false;
		}
		final NanoForm form = NanoAttachments.get(player).form();
		return form == NanoForm.BRIDGE || form == NanoForm.SAY;
	}

	/**
	 * How far to move the view this frame (world blocks, sideways only), moving a little toward where it
	 * should be. Called once a frame while the camera is placed; null for no change.
	 */
	public static @Nullable Vec3 offset(final @Nullable Entity entity, final boolean thirdPerson, final Vec3 eyes) {
		final long now = System.nanoTime();
		final float dt = lastNanos == 0L ? 0.0F : Math.min(0.1F, (now - lastNanos) / 1.0E9F);
		lastNanos = now;
		if (thirdPerson || !(entity instanceof LocalPlayer player)) {
			pull = 0.0F; // third person already shows the wall and you
			return null;
		}
		final NanoState nano = NanoAttachments.get(player);
		boolean want = NanoSettings.enabled && NanoSettings.climbView && nano.absorbed()
			&& nano.form() == NanoForm.CLIMB && nano.feature(NanoFeatures.CLIMB);
		if (want) {
			final ClimbRules.Wall wall = ClimbRules.roofed(player) ? null : ClimbRules.wall(player);
			if (wall != null) {
				awayX = -wall.dx();
				awayZ = -wall.dz();
				awayY = 0;
			} else if (ClimbRules.roofed(player)) {
				awayX = 0; // (1.34.0) under a ceiling: down off it
				awayZ = 0;
				awayY = -1;
			}
		}
		if (awayX == 0 && awayZ == 0 && awayY == 0) {
			want = false;
		}
		// (round a corner it slides over from the one way to the other)
		final float over = 1.0F - (float) Math.exp(-dt * 8.0F);
		slideX += (awayX - slideX) * over;
		slideY += (awayY - slideY) * over;
		slideZ += (awayZ - slideZ) * over;
		final float rate = want ? 7.0F : 9.0F;
		pull += ((want ? 1.0F : 0.0F) - pull) * (1.0F - (float) Math.exp(-dt * rate));
		if (!want && pull < 0.01F) {
			pull = 0.0F;
		}
		if (pull <= 0.0F) {
			return null;
		}
		// slide back, but never into a block behind you
		double distance = DISTANCE * pull;
		final Vec3 to = eyes.add(slideX * (distance + CLEARANCE), slideY * (distance + CLEARANCE), slideZ * (distance + CLEARANCE));
		final HitResult hit = player.level().clip(new ClipContext(eyes, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player));
		if (hit.getType() != HitResult.Type.MISS) {
			distance = Math.max(0.0, Math.min(distance, hit.getLocation().distanceTo(eyes) - CLEARANCE));
		}
		return new Vec3(slideX * distance, slideY * distance, slideZ * distance);
	}
}
