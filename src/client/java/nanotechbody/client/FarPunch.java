package nanotechbody.client;

import nanotechbody.client.seed.SeedClient;
import nanotechbody.form.BlastReach;
import nanotechbody.form.Gestures;
import nanotechbody.form.KineticRules;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoState;
import nanotechbody.form.SwarmShotRules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * (1.33.3) A punch while you crouch: the kinetic blast if there's something close enough for it, else a swarm shot at the enemy
 * farther off in your aim, the same as standing up. (Before, sneaking up on somebody with a bow you punched for nothing.)
 */
final class FarPunch {
	private FarPunch() {
	}

	static boolean shoots(final Minecraft minecraft, final LocalPlayer player, final NanoState state) {
		if (!player.getMainHandItem().isEmpty() || !NanoSettings.gesture(Gestures.SWARM_SHOT) || !NanoInput.swarmShotFree(player, state)
			|| minecraft.hitResult != null && minecraft.hitResult.getType() != HitResult.Type.MISS || SeedClient.carrying(minecraft) != null) {
			return false;
		}
		if (NanoSettings.gesture(Gestures.BLAST) && KineticRules.releasesFrom(state.form()) && state.feature(4194304L)
			&& NanoAttachments.charge(player) >= 2 && BlastReach.finds(player)) {
			return false;
		}
		final Vec3 eye = player.getEyePosition();
		final Vec3 look = player.getViewVector(1.0F);
		final HitResult wall = SwarmShotRules.inTheWay(player.level(), eye, eye.add(look.scale(SwarmShotRules.RANGE)), net.minecraft.world.phys.shapes.CollisionContext.of(player));
		return SwarmShotRules.aim(player, eye, look, wall != null ? wall.getLocation() : null, true) != null;
	}
}
