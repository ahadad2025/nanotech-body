package nanotechbody.client.look;

import nanotechbody.NanoMath;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * The nanites' light: a cyan glow that is added on top of whatever is behind it (so it reads as
 * light, and shows up at night). Shapes here are written straight into a "glow" buffer
 * (position and color only), in camera space.
 */
public final class Glow {
	private Glow() {
	}

	/** Nanite cyan, and the near-white it turns when it's at its brightest. */
	private static final float CYAN_R = 0.16F;
	private static final float CYAN_G = 0.86F;
	private static final float CYAN_B = 1.0F;
	private static final float HOT_R = 0.8F;
	private static final float HOT_G = 1.0F;
	private static final float HOT_B = 1.0F;

	/** Kinetic violet, and the pale lilac it turns at its brightest. */
	private static final float VIOLET_R = 0.62F;
	private static final float VIOLET_G = 0.32F;
	private static final float VIOLET_B = 1.0F;
	private static final float HOT_VIOLET_R = 0.93F;
	private static final float HOT_VIOLET_G = 0.82F;
	private static final float HOT_VIOLET_B = 1.0F;

	/** Glow color as {@link #color(float, float)}, turned {@code violet} (0..1) of the way to kinetic violet. */
	public static int color(final float strength, final float hot, final float violet) {
		if (violet <= 0.0F) {
			return color(strength, hot);
		}
		final float v = NanoMath.clamp(violet, 0.0F, 1.0F);
		final float s = NanoMath.clamp(strength, 0.0F, 1.0F);
		final float w = NanoMath.clamp(hot, 0.0F, 1.0F);
		final float baseR = Mth.lerp(v, CYAN_R, VIOLET_R);
		final float baseG = Mth.lerp(v, CYAN_G, VIOLET_G);
		final float baseB = Mth.lerp(v, CYAN_B, VIOLET_B);
		final float hotR = Mth.lerp(v, HOT_R, HOT_VIOLET_R);
		final float hotG = Mth.lerp(v, HOT_G, HOT_VIOLET_G);
		final float hotB = Mth.lerp(v, HOT_B, HOT_VIOLET_B);
		final int a = Math.round(s * 255.0F);
		final int r = Math.round((baseR + (hotR - baseR) * w) * 255.0F);
		final int g = Math.round((baseG + (hotG - baseG) * w) * 255.0F);
		final int b = Math.round((baseB + (hotB - baseB) * w) * 255.0F);
		return (a << 24) | (r << 16) | (g << 8) | b;
	}

	/**
	 * Glow color as {@link #color(float, float, float)}, in a light color of the player's own ({@code rgb}, see
	 * SuitColors) instead of nanite cyan: brightest, it turns most of the way to white the same way.
	 */
	public static int color(final float strength, final float hot, final float violet, final int rgb) {
		if (rgb == nanotechbody.form.SuitColors.OWN_LIGHTS || violet >= 1.0F) {
			return color(strength, hot, violet);
		}
		final float v = NanoMath.clamp(violet, 0.0F, 1.0F);
		final float s = NanoMath.clamp(strength, 0.0F, 1.0F);
		final float w = NanoMath.clamp(hot, 0.0F, 1.0F);
		final float r0 = ((rgb >> 16) & 0xFF) / 255.0F;
		final float g0 = ((rgb >> 8) & 0xFF) / 255.0F;
		final float b0 = (rgb & 0xFF) / 255.0F;
		// black lights stay dark: no light to turn white
		final float lift = Math.max(r0, Math.max(g0, b0)) * 0.75F;
		final float baseR = Mth.lerp(v, r0, VIOLET_R);
		final float baseG = Mth.lerp(v, g0, VIOLET_G);
		final float baseB = Mth.lerp(v, b0, VIOLET_B);
		final float hotR = Mth.lerp(v, r0 + (1.0F - r0) * lift, HOT_VIOLET_R);
		final float hotG = Mth.lerp(v, g0 + (1.0F - g0) * lift, HOT_VIOLET_G);
		final float hotB = Mth.lerp(v, b0 + (1.0F - b0) * lift, HOT_VIOLET_B);
		final int a = Math.round(s * 255.0F);
		final int r = Math.round(NanoMath.clamp(baseR + (hotR - baseR) * w, 0.0F, 1.0F) * 255.0F);
		final int g = Math.round(NanoMath.clamp(baseG + (hotG - baseG) * w, 0.0F, 1.0F) * 255.0F);
		final int b = Math.round(NanoMath.clamp(baseB + (hotB - baseB) * w, 0.0F, 1.0F) * 255.0F);
		return (a << 24) | (r << 16) | (g << 8) | b;
	}

	/** Glow color: {@code strength} 0..1 (how much light), {@code hot} 0..1 (how close to white). */
	public static int color(final float strength, final float hot) {
		final float s = NanoMath.clamp(strength, 0.0F, 1.0F);
		final float w = NanoMath.clamp(hot, 0.0F, 1.0F);
		final int a = Math.round(s * 255.0F);
		final int r = Math.round((CYAN_R + (HOT_R - CYAN_R) * w) * 255.0F);
		final int g = Math.round((CYAN_G + (HOT_G - CYAN_G) * w) * 255.0F);
		final int b = Math.round((CYAN_B + (HOT_B - CYAN_B) * w) * 255.0F);
		return (a << 24) | (r << 16) | (g << 8) | b;
	}

	/** Same color, no light (for the fading end of a streak). */
	public static int clear(final int color) {
		return color & 0x00FFFFFF;
	}

	/** Corner numbers: bit 0 = +X, bit 1 = +Y, bit 2 = +Z; outward-facing, the same winding the cubes use. */
	private static final int[][] FACE_CORNERS = {
		{0, 4, 6, 2}, {5, 1, 3, 7}, {5, 4, 0, 1}, {3, 2, 6, 7}, {1, 0, 2, 3}, {4, 5, 7, 6}
	};

	/**
	 * A glowing box around {@code (cx, cy, cz)} with half-axes {@code a} (x, y, z of each of its three axes,
	 * already scaled to half its size), seen from outside.
	 */
	public static void box(final VertexConsumer buffer, final float cx, final float cy, final float cz, final float[] a, final int color) {
		for (int[] face : FACE_CORNERS) {
			for (int corner : face) {
				final float sx = (corner & 1) != 0 ? 1.0F : -1.0F;
				final float sy = (corner & 2) != 0 ? 1.0F : -1.0F;
				final float sz = (corner & 4) != 0 ? 1.0F : -1.0F;
				buffer.addVertex(
					cx + sx * a[0] + sy * a[3] + sz * a[6],
					cy + sx * a[1] + sy * a[4] + sz * a[7],
					cz + sx * a[2] + sy * a[5] + sz * a[8]
				).setColor(color);
			}
		}
	}

	/** A streak of light from a bright head to a faded tail (two crossed ribbons, so it shows from any side). */
	public static void streak(
		final VertexConsumer buffer, final float hx, final float hy, final float hz, final float tx, final float ty, final float tz,
		final float width, final int headColor, final int tailColor
	) {
		float dx = tx - hx;
		float dy = ty - hy;
		float dz = tz - hz;
		final float length = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
		if (length < 1.0E-4F) {
			return;
		}
		dx /= length;
		dy /= length;
		dz /= length;
		// any direction across the streak, then a second one across both
		float ax = 0.0F;
		float ay = 1.0F;
		float az = 0.0F;
		if (Math.abs(dy) > 0.9F) {
			ax = 1.0F;
			ay = 0.0F;
		}
		float s1x = dy * az - dz * ay;
		float s1y = dz * ax - dx * az;
		float s1z = dx * ay - dy * ax;
		final float s1 = (float) Math.sqrt(s1x * s1x + s1y * s1y + s1z * s1z);
		s1x /= s1;
		s1y /= s1;
		s1z /= s1;
		final float s2x = dy * s1z - dz * s1y;
		final float s2y = dz * s1x - dx * s1z;
		final float s2z = dx * s1y - dy * s1x;
		final float half = width * 0.5F;
		ribbon(buffer, hx, hy, hz, tx, ty, tz, s1x * half, s1y * half, s1z * half, headColor, tailColor);
		ribbon(buffer, hx, hy, hz, tx, ty, tz, s2x * half, s2y * half, s2z * half, headColor, tailColor);
	}

	/** One flat strip from head to tail, {@code (wx, wy, wz)} wide on each side, drawn from both sides. */
	private static void ribbon(
		final VertexConsumer buffer, final float hx, final float hy, final float hz, final float tx, final float ty, final float tz,
		final float wx, final float wy, final float wz, final int headColor, final int tailColor
	) {
		quad2(buffer,
			hx + wx, hy + wy, hz + wz, headColor,
			hx - wx, hy - wy, hz - wz, headColor,
			tx - wx, ty - wy, tz - wz, tailColor,
			tx + wx, ty + wy, tz + wz, tailColor);
	}

	/**
	 * A flat ring (a shockwave) around {@code c}, in the plane facing {@code n} (unit length):
	 * brightest along radius {@code r}, fading out to {@code r - w} and {@code r + w}.
	 */
	public static void ring(
		final VertexConsumer buffer, final float cx, final float cy, final float cz, final float nx, final float ny, final float nz,
		final float r, final float w, final int color, final int segments
	) {
		float ax = 0.0F;
		float ay = 1.0F;
		float az = 0.0F;
		if (Math.abs(ny) > 0.9F) {
			ax = 1.0F;
			ay = 0.0F;
		}
		float e1x = ny * az - nz * ay;
		float e1y = nz * ax - nx * az;
		float e1z = nx * ay - ny * ax;
		final float e1 = (float) Math.sqrt(e1x * e1x + e1y * e1y + e1z * e1z);
		e1x /= e1;
		e1y /= e1;
		e1z /= e1;
		final float e2x = ny * e1z - nz * e1y;
		final float e2y = nz * e1x - nx * e1z;
		final float e2z = nx * e1y - ny * e1x;
		final float inner = Math.max(0.0F, r - w);
		final float outer = r + w;
		final int faded = clear(color);
		float lastCos = 1.0F;
		float lastSin = 0.0F;
		for (int i = 1; i <= segments; i++) {
			final float angle = (float) (Math.PI * 2.0 * i / segments);
			final float cos = Mth.cos(angle);
			final float sin = Mth.sin(angle);
			final float d0x = e1x * lastCos + e2x * lastSin;
			final float d0y = e1y * lastCos + e2y * lastSin;
			final float d0z = e1z * lastCos + e2z * lastSin;
			final float d1x = e1x * cos + e2x * sin;
			final float d1y = e1y * cos + e2y * sin;
			final float d1z = e1z * cos + e2z * sin;
			quad2(buffer,
				cx + d0x * inner, cy + d0y * inner, cz + d0z * inner, faded,
				cx + d1x * inner, cy + d1y * inner, cz + d1z * inner, faded,
				cx + d1x * r, cy + d1y * r, cz + d1z * r, color,
				cx + d0x * r, cy + d0y * r, cz + d0z * r, color);
			quad2(buffer,
				cx + d0x * r, cy + d0y * r, cz + d0z * r, color,
				cx + d1x * r, cy + d1y * r, cz + d1z * r, color,
				cx + d1x * outer, cy + d1y * outer, cz + d1z * outer, faded,
				cx + d0x * outer, cy + d0y * outer, cz + d0z * outer, faded);
			lastCos = cos;
			lastSin = sin;
		}
	}

	/**
	 * (1.18.0) A soft glow round a light: a square facing the camera (at the origin) with a round, soft-edged glow drawn on
	 * it (see HALO), for the see-through beacon beam's kind of buffer, which lays its light over what's behind it without
	 * hiding anything (1.17.0 tried see-through boxes in the glow's own buffer, which hides what's behind its shapes, and
	 * they showed as boxes). {@code color}'s alpha is how strong it is.
	 */
	public static void halo(final VertexConsumer buffer, final float cx, final float cy, final float cz, final float radius, final int wanted) {
		// (1.33.9: a shader pack makes its own shine round whatever glows, and all of this on top of it drowned the suit's face)
		final int color = nanotechbody.client.gadget.ShaderCheck.shadersOn() ? (wanted >>> 24) * 3 / 5 << 24 | wanted & 0xFFFFFF : wanted;
		final float distance = (float) Math.sqrt(cx * cx + cy * cy + cz * cz);
		final int alpha = color >>> 24;
		if (distance < 1.0E-3F || alpha == 0) {
			return;
		}
		final float nx = cx / distance;
		final float ny = cy / distance;
		final float nz = cz / distance;
		// two directions across the line of sight
		float ax = 0.0F;
		float ay = 1.0F;
		float az = 0.0F;
		if (Math.abs(ny) > 0.9F) {
			ax = 1.0F;
			ay = 0.0F;
		}
		float e1x = ny * az - nz * ay;
		float e1y = nz * ax - nx * az;
		float e1z = nx * ay - ny * ax;
		final float e1 = (float) Math.sqrt(e1x * e1x + e1y * e1y + e1z * e1z);
		e1x = e1x / e1 * radius;
		e1y = e1y / e1 * radius;
		e1z = e1z / e1 * radius;
		final float e2x = (e1y * nz - e1z * ny);
		final float e2y = (e1z * nx - e1x * nz);
		final float e2z = (e1x * ny - e1y * nx);
		// (both ways round: whichever way the buffer culls)
		corner(buffer, cx - e1x - e2x, cy - e1y - e2y, cz - e1z - e2z, color, 0.0F, 0.0F);
		corner(buffer, cx + e1x - e2x, cy + e1y - e2y, cz + e1z - e2z, color, 1.0F, 0.0F);
		corner(buffer, cx + e1x + e2x, cy + e1y + e2y, cz + e1z + e2z, color, 1.0F, 1.0F);
		corner(buffer, cx - e1x + e2x, cy - e1y + e2y, cz - e1z + e2z, color, 0.0F, 1.0F);
		corner(buffer, cx - e1x + e2x, cy - e1y + e2y, cz - e1z + e2z, color, 0.0F, 1.0F);
		corner(buffer, cx + e1x + e2x, cy + e1y + e2y, cz + e1z + e2z, color, 1.0F, 1.0F);
		corner(buffer, cx + e1x - e2x, cy + e1y - e2y, cz + e1z - e2z, color, 1.0F, 0.0F);
		corner(buffer, cx - e1x - e2x, cy - e1y - e2y, cz - e1z - e2z, color, 0.0F, 0.0F);
	}

	public static void faces(final VertexConsumer buffer, final float cx, final float cy, final float cz, final float[] a, final int faces, final int color) {
		for (int face = 0; face < 6; face++) {
			if ((faces & 1 << face) != 0) {
				for (int corner : FACE_CORNERS[face]) {
					float sx = (corner & 1) != 0 ? 1.0F : -1.0F;
					float sy = (corner & 2) != 0 ? 1.0F : -1.0F;
					float sz = (corner & 4) != 0 ? 1.0F : -1.0F;
					corner(
						buffer,
						cx + sx * a[0] + sy * a[3] + sz * a[6],
						cy + sx * a[1] + sy * a[4] + sz * a[7],
						cz + sx * a[2] + sy * a[5] + sz * a[8],
						color,
						0.5F,
						0.5F
					);
				}
			}
		}
	}

	/**
	 * (1.33.9) What a halo is drawn with. A shader pack draws a beacon's beam its own way (a screen of dots, as bright as
	 * the real one), so with one on, a halo goes the way a spider's eyes do: light on top, soft at its edge.
	 */
	public static net.minecraft.client.renderer.rendertype.RenderType haloType() {
		return nanotechbody.client.gadget.ShaderCheck.shadersOn() ? net.minecraft.client.renderer.rendertype.RenderTypes.eyes(HALO) : net.minecraft.client.renderer.rendertype.RenderTypes.beaconBeam(HALO, true);
	}

	/** The soft round glow drawn on a halo (see halo). */
	public static final net.minecraft.resources.Identifier HALO = net.minecraft.resources.Identifier.fromNamespaceAndPath(
		nanotechbody.NanotechBody.MOD_ID, "textures/misc/halo.png");

	private static void corner(final VertexConsumer buffer, final float x, final float y, final float z, final int color, final float u, final float v) {
		buffer.addVertex(x, y, z, color, u, v, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, 0xF000F0, 0.0F, 1.0F, 0.0F);
	}

	/** A quad seen from both sides (the glow is drawn with back sides hidden). */
	private static void quad2(
		final VertexConsumer b,
		final float x0, final float y0, final float z0, final int c0,
		final float x1, final float y1, final float z1, final int c1,
		final float x2, final float y2, final float z2, final int c2,
		final float x3, final float y3, final float z3, final int c3
	) {
		b.addVertex(x0, y0, z0).setColor(c0);
		b.addVertex(x1, y1, z1).setColor(c1);
		b.addVertex(x2, y2, z2).setColor(c2);
		b.addVertex(x3, y3, z3).setColor(c3);
		b.addVertex(x3, y3, z3).setColor(c3);
		b.addVertex(x2, y2, z2).setColor(c2);
		b.addVertex(x1, y1, z1).setColor(c1);
		b.addVertex(x0, y0, z0).setColor(c0);
	}
}
