package nanotechbody.test.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Test-only (NANOTECH_TALL): the window 16 to 10 in place of 16 to 9, the shape of the pictures taken in Bedrock. */
@Mixin(net.fabricmc.fabric.impl.client.gametest.TestInputImpl.class)
public class WindowSizeMixin {
	@ModifyVariable(method = "resizeWindow", at = @At("HEAD"), ordinal = 1, argsOnly = true)
	private int nanotech$tall(final int height) {
		return System.getenv("NANOTECH_TALL") == null ? height : Math.round(height * 10.0F / 9.0F);
	}
}
