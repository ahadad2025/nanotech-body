package nanotechbody.client.bloom;

import nanotechbody.lost.Echo;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

public final class EchoRenderer extends MobRenderer<Echo, EchoRenderer.State, EchoRenderer.Model> {
	private static final Identifier TEXTURE = BloomModels.texture("echo");
	private static final Identifier GLOW = BloomModels.texture("echo_glow");

	public EchoRenderer(final Context context) {
		super(context, new EchoRenderer.Model(context.bakeLayer(BloomModels.ECHO)), 0.4F);
		this.addLayer(new BloomGlowLayer<>(this, state -> GLOW));
	}

	public EchoRenderer.State createRenderState() {
		return new EchoRenderer.State();
	}

	public Identifier getTextureLocation(final EchoRenderer.State state) {
		return TEXTURE;
	}

	public void extractRenderState(final Echo entity, final EchoRenderer.State state, final float partial) {
		super.extractRenderState(entity, state, partial);
		state.gathered = entity.gathered(partial);
		state.swing = entity.getSwingAnimation(partial);
		state.crouching = entity.isCrouching();
		state.seed = entity.getId();
	}

	public static final class Model extends EntityModel<EchoRenderer.State> {
		private final ModelPart[] parts = new ModelPart[BloomModels.ECHO_PARTS.length];
		private final ModelPart[][] cubes = new ModelPart[BloomModels.ECHO_PARTS.length][];
		private final ModelPart[] lights = new ModelPart[BloomModels.ECHO_PARTS.length];
		private final ModelPart[] bits = new ModelPart[BloomModels.ECHO_BITS.length];

		public Model(final ModelPart root) {
			super(root);

			for (int i = 0; i < this.parts.length; i++) {
				this.parts[i] = root.getChild(BloomModels.ECHO_PARTS[i]);
				this.cubes[i] = new ModelPart[BloomModels.ECHO_CUBES[i].length];

				for (int k = 0; k < this.cubes[i].length; k++) {
					this.cubes[i][k] = this.parts[i].getChild("c" + k);
				}

				this.lights[i] = this.parts[i].getChild("light");
			}

			for (int k = 0; k < this.bits.length; k++) {
				this.bits[k] = root.getChild("bit" + k);
			}
		}

		public void setupAnim(final EchoRenderer.State state) {
			super.setupAnim(state);
			ModelPart head = this.parts[0];
			ModelPart body = this.parts[1];
			ModelPart rightArm = this.parts[2];
			ModelPart leftArm = this.parts[3];
			ModelPart rightLeg = this.parts[4];
			ModelPart leftLeg = this.parts[5];
			float t = state.ageInTicks;
			head.yRot = state.yRot * (float) (Math.PI / 180.0);
			head.xRot = state.xRot * (float) (Math.PI / 180.0);
			float walk = state.walkAnimationPos * 0.6662F;
			float speed = Math.min(1.0F, state.walkAnimationSpeed);
			rightArm.xRot = Mth.cos(walk + (float) Math.PI) * speed;
			leftArm.xRot = Mth.cos(walk) * speed;
			rightLeg.xRot = Mth.cos(walk) * 1.4F * speed;
			leftLeg.xRot = Mth.cos(walk + (float) Math.PI) * 1.4F * speed;
			if (state.swing > 0.0F) {
				float f = state.swing;
				body.yRot = Mth.sin(Mth.sqrt(f) * (float) (Math.PI * 2)) * 0.2F;
				rightArm.z = Mth.sin(body.yRot) * 5.0F;
				rightArm.x = -Mth.cos(body.yRot) * 5.0F;
				leftArm.z = -Mth.sin(body.yRot) * 5.0F;
				leftArm.x = Mth.cos(body.yRot) * 5.0F;
				rightArm.yRot = rightArm.yRot + body.yRot;
				leftArm.yRot = leftArm.yRot + body.yRot;
				leftArm.xRot = leftArm.xRot + body.yRot;
				float left = 1.0F - f;
				float down = Mth.sin((1.0F - left * left * left * left) * (float) Math.PI);
				rightArm.xRot = rightArm.xRot - (down * 1.2F + Mth.sin(f * (float) Math.PI) * -(head.xRot - 0.7F) * 0.75F);
				rightArm.yRot = rightArm.yRot + body.yRot * 2.0F;
				rightArm.zRot = rightArm.zRot + Mth.sin(f * (float) Math.PI) * -0.4F;
			}

			if (state.crouching) {
				body.xRot = 0.5F;
				rightArm.xRot += 0.4F;
				leftArm.xRot += 0.4F;
				rightLeg.z = 4.0F;
				leftLeg.z = 4.0F;
				rightLeg.y = 12.2F;
				leftLeg.y = 12.2F;
				head.y = 4.2F;
				body.y = 3.2F;
				rightArm.y = 5.2F;
				leftArm.y = 5.2F;
			}

			rightArm.zRot = rightArm.zRot + (Mth.cos(t * 0.09F) * 0.05F + 0.05F);
			leftArm.zRot = leftArm.zRot - (Mth.cos(t * 0.09F) * 0.05F + 0.05F);
			rightArm.xRot = rightArm.xRot + Mth.sin(t * 0.067F) * 0.05F;
			leftArm.xRot = leftArm.xRot - Mth.sin(t * 0.067F) * 0.05F;
			float beat = (t + state.seed * 13) % 53.0F;
			boolean slips = beat < 3.0F;
			int n = 0;

			for (int i = 0; i < this.cubes.length; i++) {
				for (int k = 0; k < this.cubes[i].length; n++) {
					ModelPart cube = this.cubes[i][k];
					float in = Math.clamp(state.gathered * 1.5F - n / 52.0F, 0.0F, 1.0F);
					float off = (1.0F - in) * (1.0F - in);
					cube.visible = in > 0.0F;
					cube.x = cube.x + (off * 34.0F * Mth.sin(n * 2.4F) + 0.14F * Mth.sin(t * 0.21F + n * 1.7F));
					cube.y = cube.y + (off * 26.0F * Mth.sin(n * 3.7F + 1.0F) + 0.14F * Mth.sin(t * 0.17F + n * 2.9F));
					cube.z = cube.z + (off * 34.0F * Mth.cos(n * 2.4F) + 0.14F * Mth.sin(t * 0.19F + n * 0.8F));
					cube.xRot = off * 4.0F;
					cube.yRot = off * 5.0F;
					if (slips) {
						cube.x = cube.x + slip((int)(this.parts[i].y + cube.y) / 4 + (int)beat * 3);
					}

					k++;
				}

				this.lights[i].visible = state.gathered > 0.85F;
			}

			for (int k = 0; k < this.bits.length; k++) {
				ModelPart bit = this.bits[k];
				float round = t * (0.03F + 0.008F * k) * (k % 2 == 0 ? 1.0F : -1.0F) + k * 2.1F;
				float out = BloomModels.ECHO_BITS[k][0] + 1.5F * Mth.sin(t * 0.05F + k) + 14.0F * (1.0F - state.gathered);
				bit.x = Mth.cos(round) * out;
				bit.z = Mth.sin(round) * out;
				bit.y = BloomModels.ECHO_BITS[k][1] + 1.5F * Mth.sin(t * 0.07F + k * 1.3F);
				bit.xRot = t * 0.06F + k;
				bit.yRot = t * 0.045F;
			}
		}

		private static float slip(final int row) {
			return switch (Math.floorMod(row * 5 + 2, 7)) {
				case 0 -> 3.5F;
				case 2 -> -2.5F;
				case 5 -> 1.5F;
				default -> 0.0F;
			};
		}
	}

	public static final class State extends LivingEntityRenderState {
		float gathered;
		float swing;
		boolean crouching;
		int seed;
	}
}
