package nanotechbody.client.look;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/**
 * What the grapple arm would take hold of: four small corners (you'd swing on it) or four points (it would pull you there).
 * (1.34.0) Drawn anew for every picture, and it glides over to the next hold instead of jumping there.
 */
public final class GrabMark {
	private GrabMark() {
	}

	private static final int CYAN = 0xFF7FE8FF;
	private static final int DARK = 0xFF06222B;
	/** How thick its lines are, and the dark edge round them, for every block it's away from you; and how big it is, and at least. */
	private static final double LINE = 0.0034;
	private static final double EDGE = 0.0064;
	private static final double SIZE = 0.026;
	private static final double LEAST = 0.16;
	/** No nearer than this (blocks): you'd see it in front of your nose. */
	private static final double NEAR = 4.5;
	/** A hold further up (or off to the side) than you can see: it waits at the edge of your view, this far out (1: right at the edge), this near (blocks). */
	private static final double BORDER = 0.84;
	private static final double WAITS = 2.5;
	/** How quickly it follows (a share of the rest, e to the minus this, a second), and further than this it starts afresh (blocks). */
	private static final double FOLLOWS = 16.0;
	private static final double JUMPS = 14.0;
	/** How long it takes to come and go (seconds). */
	private static final double COMES = 0.12;

	/** Where it should be, since when, and how it's moving along (blocks a second). */
	private static @Nullable Vec3 spot;
	private static @Nullable Direction face;
	private static @Nullable Entity mob;
	private static boolean pulls;
	private static long since;
	private static Vec3 moves = Vec3.ZERO;
	/** Where it's drawn, which way out of the block, how much of it there is, and when it was last drawn. */
	private static @Nullable Vec3 at;
	private static Vec3 out = Vec3.ZERO;
	private static double there;
	private static long drawn;

	/** This tick's hold (null: none): a spot on a block's face, or a mob. */
	public static void show(final @Nullable Vec3 now, final @Nullable Direction side, final @Nullable Entity who, final boolean pull) {
		if (now == null) {
			spot = null;
			return;
		}
		if (spot != null && spot.equals(now) && who == mob && pull == pulls) {
			if ((System.nanoTime() - since) / 1.0E9 > 0.16) {
				moves = Vec3.ZERO; // (the same spot for a while: it stays)
			}
			return;
		}
		final long time = System.nanoTime();
		final double passed = (time - since) / 1.0E9;
		// it moves along with you, over a wall you're going by: on with it between two looks
		moves = spot != null && who == null && mob == null && passed < 0.25 && passed > 0.02 && spot.distanceTo(now) < 5.0
			? now.subtract(spot).scale(1.0 / Math.max(0.05, passed)) : Vec3.ZERO;
		if (moves.length() > 60.0) {
			moves = Vec3.ZERO;
		}
		spot = now;
		face = side;
		mob = who;
		pulls = pull;
		since = time;
	}

	/** For every picture: where it is now, and there it's drawn. */
	public static void draw(final LevelSubmitContext context) {
		final Minecraft minecraft = Minecraft.getInstance();
		final LocalPlayer player = minecraft.player;
		final long time = System.nanoTime();
		final double passed = Math.clamp((time - drawn) / 1.0E9, 0.0, 0.1);
		drawn = time;
		there = Math.clamp(there + (spot != null ? passed : -passed) / COMES, 0.0, 1.0);
		if (player == null || there <= 0.0 && spot == null) {
			at = null;
			return;
		}
		final float partialTicks = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		if (spot != null) {
			final Vec3 want = mob != null ? mob.getPosition(partialTicks).add(0.0, mob.getBbHeight() * 0.5, 0.0)
				: spot.add(moves.scale(Math.min(0.12, (time - since) / 1.0E9)));
			final Vec3 side = face == null ? Vec3.ZERO : new Vec3(face.getStepX(), face.getStepY(), face.getStepZ());
			if (at == null || at.distanceTo(want) > JUMPS) {
				at = want;
				out = side;
			} else {
				final double share = 1.0 - Math.exp(-FOLLOWS * passed);
				final Vec3 on = at.add(moves.scale(passed));
				at = on.add(want.subtract(on).scale(share));
				out = out.add(side.subtract(out).scale(share));
			}
		}
		if (at != null) {
			final Camera camera = minecraft.gameRenderer.mainCamera();
			final Vec3 eye = camera.position();
			final double share = there * there * (3.0 - 2.0 * there);
			final Vec3 border = border(minecraft, camera, at.subtract(eye));
			if (border != null) {
				draw(context, eye, eye.add(border), Vec3.ZERO, null, pulls, share, true);
			} else if (at.distanceTo(eye) >= NEAR) {
				draw(context, eye, at, out, mob, pulls, share, false);
			}
		}
	}

	/** Out of your view? Then where it waits at the edge of it (from your eye), on that side. Null: you can see it. */
	private static @Nullable Vec3 border(final Minecraft minecraft, final Camera camera, final Vec3 to) {
		final Vector3fc ahead = camera.forwardVector();
		final Vector3fc up = camera.upVector();
		final Vector3fc leftward = camera.leftVector();
		final double deep = to.x * ahead.x() + to.y * ahead.y() + to.z * ahead.z();
		double x = -(to.x * leftward.x() + to.y * leftward.y() + to.z * leftward.z());
		double y = to.x * up.x() + to.y * up.y() + to.z * up.z();
		final double high = Math.tan(Math.toRadians(minecraft.options.fov().get() * 0.5)) * BORDER;
		final double wide = high * minecraft.getWindow().getWidth() / Math.max(1, minecraft.getWindow().getHeight());
		final double by = deep > 0.01 ? 1.0 / deep : 1000.0 / Math.max(0.001, Math.hypot(x, y)); // (behind you: all the way out on that side)
		x *= by;
		y *= by;
		final double over = Math.max(Math.abs(x) / wide, Math.abs(y) / high);
		if (over <= 1.0) {
			return null;
		}
		x /= over;
		y /= over;
		return new Vec3(ahead.x() - leftward.x() * x + up.x() * y, ahead.y() - leftward.y() * x + up.y() * y, ahead.z() - leftward.z() * x + up.z() * y).normalize().scale(WAITS);
	}

	private static void draw(final LevelSubmitContext context, final Vec3 eye, final Vec3 spot, final Vec3 out, final @Nullable Entity mob, final boolean pulls, final double share,
		final boolean waits) {
		final double far = spot.distanceTo(eye);
		final double size = (waits ? far * SIZE : Math.max(LEAST, far * SIZE)) * (0.55 + 0.45 * share);
		final Vec3 near = eye.subtract(spot).scale(1.0 / far);
		// (a little off the face it's on, and in front of a mob)
		final Vec3 middle = spot.add(near.scale(Math.min(far * 0.3, mob != null ? mob.getBbWidth() * 0.5 + 0.25 : 0.2)))
			.add(out.scale(size * Math.sqrt(Math.max(0.0, 1.0 - near.dot(out) * near.dot(out))))).subtract(eye);
		final double level = Math.hypot(near.x, near.z);
		final Vec3 side = level < 0.001 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(-near.z / level, 0.0, near.x / level);
		final Vec3 up = new Vec3(side.y * near.z - side.z * near.y, side.z * near.x - side.x * near.z, side.x * near.y - side.y * near.x);
		final PoseStack poseStack = context.poseStack();
		context.submitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.entityCutout(nanotechbody.client.cloud.CloudDraw.WHITE), (pose, buffer) -> {
			final Matrix4f m = pose.pose();
			for (int layer = 0; layer < 2; layer++) {
				final int color = layer == 0 ? DARK : CYAN;
				final double wide = (layer == 0 ? EDGE : LINE) * far * share;
				final Vec3 from = layer == 0 ? middle : middle.add(near.scale(0.01 + far * 5.0E-4));
				for (int k = 0; k < 4; k++) {
					if (pulls) {
						final double x = k == 0 ? 1.0 : k == 1 ? -1.0 : 0.0;
						final double y = k == 2 ? 1.0 : k == 3 ? -1.0 : 0.0;
						final double[] tip = {x * 0.28 * size, y * 0.28 * size};
						final double[] one = {(x * 0.78 + y * 0.42) * size, (y * 0.78 + x * 0.42) * size};
						final double[] two = {(x * 0.78 - y * 0.42) * size, (y * 0.78 - x * 0.42) * size};
						line(buffer, m, from, side, up, near, tip, one, wide, color);
						line(buffer, m, from, side, up, near, tip, two, wide, color);
						line(buffer, m, from, side, up, near, one, two, wide, color);
					} else {
						final double x = (k & 1) == 0 ? 0.8 : -0.8;
						final double y = (k & 2) == 0 ? 0.8 : -0.8;
						line(buffer, m, from, side, up, near, new double[] {x * size, y * size}, new double[] {x * 0.4 * size, y * size}, wide, color);
						line(buffer, m, from, side, up, near, new double[] {x * size, y * size}, new double[] {x * size, y * 0.4 * size}, wide, color);
					}
				}
			}
		});
	}

	/** A line from one place on the mark to another, this wide, facing you (seen from both sides). */
	private static void line(final VertexConsumer buffer, final Matrix4f m, final Vec3 middle, final Vec3 side, final Vec3 up, final Vec3 near,
		final double[] from, final double[] to, final double wide, final int color) {
		double x = to[0] - from[0];
		double y = to[1] - from[1];
		final double length = Math.max(1.0E-6, Math.hypot(x, y));
		x *= wide * 0.5 / length;
		y *= wide * 0.5 / length;
		final double[][] corners = {{from[0] - x - y, from[1] - y + x}, {from[0] - x + y, from[1] - y - x}, {to[0] + x + y, to[1] + y - x}, {to[0] + x - y, to[1] + y + x}};
		for (int k = 0; k < 8; k++) {
			final double[] c = corners[k < 4 ? k : 7 - k];
			final Vec3 v = middle.add(side.scale(c[0])).add(up.scale(c[1]));
			final Vector3f p = m.transformPosition((float) v.x, (float) v.y, (float) v.z, new Vector3f());
			buffer.addVertex(p.x, p.y, p.z, color, 0.5F, 0.5F, OverlayTexture.NO_OVERLAY, 15728880, (float) near.x, (float) near.y, (float) near.z);
		}
	}
}
