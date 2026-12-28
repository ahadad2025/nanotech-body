package nanotechbody.client.mixin;

import nanotechbody.client.look.SentryView;
import nanotechbody.client.look.VisorZoom;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** (1.21.0) With the visor zoomed in, the mouse turns you slower to match, as it does through a spyglass (see VisorZoom). */
@Mixin(MouseHandler.class)
public abstract class ZoomMouseMixin {
	@ModifyArg(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"), index = 0)
	private double nanotech$zoomTurnX(final double x) {
		if (SentryView.on()) {
			SentryView.turn(x, 0.0);
			return 0.0;
		} else {
		return x * nanotechbody.client.look.VisorZoom.factor();
	}
	}

	@ModifyArg(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"), index = 1)
	private double nanotech$zoomTurnY(final double y) {
		if (SentryView.on()) {
			SentryView.turn(0.0, y);
			return 0.0;
		} else {
		return y * nanotechbody.client.look.VisorZoom.factor();
	}
	}
}
