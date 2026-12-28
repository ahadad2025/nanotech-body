package nanotechbody.client.bloom;

import com.mojang.blaze3d.vertex.PoseStack;
import nanotechbody.burnt.Burnt;
import nanotechbody.burnt.Cinder;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

public final class CinderRenderer extends MobRenderer<Cinder, CinderRenderer.State, CinderRenderer.Model> {
	private static final Identifier TEXTURE = BloomModels.texture("cinder");
	private static final Identifier COLD = BloomModels.texture("cinder_cold");
	private static final Identifier GLOW = BloomModels.texture("cinder_glow");
	private static final BlockDisplayContext BLOCK = BlockDisplayContext.create();
	private final BlockModelResolver blocks;

	public CinderRenderer(final Context context) {
		super(context, new CinderRenderer.Model(context.bakeLayer(BloomModels.CINDER)), 0.45F);
		this.blocks = context.getBlockModelResolver();
		this.addLayer(new BloomGlowLayer<>(this, state -> !state.shut && !state.cracked ? GLOW : null));
	}

	public CinderRenderer.State createRenderState() {
		return new CinderRenderer.State();
	}

	public Identifier getTextureLocation(final CinderRenderer.State state) {
		return state.cracked ? COLD : TEXTURE;
	}

	public void extractRenderState(final Cinder entity, final CinderRenderer.State state, final float partial) {
		super.extractRenderState(entity, state, partial);
		state.open = entity.open(partial);
		state.heat = entity.heat(partial);
		state.shut = entity.asleep() && state.open < 0.05F;
		state.cracked = entity.state() == 3;
		if (state.shut) {
			state.bodyRot = 0.0F;
			this.blocks.update(state.block, Burnt.SLAG_LUMP.defaultBlockState(), BLOCK);
		} else {
			state.block.clear();
		}
	}

	protected float getShadowRadius(final CinderRenderer.State state) {
		return state.shut ? 0.0F : super.getShadowRadius(state);
	}

	public void submit(final CinderRenderer.State state, final PoseStack poseStack, final SubmitNodeCollector collector, final CameraRenderState camera) {
		super.submit(state, poseStack, collector, camera);
		if (state.shut && !state.isInvisible && !state.block.isEmpty()) {
			poseStack.pushPose();
			poseStack.translate(-0.5F, 0.0F, -0.5F);
			state.block
				.submit(
					poseStack, collector, state.lightCoords, state.hasRedOverlay ? OverlayTexture.pack(0.0F, true) : OverlayTexture.NO_OVERLAY, state.outlineColor
				);
			poseStack.popPose();
		}
	}

	public static final class Model extends EntityModel<CinderRenderer.State> {
		private final ModelPart base;
		private final ModelPart left;
		private final ModelPart right;
		private final ModelPart core;
		private final ModelPart[] legs = new ModelPart[4];

		public Model(final ModelPart root) {
			super(root);
			this.base = root.getChild("base");
			this.left = this.base.getChild("left");
			this.right = this.base.getChild("right");
			this.core = this.base.getChild("core");

			for (int i = 0; i < 4; i++) {
				this.legs[i] = root.getChild("leg" + i);
			}
		}

		public void setupAnim(final CinderRenderer.State state) {
			super.setupAnim(state);
			this.root().visible = !state.shut;
			float open = state.open;
			float t = state.ageInTicks;
			this.base.y = 24.0F - 3.0F * open;
			float speed = Math.min(1.0F, state.walkAnimationSpeed);

			for (int i = 0; i < 4; i++) {
				ModelPart leg = this.legs[i];
				leg.visible = open > 0.3F;
				leg.yScale = open;
				leg.y = 24.0F - 4.0F * open;
				leg.xRot = Mth.cos(state.walkAnimationPos * 1.6F + (i != 0 && i != 3 ? (float) Math.PI : 0.0F)) * 0.8F * speed;
			}

			float breath = 0.05F * Mth.sin(t * 0.12F);
			float apart = open * (0.62F + breath + 0.35F * state.heat + (state.cracked ? 0.45F : 0.0F));
			this.left.zRot = apart;
			this.right.zRot = -apart;
			this.core.y = -6.0F - 5.0F * open - 1.5F * state.heat + (state.cracked ? 3.5F : 0.0F);
			this.core.yRot = state.cracked ? 0.3F : t * 0.04F + state.heat * t * 0.1F;
			float big = 1.0F + 0.16F * state.heat + 0.03F * Mth.sin(t * 0.3F);
			this.core.xScale = big;
			this.core.yScale = big;
			this.core.zScale = big;
			if (state.cracked) {
				this.base.zRot = 0.05F * Mth.sin(t * 1.9F);
			}
		}
	}

	public static final class State extends LivingEntityRenderState {
		float open;
		float heat;
		boolean shut;
		boolean cracked;
		final BlockModelRenderState block = new BlockModelRenderState();
	}
}
