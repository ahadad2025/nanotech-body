package nanotechbody.client.mixin;

import nanotechbody.client.look.OnTop;
import nanotechbody.client.look.SentryView;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Hud.class)
public abstract class LensHudMixin {
	@Inject(method = {"extractHotbarAndDecorations", "extractCrosshair", "extractEffects", "extractOverlayMessage"}, at = @At("HEAD"), cancellable = true)
	private void nanotech$onlyTheLens(final CallbackInfo ci) {
		if (SentryView.on()) {
			ci.cancel();
		}
	}

	/** (1.33.9) With a shader pack on: what you see through walls, first of all on the screen. */
	@Inject(method = "extractRenderState", at = @At("HEAD"))
	private void nanotech$throughWalls(final GuiGraphicsExtractor graphics, final DeltaTracker delta, final CallbackInfo ci) {
		OnTop.draw(graphics);
	}
}
