package nanotechbody.client.bloom;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.mojang.blaze3d.vertex.VertexConsumer;
import nanotechbody.bloom.Searchlight;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.EnergySwirlLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * A Sentry (1.19.5; a blocky model since 1.24.0): a column of dark plates with three plates round it, each turning its
 * own way, lit at the corners; one bright lens on a turning head, and from it a long cone of light sweeping to and fro
 * over the ground. Alarmed, the lens, the lights and the light go red and pulse.
 */
public final class SentryRenderer<T extends Mob & Searchlight> extends MobRenderer<T, SentryRenderer.State, SentryRenderer.Model> {
	private static final Identifier TEXTURE = BloomModels.texture("sentry");
	private static final Identifier GLOW = BloomModels.texture("sentry_glow");
	private static final Identifier ALARM = BloomModels.texture("sentry_alarm_glow");
	private static final Identifier TAME = BloomModels.texture("tame_sentry");
	private static final Identifier TAME_GLOW = BloomModels.texture("tame_sentry_glow");
	private static final float MIDDLE = 0.55F;

	public static final class State extends LivingEntityRenderState {
		int id;
		float time;
		boolean alarmed;
		/** (1.27.0) a Storm Sentry */
		boolean storm;
		boolean tame;
		final Vector3f lens = new Vector3f(0, 0, 1);
		boolean pool;
		final Vector3f poolAt = new Vector3f();
		float poolDistance;
	}

	public static final class Model extends EntityModel<State> {
		private final ModelPart column;
		private final ModelPart[] plates = new ModelPart[3];
		private final ModelPart head;

		public Model(final ModelPart root) {
			super(root);
			this.column = root.getChild("column");
			for (int i = 0; i < 3; i++) {
				this.plates[i] = root.getChild("plate" + i);
			}
			this.head = root.getChild("head");
		}

		@Override
		public void setupAnim(final State state) {
			super.setupAnim(state);
			final float t = state.time;
			final float bob = -16.0F * 0.05F * (float) Math.sin(t * 1.2F + state.id);
			this.column.y += bob;
			this.head.y += bob;
			final float[] speeds = {0.5F, -0.32F, 0.7F};
			for (int i = 0; i < 3; i++) {
				this.plates[i].y += bob;
				this.plates[i].yRot = t * speeds[i] + i;
			}
			// the lens's way (the model's drawn square to the world: see extractRenderState)
			final Vector3f m = new Vector3f(state.lens.x, -state.lens.y, -state.lens.z);
			this.head.xRot = (float) Math.asin(Math.clamp(m.y, -1.0F, 1.0F));
			this.head.yRot = (float) Math.atan2(-m.x, -m.z);
		}
	}

	public SentryRenderer(final Context context) {
		super(context, new SentryRenderer.Model(context.bakeLayer(BloomModels.SENTRY)), 0.3F);
		this.addLayer(
			new BloomGlowLayer<>(this, state -> state.alarmed && state.time * 6.0F % 2.0F < 1.4F ? ALARM : (state.alarmed ? null : (state.tame ? TAME_GLOW : GLOW)))
		);
		this.addLayer(new SentryRenderer.StormLayer(this, new SentryRenderer.Model(context.bakeLayer(BloomModels.SENTRY_STORM))));
	}

	/** (1.27.0) A Storm Sentry's aura: crackling light swirling round it, the way a charged creeper's does. */
	private static final class StormLayer extends net.minecraft.client.renderer.entity.layers.EnergySwirlLayer<State, Model> {
		private static final Identifier SWIRL = BloomModels.texture("storm_swirl");
		private final Model model;

		StormLayer(final net.minecraft.client.renderer.entity.RenderLayerParent<State, Model> parent, final Model model) {
			super(parent);
			this.model = model;
		}

		@Override
		protected boolean isPowered(final State state) {
			return state.storm;
		}

		@Override
		protected float xOffset(final float time) {
			return time * 0.015F;
		}

		@Override
		protected Identifier getTextureLocation() {
			return SWIRL;
		}

		@Override
		protected Model model() {
			return this.model;
		}
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public Identifier getTextureLocation(final State state) {
		return state.tame ? TAME : TEXTURE;
	}

	protected AABB getBoundingBoxForCulling(final T entity, final float partial) {
		return super.getBoundingBoxForCulling(entity, partial).inflate(16.0);
	}

	public void extractRenderState(final T entity, final SentryRenderer.State state, final float partial) {
		super.extractRenderState(entity, state, partial);
		state.bodyRot = 0.0F;
		state.yRot = 0.0F;
		state.xRot = 0.0F;
		state.id = entity.getId();
		state.time = (entity.tickCount + partial) / 20.0F;
		state.alarmed = entity.alarmed() > 0;
		state.storm = entity.storm();
		state.tame = entity.tame();
		Vec3 lens = entity.lensWay(partial);
		state.lens.set((float)lens.x, (float)lens.y, (float)lens.z);
		Vec3 base = entity.getPosition(partial);
		Vec3 from = base.add(0.0, 0.55F + 0.05 * Math.sin(state.time * 1.2F + state.id), 0.0).add(lens.scale(0.42));
		BlockHitResult hit = entity.level().clip(new ClipContext(from, from.add(lens.scale(16.0)), Block.VISUAL, Fluid.ANY, entity));
		state.pool = hit.getType() == Type.BLOCK && hit.getDirection() == Direction.UP;
		if (state.pool) {
			Vec3 at = hit.getLocation().subtract(base);
			state.poolAt.set((float)at.x, (float)at.y + 0.03F, (float)at.z);
			state.poolDistance = (float)hit.getLocation().distanceTo(from);
		}
	}

	public void submit(final SentryRenderer.State state, final PoseStack poseStack, final SubmitNodeCollector collector, final CameraRenderState camera) {
		super.submit(state, poseStack, collector, camera);
		if (!state.isInvisible && !(state.deathTime > 0.0F)) {
			float t = state.time;
			int lensColor = state.alarmed ? 16728128 : (state.tame ? 4646130 : 15269887);
			float pulse = state.alarmed ? 0.65F + 0.35F * (float)Math.sin(t * 18.0F) : 0.9F + 0.1F * (float)Math.sin(t * 2.0F);
			if (state.pool) {
				float r = 1.1F * state.poolDistance * (float)Math.tan(Math.toRadians(17.0));
				float alpha = (state.alarmed ? 0.6F : 0.48F) * pulse * Math.clamp(1.3F - state.poolDistance / 16.0F, 0.0F, 1.0F);
				collector.submitCustomGeometry(
					poseStack,
					RenderTypes.lightning(),
					(pose, buffer) -> pool(pose, buffer, state.poolAt, state.lens, r, BloomDraw.mix(lensColor, 16777215, 0.3F), alpha)
				);
			}

			poseStack.pushPose();
			poseStack.translate(0.0F, 0.55F + 0.05F * (float)Math.sin(t * 1.2F + state.id), 0.0F);
			collector.submitCustomGeometry(
				poseStack,
				RenderTypes.lightning(),
				(pose, buffer) -> {
					Vector3f at = new Vector3f(state.lens).mul(0.4F);
					BloomDraw.glow(pose, buffer, at.x, at.y, at.z, 0.06F, 0.06F, 0.06F, BloomDraw.argb(0.5F * pulse, lensColor));
					float far = 16.0F;
					float wide = (float)Math.tan(Math.toRadians(17.0)) * 16.0F;
					BloomDraw.cone(pose, buffer, at, state.lens, 16.0F, 0.08F, wide, BloomDraw.argb(0.2F * pulse, lensColor), BloomDraw.argb(0.0F, lensColor), 24);
					BloomDraw.cone(
						pose,
						buffer,
						at,
						state.lens,
						12.8F,
						0.05F,
						wide * 0.45F,
						BloomDraw.argb(0.16F * pulse, BloomDraw.mix(lensColor, 16777215, 0.4F)),
						BloomDraw.argb(0.0F, lensColor),
						20
					);
					Vector3f u = Math.abs(state.lens.y) < 0.9F
						? new Vector3f(state.lens).cross(0.0F, 1.0F, 0.0F).normalize()
						: new Vector3f(state.lens).cross(1.0F, 0.0F, 0.0F).normalize();
					Vector3f v = new Vector3f(state.lens).cross(u).normalize();
					float reach = state.pool ? Math.min(16.0F, state.poolDistance) : 16.0F;

					for (int i = 0; i < 14; i++) {
						float k = (BloomDraw.hash(state.id, i) + t * 0.035F) % 1.0F;
						float d = 0.8F + k * (reach - 1.0F);
						float ang = BloomDraw.hash(state.id, i + 31) * 6.283F + t * 0.3F * (i % 2 == 0 ? 1.0F : -1.0F);
						float rad = BloomDraw.hash(state.id, i + 57) * 0.8F * d * (float)Math.tan(Math.toRadians(17.0));
						float px = at.x + state.lens.x * d + (u.x * (float)Math.cos(ang) + v.x * (float)Math.sin(ang)) * rad;
						float py = at.y + state.lens.y * d + (u.y * (float)Math.cos(ang) + v.y * (float)Math.sin(ang)) * rad;
						float pz = at.z + state.lens.z * d + (u.z * (float)Math.cos(ang) + v.z * (float)Math.sin(ang)) * rad;
						float a = 0.6F * pulse * (1.0F - k) * Math.min(1.0F, k * 6.0F);
						BloomDraw.glow(pose, buffer, px, py, pz, 0.022F, 0.022F, 0.022F, BloomDraw.argb(a, BloomDraw.mix(lensColor, 16777215, 0.5F)));
					}
				}
			);
			poseStack.popPose();
		}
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
