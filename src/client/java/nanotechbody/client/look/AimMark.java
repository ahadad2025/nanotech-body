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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * The swarm shot's aiming mark (1.9.0): with an empty hand, what a punch would send a swarm shot at (under or right by the
 * crosshair, nothing but bars in the way) gets a thin cyan frame, so you know the shot will land. Only you see it; "Aiming
 * marks" on the Look page switches it off. (1.33.0: as far as the shot goes now, 192 blocks; before, a mob past 32 blocks
 * got a grey one.)
 */
public final class AimMark {
	private AimMark() {
	}

	private static final int CYAN = 0xFF7FE8FF;

	/** What was marked last tick (-1: nothing). For the checks. */
	private static int marked = -1;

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
		final BlockHitResult wall = SwarmShotRules.inTheWay(minecraft.level, eye, eye.add(look.scale(SwarmShotRules.RANGE)), CollisionContext.of(player));
		final Entity target = SwarmShotRules.aim(player, eye, look, wall != null ? wall.getLocation() : null, true);
		if (target != null) {
			mark(target);
		}
	}

	private static void mark(final Entity entity) {
		marked = entity.getId();
		Gizmos.cuboid(entity.getBoundingBox().inflate(0.12), GizmoStyle.stroke(CYAN, 1.5F));
	}

	/** What's marked right now, for the checks: "none" or "near". */
	public static String describe() {
		return marked < 0 ? "none" : "near";
	}
}
