package nanotechbody.client.look;

import nanotechbody.client.cloud.CloudRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

/**
 * Clinging to a wall, as seen this frame. The climber itself is drawn by the cube cloud: the body's
 * cubes become a mass of goo on the wall, with the arms and legs as limbs that grip it (see ClimbShape).
 */
public final class ClimbLook {
	private ClimbLook() {
	}

	/**
	 * Which way the wall is ({@code dx}, {@code dz}), where its face is, how far along the climb the body is,
	 * and the way the body faces (degrees). (1.34.0) Or {@code roof}: it's a ceiling, and {@code surface} how high its underside is.
	 */
	public record Pose(int dx, int dz, double surface, float phase, float yaw, boolean roof) {
		public static final Pose NONE = new Pose(0, 0, 0.0, 0.0F, 0.0F, false);

		public boolean active() {
			return this.dx != 0 || this.dz != 0 || this.roof;
		}
	}

	public static Pose of(final AvatarRenderState state) {
		final Pose pose = ((FabricRenderState) state).getData(CloudRegistry.CLIMB);
		return pose != null ? pose : Pose.NONE;
	}
}
