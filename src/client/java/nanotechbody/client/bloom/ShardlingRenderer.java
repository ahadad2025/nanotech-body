package nanotechbody.client.bloom;

import com.mojang.blaze3d.vertex.PoseStack;
import nanotechbody.bloom.Shardling;
import nanotechbody.client.cloud.CloudDraw;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A Shardling (1.19.5): eight long violet crystal shards standing out from a small dark core in a slowly turning star.
 * Aiming, they swing round into a tight bundle pointing at its target, a thin red line reaching out ahead of them; bare,
 * the core wobbles and sparks while the shards grow back.
 */
public final class ShardlingRenderer extends EntityRenderer<Shardling, ShardlingRenderer.State> {
	private static final int VIOLET = 0x9C7CFF;
	private static final int VIOLET_LIGHT = 0xD9C6FF;
	private static final int VIOLET_DEEP = 0x6A4FD8;
	private static final float MIDDLE = 0.4F;
	private static final float[][] STAR = {{1, 1, 1}, {1, 1, -1}, {1, -1, 1}, {1, -1, -1}, {-1, 1, 1}, {-1, 1, -1}, {-1, -1, 1}, {-1, -1, -1}};

	public static final class State extends EntityRenderState {
		int id;
		float time;
		byte mode;
		float aimed;
		float grown;
		float hurt;
		float dying;
		final Vector3f toTarget = new Vector3f(0, 0, 1);
		boolean hasTarget;
	}

	public ShardlingRenderer(final EntityRendererProvider.Context context) {
		super(context);
		this.shadowRadius = 0.25F;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected AABB getBoundingBoxForCulling(final Shardling entity, final float partial) {
		return super.getBoundingBoxForCulling(entity, partial).inflate(entity.state() == Shardling.AIMING ? 12.0 : 0.6);
	}

	@Override
	public void extractRenderState(final Shardling entity, final State state, final float partial) {
		super.extractRenderState(entity, state, partial);
		state.id = entity.getId();
		state.time = (entity.tickCount + partial) / 20.0F;
		state.mode = entity.state();
		state.aimed = entity.aimed(partial);
		state.grown = state.mode == Shardling.BARE ? Math.clamp((entity.stateTicks() + partial - 30.0F) / 30.0F, 0.0F, 1.0F) : 1.0F;
		state.hurt = entity.hurtTime > 0 ? (entity.hurtTime - partial) / 10.0F : 0.0F;
		state.dying = entity.deathTime > 0 ? Math.min(1.0F, (entity.deathTime + partial) / 20.0F) : 0.0F;
		state.hasTarget = false;
		final int id = entity.targetId();
		if (id >= 0) {
			final Entity target = entity.level().getEntity(id);
			if (target != null) {
				final Vec3 from = entity.getPosition(partial).add(0.0, MIDDLE, 0.0);
				final Vec3 to = target.getPosition(partial).add(0.0, target.getBbHeight() * 0.7, 0.0).subtract(from);
				if (to.lengthSqr() > 1.0E-4) {
					final Vec3 n = to.normalize();
					state.toTarget.set((float) n.x, (float) n.y, (float) n.z);
					state.hasTarget = true;
				}
			}
		}
	}

	@Override
	public void submit(final State state, final PoseStack poseStack, final SubmitNodeCollector collector, final CameraRenderState camera) {
		super.submit(state, poseStack, collector, camera);
		if (state.isInvisible) {
			return;
		}
		final float t = state.time;
		final boolean bare = state.mode == Shardling.BARE;
		final float wobble = bare ? 0.12F : 0.02F;
		final float spin = t * 0.6F;
		final float fade = 1.0F - state.dying;
		final int light = state.lightCoords;
		poseStack.pushPose();
		poseStack.translate(0.0F, MIDDLE, 0.0F);
		// the shards' ways: the star, turning; aiming, swung toward the target
		final Vector3f[] ways = new Vector3f[STAR.length];
		final Quaternionf turn = new Quaternionf().rotateY(spin).rotateX(0.3F * (float) Math.sin(t * 0.4F));
		for (int i = 0; i < STAR.length; i++) {
			final Vector3f way = new Vector3f(STAR[i][0], STAR[i][1], STAR[i][2]).normalize().rotate(turn);
			if (state.hasTarget && state.aimed > 0.0F) {
				// a tight bundle round the line to the target
				final Vector3f bundle = new Vector3f(state.toTarget).add(new Vector3f(way).mul(0.18F)).normalize();
				way.lerp(bundle, state.aimed * state.aimed * (3.0F - 2.0F * state.aimed)).normalize();
			}
			ways[i] = way;
		}
		final float length = 0.42F * state.grown * (1.0F + 0.25F * state.dying);
		final float wx = wobble * (float) Math.sin(t * 17.0F);
		final float wz = wobble * (float) Math.cos(t * 13.0F);
		Outlines.submit(collector, poseStack, RenderTypes.entityTranslucent(CloudDraw.WHITE), state.outlineColor, (pose, buffer) -> {
			// the core
			BloomDraw.cube(pose, buffer, wx, 0.0F, wz, 0.13F, 0.13F, 0.13F, 0xFF000000 | BloomDraw.mix(0x0B1E2D, 0xFF6060, state.hurt * 0.6F), light,
				OverlayTexture.NO_OVERLAY);
			if (length > 0.01F) {
				// each shard a tapering crystal (turned to show an edge), a little lit from within, its tip bright
				final int lit = (light & 0xFFFF0000) | Math.max(light & 0xFFFF, 0xA0);
				final int hurt = BloomDraw.mix(VIOLET_DEEP, 0xFFFFFF, state.hurt * 0.4F);
				for (Vector3f way : ways) {
					final PoseStack.Pose shard = pose.copy();
					shard.rotate(new Quaternionf().rotationTo(0.0F, 1.0F, 0.0F, way.x, way.y, way.z).rotateY(0.785F));
					BloomDraw.cube(shard, buffer, 0.0F, 0.12F + length * 0.25F, 0.0F, 0.05F, length * 0.25F, 0.05F, BloomDraw.argb(0.92F * fade, hurt), lit,
						OverlayTexture.NO_OVERLAY);
					BloomDraw.cube(shard, buffer, 0.0F, 0.12F + length * 0.675F, 0.0F, 0.035F, length * 0.175F, 0.035F,
						BloomDraw.argb(0.9F * fade, BloomDraw.mix(VIOLET, 0xFFFFFF, state.hurt * 0.4F)), lit, OverlayTexture.NO_OVERLAY);
					BloomDraw.cube(shard, buffer, 0.0F, 0.12F + length * 0.925F, 0.0F, 0.02F, length * 0.075F, 0.02F,
						BloomDraw.argb(0.95F * fade, VIOLET_LIGHT), 0xF000F0, OverlayTexture.NO_OVERLAY);
				}
			}
		});
		collector.submitCustomGeometry(poseStack, RenderTypes.lightning(), (pose, buffer) -> {
			final float pulse = bare ? 0.6F + 0.4F * (float) Math.sin(t * 25.0F) : 0.7F + 0.3F * (float) Math.sin(t * 3.0F);
			// a halo round the core (round its wobble too): violet, or hot while it's bare
			BloomDraw.glow(pose, buffer, wx, 0.0F, wz, 0.165F, 0.165F, 0.165F, BloomDraw.argb((bare ? 0.32F : 0.2F) * pulse * fade, bare ? 0xFF8F6F : VIOLET_LIGHT));
			if (length > 0.01F) {
				for (Vector3f way : ways) {
					final Vector3f a = new Vector3f(way).mul(0.14F);
					final Vector3f b = new Vector3f(way).mul(0.12F + length * 0.95F);
					BloomDraw.line(pose, buffer, a, b, 0.016F, BloomDraw.argb((0.45F + 0.45F * state.aimed) * fade, VIOLET_LIGHT));
					// a glint at the tip
					final Vector3f tip = new Vector3f(way).mul(0.12F + length);
					BloomDraw.glow(pose, buffer, tip.x, tip.y, tip.z, 0.035F, 0.035F, 0.035F, BloomDraw.argb((0.35F + 0.5F * state.aimed) * fade, VIOLET_LIGHT));
				}
			}
			if (state.hasTarget && state.aimed > 0.0F) {
				// the line it's aiming along
				final Vector3f a = new Vector3f(state.toTarget).mul(0.6F);
				final Vector3f b = new Vector3f(state.toTarget).mul(0.6F + 10.0F * state.aimed);
				BloomDraw.line(pose, buffer, a, b, 0.008F, BloomDraw.argb(0.35F * state.aimed, 0xFF4040));
				BloomDraw.glow(pose, buffer, 0.0F, 0.0F, 0.0F, 0.2F, 0.2F, 0.2F, BloomDraw.argb(0.12F * state.aimed, 0xFF6060));
			}
			if (bare) {
				// sparks off the bare core
				for (int i = 0; i < 4; i++) {
					final float k = (t * 3.0F + BloomDraw.hash(state.id, i)) % 1.0F;
					final float ang = BloomDraw.hash(state.id, i + 7) * 6.28F + (int) (t * 3.0F + BloomDraw.hash(state.id, i)) * 2.1F;
					final float r = 0.15F + 0.35F * k;
					BloomDraw.glow(pose, buffer, (float) Math.cos(ang) * r, 0.1F * (float) Math.sin(ang * 1.7F) + k * 0.1F, (float) Math.sin(ang) * r,
						0.018F, 0.018F, 0.018F, BloomDraw.argb(0.8F * (1.0F - k), 0xFFC07A));
				}
			}
		});
		poseStack.popPose();
	}
}
