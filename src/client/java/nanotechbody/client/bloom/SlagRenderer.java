package nanotechbody.client.bloom;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import nanotechbody.burnt.Slag;
import nanotechbody.client.cloud.CloudDraw;
import nanotechbody.client.look.SoftLight;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;

public final class SlagRenderer extends EntityRenderer<Slag, SlagRenderer.State> {
	public SlagRenderer(final Context context) {
		super(context);
	}

	public SlagRenderer.State createRenderState() {
		return new SlagRenderer.State();
	}

	public void extractRenderState(final Slag entity, final SlagRenderer.State state, final float partial) {
		super.extractRenderState(entity, state, partial);
		state.turn = (entity.tickCount + partial) * 0.5F + entity.getId();
	}

	public void submit(final SlagRenderer.State state, final PoseStack poseStack, final SubmitNodeCollector collector, final CameraRenderState camera) {
		super.submit(state, poseStack, collector, camera);
		poseStack.pushPose();
		poseStack.translate(0.0F, 0.15F, 0.0F);
		poseStack.rotate(Axis.YP.rotation(state.turn));
		poseStack.rotate(Axis.XP.rotation(state.turn * 0.7F));
		Outlines.submit(collector, poseStack, RenderTypes.entityCutout(CloudDraw.WHITE), state.outlineColor, (pose, buffer) -> {
			BloomDraw.cube(pose, buffer, 0.0F, 0.0F, 0.0F, 0.1F, 0.1F, 0.1F, -26066, 15728880, OverlayTexture.NO_OVERLAY);
			BloomDraw.cube(pose, buffer, 0.09F, 0.05F, 0.02F, 0.055F, 0.055F, 0.055F, -14246, 15728880, OverlayTexture.NO_OVERLAY);
			BloomDraw.cube(pose, buffer, -0.08F, -0.04F, 0.05F, 0.06F, 0.06F, 0.06F, -2534374, 15728880, OverlayTexture.NO_OVERLAY);
			BloomDraw.cube(pose, buffer, 0.03F, -0.08F, -0.07F, 0.05F, 0.05F, 0.05F, -13949918, state.lightCoords, OverlayTexture.NO_OVERLAY);
		});
		collector.submitCustomGeometry(
			poseStack, SoftLight.type(), SoftLight.lit((pose, buffer) -> BloomDraw.glow(pose, buffer, 0.0F, 0.0F, 0.0F, 0.17F, 0.17F, 0.17F, 956267040))
		);
		poseStack.popPose();
	}

	public static final class State extends EntityRenderState {
		float turn;
	}
}
