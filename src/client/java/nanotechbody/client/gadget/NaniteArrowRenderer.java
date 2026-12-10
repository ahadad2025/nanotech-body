package nanotechbody.client.gadget;

import nanotechbody.NanotechBody;
import nanotechbody.gadget.NaniteArrow;
import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.ArrowRenderState;
import net.minecraft.resources.Identifier;

/** A Nanite Arrow in flight (or stuck in something): an arrow with a tip of grey nanites. */
public class NaniteArrowRenderer extends ArrowRenderer<NaniteArrow, ArrowRenderState> {
	private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "textures/entity/projectiles/nanite_arrow.png");

	public NaniteArrowRenderer(final EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	protected Identifier getTextureLocation(final ArrowRenderState state) {
		return TEXTURE;
	}

	@Override
	public ArrowRenderState createRenderState() {
		return new ArrowRenderState();
	}
}
