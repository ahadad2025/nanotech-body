package nanotechbody.client.bloom;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import nanotechbody.bloom.Tumbler;
import nanotechbody.client.cloud.CloudDraw;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;

/**
 * A Tumbler (1.19.5): a frame of dark nanite cubes along a box's twelve edges, a few corners lit, tumbling over its own
 * edges as it goes (a quarter turn for each width it rolls); inside, its glowing core stays level, and whatever it has
 * gathered turns slowly round it. Sitting, it settles down low; hurt, it flashes.
 */
public final class TumblerRenderer extends EntityRenderer<Tumbler, TumblerRenderer.State> {
	private static final float SIZE = 0.8F;
	private static final int STEEL = 0x2A3A46;
	private static final int STEEL_LIGHT = 0x4C5F6D;
	private final ItemModelResolver items;

	public static final class State extends EntityRenderState {
		int id;
		float time;
		float rolled;
		float yaw;
		boolean sitting;
		boolean baby;
		float hurt;
		final ItemStackRenderState item = new ItemStackRenderState();
		boolean hasItem;
	}

	public TumblerRenderer(final EntityRendererProvider.Context context) {
		super(context);
		this.shadowRadius = 0.4F;
		this.items = context.getItemModelResolver();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(final Tumbler entity, final State state, final float partial) {
		super.extractRenderState(entity, state, partial);
		state.id = entity.getId();
		state.time = (entity.tickCount + partial) / 20.0F;
		state.rolled = Mth.lerp(partial, entity.rolledBefore, entity.rolled);
		state.yaw = Mth.rotLerp(partial, entity.yBodyRotO, entity.yBodyRot);
		state.sitting = entity.isInSittingPose();
		state.baby = entity.isBaby();
		state.hurt = entity.hurtTime > 0 ? (entity.hurtTime - partial) / 10.0F : 0.0F;
		state.hasItem = !entity.shown().isEmpty();
		if (state.hasItem) {
			this.items.updateForNonLiving(state.item, entity.shown(), ItemDisplayContext.GROUND, entity);
		} else {
			state.item.clear();
		}
	}

	@Override
	public void submit(final State state, final PoseStack poseStack, final SubmitNodeCollector collector, final CameraRenderState camera) {
		super.submit(state, poseStack, collector, camera);
		if (state.isInvisible) {
			return;
		}
		final float scale = state.baby ? 0.55F : 1.0F;
		final float half = SIZE / 2.0F;
		// a quarter turn for each width rolled; the middle lifts as it goes over an edge
		final float turn = state.rolled / SIZE * 90.0F;
		final float edge = (turn % 90.0F) / 90.0F;
		final float lift = state.sitting ? 0.0F : (float) (Math.sin(edge * Math.PI) * (Math.sqrt(2.0) - 1.0) * half);
		final int light = state.lightCoords;
		poseStack.pushPose();
		poseStack.scale(scale, scale, scale);
		// sitting, its frame settles down low and a little wider (the cubes keep their shape)
		final float squash = state.sitting ? 0.42F : 1.0F;
		final float spread = state.sitting ? 1.12F : 1.0F;
		poseStack.translate(0.0F, (state.sitting ? half * squash + 0.02F : half) + lift, 0.0F);
		poseStack.rotate(Axis.YP.rotationDegrees(180.0F - state.yaw));
		// the frame
		poseStack.pushPose();
		if (!state.sitting) {
			poseStack.rotate(Axis.XP.rotationDegrees(turn));
		}
		final int flash = state.hurt > 0.0F ? 0xFF8080 : 0xFFFFFF;
		Outlines.submit(collector, poseStack, RenderTypes.entityTranslucent(CloudDraw.WHITE), state.outlineColor, (pose, buffer) -> {
			final float c = 0.065F;
			for (int k = 0; k < 12; k++) {
				final int along = k / 4;
				final float a = (k & 1) == 0 ? -half : half;
				final float b = (k >> 1 & 1) == 0 ? -half : half;
				for (int i = 0; i < 4; i++) {
					final float f = -half + (i + 0.5F) * (SIZE / 4.0F);
					final float x = (along == 0 ? f : a) * spread;
					final float y = (along == 1 ? f : along == 0 ? a : b) * squash;
					final float z = (along == 2 ? f : b) * spread;
					final int shade = (k + i) % 3 == 0 ? STEEL_LIGHT : STEEL;
					BloomDraw.cube(pose, buffer, x, y, z, c * 0.9F, c * 0.9F, c * 0.9F, 0xFF000000 | BloomDraw.mix(shade, flash, state.hurt * 0.5F), light,
						OverlayTexture.NO_OVERLAY);
				}
			}
			for (int corner = 0; corner < 8; corner++) {
				BloomDraw.cube(pose, buffer, ((corner & 1) == 0 ? -half : half) * spread, ((corner & 2) == 0 ? -half : half) * squash,
					((corner & 4) == 0 ? -half : half) * spread, c, c, c, 0xFF1A2530, light, OverlayTexture.NO_OVERLAY);
			}
		});
		collector.submitCustomGeometry(poseStack, RenderTypes.lightning(), (pose, buffer) -> {
			// lit corners
			for (int corner = 0; corner < 8; corner += 3) {
				BloomDraw.glow(pose, buffer, ((corner & 1) == 0 ? -half : half) * spread, ((corner & 2) == 0 ? -half : half) * squash,
					((corner & 4) == 0 ? -half : half) * spread, 0.072F, 0.072F, 0.072F, BloomDraw.argb(0.55F, 0x5CF2E8));
			}
		});
		poseStack.popPose();
		// the core, level, and what it carries turning round it
		final float bob = (float) Math.sin(state.time * 2.0F + state.id) * 0.03F - (state.sitting ? half * (1.0F - squash) * 0.5F : 0.0F);
		final float pulse = 0.75F + 0.25F * (float) Math.sin(state.time * 3.1F);
		collector.submitCustomGeometry(poseStack, RenderTypes.lightning(), (pose, buffer) -> {
			BloomDraw.glow(pose, buffer, 0.0F, bob, 0.0F, 0.09F, 0.09F, 0.09F, BloomDraw.argb(0.95F * pulse, 0xBFFBFF));
			BloomDraw.glow(pose, buffer, 0.0F, bob, 0.0F, 0.16F, 0.16F, 0.16F, BloomDraw.argb(0.22F * pulse, 0x5CF2E8));
		});
		if (state.hasItem) {
			poseStack.pushPose();
			final float around = state.time * 1.4F;
			poseStack.translate((float) Math.cos(around) * 0.2F, bob - 0.12F, (float) Math.sin(around) * 0.2F);
			poseStack.rotate(Axis.YP.rotation(state.time * 2.0F));
			poseStack.scale(0.7F, 0.7F, 0.7F);
			state.item.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
			poseStack.popPose();
		}
		poseStack.popPose();
	}
}
