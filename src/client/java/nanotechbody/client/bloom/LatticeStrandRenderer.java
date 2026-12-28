package nanotechbody.client.bloom;

import nanotechbody.NanoMath;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.Map;
import nanotechbody.bloom.LatticeStrand;
import nanotechbody.client.cloud.CloudDraw;
import nanotechbody.client.seed.CubeBatch;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

public final class LatticeStrandRenderer extends EntityRenderer<LatticeStrand, LatticeStrandRenderer.State> {
	private static final int[] DARK = new int[]{-13946568, -13222586, -14670549, -11906210};
	private static final int CYAN = -10685720;
	private static final int BRIGHT = -1507329;
	private static final int FULL_BRIGHT = 15728880;
	private static final float STEP = 0.16F;
	private static final float HALF = 0.036F;
	private final Map<Integer, float[]> seen = new HashMap<>();

	public LatticeStrandRenderer(final Context context) {
		super(context);
		this.shadowRadius = 0.0F;
	}

	protected AABB getBoundingBoxForCulling(final LatticeStrand entity, final float partialTicks) {
		Direction way = entity.way();
		return super.getBoundingBoxForCulling(entity, partialTicks)
			.expandTowards(way.getStepX() * entity.far(), way.getStepY() * entity.far(), way.getStepZ() * entity.far())
			.inflate(1.0);
	}

	public LatticeStrandRenderer.State createRenderState() {
		return new LatticeStrandRenderer.State();
	}

	public void extractRenderState(final LatticeStrand entity, final LatticeStrandRenderer.State state, final float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.way = entity.way();
		state.far = entity.far();
		state.power = entity.power();
		state.seconds = (entity.tickCount + partialTicks) / 20.0F;
		if (this.seen.size() > 256) {
			this.seen.clear();
		}

		float[] was = this.seen.computeIfAbsent(entity.getId(), id -> new float[]{1.0F, entity.far() * 0.5F, state.seconds});
		float t = NanoMath.clamp(state.seconds - was[2], 0.0F, 0.2F);
		was[2] = state.seconds;
		if (entity.cut() >= 0.0F) {
			was[0] = Math.min(1.0F, was[0] + t * 7.0F);
			was[1] = entity.cut() > 0.0F ? entity.cut() : was[1];
		} else {
			was[0] = Math.max(0.0F, was[0] - t * 4.0F);
		}

		state.loose = was[0];
		state.cut = was[1];
	}

	public void submit(final LatticeStrandRenderer.State state, final PoseStack poseStack, final SubmitNodeCollector collector, final CameraRenderState camera) {
		super.submit(state, poseStack, collector, camera);
		if (state.far >= 2) {
			int light = state.lightCoords;
			int overlay = OverlayTexture.NO_OVERLAY;
			collector.submitCustomGeometry(
				poseStack,
				RenderTypes.entityCutout(CloudDraw.WHITE),
				(pose, buffer) -> {
					CubeBatch batch = CubeBatch.of(pose);
					Direction way = state.way;
					Direction side = way.getAxis() == Axis.Y ? Direction.EAST : way.getClockWise();
					boolean upright = way.getAxis() == Axis.Y;
					float first = 0.5F;
					float length = state.far - 1.0F;
					int cubes = Math.max(2, Math.round(length / 0.16F));
					float loose = state.loose * state.loose * (3.0F - 2.0F * state.loose);

					for (int k = 0; k <= cubes; k++) {
						float s = 0.5F + length * k / cubes;
						float along = length * k / cubes;
						float reach = Math.min(1.0F, Math.min(along, length - along) * 2.0F);
						float a = 0.03F * reach * Mth.sin(state.seconds * 1.7F + s * 1.9F);
						float h = 0.03F * reach * Mth.sin(state.seconds * 1.3F + s * 2.3F + 1.0F);
						float at = s;
						if (loose > 0.0F) {
							boolean near = s < state.cut;
							float from = near ? s - 0.5F : 0.5F + length - s;
							float keeps = Math.min(from, 0.9F + 0.1F * from);
							float hangs = from <= 0.0F ? 0.0F : Mth.sin(Math.min(1.0F, from) * 1.3F);
							float to = near ? 0.5F + keeps * (1.0F - 0.75F * hangs) : 0.5F + length - keeps * (1.0F - 0.75F * hangs);
							at = Mth.lerp(loose, s, to);
							h -= upright ? 0.0F : loose * hangs * keeps * 0.8F;
							a += loose * 0.12F * hangs * Mth.sin(state.seconds * 2.6F + (near ? 0.0F : 2.0F));
						}

						float bead = (state.seconds * 6.0F - s * 0.7F) % 2.6F;
						boolean lit = state.power > 0 && loose < 0.5F;
						int color = lit
							? ((bead < 0.0F ? bead + 2.6F : bead) < 0.45F ? -1507329 : -10685720)
							: (k % 7 == 3 ? -10685720 : DARK[(k * 31 + 7 & 2147483647) % 4]);
						float half = 0.036F * (lit && color == -1507329 ? 1.5F : 1.0F);
						batch.cube(
							buffer,
							way.getStepX() * at + side.getStepX() * a,
							way.getStepY() * at + (upright ? 0.0F : h),
							way.getStepZ() * at + side.getStepZ() * a + (upright ? h : 0.0F),
							half,
							color,
							!lit && color != -10685720 ? light : 15728880,
							overlay,
							!lit
						);
					}
				}
			);
		}
	}

	public static final class State extends EntityRenderState {
		Direction way = Direction.NORTH;
		int far;
		int power;
		float cut;
		float seconds;
		float loose;
	}
}
