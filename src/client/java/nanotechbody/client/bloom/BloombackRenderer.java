package nanotechbody.client.bloom;

import com.mojang.blaze3d.vertex.PoseStack;
import nanotechbody.bloom.Bloomback;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * A Bloomback (1.24.0): a blocky grazer, its garden of moss and glowing Cube Blooms on its back (gone while it's
 * brushed bare), two glowing eyes; it walks as a cow does, and now and then lowers its head to graze.
 */
public final class BloombackRenderer extends MobRenderer<Bloomback, BloombackRenderer.State, BloombackRenderer.Model> {
	private static final Identifier TEXTURE = BloomModels.texture("bloomback");
	private static final Identifier GLOW = BloomModels.texture("bloomback_glow");

	public static final class State extends LivingEntityRenderState {
		boolean bare;
		float grazing;
		/** (1.26.0) wearing a saddle */
		boolean saddled;
		/** (1.27.0) in storm bloom */
		boolean storm;
	}

	public static final class Model extends EntityModel<State> {
		private final ModelPart head;
		private final ModelPart moss;
		private final ModelPart tail;
		private final ModelPart saddle;
		private final ModelPart[] blooms = new ModelPart[5];
		private final ModelPart[] legs = new ModelPart[4];

		public Model(final ModelPart root) {
			super(root);
			final ModelPart body = root.getChild("body");
			this.head = root.getChild("head");
			this.moss = body.getChild("moss");
			this.tail = body.getChild("tail");
			this.saddle = body.getChild("saddle");
			for (int i = 0; i < 5; i++) {
				this.blooms[i] = body.getChild("bloom" + i);
			}
			this.legs[0] = root.getChild("leg_front_right");
			this.legs[1] = root.getChild("leg_front_left");
			this.legs[2] = root.getChild("leg_back_right");
			this.legs[3] = root.getChild("leg_back_left");
		}

		@Override
		public void setupAnim(final State state) {
			super.setupAnim(state);
			final float walk = state.walkAnimationPos;
			final float speed = Math.min(1.0F, state.walkAnimationSpeed);
			for (int i = 0; i < 4; i++) {
				final boolean even = i == 0 || i == 3;
				this.legs[i].xRot = Mth.cos(walk * 0.6662F + (even ? 0.0F : (float) Math.PI)) * 1.4F * speed;
			}
			this.head.xRot = state.xRot * Mth.DEG_TO_RAD;
			this.head.yRot = state.yRot * Mth.DEG_TO_RAD;
			if (state.grazing > 0.0F) {
				// head down to the moss, and a little nibbling
				final float g = Math.min(1.0F, Math.min(state.grazing, 40.0F - state.grazing) / 6.0F);
				this.head.xRot = Mth.lerp(g, this.head.xRot, 1.1F + 0.08F * Mth.sin(state.ageInTicks * 1.3F));
				this.head.y += 4.0F * g;
			}
			this.tail.xRot = 0.5F + 0.15F * Mth.sin(state.ageInTicks * 0.15F);
			this.moss.visible = !state.bare;
			for (ModelPart bloom : this.blooms) {
				bloom.visible = !state.bare;
				bloom.zRot = 0.05F * Mth.sin(state.ageInTicks * 0.1F + bloom.x);
			}
			// (1.26.0) the saddle sits where two of its blooms grew (and down on its back when the moss is brushed off)
			this.saddle.visible = state.saddled;
			if (state.saddled) {
				this.blooms[1].visible = false;
				this.blooms[2].visible = false;
				if (state.bare) {
					this.saddle.y += 2.0F;
				}
			}
		}
	}

	public BloombackRenderer(final EntityRendererProvider.Context context) {
		super(context, new Model(context.bakeLayer(BloomModels.BLOOMBACK)), 0.6F);
		this.addLayer(new BloomGlowLayer<>(this, state -> GLOW));
		this.addLayer(new BloomGlowLayer<>(this, state -> state.storm && !state.bare ? GLOW : null));
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public Identifier getTextureLocation(final State state) {
		return TEXTURE;
	}

	@Override
	public void extractRenderState(final Bloomback entity, final State state, final float partial) {
		super.extractRenderState(entity, state, partial);
		state.bare = entity.bare();
		state.grazing = entity.grazing > 0 ? entity.grazing - partial : 0.0F;
		state.saddled = entity.isSaddled();
		state.storm = entity.storm();
	}

	@Override
	protected void scale(final State state, final PoseStack poseStack) {
		if (state.isBaby) {
			poseStack.scale(0.5F, 0.5F, 0.5F);
		}
	}
}
