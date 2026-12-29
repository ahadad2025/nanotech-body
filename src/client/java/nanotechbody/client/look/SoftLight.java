package nanotechbody.client.look;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import nanotechbody.NanotechBody;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;

/**
 * (1.33.1) What the nanites' light is drawn with: added on top, like lightning, but it never hides what's behind it.
 * (Lightning does: water, glass and the light's own other side vanished behind a Sentry's light.)
 */
public final class SoftLight {
	private static RenderType type;

	private SoftLight() {
	}

	public static RenderType type() {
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
}
