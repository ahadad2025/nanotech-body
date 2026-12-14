package nanotechbody.client.mixin;

import nanotechbody.client.NanoInput;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The grapple arm fires on a right-click that does nothing else: the game has already tried everything it
 * does with a right-click (open a door, eat, raise a shield...) by the time it gets to the end of this, and
 * only if none of that happened does an empty hand aimed at a far block reach out for it.
 */
@Mixin(Minecraft.class)
public abstract class GrappleUseMixin {
	@Inject(method = "startUseItem", at = @At("TAIL"))
	private void nanotech$grapple(final CallbackInfo ci) {
		// (or, with something inside picked for it, the hand uses that: the bow, the crossbow, the shield)
		if (!NanoInput.handUseClick((Minecraft) (Object) this)) {
			NanoInput.grappleClick((Minecraft) (Object) this);
		}
	}
}
