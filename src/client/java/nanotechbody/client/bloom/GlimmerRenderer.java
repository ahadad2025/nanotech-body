package nanotechbody.client.bloom;

import com.mojang.blaze3d.vertex.PoseStack;
import nanotechbody.bloom.Glimmer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.AABB;

/**
 * A Glimmer (1.19.5): seven tiny glowing cubes, one at the middle and six circling it each on its own tilt, in a soft
 * glow that breathes; cyan, gold or rose.
 */
public final class GlimmerRenderer extends EntityRenderer<Glimmer, GlimmerRenderer.State> {
	private static final int[] COLORS = {0x5CF2E8, 0xFFC857, 0xFF8FC0};

	public static final class State extends EntityRenderState {
		int id;
		float time;
		int color;
		float dying;
	}

	public GlimmerRenderer(final EntityRendererProvider.Context context) {
		super(context);
		this.shadowRadius = 0.0F;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected AABB getBoundingBoxForCulling(final Glimmer entity, final float partial) {
		return super.getBoundingBoxForCulling(entity, partial).inflate(0.5);
	}

	@Override
	public void extractRenderState(final Glimmer entity, final State state, final float partial) {
		super.extractRenderState(entity, state, partial);
		state.id = entity.getId();
		state.time = (entity.tickCount + partial) / 20.0F;
		state.color = COLORS[Math.clamp(entity.variant(), 0, COLORS.length - 1)];
		state.dying = entity.deathTime > 0 ? Math.min(1.0F, (entity.deathTime + partial) / 20.0F) : 0.0F;
	}

	@Override
	public void submit(final State state, final PoseStack poseStack, final SubmitNodeCollector collector, final CameraRenderState camera) {
		super.submit(state, poseStack, collector, camera);
		if (state.isInvisible) {
			return;
		}
		final float t = state.time;
		final float breathe = 0.75F + 0.25F * (float) Math.sin(t * 2.6F + state.id);
		final float fade = 1.0F - state.dying;
		final int color = state.color;
		final int hot = BloomDraw.mix(color, 0xFFFFFF, 0.55F);
		Outlines.submit(collector, poseStack, RenderTypes.lightning(), state.outlineColor, (pose, buffer) -> {
			final float y = 0.15F;
			BloomDraw.glow(pose, buffer, 0.0F, y, 0.0F, 0.034F, 0.034F, 0.034F, BloomDraw.argb(0.95F * breathe * fade, hot));
			for (int i = 0; i < 6; i++) {
				final float tilt = BloomDraw.hash(state.id, i) * 3.0F;
				final float speed = 1.6F + 1.4F * BloomDraw.hash(state.id, i + 10);
				final float a = t * speed + i * 1.047F;
				final float r = 0.085F + 0.025F * (float) Math.sin(t * 1.3F + i) + 0.25F * state.dying;
				final float x = (float) Math.cos(a) * r;
				final float z = (float) Math.sin(a) * r;
				final float yy = y + (float) Math.sin(a + tilt) * r * 0.6F;
				BloomDraw.glow(pose, buffer, x, yy, z, 0.02F, 0.02F, 0.02F, BloomDraw.argb(0.85F * breathe * fade, color));
			}
			// its soft glow
			BloomDraw.glow(pose, buffer, 0.0F, y, 0.0F, 0.11F, 0.11F, 0.11F, BloomDraw.argb(0.16F * breathe * fade, color));
			BloomDraw.glow(pose, buffer, 0.0F, y, 0.0F, 0.2F, 0.2F, 0.2F, BloomDraw.argb(0.06F * breathe * fade, color));
		});
	}
}
