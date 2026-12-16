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
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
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
			// (1.17.0) one rippling surface of water over the whole shape, instead of a clump of flat blue boxes in every
			// block: only the outside faces, each a fine grid whose points sway together (shared corners sway alike, so
			// the surface never cracks), lighter on top and darker underneath, with a slow sheen moving across it, a cyan
			// glint of nanites now and then, and drops falling from underneath while it's held
			final java.util.Set<Long> inShape = new java.util.HashSet<>();
			for (BlockPos b : blocks) {
				inShape.add(b.asLong());
			}
			final Matrix4f m = pose.pose();
			final Vector3f at = new Vector3f();
			final Vector3f up = new Vector3f();
			pose.transformNormal(0.0F, 1.0F, 0.0F, up);
			final int overlay = net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY;
			final float[] corner = new float[3];
			for (int i = 0; i < blocks.size(); i++) {
				final BlockPos b = blocks.get(i);
				for (Direction face : FACES) {
					if (inShape.contains(b.relative(face).asLong())) {
						continue; // water on that side: not the surface
					}
					final float shadeBy = face == Direction.UP ? 1.2F : face == Direction.DOWN ? 0.75F : 0.95F;
					final Direction ua = face.getAxis() == Direction.Axis.X ? Direction.SOUTH : Direction.EAST;
					final Direction va = face.getAxis() == Direction.Axis.Y ? Direction.SOUTH : Direction.UP;
					for (int gu = 0; gu < GRID; gu++) {
						for (int gv = 0; gv < GRID; gv++) {
							for (int k = 0; k < 4; k++) {
								// (a quad's corners, wound the same way for every face)
								final int cu = gu + (k == 1 || k == 2 ? 1 : 0);
								final int cv = gv + (k >= 2 ? 1 : 0);
								final float fu = (float) cu / GRID - 0.5F;
								final float fv = (float) cv / GRID - 0.5F;
								corner[0] = b.getX() + face.getStepX() * 0.5F + ua.getStepX() * fu + va.getStepX() * fv;
								corner[1] = b.getY() + face.getStepY() * 0.5F + ua.getStepY() * fu + va.getStepY() * fv;
								corner[2] = b.getZ() + face.getStepZ() * 0.5F + ua.getStepZ() * fu + va.getStepZ() * fv;
								final float x = corner[0];
								final float y = corner[1];
								final float z = corner[2];
								final float sx = (x + SWAY * Mth.sin(t * 2.1F + y * 1.7F + z * 1.3F + state.seed)) * squeeze;
								final float sy = (y + SWAY * Mth.sin(t * 2.5F + x * 1.5F + z * 1.1F + state.seed * 0.7F)) * squeeze;
								final float sz = (z + SWAY * Mth.sin(t * 1.9F + x * 1.2F + y * 1.6F + state.seed * 1.3F)) * squeeze;
								final float sheen = Mth.sin(t * 1.4F + x * 0.8F - z * 0.6F + y * 0.5F);
								final float shine = sheen > 0.0F ? sheen * sheen * sheen * sheen * sheen * sheen : 0.0F;
								final int color = lighten(shade(WATER, shadeBy), shine * 0.7F);
								m.transformPosition(sx, sy, sz, at);
								buffer.addVertex(at.x, at.y, at.z, color, 0.5F, 0.5F, overlay, light, up.x, up.y, up.z);
							}
						}
					}
				}
				// a glint of nanites now and then, just inside the water
				if (i % 5 == (int) (t * 3.0F) % 5) {
					CubeBatch.of(pose).cube(buffer, b.getX() * squeeze, (b.getY() + 0.1F * Mth.sin(t * 3.0F + i)) * squeeze, b.getZ() * squeeze, 0.05F,
						GLINT, 0x00F000F0, overlay, false);
				}
				// held, drops fall from its underside
				if (!state.thrown && !inShape.contains(b.below().asLong()) && i % 3 == 0) {
					final float fall = (t * 0.8F + i * 0.37F) % 1.0F;
					final int drop = (int) (0xC0 * (1.0F - fall)) << 24 | (WATER & 0x00FFFFFF);
					CubeBatch.of(pose).cube(buffer, b.getX() + 0.18F * Mth.sin(i * 2.3F), b.getY() - 0.5F - fall * 1.3F, b.getZ() + 0.18F * Mth.cos(i * 1.7F),
						0.035F, drop, light, overlay, true);
				}
			}
		});
	}

	/** Each outside face of the water is cut into GRID by GRID pieces, so it can ripple; how far its points sway (blocks). */
	private static final int GRID = 4;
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
}
