package nanotechbody.client.water;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import nanotechbody.client.cloud.CloudDraw;
import nanotechbody.client.seed.CubeBatch;
import nanotechbody.water.HeldWater;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;

/**
 * Water held together by nanites (see HeldWater): every block of its shape a wobbling clump of water cubes, see-through
 * and rippling, with a cyan glint of nanites here and there. It's drawn where it floats (smoothly); set, it lands in
 * the blocks around that spot.
 */
public final class HeldWaterRenderer extends EntityRenderer<HeldWater, HeldWaterRenderer.State> {
	/** Water blue (the game's own, more or less), see-through; the glints' cyan. */
	private static final int WATER = 0xB03C78E6;
	private static final int GLINT = 0xE0A0F8FF;

	public static final class State extends EntityRenderState {
		List<BlockPos> blocks = List.of();
		float seconds;
		int seed;
		boolean thrown;
	}

	public HeldWaterRenderer(final EntityRendererProvider.Context context) {
		super(context);
		this.shadowRadius = 0.0F;
	}

	@Override
	protected net.minecraft.world.phys.AABB getBoundingBoxForCulling(final HeldWater entity, final float partialTicks) {
		return super.getBoundingBoxForCulling(entity, partialTicks).inflate(7.0);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(final HeldWater entity, final State state, final float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.blocks = entity.blocks();
		state.seconds = (entity.tickCount + partialTicks) / 20.0F;
		state.seed = entity.getId();
		state.thrown = entity.mode() == HeldWater.THROWN;
	}

	@Override
	public void submit(final State state, final PoseStack poseStack, final SubmitNodeCollector collector, final CameraRenderState camera) {
		super.submit(state, poseStack, collector, camera);
		final List<BlockPos> blocks = state.blocks;
		final float t = state.seconds;
		// thrown, it pulls in a little (a ball of water flying); held, it shows the shape it'll be set in
		final float squeeze = state.thrown ? 0.6F : 1.0F;
		final int light = state.lightCoords;
		collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(CloudDraw.WHITE), (pose, buffer) -> {
			final CubeBatch cubes = CubeBatch.of(pose);
			for (int i = 0; i < blocks.size(); i++) {
				final BlockPos b = blocks.get(i);
				// each block a clump of 8 cubes, wobbling a little out of step with each other
				for (int k = 0; k < 8; k++) {
					final float phase = (i * 8 + k) * 0.37F + state.seed;
					final float wobble = 0.04F * Mth.sin(t * 3.1F + phase);
					final float x = (b.getX() + ((k & 1) == 0 ? -0.25F : 0.25F)) * squeeze + wobble;
					final float y = (b.getY() + ((k & 2) == 0 ? -0.25F : 0.25F)) * squeeze + 0.04F * Mth.sin(t * 2.3F + phase * 1.7F);
					final float z = (b.getZ() + ((k & 4) == 0 ? -0.25F : 0.25F)) * squeeze - wobble;
					final float ripple = 0.5F + 0.5F * Mth.sin(t * 2.0F + (b.getX() + b.getZ()) * 0.9F + b.getY() * 0.6F);
					final int color = shade(WATER, 0.85F + 0.25F * ripple);
					cubes.cube(buffer, x, y, z, 0.26F, color, light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, true);
					if ((i * 8 + k) % 23 == (int) (t * 4.0F) % 23) {
						cubes.cube(buffer, x, y + 0.02F, z, 0.06F, GLINT, 0x00F000F0, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, false);
					}
				}
			}
		});
	}

	private static int shade(final int argb, final float by) {
		final int r = Math.min(255, (int) (((argb >> 16) & 0xFF) * by));
		final int g = Math.min(255, (int) (((argb >> 8) & 0xFF) * by));
		final int b = Math.min(255, (int) ((argb & 0xFF) * by));
		return argb & 0xFF000000 | r << 16 | g << 8 | b;
	}
}
