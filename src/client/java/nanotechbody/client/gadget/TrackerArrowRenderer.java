package nanotechbody.client.gadget;

import nanotechbody.NanotechBody;
import nanotechbody.gadget.TrackerArrow;
import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.ArrowRenderState;
import net.minecraft.resources.Identifier;

/** A Tracker Arrow in flight (or stuck in something): an arrow with a nanite tip. */
public class TrackerArrowRenderer extends ArrowRenderer<TrackerArrow, ArrowRenderState> {
	private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "textures/entity/projectiles/tracker_arrow.png");

	public TrackerArrowRenderer(final EntityRendererProvider.Context context) {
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
