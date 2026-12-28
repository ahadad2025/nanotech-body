package nanotechbody.client.look;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public final class GrabMark {
	private static final int CYAN = -8394497;
	private static final int DARK = -1073338832;
	private static final float WIDE = 2.5F;
	private static final float EDGE = 5.0F;
	private static final double NEAR = 4.5;

	private GrabMark() {
	}

	public static void draw(final LocalPlayer player, final Vec3 at, @Nullable final Direction face, @Nullable final Entity mob, final boolean pulls) {
		Vec3 eye = player.getEyePosition();
		double far = at.distanceTo(eye);
		if (!(far < 4.5)) {
			double size = Math.max(0.16, far * 0.026);
			Vec3 near = eye.subtract(at).scale(1.0 / far);
			Vec3 middle = at.add(near.scale(Math.min(far * 0.3, mob != null ? mob.getBbWidth() * 0.5 + 0.25 : 0.2)));
			if (face != null) {
				Vec3 out = new Vec3(face.getStepX(), face.getStepY(), face.getStepZ());
				middle = middle.add(out.scale(size * Math.sqrt(Math.max(0.0, 1.0 - near.dot(out) * near.dot(out)))));
			}

			double level = Math.hypot(near.x, near.z);
			Vec3 side = level < 0.001 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(-near.z / level, 0.0, near.x / level);
			Vec3 up = new Vec3(side.y * near.z - side.z * near.y, side.z * near.x - side.x * near.z, side.x * near.y - side.y * near.x);

			for (int layer = 0; layer < 2; layer++) {
				int color = layer == 0 ? -1073338832 : -8394497;
				float wide = layer == 0 ? 5.0F : 2.5F;
				Vec3 from = layer == 0 ? middle : middle.add(near.scale(0.01 + far * 5.0E-4));

				for (int k = 0; k < 4; k++) {
					if (pulls) {
						double x = k == 0 ? 1.0 : (k == 1 ? -1.0 : 0.0);
						double y = k == 2 ? 1.0 : (k == 3 ? -1.0 : 0.0);
						Vec3 tip = spot(from, side, up, x * 0.28 * size, y * 0.28 * size);
						Vec3 one = spot(from, side, up, (x * 0.78 + y * 0.42) * size, (y * 0.78 + x * 0.42) * size);
						Vec3 two = spot(from, side, up, (x * 0.78 - y * 0.42) * size, (y * 0.78 - x * 0.42) * size);
						Gizmos.line(tip, one, color, wide);
						Gizmos.line(tip, two, color, wide);
						Gizmos.line(one, two, color, wide);
					} else {
						double x = (k & 1) == 0 ? 0.8 : -0.8;
						double y = (k & 2) == 0 ? 0.8 : -0.8;
						Vec3 corner = spot(from, side, up, x * size, y * size);
						Gizmos.line(corner, spot(from, side, up, x * 0.4 * size, y * size), color, wide);
						Gizmos.line(corner, spot(from, side, up, x * size, y * 0.4 * size), color, wide);
					}
				}
			}
		}
	}

	private static Vec3 spot(final Vec3 middle, final Vec3 side, final Vec3 up, final double x, final double y) {
		return middle.add(side.scale(x)).add(up.scale(y));
	}
}
