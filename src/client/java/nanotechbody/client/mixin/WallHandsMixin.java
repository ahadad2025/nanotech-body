package nanotechbody.client.mixin;

import nanotechbody.client.look.SentryView;
import nanotechbody.client.look.WallView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** In your shield wall, seeing out through it (1.8.0): you're the wall, so no hand (or what it holds) in front of you. */
@Mixin(GameRenderer.class)
public abstract class WallHandsMixin {
	@Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
	private void nanotech$noHandInTheWall(final CallbackInfo ci) {
		if (SentryView.on() || WallView.inside(Minecraft.getInstance().player)) {
			ci.cancel();
		}
	}
}
