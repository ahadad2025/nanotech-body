package nanotechbody.client.base;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import nanotechbody.base.Dome;
import nanotechbody.client.look.Glow;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * How a dome looks: a nearly see-through shell of nanite light (brighter where you look along it), a grid that shows
 * near you, a glowing line where it meets the ground, ripples where something meets it, and its rising: light runs
 * between the rods, then sweeps up into the dome. A dome switched off is just a faint outline at its rods.
 */
public final class DomeLook {
	private DomeLook() {
	}

	private record Ripple(Vec3 at, int kind, double start) {
	}

	private record Anim(boolean up, double start, @Nullable Dome dome) {
	}

	private static final List<Ripple> RIPPLES = new ArrayList<>();
	private static final Map<UUID, Anim> ANIMS = new HashMap<>();
	/** How long the light runs between the rods, then how long it takes to sweep up; how long a dome takes to fade out. */
	private static final double CRAWL = 0.9;
	private static final double SWEEP = 2.4;
	private static final double FALL = 1.2;
	private static final double RIPPLE = 0.9;
	/** The grid shows within this many blocks of you. */
	private static final double NEAR = 22.0;

	private static @Nullable RenderType glass;

	/**
	 * What the dome is drawn with: light added on top, like lightning, but never written into the depth the game keeps, so
	 * it never hides what's behind it (1.16.1: water, glass and ice past the wall vanished; they're drawn after it).
	 */
	private static RenderType glass() {
		if (glass == null) {
			final RenderPipeline plain = RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
				.withLocation(Identifier.fromNamespaceAndPath(nanotechbody.NanotechBody.MOD_ID, "pipeline/dome_glass"))
				.withVertexShader(Identifier.withDefaultNamespace("core/rendertype_lightning"))
				.withFragmentShader(Identifier.withDefaultNamespace("core/rendertype_lightning"))
				.withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
				.withPrimitiveTopology(PrimitiveTopology.QUADS)
				// (the game's depth runs backwards: nearer is greater; tested against, never written)
				.withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
				.withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
				.build();
			glass = RenderType.create("nanotechbody_dome_glass", RenderSetup.builder(stage -> stage == null ? plain
				: RenderPipelines.additiveVisualEffect(new RenderPipelines.AdditiveVisualEffectParameters(PrimitiveTopology.QUADS, stage)))
				.sortOnUpload().createRenderSetup());
		}
		return glass;
	}

	static double now() {
		return System.nanoTime() / 1.0E9;
	}

	static void ripple(final Vec3 at, final int kind) {
		synchronized (RIPPLES) {
			RIPPLES.add(new Ripple(at, kind, now()));
			while (RIPPLES.size() > 64) {
				RIPPLES.remove(0);
			}
		}
	}

	static void formed(final UUID set, final boolean up) {
		synchronized (ANIMS) {
			ANIMS.put(set, new Anim(up, now(), up ? null : ClientDomes.byId(set)));
		}
	}

	static void clear() {
		synchronized (RIPPLES) {
			RIPPLES.clear();
		}
		synchronized (ANIMS) {
			ANIMS.clear();
		}
	}

	public static void draw(final LevelSubmitContext context) {
		final Minecraft minecraft = Minecraft.getInstance();
		final ClientLevel level = minecraft.level;
		if (level == null) {
			return;
		}
		final double t = now();
		final List<Dome> domes = ClientDomes.domes();
		final List<Anim> falling = new ArrayList<>();
		final Map<UUID, Anim> anims;
		synchronized (ANIMS) {
			ANIMS.values().removeIf(a -> t - a.start > (a.up ? CRAWL + SWEEP : FALL) + 0.5);
			anims = ANIMS.isEmpty() ? Map.of() : new HashMap<>(ANIMS);
		}
		for (Anim anim : anims.values()) {
			if (!anim.up && anim.dome != null && t - anim.start < FALL) {
				falling.add(anim);
			}
		}
		final List<Ripple> ripples;
		synchronized (RIPPLES) {
			RIPPLES.removeIf(r -> t - r.start > RIPPLE);
			ripples = RIPPLES.isEmpty() ? List.of() : new ArrayList<>(RIPPLES);
		}
		if (domes.isEmpty() && falling.isEmpty() && ripples.isEmpty()) {
			return;
		}
		final Vec3 eye = minecraft.gameRenderer.mainCamera().position();
		final double reach = minecraft.options.getEffectiveRenderDistance() * 16.0 + 48.0;
		context.submitNodeCollector().submitCustomGeometry(context.poseStack(), glass(), (pose, buffer) -> {
			final Painter paint = new Painter(pose.pose(), buffer, eye);
			for (Dome dome : domes) {
				if (Dome.gap(dome.box, new net.minecraft.world.phys.AABB(eye, eye)) > reach) {
					continue;
				}
				if (!dome.on) {
					outline(paint, dome, 1.0);
					continue;
				}
				// (a dome merged from several sets rises again when any of them forms)
				Anim anim = null;
				for (UUID member : dome.members) {
					final Anim one = anims.get(member);
					if (one != null && (anim == null || one.start > anim.start)) {
						anim = one;
					}
				}
				if (anim != null && anim.up) {
					final double age = t - anim.start;
					crawl(paint, dome, Math.min(1.0, age / CRAWL));
					if (age > CRAWL) {
						final double k = Math.min(1.0, (age - CRAWL) / SWEEP);
						final double e = k * k * (3.0 - 2.0 * k);
						shell(paint, dome, level, dome.rodY() + (dome.top - dome.rodY()) * e, 1.0, true);
					}
				} else {
					shell(paint, dome, level, Double.MAX_VALUE, 1.0, false);
				}
			}
			for (Anim anim : falling) {
				final double k = (t - anim.start) / FALL;
				shell(paint, anim.dome, level, Double.MAX_VALUE, 1.0 - k, false);
			}
			for (Ripple ripple : ripples) {
				ring(paint, ripple, t);
			}
		});
	}

	/** The shell: walls and roof, faint (brighter where you look along it), with the grid near you and the ground line. */
	private static void shell(final Painter paint, final Dome dome, final ClientLevel level, final double limitY, final double fade,
		final boolean rising) {
		final double[][] walls = dome.walls();
		final double[] wx = walls[0];
		final double[] wz = walls[1];
		final int n = wx.length;
		final Vec3 eye = paint.eye;
		final double low = Math.max(dome.minY, eye.y - 96.0);
		final double wallTop = Math.min(dome.wallTop, limitY);
		for (int i = 0; i < n; i++) {
			final int j = (i + 1) % n;
			final double length = Math.hypot(wx[j] - wx[i], wz[j] - wz[i]);
			final Vec3 normal = new Vec3(dome.wallNormalX(i), 0.0, dome.wallNormalZ(i));
			// the faint fill, in pieces about 8 blocks each way (so how bright it is can follow your view)
			if (wallTop > low) {
				final int along = Math.max(1, (int) Math.ceil(length / 8.0));
				final int up = Math.max(1, (int) Math.ceil((wallTop - low) / 8.0));
				for (int a = 0; a < along; a++) {
					final double f0 = (double) a / along;
					final double f1 = (double) (a + 1) / along;
					final double x0 = Mth.lerp(f0, wx[i], wx[j]);
					final double z0 = Mth.lerp(f0, wz[i], wz[j]);
					final double x1 = Mth.lerp(f1, wx[i], wx[j]);
					final double z1 = Mth.lerp(f1, wz[i], wz[j]);
					for (int b = 0; b < up; b++) {
						final double y0 = Mth.lerp((double) b / up, low, wallTop);
						final double y1 = Mth.lerp((double) (b + 1) / up, low, wallTop);
						paint.quad(x0, y0, z0, x1, y0, z1, x1, y1, z1, x0, y1, z0,
							fill(paint, x0, y0, z0, normal, fade), fill(paint, x1, y0, z1, normal, fade),
							fill(paint, x1, y1, z1, normal, fade), fill(paint, x0, y1, z0, normal, fade));
					}
				}
			}
			// the grid near you: lines every 4 blocks
			final double toWall = Math.abs((eye.x - wx[i]) * normal.x + (eye.z - wz[i]) * normal.z);
			if (toWall < NEAR) {
				final double ux = (wx[j] - wx[i]) / length;
				final double uz = (wz[j] - wz[i]) / length;
				final double along = (eye.x - wx[i]) * ux + (eye.z - wz[i]) * uz;
				final double from = Math.max(0.0, Math.floor((along - NEAR) / 4.0) * 4.0);
				final double to = Math.min(length, along + NEAR);
				for (double s = from; s <= to; s += 4.0) {
					final double x = wx[i] + ux * s;
					final double z = wz[i] + uz * s;
					final double y0 = Math.max(low, eye.y - NEAR);
					final double y1 = Math.min(wallTop, eye.y + NEAR);
					if (y1 > y0) {
						paint.line(x, y0, z, x, y1, z, normal, 0.05, gridColor(paint, x, (y0 + y1) / 2, z, fade), true);
					}
				}
				for (double y = Math.ceil(Math.max(low, eye.y - NEAR) / 4.0) * 4.0; y <= Math.min(wallTop, eye.y + NEAR); y += 4.0) {
					final double s0 = Math.max(0.0, along - NEAR);
					final double s1 = Math.min(length, along + NEAR);
					if (s1 > s0) {
						paint.line(wx[i] + ux * s0, y, wz[i] + uz * s0, wx[i] + ux * s1, y, wz[i] + uz * s1, normal, 0.05,
							gridColor(paint, wx[i] + ux * along, y, wz[i] + uz * along, fade), true);
					}
				}
			}
			// where it meets the ground
			if (Math.hypot(eye.x - (wx[i] + wx[j]) / 2, eye.z - (wz[i] + wz[j]) / 2) < length / 2 + 112.0) {
				for (double s = 0.5; s < length; s += 1.0) {
					final double x = Mth.lerp(s / length, wx[i], wx[j]);
					final double z = Mth.lerp(s / length, wz[i], wz[j]);
					final double gx = x - normal.x * 0.6;
					final double gz = z - normal.z * 0.6;
					final int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(gx), Mth.floor(gz));
					if (ground < low || ground > wallTop || Math.abs(ground - eye.y) > 128) {
						continue;
					}
					final double half = 0.5;
					final double xa = Mth.lerp((s - half) / length, wx[i], wx[j]);
					final double za = Mth.lerp((s - half) / length, wz[i], wz[j]);
					final double xb = Mth.lerp(Math.min(length, s + half) / length, wx[i], wx[j]);
					final double zb = Mth.lerp(Math.min(length, s + half) / length, wz[i], wz[j]);
					// (1.17.0: a softer, lower line of light)
					final int bright = Glow.color((float) (0.3 * fade), 0.3F);
					final int clear = Glow.clear(bright);
					paint.quad(xa, ground, za, xb, ground, zb, xb, ground + 0.5, zb, xa, ground + 0.5, za, bright, bright, clear, clear);
				}
			}
		}
		// the roof: rings from the walls' top to the middle
		if (limitY > dome.wallTop) {
			roof(paint, dome, wx, wz, limitY, fade);
		}
		// the rising light's edge
		if (rising && limitY < dome.top) {
			band(paint, dome, wx, wz, limitY, fade);
		}
	}

	private static void roof(final Painter paint, final Dome dome, final double[] wx, final double[] wz, final double limitY,
		final double fade) {
		// points round the walls' top, about every 6 blocks
		final List<double[]> rim = new ArrayList<>();
		final int n = wx.length;
		for (int i = 0; i < n; i++) {
			final int j = (i + 1) % n;
			final double length = Math.hypot(wx[j] - wx[i], wz[j] - wz[i]);
			final int pieces = Math.max(1, (int) Math.ceil(length / 6.0));
			for (int k = 0; k < pieces; k++) {
				rim.add(new double[] {Mth.lerp((double) k / pieces, wx[i], wx[j]), Mth.lerp((double) k / pieces, wz[i], wz[j])});
			}
		}
		final int rings = 10;
		final int m = rim.size();
		for (int r = 0; r < rings; r++) {
			final double s0 = (double) r / rings;
			final double s1 = (double) (r + 1) / rings;
			for (int k = 0; k < m; k++) {
				final double[] a = rim.get(k);
				final double[] b = rim.get((k + 1) % m);
				final double ax0 = dome.cx + (a[0] - dome.cx) * (1 - s0);
				final double az0 = dome.cz + (a[1] - dome.cz) * (1 - s0);
				final double bx0 = dome.cx + (b[0] - dome.cx) * (1 - s0);
				final double bz0 = dome.cz + (b[1] - dome.cz) * (1 - s0);
				final double ax1 = dome.cx + (a[0] - dome.cx) * (1 - s1);
				final double az1 = dome.cz + (a[1] - dome.cz) * (1 - s1);
				final double bx1 = dome.cx + (b[0] - dome.cx) * (1 - s1);
				final double bz1 = dome.cz + (b[1] - dome.cz) * (1 - s1);
				final double ay0 = r == 0 ? dome.wallTop : dome.roofY(ax0, az0);
				final double by0 = r == 0 ? dome.wallTop : dome.roofY(bx0, bz0);
				final double ay1 = dome.roofY(ax1, az1);
				final double by1 = dome.roofY(bx1, bz1);
				if (Math.min(ay0, by0) > limitY) {
					continue;
				}
				final Vec3 normal = roofNormal(dome, (ax0 + bx1) / 2, (az0 + bz1) / 2, s0);
				paint.quad(ax0, ay0, az0, bx0, by0, bz0, bx1, by1, bz1, ax1, ay1, az1,
					fill(paint, ax0, ay0, az0, normal, fade), fill(paint, bx0, by0, bz0, normal, fade),
					fill(paint, bx1, by1, bz1, normal, fade), fill(paint, ax1, ay1, az1, normal, fade));
				// the grid near you: the rings and the lines to the middle
				final double mx = (ax0 + bx0) / 2;
				final double my = (ay0 + by0) / 2;
				final double mz = (az0 + bz0) / 2;
				if (paint.eye.distanceToSqr(mx, my, mz) < NEAR * NEAR * 1.5) {
					final int color = gridColor(paint, mx, my, mz, fade);
					paint.line(ax0, ay0 + 0.02, az0, bx0, by0 + 0.02, bz0, normal, 0.06, color, false);
					paint.line(ax0, ay0 + 0.02, az0, ax1, ay1 + 0.02, az1, normal, 0.06, color, false);
				}
			}
		}
	}

	/** Which way the roof faces here: out like the walls at its rim, up in the middle. */
	private static Vec3 roofNormal(final Dome dome, final double x, final double z, final double s) {
		final Vec3 out = dome.outward(new Vec3(x, 0.0, z));
		return out.scale(1.0 - s).add(0.0, 0.4 + s, 0.0).normalize();
	}

	/** The rising light's edge: a bright band round the walls (or the roof) at this height. */
	private static void band(final Painter paint, final Dome dome, final double[] wx, final double[] wz, final double y, final double fade) {
		final int bright = Glow.color((float) (0.8 * fade), 0.7F);
		final int clear = Glow.clear(bright);
		final int n = wx.length;
		for (int i = 0; i < n; i++) {
			final int j = (i + 1) % n;
			if (y <= dome.wallTop) {
				paint.quad(wx[i], y - 0.6, wz[i], wx[j], y - 0.6, wz[j], wx[j], y, wz[j], wx[i], y, wz[i], clear, clear, bright, bright);
				paint.quad(wx[i], y, wz[i], wx[j], y, wz[j], wx[j], y + 0.25, wz[j], wx[i], y + 0.25, wz[i], bright, bright, clear, clear);
			} else {
				// over the roof: where it reaches this height, about (between the rim and the middle)
				final double s = Math.sqrt(Math.max(0.0, Math.min(1.0, 1.0 - Math.pow(1.0 - (y - dome.wallTop) / dome.rise, 2))));
				final double ax = dome.cx + (wx[i] - dome.cx) * (1 - s);
				final double az = dome.cz + (wz[i] - dome.cz) * (1 - s);
				final double bx = dome.cx + (wx[j] - dome.cx) * (1 - s);
				final double bz = dome.cz + (wz[j] - dome.cz) * (1 - s);
				paint.line(ax, y, az, bx, y, bz, new Vec3(0, 1, 0), 0.35, bright, false);
			}
		}
	}

	/** Light running from each rod to the next along the ground, as a dome forms. */
	private static void crawl(final Painter paint, final Dome dome, final double k) {
		final double[][] walls = dome.walls();
		final double[] wx = walls[0];
		final double[] wz = walls[1];
		final double y = dome.rodY() + 0.15;
		final int bright = Glow.color(0.9F, 0.8F);
		for (int i = 0; i < wx.length; i++) {
			final int j = (i + 1) % wx.length;
			final double x1 = Mth.lerp(k, wx[i], wx[j]);
			final double z1 = Mth.lerp(k, wz[i], wz[j]);
			paint.line(wx[i], y, wz[i], x1, y, z1, new Vec3(0, 1, 0), 0.18, bright, false);
			paint.line(wx[i], y, wz[i], wx[i], y + 3.0 * k, wz[i], new Vec3(dome.wallNormalX(i), 0, dome.wallNormalZ(i)), 0.12, bright, false);
		}
	}

	/** A dome switched off: a faint line round its rods. */
	private static void outline(final Painter paint, final Dome dome, final double fade) {
		final double[][] walls = dome.walls();
		final double[] wx = walls[0];
		final double[] wz = walls[1];
		final double y = dome.rodY() + 0.1;
		final int faint = Glow.color((float) (0.25 * fade), 0.1F);
		for (int i = 0; i < wx.length; i++) {
			final int j = (i + 1) % wx.length;
			final double length = Math.hypot(wx[j] - wx[i], wz[j] - wz[i]);
			for (double s = 0.0; s < length; s += 2.0) {
				final double e = Math.min(length, s + 1.0);
				paint.line(Mth.lerp(s / length, wx[i], wx[j]), y, Mth.lerp(s / length, wz[i], wz[j]),
					Mth.lerp(e / length, wx[i], wx[j]), y, Mth.lerp(e / length, wz[i], wz[j]), new Vec3(0, 1, 0), 0.08, faint, false);
			}
		}
	}

	/** A ripple: a ring running out over the dome from where something met it. */
	private static void ring(final Painter paint, final Ripple ripple, final double t) {
		final Dome dome = ClientDomes.guardAt(ripple.at) != null ? ClientDomes.guardAt(ripple.at) : nearest(ripple.at);
		if (dome == null) {
			return;
		}
		final double k = (t - ripple.start) / RIPPLE;
		final double radius = 0.4 + (ripple.kind == 2 ? 2.5 : 4.0) * Math.sqrt(k);
		final Vec3 normal = dome.surfaceNormal(ripple.at);
		final Vec3 side = Math.abs(normal.y) > 0.9 ? new Vec3(1, 0, 0) : normal.cross(new Vec3(0, 1, 0)).normalize();
		final Vec3 up = normal.cross(side).normalize();
		final int color = Glow.color((float) (0.9 * (1.0 - k) * (1.0 - k)), 0.6F);
		final int segments = 28;
		Vec3 last = null;
		for (int s = 0; s <= segments; s++) {
			final double a = s * Math.PI * 2.0 / segments;
			final Vec3 p = ripple.at.add(side.scale(Math.cos(a) * radius)).add(up.scale(Math.sin(a) * radius)).add(normal.scale(0.05));
			if (last != null) {
				paint.line(last.x, last.y, last.z, p.x, p.y, p.z, normal, 0.09, color, false);
			}
			last = p;
		}
	}

	private static @Nullable Dome nearest(final Vec3 at) {
		Dome best = null;
		double bestGap = 3.0;
		for (Dome dome : ClientDomes.domes()) {
			final double gap = Math.abs(dome.edge(at.x, at.z) - Dome.PAD);
			if (gap < bestGap) {
				bestGap = gap;
				best = dome;
			}
		}
		return best;
	}

	/** How bright the fill is here: faint face-on, brighter where you look along it, fading far off. */
	private static int fill(final Painter paint, final double x, final double y, final double z, final Vec3 normal, final double fade) {
		final double dx = x - paint.eye.x;
		final double dy = y - paint.eye.y;
		final double dz = z - paint.eye.z;
		final double distance = Math.sqrt(dx * dx + dy * dy + dz * dz) + 1.0E-6;
		final double facing = Math.abs((dx * normal.x + dy * normal.y + dz * normal.z) / distance);
		final double grazing = 1.0 - facing;
		final double near = distance < 48.0 ? 1.0 : Math.max(0.45, 1.0 - (distance - 48.0) / 300.0);
		// (1.17.0: evener: brighter facing you, less bright edge-on, so no harsh band low down and no dark patch overhead;
		// and a slow shimmer drifting across it, so it reads as a living field, not a film)
		final double wave = 0.5 + 0.5 * Math.sin(paint.time * 0.45 + (x + z) * 0.045 + y * 0.07);
		final double shimmer = 0.85 + 0.45 * wave * wave * wave * wave;
		return Glow.color((float) ((0.035 + 0.06 * grazing * grazing * grazing) * near * fade * shimmer), 0.15F);
	}

	private static int gridColor(final Painter paint, final double x, final double y, final double z, final double fade) {
		final double distance = paint.eye.distanceTo(new Vec3(x, y, z));
		final double k = Math.max(0.0, 1.0 - distance / NEAR);
		return Glow.color((float) (0.28 * k * k * fade), 0.35F);
	}

	/** Writes quads (both faces) in camera space. */
	private static final class Painter {
		final Matrix4f matrix;
		final VertexConsumer buffer;
		final Vec3 eye;
		/** (1.17.0) Seconds, for the slow shimmer that drifts across the shell. */
		final double time = System.currentTimeMillis() % 3_600_000L / 1000.0;
		private final Vector3f a = new Vector3f();

		Painter(final Matrix4f matrix, final VertexConsumer buffer, final Vec3 eye) {
			this.matrix = matrix;
			this.buffer = buffer;
			this.eye = eye;
		}

		private void vertex(final double x, final double y, final double z, final int color) {
			matrix.transformPosition((float) (x - eye.x), (float) (y - eye.y), (float) (z - eye.z), a);
			buffer.addVertex(a.x, a.y, a.z).setColor(color);
		}

		void quad(final double x0, final double y0, final double z0, final double x1, final double y1, final double z1,
			final double x2, final double y2, final double z2, final double x3, final double y3, final double z3,
			final int c0, final int c1, final int c2, final int c3) {
			if (((c0 | c1 | c2 | c3) >>> 24) == 0) {
				return;
			}
			vertex(x0, y0, z0, c0);
			vertex(x1, y1, z1, c1);
			vertex(x2, y2, z2, c2);
			vertex(x3, y3, z3, c3);
			vertex(x3, y3, z3, c3);
			vertex(x2, y2, z2, c2);
			vertex(x1, y1, z1, c1);
			vertex(x0, y0, z0, c0);
		}

		/** A thin strip from one point to another, lying on a surface facing `normal`. */
		void line(final double x0, final double y0, final double z0, final double x1, final double y1, final double z1, final Vec3 normal,
			final double width, final int color, final boolean softEnds) {
			if ((color >>> 24) == 0) {
				return;
			}
			final Vec3 along = new Vec3(x1 - x0, y1 - y0, z1 - z0);
			Vec3 side = along.cross(normal);
			if (side.lengthSqr() < 1.0E-9) {
				side = along.cross(new Vec3(0, 1, 0));
				if (side.lengthSqr() < 1.0E-9) {
					side = new Vec3(1, 0, 0);
				}
			}
			side = side.normalize().scale(width / 2.0);
			final int end = softEnds ? Glow.clear(color) : color;
			quad(x0 - side.x, y0 - side.y, z0 - side.z, x1 - side.x, y1 - side.y, z1 - side.z,
				x1 + side.x, y1 + side.y, z1 + side.z, x0 + side.x, y0 + side.y, z0 + side.z, end, end, end, end);
			if (softEnds) {
				// bright in the middle: two halves meeting at full strength
				final double mx = (x0 + x1) / 2;
				final double my = (y0 + y1) / 2;
				final double mz = (z0 + z1) / 2;
				quad(x0 - side.x, y0 - side.y, z0 - side.z, mx - side.x, my - side.y, mz - side.z,
					mx + side.x, my + side.y, mz + side.z, x0 + side.x, y0 + side.y, z0 + side.z, end, color, color, end);
				quad(mx - side.x, my - side.y, mz - side.z, x1 - side.x, y1 - side.y, z1 - side.z,
					x1 + side.x, y1 + side.y, z1 + side.z, mx + side.x, my + side.y, mz + side.z, color, end, end, color);
			}
		}
	}
}
