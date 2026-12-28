package nanotechbody.client.mixin;

import nanotechbody.client.look.SentryView;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class SentryViewMixin {
	@Inject(method = "handleKeybinds", at = @At("HEAD"), cancellable = true)
	private void nanotech$sentryKeys(final CallbackInfo ci) {
		if (SentryView.on()) {
			SentryView.keys((Minecraft) (Object) this);
			ci.cancel();
		}
	}
}
