package nanotechbody.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The mouse wheel for Seed Nanites (see SeedClient): carrying something, it moves it nearer or farther; looking at your
 * own seeded water, it picks how much to lift. Holding gathered water (WaterClient): nearer or farther, or with crouch,
 * stretch or squash it. Otherwise it scrolls the hotbar as usual.
 */
@Mixin(MouseHandler.class)
public abstract class SeedScrollMixin {
	@Shadow
	@Final
	private Minecraft minecraft;

	@Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
	private void nanotech$seedScroll(final long handle, final double xoffset, final double yoffset, final CallbackInfo ci) {
		// (counted the game's way, a step for each notch's worth: see NanoScroll)
		if (handle == this.minecraft.getWindow().handle() && this.minecraft.gui.screen() == null && this.minecraft.player != null
			&& nanotechbody.client.NanoScroll.onWorldScroll(this.minecraft, xoffset, yoffset)) {
			ci.cancel();
		}
	}
}
