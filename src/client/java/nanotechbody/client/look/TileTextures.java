package nanotechbody.client.look;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTexture;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import nanotechbody.NanotechBody;
import nanotechbody.client.NanoSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * The "machined" look of every cube: a copy of a skin or armor picture where each pixel becomes
 * a little beveled tile (a bright top edge, a darker bottom edge, slightly darker sides), so each
 * cube face reads like a tiny metal plate instead of a flat square.
 *
 * Far away those details would flicker, so the copy has smaller versions built in ("mipmaps"),
 * the smallest being the original picture: at a distance the cubes look exactly like before.
 */
public final class TileTextures {
	private TileTextures() {
	}

	/** Pixels per original pixel in the most detailed version. */
	private static final int TILE = 8;
	/** 8x8, 4x4, 2x2, then 1x1 (the original). */
	private static final int LEVELS = 4;
	/** Biggest picture we turn into tiles (anything larger is an unusual HD texture: left as it is). */
	private static final int MAX_SOURCE = 256;

	/** Brightness of each spot of a tile (top row first). The top edge catches the light, the bottom edge is in shade. */
	private static final float[] SHADE = new float[TILE * TILE];

	static {
		for (int y = 0; y < TILE; y++) {
			for (int x = 0; x < TILE; x++) {
				final float f;
				if (y == 0) {
					f = x == 0 || x == TILE - 1 ? 1.1F : 1.24F;
				} else if (y == TILE - 1) {
					f = x == 0 || x == TILE - 1 ? 0.62F : 0.68F;
				} else if (x == 0 || x == TILE - 1) {
					f = 0.9F;
				} else if (y == 1) {
					f = 1.08F; // a soft second line under the bright edge
				} else {
					// the flat middle: a whisper of a top-to-bottom gradient, like brushed metal under a ceiling light
					f = 1.03F - (y - 2) * 0.012F;
				}
				SHADE[y * TILE + x] = f;
			}
		}
	}

	/** A picture turned into tiles: where it's registered, and the original picture's size. */
	public record Tiles(Identifier id, int width, int height) {
		/** Half the width of one original pixel, in texture coordinates (0 to 1 across the picture). */
		public float halfU() {
			return 0.5F / this.width;
		}

		public float halfV() {
			return 0.5F / this.height;
		}
	}

	private static final Map<String, Optional<Tiles>> CACHE = new HashMap<>();
	private static final List<Identifier> REGISTERED = new ArrayList<>();
	private static final Map<Integer, Tiles> WHITE = new HashMap<>();
	private static int made;

	// ------------------------------------------------------------------ variants (1.8.0, the Look page)

	/**
	 * How the tiles are cut and shaded: the nanites' shape (Looks.CUBES, ROUNDED, TILES, BEADS), the suit's style
	 * (Looks.SLEEK, HEAVY, SCALES, SYMBIOTE: for the suit's own plates and pieces; its colors come from the paint, see
	 * SuitColors.platePaint), and whether the picture is first turned gray (armor worn in the suit's colors: the color
	 * comes from the paint it's drawn with).
	 */
	public static int variant(final int shape, final int style, final boolean gray) {
		return (shape & 0x3) | (style & 0x3) << 2 | (gray ? 1 << 4 : 0);
	}

	/**
	 * (1.17.0) The same variant as a closed-up plate: a formed suit's cubes of the plain cube shape, in Sleek or a
	 * Symbiote's style, show one smooth surface (an even face with a faint gradient, no bevel round each cube) instead of
	 * a grid of separate cubes. Other shapes and styles keep their own look.
	 */
	public static int plate(final int variant) {
		final boolean plain = shapeOf(variant) == nanotechbody.form.Looks.CUBES;
		final int style = styleOf(variant);
		return plain && (style == nanotechbody.form.Looks.SLEEK || style == nanotechbody.form.Looks.SYMBIOTE) ? variant | 1 << 5 : variant;
	}

	private static boolean plateOf(final int variant) {
		return (variant >> 5 & 0x1) != 0;
	}

	private static int shapeOf(final int variant) {
		return variant & 0x3;
	}

	private static int styleOf(final int variant) {
		return variant >> 2 & 0x3;
	}

	private static boolean grayOf(final int variant) {
		return (variant >> 4 & 0x1) != 0;
	}

	/** The tiled copy of a picture (made the first time it's asked for), or null if the detail is off or it can't be read. */
	public static @Nullable Tiles of(final @Nullable Identifier source) {
		return of(source, 0);
	}

	/** The tiled copy of a picture, cut and shaded the way this variant says (see variant). */
	public static @Nullable Tiles of(final @Nullable Identifier source, final int variant) {
		if (source == null || !NanoSettings.detail) {
			return null;
		}
		final String key = variant == 0 ? source.toString() : source + "#" + variant;
		final Optional<Tiles> known = CACHE.get(key);
		if (known != null) {
			return known.orElse(null);
		}
		Optional<Tiles> built = Optional.empty();
		try {
			built = Optional.ofNullable(build(source, variant));
		} catch (RuntimeException e) {
			NanotechBody.LOG.warn("Couldn't make the cube detail for {}: {}", source, e.toString());
		}
		CACHE.put(key, built);
		return built.orElse(null);
	}

	/** A single plain tile (light gray-white) for cubes that are given their color directly (block disguise, absorbing). */
	public static @Nullable Tiles white() {
		return white(0);
	}

	/** A plain tile, cut and shaded the way this variant says. */
	public static @Nullable Tiles white(final int variant) {
		if (!NanoSettings.detail) {
			return null;
		}
		Tiles tiles = WHITE.get(variant);
		if (tiles == null) {
			final Identifier id = Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, variant == 0 ? "tiles/plain" : "tiles/plain_" + variant);
			register(id, 1, 1, new int[] {0xFFE6E6E6}, variant, false); // (given its color when drawn: never turned dark or gray)
			tiles = new Tiles(id, 1, 1);
			WHITE.put(variant, tiles);
		}
		return tiles;
	}

	/**
	 * Each spot of a tile for this variant: how bright (above 0) or cut away (0). The usual tile is SHADE; the shapes
	 * cut it (rounded corners, a gap all round, a round bead) and the suit styles shade it their own way.
	 */
	private static float[] shades(final int variant) {
		final int shape = shapeOf(variant);
		final int style = styleOf(variant);
		final float[] out = SHADE.clone();
		final float mid = (TILE - 1) * 0.5F;
		final boolean plate = plateOf(variant);
		for (int y = 0; y < TILE; y++) {
			for (int x = 0; x < TILE; x++) {
				final int i = y * TILE + x;
				if (plate) {
					// a closed-up plate (see plate): even, the faintest gradient, a glossier sheen along a Symbiote's top
					out[i] = style == nanotechbody.form.Looks.SYMBIOTE ? (y == 0 ? 1.3F : 1.06F - y * 0.008F) : 1.02F - y * 0.01F;
					continue;
				}
				// the suit's styles first
				if (style == nanotechbody.form.Looks.HEAVY) {
					// deep machined edges, two spots wide, round a plate
					final int fromEdge = Math.min(Math.min(x, y), Math.min(TILE - 1 - x, TILE - 1 - y));
					final boolean lit = fromEdge == x || fromEdge == y; // (the top and left sides catch the light)
					if (fromEdge == 0) {
						out[i] = lit ? 1.45F : 0.36F;
					} else if (fromEdge == 1) {
						out[i] = lit ? 1.16F : 0.58F;
					} else {
						out[i] = 0.94F - (y - 2) * 0.012F;
					}
				} else if (style == nanotechbody.form.Looks.SCALES) {
					// a scale, rounded at the bottom: lit at the top, a dark rim along its curve, and the next scale's
					// shadow in the corners below it
					final float u = (x - mid) / (mid + 0.5F);
					final float v = (y + 0.5F) / TILE;
					final float edge = 0.55F + 0.45F * (float) Math.sqrt(Math.max(0.0F, 1.0F - u * u));
					if (v > edge) {
						out[i] = 0.42F;
					} else if (edge - v < 0.16F) {
						out[i] = 0.62F;
					} else {
						out[i] = 1.38F - 0.55F * v - 0.2F * Math.abs(u);
					}
				} else if (style == nanotechbody.form.Looks.SYMBIOTE) {
					// smooth and glossy: a sheen along the top, the faintest of edges, the rest even
					out[i] = y == 0 ? 1.55F : y == 1 ? 1.25F : y == TILE - 1 ? 0.86F : 1.06F - (y - 2) * 0.01F;
				}
				// then the shape
				if (shape == nanotechbody.form.Looks.ROUNDED) {
					final int cx = Math.min(x, TILE - 1 - x);
					final int cy = Math.min(y, TILE - 1 - y);
					if (cx + cy < 2) {
						out[i] = 0.0F; // the corner rounded off
					} else if (cx + cy == 2) {
						out[i] *= 0.92F;
					}
				} else if (shape == nanotechbody.form.Looks.TILES) {
					if (x == TILE - 1 || y == TILE - 1) {
						out[i] = 0.0F; // the gap between tiles (a hair: one spot, on two sides)
					} else if (style == nanotechbody.form.Looks.SLEEK) {
						out[i] = 1.04F - (y - 1) * 0.02F; // flat, a whisper of a gradient
					}
				} else if (shape == nanotechbody.form.Looks.BEADS) {
					final float dx = (x - mid) / (mid + 0.3F);
					final float dy = (y - mid) / (mid + 0.3F);
					final float r2 = dx * dx + dy * dy;
					if (r2 > 1.0F) {
						out[i] = 0.0F; // round
					} else if (style == nanotechbody.form.Looks.SLEEK) {
						// lit like a ball: from the top left, a bright spot, dark round the rim
						final float z = (float) Math.sqrt(1.0F - r2);
						final float lit = Math.max(0.0F, -0.45F * dx - 0.55F * dy + 0.7F * z);
						out[i] = 0.55F + 0.6F * lit + (lit > 0.92F ? 0.35F : 0.0F);
					}
				}
			}
		}
		return out;
	}

	/** Forget every tiled copy (leaving a world, or the detail switched off). */
	public static void clear() {
		if (REGISTERED.isEmpty() && CACHE.isEmpty()) {
			return;
		}
		final Minecraft minecraft = Minecraft.getInstance();
		for (Identifier id : REGISTERED) {
			minecraft.getTextureManager().release(id);
		}
		REGISTERED.clear();
		CACHE.clear();
		WHITE.clear();
	}

	private static @Nullable Tiles build(final Identifier source, final int variant) {
		final Pixels.Image image = Pixels.read(source);
		if (image == null || image.width() > MAX_SOURCE || image.height() > MAX_SOURCE) {
			return null;
		}
		final Identifier id = Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "tiles/" + (made++));
		register(id, image.width(), image.height(), image.argb(), variant, true);
		return new Tiles(id, image.width(), image.height());
	}

	/** A color as the variant wants it: gray, to be painted the suit's color when drawn (armor worn in the suit's colors). */
	private static int recolor(final int color, final int variant) {
		if (!grayOf(variant)) {
			return color;
		}
		final int r = (color >> 16) & 0xFF;
		final int g = (color >> 8) & 0xFF;
		final int b = color & 0xFF;
		final float luma = (0.299F * r + 0.587F * g + 0.114F * b) / 255.0F;
		// brightened so the paint keeps its color (the darkest stays dark, so the armor's shapes still read)
		final int k = Math.min(255, Math.round(70 + 185 * luma));
		return (color & 0xFF000000) | (k << 16) | (k << 8) | k;
	}

	private static void register(final Identifier id, final int width, final int height, final int[] original, final int variant,
		final boolean recolorToo) {
		final int[][] levels = new int[LEVELS][];
		final int w0 = width * TILE;
		final int h0 = height * TILE;
		final float[] shade = variant == 0 ? SHADE : shades(variant);
		final int[] source = original.clone();
		if (recolorToo) {
			for (int i = 0; i < source.length; i++) {
				source[i] = recolor(source[i], variant);
			}
		}

		// Most detailed: every pixel becomes a shaded tile (see-through pixels stay see-through; a cut-away spot too).
		final int[] full = new int[w0 * h0];
		for (int ty = 0; ty < height; ty++) {
			for (int tx = 0; tx < width; tx++) {
				final int color = source[ty * width + tx];
				if ((color >>> 24) == 0) {
					continue;
				}
				for (int y = 0; y < TILE; y++) {
					final int row = (ty * TILE + y) * w0 + tx * TILE;
					for (int x = 0; x < TILE; x++) {
						final float f = shade[y * TILE + x];
						full[row + x] = f <= 0.0F ? 0 : scale(color, f);
					}
				}
			}
		}
		levels[0] = full;
		// Smaller versions: each pixel the average of four (never mixing two tiles), and the smallest is the original.
		for (int level = 1; level < LEVELS - 1; level++) {
			levels[level] = halve(levels[level - 1], w0 >> (level - 1), h0 >> (level - 1));
		}
		levels[LEVELS - 1] = source.clone();

		final GpuDevice device = RenderSystem.getDevice();
		final GpuTexture texture = device.createTexture(
			id.toString(), GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, GpuFormat.RGBA8_UNORM, w0, h0, 1, LEVELS
		);
		final CommandEncoder encoder = device.createCommandEncoder();
		for (int level = 0; level < LEVELS; level++) {
			final int lw = Math.max(1, w0 >> level);
			final int lh = Math.max(1, h0 >> level);
			try (NativeImage picture = new NativeImage(lw, lh, false)) {
				final int[] pixels = levels[level];
				for (int y = 0; y < lh; y++) {
					for (int x = 0; x < lw; x++) {
						picture.setPixel(x, y, pixels[y * lw + x]);
					}
				}
				encoder.writeToTexture(texture, picture, level, 0, 0, 0);
			}
		}
		Minecraft.getInstance().getTextureManager().register(id, new TileTexture(texture, device));
		REGISTERED.add(id);
	}

	private static int[] halve(final int[] pixels, final int width, final int height) {
		final int w = Math.max(1, width / 2);
		final int h = Math.max(1, height / 2);
		final int[] out = new int[w * h];
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				int a = 0;
				int r = 0;
				int g = 0;
				int b = 0;
				int seen = 0;
				for (int dy = 0; dy < 2; dy++) {
					for (int dx = 0; dx < 2; dx++) {
						final int c = pixels[Math.min(height - 1, y * 2 + dy) * width + Math.min(width - 1, x * 2 + dx)];
						a += c >>> 24;
						if ((c >>> 24) != 0) {
							// (a cut-away spot, a rounded corner or the gap round a tile, doesn't darken what's next to it)
							r += (c >> 16) & 0xFF;
							g += (c >> 8) & 0xFF;
							b += c & 0xFF;
							seen++;
						}
					}
				}
				out[y * w + x] = seen == 0 ? 0 : ((a / 4) << 24) | ((r / seen) << 16) | ((g / seen) << 8) | (b / seen);
			}
		}
		return out;
	}

	private static int scale(final int color, final float factor) {
		final int r = Math.min(255, Math.round(((color >> 16) & 0xFF) * factor));
		final int g = Math.min(255, Math.round(((color >> 8) & 0xFF) * factor));
		final int b = Math.min(255, Math.round((color & 0xFF) * factor));
		return (color & 0xFF000000) | (r << 16) | (g << 8) | b;
	}

	/** A texture with its smaller versions already filled in, sampled without blurring. */
	private static final class TileTexture extends AbstractTexture {
		TileTexture(final GpuTexture texture, final GpuDevice device) {
			this.texture = texture;
			this.textureView = device.createTextureView(texture);
			this.sampler = RenderSystem.getSamplerCache().getRepeat(FilterMode.NEAREST, true);
		}
	}
}
