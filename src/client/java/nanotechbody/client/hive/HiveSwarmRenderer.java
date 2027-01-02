package nanotechbody.client.hive;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import nanotechbody.client.bloom.Outlines;
import nanotechbody.client.cloud.CloudDraw;
import nanotechbody.client.look.Glow;
import nanotechbody.client.look.SoftLight;
import nanotechbody.client.seed.CubeBatch;
import nanotechbody.client.seed.SeedLook;
import nanotechbody.hive.HiveSwarm;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The Hive's swarm (1.29.0): a huge cloud of grey nanite cubes, each on its own path round a glowing core, a fifth of them
 * lit. Rising, its cubes stream in from the four pools and the core lights; winding up for a dive, the cloud pulls in
 * tight and spins; diving, it streams out behind; pouring into a pool, it flattens and sinks; stunned, it sags; seeping
 * through blocks, it thins out; hurt, it scatters for a moment; beaten, it falls apart. Its pieces (after it splits) are
 * the same, a third of the size.
 */
public final class HiveSwarmRenderer extends EntityRenderer<HiveSwarm, HiveSwarmRenderer.State> {
	/** How many cubes the whole of it has (a piece: its share), how many lit, how big (half: smallest and most added). */
	private static final int CUBES = 420;
	private static final float LIT = 0.2F;
	private static final float HALF = 0.05F;
	private static final float HALF_MORE = 0.045F;
	/** How far out they go (the whole of it), and the core's size. */
	private static final float OUT = 1.9F;
	private static final float CORE = 0.22F;
	private static final int LEAST_LIGHT = 4;
	private static final float NOT_IN_YOUR_EYE = 0.5F;

	public static final class State extends EntityRenderState {
		int id;
		float time;
		int size;
		int mode;
		float modeTime;
		float hurt;
		float dying;
		float eyeX;
		float eyeY;
		float eyeZ;
		final Vector3f way = new Vector3f();
	}

	public HiveSwarmRenderer(final EntityRendererProvider.Context context) {
		super(context);
		this.shadowRadius = 1.0F;
		this.shadowStrength = 0.4F;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected AABB getBoundingBoxForCulling(final HiveSwarm entity, final float partialTicks) {
		// (rising, its cubes come from the pools, 9 blocks out)
		return super.getBoundingBoxForCulling(entity, partialTicks).inflate(entity.mode() == HiveSwarm.RISING ? 11.0 : 2.0);
	}

	@Override
	public void extractRenderState(final HiveSwarm entity, final State state, final float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.id = entity.getId();
		state.time = (entity.tickCount + partialTicks) / 20.0F;
		state.size = entity.size();
		state.mode = entity.mode();
		state.modeTime = entity.shownTicks() + partialTicks;
		state.hurt = entity.hurtTime > 0 ? (entity.hurtTime - partialTicks) / 10.0F : 0.0F;
		state.dying = entity.deathTime > 0 ? Math.min(1.0F, (entity.deathTime + partialTicks) / 20.0F) : 0.0F;
		final Vec3 eye = Minecraft.getInstance().gameRenderer.mainCamera().position();
		final Vec3 at = entity.getPosition(partialTicks);
		state.eyeX = (float) (eye.x - at.x);
		state.eyeY = (float) (eye.y - at.y);
		state.eyeZ = (float) (eye.z - at.z);
		final Vec3 move = entity.getDeltaMovement();
		state.way.set((float) move.x, (float) move.y, (float) move.z);
	}

	private record Cube(float x, float y, float z, float half, int color, boolean lit, float heat, float pulse) {
	}

	private static float hash(final long a, final long b) {
		long h = a * 0x9E3779B97F4A7C15L + b * 0xC2B2AE3D27D4EB4FL;
		h ^= h >>> 31;
		h *= 0xBF58476D1CE4E5B9L;
		h ^= h >>> 29;
		return (h >>> 40) / (float) (1L << 24);
	}

	private static float ease(final float k) {
		final float c = Math.max(0.0F, Math.min(1.0F, k));
		return c * c * (3.0F - 2.0F * c);
	}

	@Override
	public void submit(final State state, final PoseStack poseStack, final SubmitNodeCollector collector, final CameraRenderState camera) {
		super.submit(state, poseStack, collector, camera);
		if (state.isInvisible) {
			return;
		}
		final float scale = state.size / 3.0F;
		final int count = Math.max(60, Math.round(CUBES * scale));
		final List<Cube> cubes = new ArrayList<>(count);
		final float t = state.time;
		final float middle = state.boundingBoxHeight * 0.5F;
		// how the cloud is shaped now
		float out = OUT * (0.45F + 0.55F * scale);
		float tall = 1.0F;
		float spin = 1.0F;
		float sag = 0.0F;
		float sink = 0.0F;
		switch (state.mode) {
			case HiveSwarm.WINDUP -> {
				out *= 1.0F - 0.4F * ease(state.modeTime / 12.0F);
				spin = 2.6F;
			}
			case HiveSwarm.POURING -> {
				final float k = ease(state.modeTime / 15.0F);
				out *= 1.0F + 0.5F * k;
				tall = 1.0F - 0.75F * k;
				sink = 0.6F * k;
			}
			case HiveSwarm.STUNNED -> {
				spin = 0.3F;
				sag = 0.7F;
			}
			case HiveSwarm.SEEPING -> {
				out *= 1.35F;
				tall = 1.4F;
			}
			case HiveSwarm.GATHERING -> spin = 1.8F;
			// (1.30.1) drawing its spear in: the cloud pulls in tight round a swelling core, spinning fast
			case HiveSwarm.CHARGING -> {
				out *= 1.0F - 0.55F * ease(state.modeTime / 20.0F);
				spin = 3.2F;
			}
			default -> {
			}
		}
		out *= 1.0F + 0.6F * state.hurt;
		final float speed = (float) Math.sqrt(state.way.x * state.way.x + state.way.y * state.way.y + state.way.z * state.way.z);
		final boolean diving = state.mode == HiveSwarm.DIVING && speed > 0.05F;
		final float rise = state.mode == HiveSwarm.RISING ? state.modeTime / HiveSwarm.RISE : 1.0F;
		for (int i = 0; i < count; i++) {
			final long id = state.id;
			final float r = out * (0.3F + 0.7F * (float) Math.sqrt(hash(id, i * 13L)));
			final float turn = (0.9F + 1.8F * hash(id, i * 13L + 1)) * (hash(id, i * 13L + 2) < 0.5F ? -1.0F : 1.0F) * spin;
			final float around = (float) (Math.PI * 2.0) * hash(id, i * 13L + 3) + t * turn;
			final float bob = (float) Math.sin(t * (0.8F + 1.4F * hash(id, i * 13L + 4)) + 6.28F * hash(id, i * 13L + 5)) * 1.05F;
			float x = r * (float) (Math.cos(bob) * Math.cos(around));
			float y = middle - sink + r * (float) Math.sin(bob) * tall - sag * hash(id, i * 13L + 6) * middle;
			float z = r * (float) (Math.cos(bob) * Math.sin(around));
			float half = (HALF + HALF_MORE * hash(id, i * 13L + 7)) * (0.7F + 0.3F * scale);
			// diving: it streams out behind, the farther back, the more
			if (diving) {
				final float back = hash(id, i * 13L + 8) * 2.4F;
				x -= state.way.x / speed * back;
				y -= state.way.y / speed * back;
				z -= state.way.z / speed * back;
			}
			// rising: each cube comes in from one of the four pools, in its own time (lit on the way: a stream of light from each pool)
			boolean streaming = false;
			if (rise < 1.0F) {
				final int k = i % 4;
				final float delay = hash(id, i * 13L + 9) * 0.55F;
				final float come = ease((rise - delay) / 0.45F);
				final float risen = 0.5F + (float) (HiveSwarm.CIRCLE_UP - 0.5 - state.boundingBoxHeight * 0.5) * ease(rise);
				final float px = nanotechbody.hive.HivePiece.DX[k] * nanotechbody.hive.HivePiece.POOL_OUT + (hash(id, i * 13L + 10) - 0.5F) * 2.6F;
				final float pz = nanotechbody.hive.HivePiece.DZ[k] * nanotechbody.hive.HivePiece.POOL_OUT + (hash(id, i * 13L + 11) - 0.5F) * 2.6F;
				final float py = -risen - 0.4F;
				// (and arcs up on the way)
				final float arc = (float) Math.sin(Math.PI * come) * 2.0F;
				x = px + (x - px) * come;
				y = py + (y - py) * come + arc;
				z = pz + (z - pz) * come;
				half *= 0.6F + 0.4F * come;
				streaming = come > 0.02F && come < 0.97F;
			}
			// beaten: each cube drops and drifts out, smaller and smaller
			if (state.dying > 0.0F) {
				final float d = state.dying;
				x *= 1.0F + 1.6F * d;
				z *= 1.0F + 1.6F * d;
				y = Math.max(half, y - (2.4F + 1.8F * hash(id, i * 13L + 12)) * d * d);
				half *= 1.0F - 0.8F * d;
			}
			float heat = 0.0F;
			if (state.displayFireAnimation && hash(id, i * 13L + 14) < 0.35F) {
				final float k = (t * 1.2F + hash(id, i * 13L + 15)) % 1.0F;
				heat = 1.0F - k;
				y += k * k * 1.4F;
				half *= 1.0F - 0.5F * k;
			}
			final float ex = x - state.eyeX;
			final float ey = y - state.eyeY;
			final float ez = z - state.eyeZ;
			if (ex * ex + ey * ey + ez * ez < NOT_IN_YOUR_EYE * NOT_IN_YOUR_EYE) {
				continue;
			}
			final boolean lit = hash(id, i * 13L + 16) < LIT || streaming && hash(id, i * 13L + 18) < 0.6F;
			final int color = SeedLook.GOO[(int) (hash(id, i * 13L + 17) * SeedLook.GOO.length) % SeedLook.GOO.length];
			cubes.add(new Cube(x, y, z, half, color, lit, heat, 0.5F + 0.5F * (float) Math.sin(t * 6.0F + i * 1.7F)));
		}
		final int light = LightCoordsUtil.pack(Math.max(LEAST_LIGHT, LightCoordsUtil.block(state.lightCoords)), LightCoordsUtil.sky(state.lightCoords));
		final int overlay = state.hurt > 0.0F ? OverlayTexture.pack(0, OverlayTexture.RED_OVERLAY_V) : OverlayTexture.NO_OVERLAY;
		Outlines.submit(collector, poseStack, RenderTypes.entityTranslucent(CloudDraw.WHITE), state.outlineColor, (pose, buffer) -> {
			final CubeBatch batch = CubeBatch.of(pose);
			for (Cube cube : cubes) {
				if (!cube.lit() && cube.heat() <= 0.0F) {
					batch.cube(buffer, cube.x(), cube.y(), cube.z(), cube.half(), cube.color(), light, overlay, true);
				}
			}
		});
		// the core: a cluster of bright cubes, pulsing (dim while it's stunned; lighting up as it rises; gone as it falls apart)
		final float coreOn = (state.mode == HiveSwarm.RISING ? ease((rise - 0.6F) / 0.4F) : 1.0F) * (1.0F - state.dying);
		final float beat = (0.75F + 0.25F * (float) Math.sin(t * (state.mode == HiveSwarm.WINDUP ? 18.0F : state.mode == HiveSwarm.CHARGING ? 26.0F : 5.0F)))
			* (state.mode == HiveSwarm.CHARGING ? 1.0F + 0.6F * ease(state.modeTime / 30.0F) : 1.0F);
		final float coreY = middle - sink - sag * 0.4F * middle;
		collector.submitCustomGeometry(poseStack, SoftLight.type(), SoftLight.lit((pose, buffer) -> {
			final Matrix4f m = pose.pose();
			final Vector3f p = new Vector3f();
			final Vector3f axis = new Vector3f();
			final float[] axes = new float[9];
			for (Cube cube : cubes) {
				if (!cube.lit() && cube.heat() <= 0.0F) {
					continue;
				}
				box(m, p, axis, axes, cube.x(), cube.y(), cube.z(), cube.half() * 0.85F);
				if (cube.heat() > 0.0F) {
					final float glow = cube.heat();
					Glow.box(buffer, p.x, p.y, p.z, axes, Glow.color(0.95F * glow, 0.6F * glow, 0.0F, glow > 0.6F ? 0xFFB347 : 0xFF6A1C));
				} else {
					Glow.box(buffer, p.x, p.y, p.z, axes, Glow.color(0.55F + 0.35F * cube.pulse(), 0.5F));
				}
			}
			if (coreOn > 0.0F) {
				final float core = CORE * (0.6F + 0.4F * scale);
				final float dim = state.mode == HiveSwarm.STUNNED ? 0.45F : 1.0F;
				for (int j = 0; j < 7; j++) {
					final float a = t * 1.7F + j * 0.9F;
					final float r = j == 0 ? 0.0F : core * 1.4F;
					final float cx = r * (float) Math.cos(a);
					final float cy = coreY + r * 0.6F * (float) Math.sin(a * 1.3F);
					final float cz = r * (float) Math.sin(a);
					box(m, p, axis, axes, cx, cy, cz, (j == 0 ? core : core * 0.55F) * beat * coreOn);
					Glow.box(buffer, p.x, p.y, p.z, axes, Glow.color(dim * (j == 0 ? 1.0F : 0.8F), j == 0 ? 0.9F : 0.6F));
				}
				// a soft glow round it
				box(m, p, axis, axes, 0.0F, coreY, 0.0F, core * 2.6F * beat * coreOn);
				Glow.box(buffer, p.x, p.y, p.z, axes, Glow.color(0.16F * dim, 0.3F));
			}
		}));
	}

	private static void box(final Matrix4f m, final Vector3f p, final Vector3f axis, final float[] axes, final float x, final float y, final float z,
		final float half) {
		for (int j = 0; j < 3; j++) {
			m.transformDirection(j == 0 ? half : 0.0F, j == 1 ? half : 0.0F, j == 2 ? half : 0.0F, axis);
			axes[j * 3] = axis.x;
			axes[j * 3 + 1] = axis.y;
			axes[j * 3 + 2] = axis.z;
		}
		m.transformPosition(x, y, z, p);
	}
}
