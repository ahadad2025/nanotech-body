package nanotechbody.client.look;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import nanotechbody.NanoMath;
import nanotechbody.client.seed.SeedLook;
import nanotechbody.gadget.Gadgets;
import nanotechbody.net.NanoPayloads;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * (1.33.1) A Swarm Compass asked the way, as everyone near sees it: a pinch of nanites lifts out of its glass, circles over
 * it once, and then streams off towards what it feels, up or down too, until it's out of sight (or into the ground).
 */
public final class CompassLook {
	private CompassLook() {
	}

	private static final int CUBES = 40;
	/** Half the size of one (blocks): tiny over the glass, a touch bigger as it goes, to be seen from afar. */
	private static final float HALF = 0.009F;
	private static final float GROWN = 0.034F;
	/** Lifting out and circling, then flying (seconds), and how far (blocks). */
	private static final float LIFT = 0.45F;
	private static final float FLY = 1.5F;
	private static final float FAR = 15.0F;

	private static final class Flight {
		final int playerId;
		final Vec3 way;
		final Vec3 side;
		final Vec3 over;
		final double start;
		/** Where each cube set off from (null: it's still over the glass). */
		final @Nullable Vec3[] from = new Vec3[CUBES];

		Flight(final int playerId, final Vec3 way, final double start) {
			this.playerId = playerId;
			this.way = way;
			this.start = start;
			final Vec3 up = Math.abs(way.y) > 0.9 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0);
			this.side = way.cross(up).normalize();
			this.over = this.side.cross(way).normalize();
		}
	}

	private static final List<Flight> FLIGHTS = new ArrayList<>();

	private static double now(final Minecraft minecraft) {
		return (minecraft.level.getGameTime() % 2000000L + minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false)) / 20.0;
	}

	public static void receive(final NanoPayloads.CompassFx fx) {
		final Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.level == null) {
			return;
		}
		final Vec3 way = new Vec3(fx.x(), fx.y(), fx.z());
		if (way.lengthSqr() < 1.0E-4) {
			return;
		}
		synchronized (FLIGHTS) {
			if (FLIGHTS.size() < 40) {
				FLIGHTS.add(new Flight(fx.playerId(), way.normalize(), now(minecraft)));
			}
		}
	}

	private static float smooth(final float x) {
		final float t = NanoMath.clamp(x, 0.0F, 1.0F);
		return t * t * (3.0F - 2.0F * t);
	}

	/** A cube's own little numbers, the same every frame. */
	private static float hash(final int i, final int salt) {
		int h = i * 0x9E3779B1 + salt * 0x85EBCA6B;
		h ^= h >>> 15;
		h *= 0x2C1B3C6D;
		h ^= h >>> 12;
		return (h & 0xFFFF) / 65535.0F;
	}

	/** Draws every pinch in flight (the world's own pass, so it shows in first person too). */
	public static void draw(final LevelSubmitContext context) {
		final Minecraft minecraft = Minecraft.getInstance();
		final List<Flight> flights;
		synchronized (FLIGHTS) {
			if (FLIGHTS.isEmpty()) {
				return;
			}
			if (minecraft.level == null) {
				FLIGHTS.clear();
				return;
			}
			final double now = now(minecraft);
			FLIGHTS.removeIf(flight -> now - flight.start > LIFT + FLY + 0.6 || now < flight.start - 1.0);
			flights = new ArrayList<>(FLIGHTS);
		}
		if (!nanotechbody.client.NanoSettings.glow) {
			return;
		}
		final double now = now(minecraft);
		final Vec3 eye = minecraft.gameRenderer.mainCamera().position();
		final List<float[]> cubes = new ArrayList<>();
		for (Flight flight : flights) {
			if (!(minecraft.level.getEntity(flight.playerId) instanceof Player player)) {
				continue;
			}
			final Vec3 hand = SeedLook.hand(minecraft, player, player.getMainHandItem().is(Gadgets.SWARM_COMPASS));
			final float t = (float) (now - flight.start);
			final double size = player.getScale();
			for (int i = 0; i < CUBES; i++) {
				final float delay = hash(i, 1) * 0.45F;
				final float lift = smooth((t - delay * 0.4F) / LIFT);
				final float u = (t - LIFT - delay) / (FLY * (0.85F + 0.3F * hash(i, 2)));
				if (lift <= 0.0F || u >= 1.0F) {
					continue;
				}
				// over the glass: a small ring, turned to face the way it's going
				final Vec3 over = hand.add(0.0, 0.17 * lift * size, 0.0);
				final float turn = t * 7.0F + hash(i, 3) * Mth.TWO_PI;
				float ring = (0.05F + 0.11F * hash(i, 4)) * lift * (float) size;
				Vec3 at = over;
				float gone = 0.0F;
				float speed = 0.0F;
				if (u > 0.0F) {
					if (flight.from[i] == null) {
						flight.from[i] = over;
					}
					// off: slowly at first, then faster and faster, the ring opening into a loose ribbon
					gone = (float) Math.pow(u, 1.8);
					speed = FAR * 1.8F * (float) Math.pow(u, 0.8) / FLY;
					at = flight.from[i].add(flight.way.scale(gone * FAR));
					ring *= 1.0F + 2.6F * smooth(u * 1.6F);
				}
				final double x = at.x + (flight.side.x * Mth.cos(turn) + flight.over.x * Mth.sin(turn)) * ring;
				final double y = at.y + (flight.side.y * Mth.cos(turn) + flight.over.y * Mth.sin(turn)) * ring;
				final double z = at.z + (flight.side.z * Mth.cos(turn) + flight.over.z * Mth.sin(turn)) * ring;
				final double cx = x - eye.x;
				final double cy = y - eye.y;
				final double cz = z - eye.z;
				final float near = NanoMath.clamp((float) (Math.sqrt(cx * cx + cy * cy + cz * cz) - 0.12) / 0.4F, 0.0F, 1.0F);
				final float light = lift * (1.0F - smooth((u - 0.6F) / 0.4F)) * near;
				if (light < 0.03F) {
					continue;
				}
				cubes.add(new float[] {(float) cx, (float) cy, (float) cz, light, (float) flight.way.x * speed, (float) flight.way.y * speed,
					(float) flight.way.z * speed, Mth.lerp(smooth(gone * 3.0F), HALF, GROWN) * (0.8F + 0.4F * hash(i, 5)), hash(i, 6) < 0.36F ? 1.0F : 0.0F});
			}
		}
		if (cubes.isEmpty()) {
			return;
		}
		final PoseStack poseStack = context.poseStack();
		context.submitNodeCollector().submitCustomGeometry(poseStack, SoftLight.type(), SoftLight.lit((pose, buffer) -> {
			final Matrix4f m = pose.pose();
			final Vector3f center = new Vector3f();
			final Vector3f tail = new Vector3f();
			final Vector3f axis = new Vector3f();
			final float[] axes = new float[9];
			for (float[] cube : cubes) {
				m.transformPosition(cube[0], cube[1], cube[2], center);
				final float half = cube[7];
				for (int j = 0; j < 3; j++) {
					m.transformDirection(j == 0 ? half : 0.0F, j == 1 ? half : 0.0F, j == 2 ? half : 0.0F, axis);
					axes[j * 3] = axis.x;
					axes[j * 3 + 1] = axis.y;
					axes[j * 3 + 2] = axis.z;
				}
				// (mostly nanite cyan, and a few in the Hive's violet)
				Glow.box(buffer, center.x, center.y, center.z, axes, Glow.color(0.72F * cube[3], 0.22F, cube[8]));
				final float speed = (float) Math.sqrt(cube[4] * cube[4] + cube[5] * cube[5] + cube[6] * cube[6]);
				if (speed > 1.5F) {
					final float back = Math.min(0.7F, speed * 0.05F) / speed;
					m.transformPosition(cube[0] - cube[4] * back, cube[1] - cube[5] * back, cube[2] - cube[6] * back, tail);
					final int head = Glow.color(0.4F * cube[3], 0.12F, cube[8]);
					Glow.streak(buffer, center.x, center.y, center.z, tail.x, tail.y, tail.z, half * 2.0F, head, Glow.clear(head));
				}
			}
		}));
	}
}
