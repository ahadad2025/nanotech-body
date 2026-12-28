package nanotechbody.client.look;

import nanotechbody.NanoMath;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import nanotechbody.client.NanoSettings;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * A decoy's cubes flying back to its player, drawn out in the world (so they show from anywhere, in first person too,
 * where your own body isn't drawn): they leave where it fell to pieces, a few at a time, and stream home in a loose,
 * curling ribbon, streaking as they come, the farther the longer. Torn apart, they burst out first. They land as the
 * body fills back in (see CubeCloud).
 */
public final class DecoyStream {
	private DecoyStream() {
	}

	/** How many cubes stream back (enough to read as half a body of them, without drawing a thousand). */
	private static final int CUBES = 260;
	/** Half the size of one (blocks: a skin pixel's cube, a touch bigger to read from afar). */
	private static final float HALF = 0.04F;

	/** How long the cubes take to get back from this far away (seconds), the main stream (a few come a moment later). */
	public static float flight(final double distance) {
		return 0.35F + (float) Math.min(1.1, distance / 26.0);
	}

	private static final class Flight {
		final int ownerId;
		final double fromX;
		final double fromY;
		final double fromZ;
		final boolean torn;
		final float startSeconds;
		/** Per cube: where it starts (off the middle), where it lands on the body (off the feet), the burst, delay, time, curl. */
		final float[] start = new float[CUBES * 3];
		final float[] land = new float[CUBES * 3];
		final float[] burst = new float[CUBES * 3];
		final float[] delay = new float[CUBES];
		final float[] time = new float[CUBES];
		final float[] curl = new float[CUBES];
		int cubes = 260;
		double lastX;
		double lastY;
		double lastZ;

		Flight(final int ownerId, final double fromX, final double fromY, final double fromZ, final boolean torn, final float startSeconds,
			final double distance, final Random random) {
			this.ownerId = ownerId;
			this.fromX = fromX;
			this.fromY = fromY;
			this.fromZ = fromZ;
			this.torn = torn;
			this.startSeconds = startSeconds;
			final float main = flight(distance);
			for (int i = 0; i < CUBES; i++) {
				this.start[i * 3] = (random.nextFloat() - 0.5F) * 0.6F;
				this.start[i * 3 + 1] = (random.nextFloat() - 0.6F) * 1.8F;
				this.start[i * 3 + 2] = (random.nextFloat() - 0.5F) * 0.6F;
				this.land[i * 3] = (random.nextFloat() - 0.5F) * 0.5F;
				this.land[i * 3 + 1] = 0.1F + random.nextFloat() * 1.7F;
				this.land[i * 3 + 2] = (random.nextFloat() - 0.5F) * 0.5F;
				final float out = torn ? 0.8F + random.nextFloat() * 1.6F : 0.15F + random.nextFloat() * 0.35F;
				final double angle = random.nextDouble() * Math.PI * 2.0;
				this.burst[i * 3] = (float) Math.cos(angle) * out;
				this.burst[i * 3 + 1] = (random.nextFloat() - 0.3F) * out;
				this.burst[i * 3 + 2] = (float) Math.sin(angle) * out;
				this.delay[i] = random.nextFloat() * 0.18F;
				this.time[i] = main * (0.85F + random.nextFloat() * 0.3F);
				this.curl[i] = (random.nextFloat() - 0.5F) * 2.0F;
			}
		}
	}

	private static final List<Flight> FLIGHTS = new ArrayList<>();
	private static final Random RANDOM = new Random();

	/** A decoy came back: its cubes set off from where it was (world position, about its middle). */
	public static void start(final int ownerId, final float x, final float y, final float z, final boolean torn) {
		start(ownerId, x, y, z, torn, 260);
	}

	public static void start(final int ownerId, final float x, final float y, final float z, final boolean torn, final int cubes) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.level != null) {
			Entity owner = minecraft.level.getEntity(ownerId);
			double distance = owner != null ? Math.sqrt(owner.distanceToSqr(x, y, z)) : 10.0;
			DecoyStream.Flight flight = new DecoyStream.Flight(ownerId, x, y, z, torn, secondsNow(), distance, RANDOM);
			flight.cubes = Math.min(260, cubes);
			if (owner != null) {
				flight.lastX = owner.getX();
				flight.lastY = owner.getY();
				flight.lastZ = owner.getZ();
			} else {
				flight.lastX = x;
				flight.lastY = y - 1.0;
				flight.lastZ = z;
			}

			synchronized (FLIGHTS) {
				FLIGHTS.add(flight);
			}
		}
	}

	private static float secondsNow() {
		final Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.level == null) {
			return 0.0F;
		}
		final float partial = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(true);
		return (float) (((minecraft.level.getGameTime() % 2000000L) + partial) / 20.0);
	}

	private static float smooth(final float x) {
		final float t = NanoMath.clamp(x, 0.0F, 1.0F);
		return t * t * (3.0F - 2.0F * t);
	}

	/** Draws every stream in flight (the world's own pass, so it shows wherever the camera is). */
	public static void draw(final LevelSubmitContext context) {
		List<DecoyStream.Flight> flights;
		synchronized (FLIGHTS) {
			if (FLIGHTS.isEmpty()) {
				return;
			}

			flights = new ArrayList<>(FLIGHTS);
		}

		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.level != null && NanoSettings.glow) {
			float now = secondsNow();
			float partial = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
			Vec3 eye = minecraft.gameRenderer.mainCamera().position();
			List<DecoyStream.Flight> done = new ArrayList<>();
			List<float[]> cubes = new ArrayList<>();

			for (DecoyStream.Flight flight : flights) {
				float t = now - flight.startSeconds;
				Entity owner = minecraft.level.getEntity(flight.ownerId);
				float size = owner instanceof LivingEntity living ? living.getScale() : 1.0F;
				if (owner != null) {
					Vec3 at = owner.getPosition(partial);
					flight.lastX = at.x;
					flight.lastY = at.y;
					flight.lastZ = at.z;
				}

				boolean ownView = minecraft.options.getCameraType().isFirstPerson()
					&& minecraft.getCameraEntity() != null
					&& minecraft.getCameraEntity().getId() == flight.ownerId;
				double toX = flight.lastX - flight.fromX;
				double toZ = flight.lastZ - flight.fromZ;
				double across = Math.sqrt(toX * toX + toZ * toZ) + 0.001;
				float sideX = (float)(-toZ / across);
				float sideZ = (float)(toX / across);
				boolean any = false;

				for (int i = 0; i < flight.cubes; i++) {
					float u = (t - flight.delay[i]) / flight.time[i];
					if (!(u >= 1.0F)) {
						any = true;
						float k = Math.max(0.0F, u);
						float home = smooth(k * 1.15F - 0.1F);
						float out = Mth.sin(NanoMath.clamp(k * 1.6F, 0.0F, 1.0F) * (float) Math.PI) * (flight.torn ? 1.0F : 0.6F);
						float curl = Mth.sin(k * (float) Math.PI) * flight.curl[i] * (float)Math.min(2.5, across * 0.12);
						double sx = flight.fromX + flight.start[i * 3];
						double sy = flight.fromY + flight.start[i * 3 + 1];
						double sz = flight.fromZ + flight.start[i * 3 + 2];
						double ex = flight.lastX + flight.land[i * 3] * size;
						double ey = flight.lastY + flight.land[i * 3 + 1] * size * (ownView ? 0.65F : 1.0F);
						double ez = flight.lastZ + flight.land[i * 3 + 2] * size;
						double x = sx + (ex - sx) * home + flight.burst[i * 3] * out + sideX * curl;
						double y = sy + (ey - sy) * home + flight.burst[i * 3 + 1] * out + Mth.sin(k * (float) Math.PI) * 0.6;
						double z = sz + (ez - sz) * home + flight.burst[i * 3 + 2] * out + sideZ * curl;
						double cx = x - eye.x;
						double cy = y - eye.y;
						double cz = z - eye.z;
						float near = NanoMath.clamp((float)(Math.sqrt(cx * cx + cy * cy + cz * cz) - 0.5) / 1.6F, 0.0F, 1.0F);
						float light = (u < 0.0F ? 0.5F : 1.0F) * (1.0F - smooth((k - 0.8F) / 0.2F)) * near;
						if (!(light < 0.02F)) {
							cubes.add(
								new float[]{
									(float)(x - eye.x),
									(float)(y - eye.y),
									(float)(z - eye.z),
									light,
									(float)((ex - sx) / Math.max(0.2F, flight.time[i])),
									(float)((ey - sy) / Math.max(0.2F, flight.time[i])),
									(float)((ez - sz) / Math.max(0.2F, flight.time[i])),
									near
								}
							);
						}
					}
				}

				if (!any && t > 0.0F) {
					done.add(flight);
				}
			}

			if (!done.isEmpty()) {
				synchronized (FLIGHTS) {
					FLIGHTS.removeAll(done);
				}
			}

			if (!cubes.isEmpty()) {
				PoseStack poseStack = context.poseStack();
				context.submitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.lightning(), (pose, buffer) -> {
					Matrix4f m = pose.pose();
					Vector3f center = new Vector3f();
					Vector3f tail = new Vector3f();
					Vector3f axis = new Vector3f();
					float[] axes = new float[9];

					for (float[] cube : cubes) {
						m.transformPosition(cube[0], cube[1], cube[2], center);
						float half = 0.04F * cube[7];

						for (int j = 0; j < 3; j++) {
							m.transformDirection(j == 0 ? half : 0.0F, j == 1 ? half : 0.0F, j == 2 ? half : 0.0F, axis);
							axes[j * 3] = axis.x;
							axes[j * 3 + 1] = axis.y;
							axes[j * 3 + 2] = axis.z;
						}

						int color = Glow.color(0.85F * cube[3], 0.55F);
						Glow.box(buffer, center.x, center.y, center.z, axes, color);
						float speed = (float)Math.sqrt(cube[4] * cube[4] + cube[5] * cube[5] + cube[6] * cube[6]);
						if (speed > 3.0F) {
							float back = Math.min(0.9F, speed * 0.04F) * cube[7] / speed;
							m.transformPosition(cube[0] - cube[4] * back, cube[1] - cube[5] * back, cube[2] - cube[6] * back, tail);
							int head = Glow.color(0.45F * cube[3], 0.3F);
							Glow.streak(buffer, center.x, center.y, center.z, tail.x, tail.y, tail.z, half * 2.4F, head, Glow.clear(head));
						}
					}
				});
			}
		} else {
			synchronized (FLIGHTS) {
				FLIGHTS.clear();
			}
		}
	}

	/** Gone with the world. */
	public static void clear() {
		synchronized (FLIGHTS) {
			FLIGHTS.clear();
		}
	}
}
