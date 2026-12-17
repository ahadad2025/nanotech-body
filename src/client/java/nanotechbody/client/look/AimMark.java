package nanotechbody.client.look;

import nanotechbody.client.NanoInput;
import nanotechbody.client.NanoSettings;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoState;
import nanotechbody.form.SwarmShotRules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The swarm shot's aiming mark (1.9.0): with an empty hand, a mob a punch would send a swarm shot at (within 32 blocks,
 * under or right by the crosshair, nothing in the way) gets a thin cyan frame, so you know the shot will land. A mob under
 * the crosshair past 32 blocks gets a grey one, with how far it is. Only you see it; "Swarm shot aiming mark" on the
 * powers screen switches it off.
 */
public final class AimMark {
	private AimMark() {
	}

	private static final int CYAN = 0xFF7FE8FF;
	private static final int GREY = 0xFFA0A0A0;
	/** How far past the shot's reach a mob still gets the grey mark (blocks). */
	private static final double FAR = 64.0;

	/** The mob marked last tick (-1: none), and whether it was out of reach. For the checks. */
	private static int marked = -1;
	private static boolean markedFar;

	public static void tick(final Minecraft minecraft) {
		marked = -1;
		final LocalPlayer player = minecraft.player;
		if (player == null || minecraft.level == null || !NanoSettings.aimMark || minecraft.gui.screen() != null || !player.getMainHandItem().isEmpty()
			|| NanoInput.handsBusy(minecraft) || !NanoInput.worldHasMod()) {
			return;
		}
		final NanoState state = NanoAttachments.get(player);
		if (!state.absorbed() || !NanoInput.swarmShotFree(player, state)
			|| minecraft.hitResult != null && minecraft.hitResult.getType() != HitResult.Type.MISS) {
			return; // (something in reach: a punch is just a punch)
		}
		final Vec3 eye = player.getEyePosition();
		final Vec3 look = player.getViewVector(1.0F);
		final BlockHitResult wall = minecraft.level.clip(new ClipContext(eye, eye.add(look.scale(FAR)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		final Vec3 blocked = wall.getType() == HitResult.Type.BLOCK ? wall.getLocation() : null;
		final Entity near = SwarmShotRules.aim(player, eye, look, blocked != null && blocked.distanceTo(eye) < SwarmShotRules.RANGE ? blocked : null, true);
		if (near != null) {
			mark(near, false, 0.0);
			return;
		}
		final Entity far = VisorZoom.held() ? null : farUnder(player, eye, look, blocked != null ? blocked : eye.add(look.scale(FAR)));
		if (far != null) {
			// (not while the visor's zoomed in: its rangefinder tells how far)
			mark(far, true, far.getBoundingBox().getCenter().distanceTo(eye));
		}
	}

	/** A mob under the crosshair past the shot's reach (but no farther than FAR, and not behind a wall), or null. */
	private static @Nullable Entity farUnder(final LocalPlayer player, final Vec3 eye, final Vec3 look, final Vec3 end) {
		Entity best = null;
		double bestDistance = Double.MAX_VALUE;
		for (Entity entity : player.level().getEntities(player, new AABB(eye, end).inflate(1.0), e -> SwarmShotRules.stings(e, player))) {
			final java.util.Optional<Vec3> hit = entity.getBoundingBox().inflate(SwarmShotRules.AIM_SLACK).clip(eye, end);
			if (hit.isPresent()) {
				final double distance = hit.get().distanceTo(eye);
				if (distance > SwarmShotRules.RANGE && distance < bestDistance) {
					best = entity;
					bestDistance = distance;
				}
			}
		}
		return best;
	}

	private static void mark(final Entity entity, final boolean far, final double distance) {
		marked = entity.getId();
		markedFar = far;
		final AABB box = entity.getBoundingBox().inflate(0.12);
		Gizmos.cuboid(box, GizmoStyle.stroke(far ? GREY : CYAN, 1.5F));
		if (far) {
			Gizmos.billboardTextOverMob(entity, 0, nanotechbody.Txt.s("aim.far", "%s m", (int) Math.round(distance)), GREY, 0.6F);
		}
	}

	/** What's marked right now, for the checks: "none", "near" or "far". */
	public static String describe() {
		return marked < 0 ? "none" : markedFar ? "far" : "near";
	}
}
