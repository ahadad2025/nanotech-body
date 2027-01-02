package nanotechbody.client.look;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import nanotechbody.NanotechBody;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.pipeline.variant.EntityRenderPipelineVariant;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

/**
 * (1.33.1) What the nanites' light is drawn with: added on top, like lightning, but it never hides what's behind it.
 * (Lightning does: water, glass and the light's own other side vanished behind a Sentry's light.)
 */
public final class SoftLight {
	private static RenderType type;

	private SoftLight() {
	}

	/** With a shader pack on, {@link #bright}; what draws with it goes through {@link #lit}. */
	public static RenderType type() {
		if (nanotechbody.client.gadget.ShaderCheck.shadersOn()) {
			return bright(false);
		}
		if (type == null) {
			final RenderPipeline plain = RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
				.withLocation(Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "pipeline/soft_light"))
				.withVertexShader(Identifier.withDefaultNamespace("core/rendertype_lightning"))
				.withFragmentShader(Identifier.withDefaultNamespace("core/rendertype_lightning"))
				.withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
				.withPrimitiveTopology(PrimitiveTopology.QUADS)
				// (the game's depth runs backwards: nearer is greater; tested against, never written)
				.withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
				.withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
				.build();
			type = RenderType.create("nanotechbody_soft_light", RenderSetup.builder(stage -> stage == null ? plain
				: RenderPipelines.additiveVisualEffect(new RenderPipelines.AdditiveVisualEffectParameters(PrimitiveTopology.QUADS, stage)))
				.sortOnUpload().createRenderSetup());
		}
		return type;
	}

	/** (The game has no plain white picture any more: our own.) */
	private static final Identifier WHITE = nanotechbody.client.cloud.CloudDraw.WHITE;
	private static RenderType bright;
	private static RenderType brightBothSides;

	/** (1.33.9) The same light for a shader pack: as what glows on a creature (see ShaderCheck.asEyes). */
	public static RenderType bright(final boolean bothSides) {
		final RenderType known = bothSides ? brightBothSides : bright;
		if (known != null) {
			return known;
		}
		final String name = bothSides ? "bright_light_both_sides" : "bright_light";
		final RenderPipeline plain = nanotechbody.client.gadget.ShaderCheck.asEyes(RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
			.withLocation(Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "pipeline/" + name))
			.withBindGroupLayout(BindGroupLayouts.SAMPLER0)
			.withVertexShader(Identifier.withDefaultNamespace("core/entity"))
			.withFragmentShader(Identifier.withDefaultNamespace("core/entity"))
			.withShaderDefine("NO_CARDINAL_LIGHTING")
			.withShaderDefine("NO_OVERLAY")
			.withShaderDefine("EMISSIVE")
			.withVertexBinding(0, DefaultVertexFormat.ENTITY)
			.withPrimitiveTopology(PrimitiveTopology.QUADS)
			.withCull(!bothSides)
			.withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
			.withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
			.build());
		final RenderType made = RenderType.create("nanotechbody_" + name, RenderSetup.builder(stage -> stage == null ? plain
			: RenderPipelines.entity(new RenderPipelines.EntityParameters(EntityRenderPipelineVariant.EYES, stage))).withTexture("Sampler0", WHITE).sortOnUpload().createRenderSetup());
		if (bothSides) {
			brightBothSides = made;
		} else {
			bright = made;
		}
		return made;
	}

	/** Whatever is drawn with this light: {@link #bright} asks for more at every corner than a place and a color. */
	public static SubmitNodeCollector.CustomGeometryRenderer lit(final SubmitNodeCollector.CustomGeometryRenderer draw) {
		return nanotechbody.client.gadget.ShaderCheck.shadersOn() ? (pose, buffer) -> draw.render(pose, new Whole(buffer)) : draw;
	}

	/** Says the rest at every corner: it's the same everywhere. */
	private record Whole(VertexConsumer to) implements VertexConsumer {
		@Override
		public VertexConsumer addVertex(final float x, final float y, final float z) {
			this.to.addVertex(x, y, z).setUv(0.5F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(0.0F, 1.0F, 0.0F);
			return this;
		}

		@Override
		public VertexConsumer setColor(final int r, final int g, final int b, final int a) {
			this.to.setColor(r, g, b, a);
			return this;
		}

		@Override
		public VertexConsumer setColor(final int color) {
			this.to.setColor(color);
			return this;
		}

		@Override
		public VertexConsumer setUv(final float u, final float v) {
			return this;
		}

		@Override
		public VertexConsumer setUv1(final int u, final int v) {
			return this;
		}

		@Override
		public VertexConsumer setUv2(final int u, final int v) {
			return this;
		}

		@Override
		public VertexConsumer setUv3(final float u, final float v) {
			return this;
		}

		@Override
		public VertexConsumer setNormal(final float x, final float y, final float z) {
			return this;
		}

		@Override
		public VertexConsumer setLineWidth(final float width) {
			return this;
		}
	}
}
