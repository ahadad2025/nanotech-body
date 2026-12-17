package nanotechbody.client.look;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import nanotechbody.client.NanoLook;
import nanotechbody.client.NanoSettings;
import nanotechbody.form.Looks;
import nanotechbody.form.LooksMore;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoState;
import nanotechbody.form.SuitColors;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Footsteps of light (1.23.0), picked on Your look's Extras page (LooksMore): suited up, walking or running on the ground,
 * each step leaves glowing prints of the suit's light that fade after a few seconds, kicks up a few sparks of it, or sends a
 * ring of it out across the ground like a step on water. Not while crouching (a quiet way to go), swimming, riding or
 * flying, nor for anyone invisible. Everyone sees everyone's (within 48 blocks). Only a look.
 */
public final class FootstepLook {
	private FootstepLook() {
	}

	/** A step: where (the ground under the foot), which way the foot points (radians), when (seconds), how, in what light. */
	private record Step(double x, double y, double z, float yaw, float born, int kind, int rgb, long seed) {
	}

	/** One player's walking: the ground covered since the last step, and which foot is next. */
	private static final class Walk {
		double lastX;
		double lastZ;
		double covered;
		boolean left;
		boolean seen;
	}

	private static final float PRINT_LIFE = 4.0F;
	private static final float SPARK_LIFE = 0.8F;
	private static final float RIPPLE_LIFE = 0.7F;
	/** Ground between steps: walking, and running (a longer stride). */
	private static final double STRIDE = 0.8;
	private static final double RUN_STRIDE = 1.15;
	/** How far apart the feet are (from the middle, blocks). */
	private static final float FOOT_OUT = 0.13F;
	private static final double RANGE = 48.0;
	private static final int MOST = 240;

	private static final List<Step> STEPS = new ArrayList<>();
	private static final Map<Integer, Walk> WALKS = new HashMap<>();
	private static int made;

	/** How many steps have left something behind since the game started (for tests). */
	public static int made() {
		return made;
	}

	/** How many show right now (for tests). */
	public static int showing() {
		synchronized (STEPS) {
			return STEPS.size();
		}
	}

	public static void clear() {
		synchronized (STEPS) {
			STEPS.clear();
		}
		WALKS.clear();
	}

	private static float now() {
		return (System.nanoTime() / 1_000_000L) / 1000.0F;
	}

	/** Every tick: who has taken a step. */
	public static void tick(final Minecraft minecraft) {
		if (minecraft.level == null || minecraft.isPaused()) {
			return;
		}
		final float now = now();
		synchronized (STEPS) {
			STEPS.removeIf(step -> now - step.born() > life(step.kind()));
		}
		final Vec3 camera = minecraft.gameRenderer.mainCamera().position();
		final java.util.Set<Integer> here = new java.util.HashSet<>();
		for (Player player : minecraft.level.players()) {
			here.add(player.getId());
			final Walk walk = WALKS.computeIfAbsent(player.getId(), id -> new Walk());
			final double dx = player.getX() - walk.lastX;
			final double dz = player.getZ() - walk.lastZ;
			walk.lastX = player.getX();
			walk.lastZ = player.getZ();
			final int kind = LooksMore.steps(LooksMore.of(player));
			if (!walk.seen || kind == LooksMore.STEPS_NONE || !walking(player) || player.distanceToSqr(camera) > RANGE * RANGE) {
				walk.seen = true;
				walk.covered = 0.0;
				continue;
			}
			final double moved = Math.sqrt(dx * dx + dz * dz);
			if (moved > 2.0) {
				walk.covered = 0.0; // (teleported, not walked)
				continue;
			}
			walk.covered += moved;
			final double stride = player.isSprinting() ? RUN_STRIDE : STRIDE;
			if (walk.covered < stride) {
				continue;
			}
			walk.covered -= stride;
			walk.left = !walk.left;
			// the foot: beside the middle, on the way it's going
			final float yaw = (float) Math.atan2(-dx, dz);
			final float side = walk.left ? 1.0F : -1.0F;
			final double fx = player.getX() + Math.cos(yaw) * FOOT_OUT * side;
			final double fz = player.getZ() + Math.sin(yaw) * FOOT_OUT * side;
			final int colors = SuitColors.of(player);
			final int rgb = SuitColors.lightPaint(colors, Looks.style(Looks.of(player)));
			synchronized (STEPS) {
				if (STEPS.size() >= MOST) {
					STEPS.removeFirst();
				}
				STEPS.add(new Step(fx, player.getY(), fz, yaw, now, kind, rgb & 0xFFFFFF, player.getRandom().nextLong()));
			}
			made++;
		}
		WALKS.keySet().retainAll(here);
	}

	/** Walking or running on the ground, suited, as itself: steps leave something. */
	private static boolean walking(final Player player) {
		if (!player.onGround() || player.isCrouching() || player.isSpectator() || player.isInvisible() || player.isPassenger()
			|| player.isInWater() || player.isSwimming() || player.isFallFlying()) {
			return false;
		}
		final NanoState nano = NanoAttachments.get(player);
		return nano.absorbed() && nano.suited() && nano.form().bodyShaped() && NanoLook.drawsCubes(player);
	}

	private static float life(final int kind) {
		return kind == LooksMore.STEPS_PRINTS ? PRINT_LIFE : kind == LooksMore.STEPS_SPARKS ? SPARK_LIFE : RIPPLE_LIFE;
	}

	public static void draw(final LevelRenderContext context) {
		final List<Step> steps;
		synchronized (STEPS) {
			if (STEPS.isEmpty()) {
				return;
			}
			steps = new ArrayList<>(STEPS);
		}
		final Minecraft minecraft = Minecraft.getInstance();
		final Vec3 eye = minecraft.gameRenderer.mainCamera().position();
		final float now = now();
		// (Hide Lightning Flashes: softer)
		final float calm = NanoLook.calm() ? 0.6F : 1.0F;
		final PoseStack poseStack = context.poseStack();
		context.submitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.lightning(), (pose, buffer) -> {
			final Matrix4f m = pose.pose();
			final Vector3f at = new Vector3f();
			final Vector3f a = new Vector3f();
			final Vector3f b = new Vector3f();
			final Vector3f c = new Vector3f();
			final float[] axes = new float[9];
			for (Step step : steps) {
				final float t = (now - step.born()) / life(step.kind());
				if (t < 0.0F || t >= 1.0F) {
					continue;
				}
				final float x = (float) (step.x() - eye.x);
				final float y = (float) (step.y() - eye.y) + 0.015F;
				final float z = (float) (step.z() - eye.z);
				switch (step.kind()) {
					case LooksMore.STEPS_PRINTS -> {
						// a boot print: the sole and the heel, flat on the ground, bright at first, fading
						final float fade = (1.0F - t) * (1.0F - t) * Math.min(1.0F, t * 40.0F);
						final int color = Glow.color(0.8F * fade * calm, 0.3F * (1.0F - t), 0.0F, step.rgb());
						final float cos = Mth.cos(step.yaw());
						final float sin = Mth.sin(step.yaw());
						for (int part = 0; part < 2; part++) {
							// (along the foot: the sole in front, the heel behind)
							final float along = part == 0 ? 0.06F : -0.13F;
							final float halfLong = part == 0 ? 0.09F : 0.05F;
							final float halfWide = part == 0 ? 0.075F : 0.065F;
							flat(m, x - sin * along, y, z + cos * along, -sin * halfLong, cos * halfLong, cos * halfWide, sin * halfWide, at, a, b, c, axes);
							Glow.box(buffer, at.x, at.y, at.z, axes, color);
						}
					}
					case LooksMore.STEPS_SPARKS -> {
						// a few sparks kicked up, falling back, going out
						final RandomSource random = RandomSource.create(step.seed());
						final float time = t * SPARK_LIFE;
						for (int k = 0; k < 8; k++) {
							final float angle = random.nextFloat() * Mth.TWO_PI;
							final float out = 0.4F + random.nextFloat() * 0.8F;
							final float up = 1.6F + random.nextFloat() * 1.4F;
							final float sx = x + Mth.cos(angle) * out * time;
							final float sz = z + Mth.sin(angle) * out * time;
							final float sy = y + up * time - 4.9F * time * time;
							if (sy < y - 0.01F) {
								continue;
							}
							final float half = 0.032F * (1.0F - 0.5F * t);
							m.transformPosition(sx, sy, sz, at);
							for (int j = 0; j < 3; j++) {
								m.transformDirection(j == 0 ? half : 0.0F, j == 1 ? half : 0.0F, j == 2 ? half : 0.0F, a);
								axes[j * 3] = a.x;
								axes[j * 3 + 1] = a.y;
								axes[j * 3 + 2] = a.z;
							}
							Glow.box(buffer, at.x, at.y, at.z, axes, Glow.color(0.95F * (1.0F - t * t) * calm, 0.6F, 0.0F, step.rgb()));
						}
					}
					default -> {
						// a ring spreading from the step, easing out, fading
						final float out = 1.0F - (1.0F - t) * (1.0F - t);
						final float r = 0.08F + 0.5F * out;
						final int color = Glow.color(0.55F * (1.0F - t) * calm, 0.3F * (1.0F - t), 0.0F, step.rgb());
						final int pieces = 20;
						final float piece = Mth.PI * r / pieces * 1.08F;
						final float w = 0.022F + 0.02F * (1.0F - t);
						for (int k = 0; k < pieces; k++) {
							final float ang = Mth.TWO_PI * (k + 0.5F) / pieces;
							final float cos = Mth.cos(ang);
							final float sin = Mth.sin(ang);
							flat(m, x + cos * r, y, z + sin * r, -sin * piece, cos * piece, cos * w, sin * w, at, a, b, c, axes);
							Glow.box(buffer, at.x, at.y, at.z, axes, color);
						}
					}
				}
			}
		});
	}

	/** A flat glowing piece lying on the ground: its middle, half its length (x, z), half its width (x, z), very thin. */
	private static void flat(final Matrix4f m, final float x, final float y, final float z, final float lx, final float lz, final float wx, final float wz,
		final Vector3f at, final Vector3f a, final Vector3f b, final Vector3f c, final float[] axes) {
		m.transformPosition(x, y, z, at);
		m.transformDirection(lx, 0.0F, lz, a);
		m.transformDirection(wx, 0.0F, wz, b);
		m.transformDirection(0.0F, 0.006F, 0.0F, c);
		axes[0] = a.x;
		axes[1] = a.y;
		axes[2] = a.z;
		axes[3] = b.x;
		axes[4] = b.y;
		axes[5] = b.z;
		axes[6] = c.x;
		axes[7] = c.y;
		axes[8] = c.z;
	}
}
