package nanotechbody.client.look;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import nanotechbody.NanotechBody;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import org.jspecify.annotations.Nullable;

/** Reads the pixels of a texture the game has (a downloaded skin, a default skin, an armor picture). */
public final class Pixels {
	private Pixels() {
	}

	/** A picture's size and its pixels, row by row, as ARGB. */
	public record Image(int width, int height, int[] argb) {
		public int at(final int x, final int y) {
			return this.argb[y * this.width + x];
		}
	}

	/** Downloaded skins, copied as they were handed to the graphics card (see SkinPixelsMixin), by texture name. */
	private static final Map<Identifier, Image> DOWNLOADED = new ConcurrentHashMap<>();

	/** Keeps a copy of a downloaded skin's pixels (the game doesn't keep them itself since 26.4). */
	public static void remember(final Identifier id, final NativeImage image) {
		try {
			DOWNLOADED.put(id, copy(image));
		} catch (RuntimeException e) {
			NanotechBody.LOG.debug("Couldn't copy the pixels of {}: {}", id, e.toString());
		}
	}

	public static @Nullable Image read(final @Nullable Identifier id) {
		if (id == null) {
			return null;
		}
		final Minecraft minecraft = Minecraft.getInstance();
		try {
			// Downloaded skins: the copy kept as they were uploaded.
			final Image downloaded = DOWNLOADED.get(id);
			if (downloaded != null) {
				return downloaded;
			}
			// Everything else (default skins, armor) comes from the game's resources.
			final Optional<Resource> resource = minecraft.getResourceManager().getResource(id);
			if (resource.isPresent()) {
				try (InputStream in = resource.get().open(); NativeImage image = NativeImage.read(in)) {
					return copy(image);
				}
			}
		} catch (IOException | RuntimeException e) {
			NanotechBody.LOG.debug("Couldn't read pixels of {}: {}", id, e.toString());
		}
		return null;
	}

	private static Image copy(final NativeImage image) {
		return new Image(image.getWidth(), image.getHeight(), image.getPixels());
	}
}
