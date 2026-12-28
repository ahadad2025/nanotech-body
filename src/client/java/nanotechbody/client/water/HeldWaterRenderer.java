package nanotechbody.client.water;

import nanotechbody.NanoMath;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import nanotechbody.client.cloud.CloudDraw;
import nanotechbody.client.seed.CubeBatch;
import nanotechbody.water.HeldWater;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Water held together by nanites (see HeldWater): every block of its shape a wobbling clump of water cubes, see-through
 * and rippling, with a cyan glint of nanites here and there. It's drawn where it floats (smoothly); set, it lands in
 * the blocks around that spot.
 */
public final class HeldWaterRenderer extends EntityRenderer<HeldWater, HeldWaterRenderer.State> {
	/** Water blue (the game's own, more or less), see-through; the glints' cyan. */
	private static final int WATER = 0xC04A96FA;
	private static final int DROP = -665147649;
	private static final int GLINT = 0xE0A0F8FF;
	private static final int[] NANITES = new int[]{-13946568, -13222586, -14670549, -13839391};
	private static final int FULL_BRIGHT = 15728880;
	private static final int CUBES = 60;
	private static final float OUT = 24.0F;
	private static final float EVERY = 1.2F;
	private static final float AWAY = 0.34F;
	private static final float HOLDING = 0.2F;
	private static final int CELLS = 12;
	private static final List<int[]> OUTSIDE = new ArrayList<>();

	public static final class State extends EntityRenderState {
		float across;
		float up;
		float along;
		float turn;
		float amount;
		float seconds;
		int seed;
		boolean thrown;
		final List<float[]> cubes = new ArrayList<>();
	}

	public HeldWaterRenderer(final EntityRendererProvider.Context context) {
		super(context);
		this.shadowRadius = 0.0F;
	}

	@Override
	protected net.minecraft.world.phys.AABB getBoundingBoxForCulling(final HeldWater entity, final float partialTicks) {
		return super.getBoundingBoxForCulling(entity, partialTicks).inflate(entity.gathering() ? 12.0 : 7.0);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	public void extractRenderState(final HeldWater entity, final HeldWaterRenderer.State state, final float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.across = entity.shown(0, partialTicks);
		state.up = entity.shown(1, partialTicks);
		state.along = entity.shown(2, partialTicks);
		state.turn = entity.shown(3, partialTicks);
		state.amount = entity.amount();
		state.seconds = (entity.tickCount + partialTicks) / 20.0F;
		state.seed = entity.getId();
		state.thrown = entity.mode() == 1;
		state.cubes.clear();
		if (!state.thrown) {
			fetch(entity, state, partialTicks);
		}
	}

	public static float away(final Player player) {
		HeldWater water = HeldWater.SEEN.get(player.getId());
		if (water == null || water.isRemoved() || water.level() != player.level()) {
			return 0.0F;
		} else {
			return water.gathering()
				? 0.34F * NanoMath.clamp((water.tickCount - 2) / 26.0F, 0.0F, 1.0F)
				: Mth.lerp(NanoMath.clamp((water.tickCount - water.gathered()) / 20.0F, 0.0F, 1.0F), 0.34F, 0.2F);
		}
	}

	private static float mix(final int seed, final int k, final int what) {
		int h = seed * 522133279 ^ k * -1640531535 ^ what * -2048144789;
		h ^= h >>> 15;
		h *= -1028477387;
		h ^= h >>> 13;
		return (h >>> 8 & 65535) / 65536.0F;
	}

	private static float smooth(final float t) {
		return t * t * (3.0F - 2.0F * t);
	}

	private static void fetch(final HeldWater entity, final HeldWaterRenderer.State state, final float partial) {
		Entity owner = entity.level().getEntity(entity.ownerId());
		float age = entity.tickCount + partial;
		if (owner != null && !(age > entity.gathered() + 24.0F + 2.0F)) {
			Vec3 you = owner.getPosition(partial).subtract(state.x, state.y, state.z);
			boolean own = Minecraft.getInstance().options.getCameraType().isFirstPerson() && Minecraft.getInstance().getCameraEntity() == owner;
			float turn = (float)Math.toRadians(owner instanceof LivingEntity living ? Mth.rotLerp(partial, living.yBodyRotO, living.yBodyRot) : owner.getYRot());
			float sin = Mth.sin(turn);
			float cos = Mth.cos(turn);
			BlockPos sea = entity.from();
			int seed = state.seed;
			int all = 60 + Math.max(0, (int)((entity.gathered() - 50) / 1.2F));

			for (int k = 0; k < all; k++) {
				float start = k < 60 ? 1.0F + 26.0F * (k + mix(seed, k, 0)) / 60.0F : 26.0F + (k - 60) * 1.2F;
				float t = (age - start) / 24.0F;
				if (!(t <= 0.0F) && !(t >= 1.0F)) {
					float a = (mix(seed, k, 1) - 0.5F) * 0.6F;
					float d = (mix(seed, k, 2) - 0.5F) * 0.32F;
					double fromX = k < 60 ? you.x + a * cos - d * sin : 0.0;
					double fromY = k < 60 ? you.y + (own ? 0.2 + mix(seed, k, 3) * 0.8 : 0.25 + mix(seed, k, 3) * 1.4) : 0.0;
					double fromZ = k < 60 ? you.z + a * sin + d * cos : 0.0;
					double toX;
					double toY;
					double toZ;
					if (entity.rain()) {
						double way = mix(seed, k, 4) * Math.PI * 2.0;
						double far = 1.3 + 3.6 * Math.sqrt(mix(seed, k, 5));
						toX = you.x + Math.cos(way) * far;
						toY = you.y + 0.8 + mix(seed, k, 6) * 3.6 + Math.max(0.0F, 0.45F - t) * 5.0;
						toZ = you.z + Math.sin(way) * far;
					} else {
						toX = sea.getX() + 0.5 + (mix(seed, k, 4) - 0.5) * 3.2 - state.x;
						toY = sea.getY() + 0.85 - state.y;
						toZ = sea.getZ() + 0.5 + (mix(seed, k, 5) - 0.5) * 3.2 - state.z;
					}

					boolean has = t > 0.48F;
					float u = has ? (t - 0.48F) / 0.52F : t / 0.48F;
					float go = has ? u * u * (1.6F - 0.6F * u) : smooth(u);
					float curl = Mth.sin(u * (float) Math.PI) * (mix(seed, k, 7) - 0.5F) * 1.6F;
					double sx = has ? toX : fromX;
					double sy = has ? toY : fromY;
					double sz = has ? toZ : fromZ;
					double ex = has ? (mix(seed, k, 8) - 0.5) * state.across * 0.5 : toX;
					double ey = has ? (mix(seed, k, 9) - 0.5) * state.up * 0.5 : toY;
					double ez = has ? (mix(seed, k, 10) - 0.5) * state.along * 0.5 : toZ;
					double wide = Math.sqrt((ex - sx) * (ex - sx) + (ez - sz) * (ez - sz)) + 0.001;
					float x = (float)(sx + (ex - sx) * go - (ez - sz) / wide * curl);
					float y = (float)(sy + (ey - sy) * go) + Mth.sin(u * (float) Math.PI) * 0.35F;
					float z = (float)(sz + (ez - sz) * go + (ex - sx) / wide * curl);
					state.cubes.add(new float[]{x, y, z, Math.min(1.0F, Math.min(t * 8.0F, (1.0F - t) * 10.0F)), has ? 1.0F : 0.0F, k & 3});
				}
			}
		}
	}

	private static boolean in(final int a, final int h, final int d) {
		return a >= 0 && h >= 0 && d >= 0 && a < 12 && h < 12 && d < 12 ? off(a) + off(h) + off(d) <= 1.0 : false;
	}

	private static double off(final int at) {
		return Math.pow(Math.abs((at + 0.5) * 2.0 / 12.0 - 1.0), 2.8);
	}

	public void submit(final HeldWaterRenderer.State state, final PoseStack poseStack, final SubmitNodeCollector collector, final CameraRenderState camera) {
		super.submit(state, poseStack, collector, camera);
		float t = state.seconds;
		int light = state.lightCoords;
		int overlay = OverlayTexture.NO_OVERLAY;
		if (!state.cubes.isEmpty()) {
			collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(CloudDraw.WHITE), (pose, buffer) -> {
				CubeBatch batch = CubeBatch.of(pose);

				for (float[] c : state.cubes) {
					if (c[4] > 0.5F) {
						batch.cube(buffer, c[0], c[1], c[2], 0.09F * c[3], -665147649, light, overlay, true);
					} else {
						batch.cube(buffer, c[0], c[1], c[2], 0.055F * c[3], NANITES[(int)c[5]], light, overlay, true);
					}
				}
			});
		}

		if (!(state.amount <= 0.0F)) {
			float squeeze = state.thrown ? 0.6F : 1.0F;
			float sin = Mth.sin((float)Math.toRadians(state.turn));
			float cos = Mth.cos((float)Math.toRadians(state.turn));
			collector.submitCustomGeometry(
				poseStack,
				RenderTypes.entityTranslucent(CloudDraw.WHITE),
				(pose, buffer) -> {
					Matrix4f m = pose.pose();
					Vector3f at = new Vector3f();
					Vector3f up = new Vector3f();
					pose.transformNormal(0.0F, 1.0F, 0.0F, up);
					float[] quad = new float[16];
					float[] size = new float[]{state.across * squeeze, state.up * squeeze, state.along * squeeze};
					float sway = 0.045F * Math.min(1.0F, Math.min(size[0], Math.min(size[1], size[2])));

					for (int[] one : OUTSIDE) {
						Direction face = FACES[one[0]];
						float shadeBy = face == Direction.UP ? 1.2F : (face == Direction.DOWN ? 0.75F : 0.95F);
						Direction ua = face.getAxis() == Axis.X ? Direction.SOUTH : Direction.EAST;
						Direction va = face.getAxis() == Axis.Y ? Direction.SOUTH : Direction.UP;
						int looks = (ua.getStepY() * va.getStepZ() - ua.getStepZ() * va.getStepY()) * face.getStepX()
							+ (ua.getStepZ() * va.getStepX() - ua.getStepX() * va.getStepZ()) * face.getStepY()
							+ (ua.getStepX() * va.getStepY() - ua.getStepY() * va.getStepX()) * face.getStepZ();

						for (int n = 0; n < 4; n++) {
							int k = looks > 0 ? n : 3 - n;
							int cu = k != 1 && k != 2 ? 0 : 1;
							int cv = k >= 2 ? 1 : 0;
							float x = ((one[1] + Math.max(0, face.getStepX()) + ua.getStepX() * cu + va.getStepX() * cv) / 12.0F - 0.5F) * size[0];
							float y = ((one[2] + Math.max(0, face.getStepY()) + ua.getStepY() * cu + va.getStepY() * cv) / 12.0F - 0.5F) * size[1];
							float z = ((one[3] + Math.max(0, face.getStepZ()) + ua.getStepZ() * cu + va.getStepZ() * cv) / 12.0F - 0.5F) * size[2];
							float sx = x + sway * Mth.sin(t * 2.1F + y * 1.7F + z * 1.3F + state.seed);
							float sy = y + sway * Mth.sin(t * 2.5F + x * 1.5F + z * 1.1F + state.seed * 0.7F);
							float sz = z + sway * Mth.sin(t * 1.9F + x * 1.2F + y * 1.6F + state.seed * 1.3F);
							float sheen = Mth.sin(t * 1.4F + x * 0.8F - z * 0.6F + y * 0.5F);
							float shine = sheen > 0.0F ? sheen * sheen * sheen * sheen * sheen * sheen : 0.0F;
							m.transformPosition(sx * cos - sz * sin, sy, sx * sin + sz * cos, at);
							quad[n * 4] = at.x;
							quad[n * 4 + 1] = at.y;
							quad[n * 4 + 2] = at.z;
							quad[n * 4 + 3] = shine;
						}

						float ax = quad[4] - quad[0];
						float ay = quad[5] - quad[1];
						float az = quad[6] - quad[2];
						float bx = quad[8] - quad[0];
						float by = quad[9] - quad[1];
						float bz = quad[10] - quad[2];
						if (!((ay * bz - az * by) * quad[0] + (az * bx - ax * bz) * quad[1] + (ax * by - ay * bx) * quad[2] >= 0.0F)) {
							for (int n = 0; n < 4; n++) {
								buffer.addVertex(
									quad[n * 4],
									quad[n * 4 + 1],
									quad[n * 4 + 2],
									lighten(shade(-1068853510, shadeBy), quad[n * 4 + 3] * 0.7F),
									0.5F,
									0.5F,
									overlay,
									light,
									up.x,
									up.y,
									up.z
								);
							}
						}
					}

					CubeBatch batch = CubeBatch.of(pose);
					int glints = Math.min(14, (int)(state.amount * 0.3F));

					for (int i = 0; i < glints; i++) {
						float turns = t * 0.5F + i * 0.618F;
						int trip = (int)turns;
						float u = turns - trip;
						float x = (mix(state.seed, i + trip * 31, 11) - 0.5F) * 0.86F * size[0];
						float z = (mix(state.seed, i + trip * 31, 13) - 0.5F) * 0.86F * size[2];
						batch.cube(
							buffer,
							x * cos - z * sin,
							(mix(state.seed, i + trip * 31, 12) - 0.5F) * 0.86F * size[1],
							x * sin + z * cos,
							0.05F * Mth.sin(u * (float) Math.PI),
							-526321409,
							15728880,
							overlay,
							false
						);
					}

					for (int i = 0; !state.thrown && i < 5; i++) {
						float turns = t * 0.8F + i * 0.37F;
						int trip = (int)turns;
						float fall = turns - trip;
						int drop = (int)(192.0F * (1.0F - fall)) << 24 | 4888314;
						float x = (mix(state.seed, i + trip * 7, 14) - 0.5F) * 0.7F * size[0];
						float z = (mix(state.seed, i + trip * 7, 15) - 0.5F) * 0.7F * size[2];
						batch.cube(buffer, x * cos - z * sin, -0.5F * size[1] - fall * 1.3F, x * sin + z * cos, 0.035F, drop, light, overlay, true);
					}
				}
			);
		}
	}
	private static final Direction[] FACES = Direction.values();
	private static final float SWAY = 0.045F;

	/** Toward a pale sheen, by {@code by} (0: as it is). */
	private static int lighten(final int argb, final float by) {
		if (by <= 0.0F) {
			return argb;
		}
		final int r = (int) Mth.lerp(by, (argb >> 16) & 0xFF, 0xD8);
		final int g = (int) Mth.lerp(by, (argb >> 8) & 0xFF, 0xF0);
		final int b = (int) Mth.lerp(by, argb & 0xFF, 0xFF);
		return argb & 0xFF000000 | r << 16 | g << 8 | b;
	}

	private static int shade(final int argb, final float by) {
		final int r = Math.min(255, (int) (((argb >> 16) & 0xFF) * by));
		final int g = Math.min(255, (int) (((argb >> 8) & 0xFF) * by));
		final int b = Math.min(255, (int) ((argb & 0xFF) * by));
		return argb & 0xFF000000 | r << 16 | g << 8 | b;
	}

	static {
		for (int a = 0; a < 12; a++) {
			for (int h = 0; h < 12; h++) {
				for (int d = 0; d < 12; d++) {
					if (in(a, h, d)) {
						for (Direction face : FACES) {
							if (!in(a + face.getStepX(), h + face.getStepY(), d + face.getStepZ())) {
								OUTSIDE.add(new int[]{face.ordinal(), a, h, d});
							}
						}
					}
				}
			}
		}
	}
}
