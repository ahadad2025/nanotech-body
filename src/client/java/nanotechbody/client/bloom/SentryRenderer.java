package nanotechbody.client.bloom;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import nanotechbody.bloom.Sentry;
import nanotechbody.client.cloud.CloudDraw;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * A Sentry (1.19.5): three dark plates stacked round a column, each turning its own way, lit at the corners; one bright
 * lens, and from it a long cone of light sweeping to and fro over the ground. Alarmed, the lens and the light go red and
 * pulse.
 */
public final class SentryRenderer extends EntityRenderer<Sentry, SentryRenderer.State> {
	private static final float MIDDLE = 0.55F;

	public static final class State extends EntityRenderState {
		int id;
		float time;
		boolean alarmed;
		float hurt;
		float dying;
		final Vector3f lens = new Vector3f(0, 0, 1);
		boolean pool;
		final Vector3f poolAt = new Vector3f();
		float poolDistance;
	}

	public SentryRenderer(final EntityRendererProvider.Context context) {
		super(context);
		this.shadowRadius = 0.3F;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected AABB getBoundingBoxForCulling(final Sentry entity, final float partial) {
		// (its light reaches far out of its box)
		return super.getBoundingBoxForCulling(entity, partial).inflate(Sentry.REACH);
	}

	@Override
	public void extractRenderState(final Sentry entity, final State state, final float partial) {
		super.extractRenderState(entity, state, partial);
		state.id = entity.getId();
		state.time = (entity.tickCount + partial) / 20.0F;
		state.alarmed = entity.alarmed() > 0;
		state.hurt = entity.hurtTime > 0 ? (entity.hurtTime - partial) / 10.0F : 0.0F;
		state.dying = entity.deathTime > 0 ? Math.min(1.0F, (entity.deathTime + partial) / 20.0F) : 0.0F;
		final Vec3 lens = Sentry.lens(Mth.rotLerp(partial, entity.yRotO, entity.getYRot()), entity.level().getGameTime(), entity.getId(), partial);
		state.lens.set((float) lens.x, (float) lens.y, (float) lens.z);
		// where its light lands: a pool of light on the ground
		final Vec3 base = entity.getPosition(partial);
		final Vec3 from = base.add(0.0, MIDDLE + 0.05 * Math.sin(state.time * 1.2F + state.id), 0.0).add(lens.scale(0.42));
		final BlockHitResult hit = entity.level().clip(new ClipContext(from, from.add(lens.scale(Sentry.REACH)), ClipContext.Block.VISUAL,
			ClipContext.Fluid.ANY, entity));
		state.pool = hit.getType() == HitResult.Type.BLOCK && hit.getDirection() == Direction.UP;
		if (state.pool) {
			final Vec3 at = hit.getLocation().subtract(base);
			state.poolAt.set((float) at.x, (float) at.y + 0.03F, (float) at.z);
			state.poolDistance = (float) hit.getLocation().distanceTo(from);
		}
	}

	@Override
	public void submit(final State state, final PoseStack poseStack, final SubmitNodeCollector collector, final CameraRenderState camera) {
		super.submit(state, poseStack, collector, camera);
		if (state.isInvisible) {
			return;
		}
		final float t = state.time;
		final int light = state.lightCoords;
		final float fade = 1.0F - state.dying;
		final int lensColor = state.alarmed ? 0xFF4040 : 0xE8FFFF;
		final float pulse = state.alarmed ? 0.65F + 0.35F * (float) Math.sin(t * 18.0F) : 0.9F + 0.1F * (float) Math.sin(t * 2.0F);
		if (state.pool) {
			final float r = 1.1F * state.poolDistance * (float) Math.tan(Math.toRadians(Sentry.WIDE));
			final float alpha = (state.alarmed ? 0.6F : 0.48F) * pulse * fade * Math.clamp(1.3F - state.poolDistance / (float) Sentry.REACH, 0.0F, 1.0F);
			collector.submitCustomGeometry(poseStack, RenderTypes.lightning(), (pose, buffer) ->
				pool(pose, buffer, state.poolAt, state.lens, r, BloomDraw.mix(lensColor, 0xFFFFFF, 0.3F), alpha));
		}
		poseStack.pushPose();
		poseStack.translate(0.0F, MIDDLE + 0.05F * (float) Math.sin(t * 1.2F + state.id), 0.0F);
		// the plates, each turning its own way
		final float[] heights = {-0.28F, 0.0F, 0.28F};
		final float[] sizes = {0.3F, 0.42F, 0.3F};
		final float[] speeds = {0.5F, -0.32F, 0.7F};
		for (int i = 0; i < 3; i++) {
			poseStack.pushPose();
			poseStack.translate(0.0F, heights[i], 0.0F);
			poseStack.rotate(Axis.YP.rotation(t * speeds[i] + i));
			final float s = sizes[i];
			final int plate = BloomDraw.mix(0x1A2530, 0xFF6060, state.hurt * 0.5F);
			Outlines.submit(collector, poseStack, RenderTypes.entityTranslucent(CloudDraw.WHITE), state.outlineColor, (pose, buffer) ->
				BloomDraw.cube(pose, buffer, 0.0F, 0.0F, 0.0F, s, 0.045F, s, 0xFF000000 | plate, light, OverlayTexture.NO_OVERLAY));
			collector.submitCustomGeometry(poseStack, RenderTypes.lightning(), (pose, buffer) -> {
				for (int c = 0; c < 4; c++) {
					BloomDraw.glow(pose, buffer, (c & 1) == 0 ? -s : s, 0.0F, (c & 2) == 0 ? -s : s, 0.03F, 0.03F, 0.03F,
						BloomDraw.argb(0.6F * fade * (state.alarmed ? pulse : 1.0F), state.alarmed ? 0xFF4040 : 0x5CF2E8));
				}
			});
			poseStack.popPose();
		}
		// the column and the lens
		Outlines.submit(collector, poseStack, RenderTypes.entityTranslucent(CloudDraw.WHITE), state.outlineColor, (pose, buffer) -> {
			BloomDraw.cube(pose, buffer, 0.0F, 0.0F, 0.0F, 0.11F, 0.36F, 0.11F, 0xFF0B1E2D, light, OverlayTexture.NO_OVERLAY);
			final Vector3f at = new Vector3f(state.lens).mul(0.3F);
			BloomDraw.cube(pose, buffer, at.x, at.y, at.z, 0.12F, 0.12F, 0.12F, 0xFF2A3A46, light, OverlayTexture.NO_OVERLAY);
		});
		collector.submitCustomGeometry(poseStack, RenderTypes.lightning(), (pose, buffer) -> {
			final Vector3f at = new Vector3f(state.lens).mul(0.42F);
			BloomDraw.glow(pose, buffer, at.x, at.y, at.z, 0.075F, 0.075F, 0.075F, BloomDraw.argb(0.95F * pulse * fade, lensColor));
			BloomDraw.glow(pose, buffer, at.x, at.y, at.z, 0.18F, 0.18F, 0.18F, BloomDraw.argb(0.2F * pulse * fade, lensColor));
			// its light
			final float far = (float) Sentry.REACH;
			final float wide = (float) Math.tan(Math.toRadians(Sentry.WIDE)) * far;
			BloomDraw.cone(pose, buffer, at, state.lens, far, 0.08F, wide, BloomDraw.argb(0.2F * pulse * fade, lensColor),
				BloomDraw.argb(0.0F, lensColor), 24);
			BloomDraw.cone(pose, buffer, at, state.lens, far * 0.8F, 0.05F, wide * 0.45F, BloomDraw.argb(0.16F * pulse * fade, BloomDraw.mix(lensColor, 0xFFFFFF, 0.4F)),
				BloomDraw.argb(0.0F, lensColor), 20);
			// motes drifting in its light
			final Vector3f u = Math.abs(state.lens.y) < 0.9F ? new Vector3f(state.lens).cross(0, 1, 0).normalize() : new Vector3f(state.lens).cross(1, 0, 0).normalize();
			final Vector3f v = new Vector3f(state.lens).cross(u).normalize();
			final float reach = state.pool ? Math.min(far, state.poolDistance) : far;
			for (int i = 0; i < 14; i++) {
				final float k = (BloomDraw.hash(state.id, i) + t * 0.035F) % 1.0F;
				final float d = 0.8F + k * (reach - 1.0F);
				final float ang = BloomDraw.hash(state.id, i + 31) * 6.283F + t * 0.3F * (i % 2 == 0 ? 1.0F : -1.0F);
				final float rad = BloomDraw.hash(state.id, i + 57) * 0.8F * d * (float) Math.tan(Math.toRadians(Sentry.WIDE));
				final float px = at.x + state.lens.x * d + (u.x * (float) Math.cos(ang) + v.x * (float) Math.sin(ang)) * rad;
				final float py = at.y + state.lens.y * d + (u.y * (float) Math.cos(ang) + v.y * (float) Math.sin(ang)) * rad;
				final float pz = at.z + state.lens.z * d + (u.z * (float) Math.cos(ang) + v.z * (float) Math.sin(ang)) * rad;
				final float a = 0.6F * pulse * fade * (1.0F - k) * Math.min(1.0F, k * 6.0F);
				BloomDraw.glow(pose, buffer, px, py, pz, 0.022F, 0.022F, 0.022F, BloomDraw.argb(a, BloomDraw.mix(lensColor, 0xFFFFFF, 0.5F)));
			}
		});
		poseStack.popPose();
	}

	/** A soft oval of light on the ground where its light lands (longer the lower the light comes in). */
	private static void pool(final PoseStack.Pose pose, final com.mojang.blaze3d.vertex.VertexConsumer buffer, final Vector3f at, final Vector3f dir, final float r,
		final int rgb, final float alpha) {
		final Vector3f along = new Vector3f(dir.x, 0.0F, dir.z);
		if (along.lengthSquared() < 1.0E-4F) {
			along.set(1.0F, 0.0F, 0.0F);
		}
		along.normalize();
		final Vector3f side = new Vector3f(-along.z, 0.0F, along.x);
		final float down = Math.max(0.3F, -dir.y);
		final float major = Math.min(r / down, r * 3.0F);
		final float[] rings = {0.0F, 0.45F, 1.0F};
		final float[] alphas = {alpha, alpha * 0.55F, 0.0F};
		final int segments = 24;
		final org.joml.Matrix4f m = pose.pose();
		final Vector3f p = new Vector3f();
		for (int ring = 0; ring < 2; ring++) {
			for (int sgm = 0; sgm < segments; sgm++) {
				final double a0 = sgm * Math.PI * 2.0 / segments;
				final double a1 = (sgm + 1) * Math.PI * 2.0 / segments;
				final float[][] quad = {
					corner(at, along, side, major, r, rings[ring], a0), corner(at, along, side, major, r, rings[ring + 1], a0),
					corner(at, along, side, major, r, rings[ring + 1], a1), corner(at, along, side, major, r, rings[ring], a1)};
				final int[] colors = {BloomDraw.argb(alphas[ring], rgb), BloomDraw.argb(alphas[ring + 1], rgb), BloomDraw.argb(alphas[ring + 1], rgb),
					BloomDraw.argb(alphas[ring], rgb)};
				// (both faces, so it shows whichever way it's drawn)
				for (int i = 0; i < 4; i++) {
					m.transformPosition(quad[i][0], quad[i][1], quad[i][2], p);
					buffer.addVertex(p.x, p.y, p.z).setColor(colors[i]);
				}
				for (int i = 3; i >= 0; i--) {
					m.transformPosition(quad[i][0], quad[i][1], quad[i][2], p);
					buffer.addVertex(p.x, p.y, p.z).setColor(colors[i]);
				}
			}
		}
	}

	private static float[] corner(final Vector3f at, final Vector3f along, final Vector3f side, final float major, final float minor, final float k,
		final double angle) {
		final float c = (float) Math.cos(angle) * major * k;
		final float s = (float) Math.sin(angle) * minor * k;
		return new float[] {at.x + along.x * c + side.x * s, at.y, at.z + along.z * c + side.z * s};
	}
}
