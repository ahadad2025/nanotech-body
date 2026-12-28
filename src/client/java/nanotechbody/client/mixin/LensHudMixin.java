package nanotechbody.client.mixin;

import nanotechbody.client.look.SentryView;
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
}
