package nanotechbody.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * While the power wheel is open, chat isn't drawn (1.9.0): its messages sat over the wheel's lower half. It's all still
 * there once the wheel closes.
 */
@Mixin(ChatComponent.class)
public class ChatUnderWheelMixin {
	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
	private void nanotech$hideUnderWheel(final CallbackInfo ci) {
		if (Minecraft.getInstance().gui.screen() instanceof nanotechbody.client.PowerWheel) {
			ci.cancel();
		}
	}
}
