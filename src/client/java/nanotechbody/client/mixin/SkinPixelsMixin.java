package nanotechbody.client.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.concurrent.CompletableFuture;
import nanotechbody.client.look.Pixels;
import net.minecraft.client.renderer.texture.SkinTextureDownloader;
import net.minecraft.core.ClientAsset;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Keeps a copy of each downloaded skin's pixels as it's handed to the graphics card. The cubes are colored from them;
 * since Minecraft 26.4 the game doesn't keep a skin's picture in memory once it's uploaded.
 */
@Mixin(SkinTextureDownloader.class)
public abstract class SkinPixelsMixin {
	@Inject(method = "registerTextureInManager", at = @At("HEAD"))
	private void nanotech$keepPixels(final ClientAsset.Texture texture, final NativeImage contents,
			final CallbackInfoReturnable<CompletableFuture<ClientAsset.Texture>> info) {
		Pixels.remember(texture.texturePath(), contents);
	}
}
