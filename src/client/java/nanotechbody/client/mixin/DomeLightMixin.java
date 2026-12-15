package nanotechbody.client.mixin;

import nanotechbody.base.Dome;
import nanotechbody.client.base.ClientDomes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Inside a dome switched on, everything looks lit up (as much as its Base screen says), like a gentle night vision. */
@Mixin(LightmapRenderStateExtractor.class)
public abstract class DomeLightMixin {
	@Inject(method = "extract", at = @At("RETURN"))
	private void nanotech$dome(final LightmapRenderState renderState, final float partialTicks, final CallbackInfo ci) {
		if (!renderState.needsUpdate) {
			return;
		}
		final Minecraft minecraft = Minecraft.getInstance();
		final Dome dome = ClientDomes.guardAt(minecraft.gameRenderer.mainCamera().position());
		if (dome != null && dome.bright > 0) {
			renderState.nightVisionEffectIntensity = Math.max(renderState.nightVisionEffectIntensity, dome.bright * 0.22F);
		}
	}
}
