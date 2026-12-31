package nanotechbody.client.look;

import java.util.Locale;
import nanotechbody.Txt;
import nanotechbody.client.NanoInput;
import nanotechbody.client.NanoSettings;
import nanotechbody.form.NanoAttachments;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The visor's zoom (1.21.0): hold the zoom key (K) in the suit and your view closes in, 4 times by default (the mouse wheel
 * picks 2, 4 or 8 while you hold it), eased so you can follow it, with the mouse slowed to match. A reticle shows in the
 * middle with a rangefinder beside it: the name of what's in the middle, and how far away it is (up to {@link #RANGE}
 * blocks). First person only, like a spyglass, and like a spyglass it's free. Only on your screen.
 */
public final class VisorZoom {
	private VisorZoom() {
	}

	/** How far the rangefinder reaches (blocks). */
	public static final double RANGE = 512.0;
	/** The zooms the wheel picks between. */
	public static final int[] LEVELS = {2, 4, 8};
	/** How quickly the view closes in or opens out (seconds, about two thirds of the way). */
	private static final float EASE = 0.07F;
	/** The reticle's size (GUI pixels). */
	private static final int R = 26;

	/** Held right now (suited, first person, nothing open). */
	private static boolean held;
	/** The view's width now, as a share of the usual (1: not zoomed). */
	private static float factor = 1.0F;
	private static long lastNanos;
	/** What's in the middle (found each tick while zoomed): its name, how far, and whether it's a creature. */
	private static @Nullable String targetName;
	private static double targetDistance = -1.0;
	private static boolean targetCreature;

	/** Held right now. */
	public static boolean held() {
		return held;
	}

	/** The zoom picked (2, 4 or 8). */
	public static int level() {
		for (int one : LEVELS) {
			if (one == NanoSettings.zoom) {
				return one;
			}
		}
		return 4;
	}

	/** The view's width now as a share of the usual, eased toward where it's headed (1: not zoomed). */
	public static float factor() {
		final long now = System.nanoTime();
		final float dt = lastNanos == 0L ? 0.0F : Math.min(0.1F, (now - lastNanos) / 1.0E9F);
		lastNanos = now;
		final float target = held ? 1.0F / level() : 1.0F;
		factor += (target - factor) * (1.0F - (float) Math.exp(-dt / EASE));
		if (Math.abs(factor - target) < 0.002F) {
			factor = target;
		}
		return factor;
	}

	/** How far it's zoomed in, 0 (not at all) to 1 (all the way to the level picked). */
	public static float amount() {
		final float f = factor();
		final float all = 1.0F / level();
		return Math.clamp((1.0F - f) / (1.0F - all), 0.0F, 1.0F);
	}

	/** What's in the middle: a name, or null for nothing in range. */
	public static @Nullable String targetName() {
		return targetName;
	}

	/** How far away what's in the middle is (blocks), or -1. */
	public static double targetDistance() {
		return targetDistance;
	}

	/** Each client tick: is the zoom held, and what's in the middle. */
	public static void tick(final Minecraft minecraft) {
		final LocalPlayer player = minecraft.player;
		final boolean was = held;
		held = player != null && NanoSettings.enabled && minecraft.gui.screen() == null && NanoInput.ZOOM_KEY.isDown()
			&& minecraft.options.getCameraType().isFirstPerson() && !player.isScoping() && !player.isSpectator() && player.isAlive()
			&& NanoAttachments.get(player).suited();
		if (held != was && player != null) {
			player.playSound(held ? SoundEvents.SPYGLASS_USE : SoundEvents.SPYGLASS_STOP_USING, 0.5F, 1.45F);
		}
		if (!held || player == null) {
			targetName = null;
			targetDistance = -1.0;
			return;
		}
		find(minecraft, player);
	}

	/** The mouse wheel while the zoom is held: the next zoom in (up) or out (down). True if it was ours. */
	public static boolean scroll(final Minecraft minecraft, final int steps) {
		if (!held || steps == 0) {
			return false;
		}
		int at = 1;
		for (int i = 0; i < LEVELS.length; i++) {
			if (LEVELS[i] == level()) {
				at = i;
			}
		}
		final int next = Math.clamp(at + Integer.signum(steps), 0, LEVELS.length - 1);
		if (next != at) {
			NanoSettings.zoom = LEVELS[next];
			NanoSettings.save();
			if (minecraft.player != null) {
				minecraft.player.playSound(SoundEvents.SPYGLASS_USE, 0.35F, 1.2F + 0.15F * next);
			}
		}
		return true;
	}

	/** The block or creature in the middle of the view, out to RANGE blocks. */
	private static void find(final Minecraft minecraft, final LocalPlayer player) {
		final Entity camera = minecraft.getCameraEntity() != null ? minecraft.getCameraEntity() : player;
		final HitResult block = camera.pick(RANGE, 1.0F, false);
		final Vec3 eye = camera.getEyePosition(1.0F);
		final Vec3 look = camera.getViewVector(1.0F);
		double reach = block.getType() == HitResult.Type.MISS ? RANGE : block.getLocation().distanceTo(eye);
		final Vec3 end = eye.add(look.scale(reach));
		Entity nearest = null;
		double nearestSq = reach * reach;
		// (every creature this game knows about is close enough to check one by one; the whole box along a long look isn't)
		for (Entity entity : minecraft.level.entitiesForRendering()) {
			if (entity == camera || entity == player || entity.isSpectator() || !entity.isPickable() && !(entity instanceof LivingEntity)
				|| entity instanceof LivingEntity living && living.isDeadOrDying()
				|| entity.getRootVehicle() == player.getRootVehicle() || entity.isInvisibleTo(player) && (entity.isInvisible() || nanotechbody.form.Disguise.passesFor(entity) == null)) {
				continue;
			}
			final AABB box = entity.getBoundingBox().inflate(Math.max(0.1, entity.getPickRadius()));
			final java.util.Optional<Vec3> at = box.clip(eye, end);
			if (at.isPresent()) {
				final double sq = eye.distanceToSqr(at.get());
				if (sq < nearestSq) {
					nearestSq = sq;
					nearest = entity;
				}
			}
		}
		if (nearest != null) {
			targetName = nanotechbody.form.Disguise.name(nearest, player).getString();
			targetDistance = Math.sqrt(nearestSq);
			targetCreature = nearest instanceof LivingEntity && (!nanotechbody.form.Disguise.fools(nearest, player) || nanotechbody.form.Disguise.asCreature(nearest));
		} else if (block instanceof BlockHitResult hit && block.getType() == HitResult.Type.BLOCK) {
			targetName = minecraft.level.getBlockState(hit.getBlockPos()).getBlock().getName().getString();
			targetDistance = reach;
			targetCreature = false;
		} else {
			targetName = null;
			targetDistance = -1.0;
			targetCreature = false;
		}
	}

	/** The reticle and the rangefinder (from the visor's drawing, in its color and fade). */
	public static void draw(final GuiGraphicsExtractor graphics, final int rgb, final float shown) {
		final float a = shown * amount();
		if (a <= 0.02F) {
			return;
		}
		final Minecraft minecraft = Minecraft.getInstance();
		final Font font = minecraft.font;
		final int cx = graphics.guiWidth() / 2;
		final int cy = graphics.guiHeight() / 2;
		final int line = alpha(rgb, 0.7F * a);
		final int dim = alpha(rgb, 0.35F * a);
		// the reticle: a ring broken at the four quarters, short ticks inside it, a dot in the middle
		for (int k = 0; k < 120; k++) {
			final double t = Math.PI * 2.0 * k / 120.0;
			final double off = Math.abs(Math.IEEEremainder(t, Math.PI / 2.0));
			if (off < 0.16) {
				continue;
			}
			final int x = cx + (int) Math.round(Math.cos(t) * R);
			final int y = cy + (int) Math.round(Math.sin(t) * R);
			graphics.fill(x, y, x + 1, y + 1, line);
		}
		graphics.fill(cx - R - 6, cy, cx - R + 4, cy + 1, line);
		graphics.fill(cx + R - 3, cy, cx + R + 7, cy + 1, line);
		graphics.fill(cx, cy - R - 6, cx + 1, cy - R + 4, line);
		graphics.fill(cx, cy + R - 3, cx + 1, cy + R + 7, line);
		graphics.fill(cx - 8, cy, cx - 4, cy + 1, dim);
		graphics.fill(cx + 5, cy, cx + 9, cy + 1, dim);
		graphics.fill(cx, cy - 8, cx + 1, cy - 4, dim);
		graphics.fill(cx, cy + 5, cx + 1, cy + 9, dim);
		graphics.fill(cx, cy, cx + 1, cy + 1, alpha(rgb, 0.9F * a));
		// the zoom, over the reticle
		final String zoom = "x" + level();
		graphics.text(font, zoom, cx - font.width(zoom) / 2, cy - R - 17, alpha(rgb, 0.9F * a), true);
		// the rangefinder, to its right
		final int x = cx + R + 11;
		if (targetName != null && targetDistance >= 0.0) {
			final String name = font.plainSubstrByWidth(targetName, 140);
			graphics.text(font, name, x, cy - 10, alpha(targetCreature ? 0xF0F0F0 : rgb, 0.95F * a), true);
			final String far = targetDistance >= 100.0 ? String.format(Locale.ROOT, "%d m", Math.round(targetDistance))
				: String.format(Locale.ROOT, "%.1f m", targetDistance);
			graphics.text(font, far, x, cy + 2, alpha(rgb, 0.85F * a), true);
		} else {
			graphics.text(font, Txt.s("zoom.out_of_range", "out of range"), x, cy - 4, alpha(rgb, 0.5F * a), true);
		}
	}

	private static int alpha(final int rgb, final float a) {
		return Math.clamp(Math.round(a * 255.0F), 0, 255) << 24 | rgb & 0xFFFFFF;
	}
}
