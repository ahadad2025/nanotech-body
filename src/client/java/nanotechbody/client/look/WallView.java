package nanotechbody.client.look;

import nanotechbody.NanotechBody;
import nanotechbody.client.NanoSettings;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * In your shield wall (1.8.0): you're in it, its middle, and in first person you see out through it the way you'd see
 * through tinted glass (your own wall isn't drawn in your face): the screen takes on the nanites' light, faint lines of
 * the wall's weave across it, its edges brighter. Stepping in, sliding a step on and pulling back out move you a block
 * at a time; the view eases across instead of jumping.
 */
public final class WallView {
	private WallView() {
	}

	public static void register() {
		HudElementRegistry.attachElementBefore(VanillaHudElements.CROSSHAIR, Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "wall_view"),
			(graphics, delta) -> WallView.draw(graphics));
	}

	/** In your own wall, seeing out through it (first person)? */
	public static boolean inside(final @Nullable Entity entity) {
		return entity instanceof LocalPlayer player && NanoSettings.enabled && NanoAttachments.get(player).form() == NanoForm.WALL
			&& Minecraft.getInstance().options.getCameraType().isFirstPerson();
	}

	private static float shown;
	private static long drawnNanos;

	private static void draw(final GuiGraphicsExtractor graphics) {
		final Minecraft minecraft = Minecraft.getInstance();
		final long now = System.nanoTime();
		final float dt = drawnNanos == 0L ? 0.0F : Math.min(0.1F, (now - drawnNanos) / 1.0E9F);
		drawnNanos = now;
		shown += ((inside(minecraft.player) ? 1.0F : 0.0F) - shown) * (1.0F - (float) Math.exp(-dt * 8.0F));
		if (shown < 0.01F || minecraft.player == null) {
			return;
		}
		final int light = 0xFF000000 | nanotechbody.client.look.SuitHud.lightColor(minecraft.player);
		final int w = graphics.guiWidth();
		final int h = graphics.guiHeight();
		final float time = (minecraft.player.tickCount + minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false)) / 20.0F;
		// the tint, and its edges brighter (top and bottom, and fainter at the sides)
		graphics.fill(0, 0, w, h, alpha(light, 0.13F * shown));
		final int edge = Math.max(12, h / 8);
		graphics.fillGradient(0, 0, w, edge, alpha(light, 0.32F * shown), alpha(light, 0.0F));
		graphics.fillGradient(0, h - edge, w, h, alpha(light, 0.0F), alpha(light, 0.32F * shown));
		final int side = Math.max(8, w / 14);
		for (int i = 0; i < 8; i++) {
			final float a = 0.2F * (1.0F - i / 8.0F) * shown;
			final int x0 = side * i / 8;
			final int x1 = side * (i + 1) / 8;
			graphics.fill(x0, 0, x1, h, alpha(light, a));
			graphics.fill(w - x1, 0, w - x0, h, alpha(light, a));
		}
		// the weave: faint lines across, a band of light drifting through now and then
		final int step = Math.max(12, h / 18);
		for (int y = (int) ((time * 6.0F) % step); y < h; y += step) {
			final float band = Math.max(0.0F, Mth.sin(y * 0.02F - time * 1.3F) - 0.6F) * 2.5F;
			graphics.horizontalLine(0, w, y, alpha(light, (0.06F + 0.1F * band) * shown));
		}
		for (int x = 0; x < w; x += step * 2) {
			graphics.verticalLine(x, 0, h, alpha(light, 0.04F * shown));
		}
	}

	private static int alpha(final int color, final float a) {
		return (Math.max(0, Math.min(255, Math.round(a * 255.0F))) << 24) | (color & 0xFFFFFF);
	}

	/** The view's eased offset: while it eases over a step into, along or out of your wall. */
	private static Vec3 offset = Vec3.ZERO;
	private static @Nullable Vec3 lastEyes;
	private static long easedNanos;
	/** When you were last in your wall (game ticks): stepping out eases too. */
	private static int lastIn = -1000;

	/** How far to move the view this frame (null: not at all), given where your eyes are. */
	public static @Nullable Vec3 ease(final @Nullable Entity entity, final Vec3 eyes) {
		final long now = System.nanoTime();
		final double dt = easedNanos == 0L ? 0.0 : Math.min(0.1, (now - easedNanos) / 1.0E9);
		easedNanos = now;
		if (!(entity instanceof LocalPlayer player)) {
			lastEyes = null;
			offset = Vec3.ZERO;
			return null;
		}
		if (NanoAttachments.get(player).form() == NanoForm.WALL) {
			lastIn = player.tickCount;
		}
		final Vec3 was = lastEyes;
		lastEyes = eyes;
		if (was != null && player.tickCount - lastIn < 10) {
			final Vec3 jump = eyes.subtract(was);
			final double across = Math.sqrt(jump.x * jump.x + jump.z * jump.z);
			if (across > 0.45 && across < 2.6 && Math.abs(jump.y) < 0.6) {
				offset = offset.subtract(jump.x, 0.0, jump.z); // (where it was: from there it eases on)
			}
		}
		offset = offset.scale(Math.exp(-dt * 11.0));
		if (offset.lengthSqr() < 1.0E-6) {
			offset = Vec3.ZERO;
			return null;
		}
		return offset;
	}
}
