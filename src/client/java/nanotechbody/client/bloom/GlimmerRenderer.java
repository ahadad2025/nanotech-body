package nanotechbody.client.bloom;

import nanotechbody.bloom.Glimmer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;

/**
 * A Glimmer (1.19.5; a blocky model since 1.24.0): the Bloom's firefly, a tiny glowing bug with two buzzing wings and two
 * motes circling it, lit by its own light; cyan, gold or rose.
 */
public final class GlimmerRenderer extends MobRenderer<Glimmer, GlimmerRenderer.State, GlimmerRenderer.Model> {
	private static final Identifier[] TEXTURES = {BloomModels.texture("glimmer_cyan"), BloomModels.texture("glimmer_gold"),
		BloomModels.texture("glimmer_rose")};

	public static final class State extends LivingEntityRenderState {
		int id;
		float time;
		int variant;
	}

	public static final class Model extends EntityModel<State> {
		private final ModelPart body;
		private final ModelPart left;
		private final ModelPart right;
		private final ModelPart motes;

		public Model(final ModelPart root) {
			super(root);
			this.body = root.getChild("body");
			this.left = this.body.getChild("wing_left");
			this.right = this.body.getChild("wing_right");
			this.motes = root.getChild("motes");
		}

		@Override
		public void setupAnim(final State state) {
			super.setupAnim(state);
			final float t = state.time;
			final float bob = (float) Math.sin(t * 2.6F + state.id) * 0.8F;
			this.body.y += bob;
			this.motes.y += bob;
			final float flap = (float) Math.sin(t * 55.0F) * 0.7F;
			this.left.zRot = 0.3F + flap;
			this.right.zRot = -0.3F - flap;
			this.motes.yRot = t * 3.0F + state.id;
			this.motes.xRot = 0.4F * (float) Math.sin(t * 1.3F + state.id);
		}
	}

	public GlimmerRenderer(final EntityRendererProvider.Context context) {
		super(context, new Model(context.bakeLayer(BloomModels.GLIMMER)), 0.0F);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public Identifier getTextureLocation(final State state) {
		return TEXTURES[state.variant];
	}

	@Override
	public void extractRenderState(final Glimmer entity, final State state, final float partial) {
		super.extractRenderState(entity, state, partial);
		state.id = entity.getId();
		state.time = (entity.tickCount + partial) / 20.0F;
		state.variant = Math.clamp(entity.variant(), 0, TEXTURES.length - 1);
	}

	@Override
	protected int getBlockLightLevel(final Glimmer entity, final BlockPos pos) {
		// lit by its own light
		return 15;
	}
}
