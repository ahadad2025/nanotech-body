package nanotechbody.client.look;

import nanotechbody.NanotechBody;
import nanotechbody.Txt;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;

/**
 * The moment your nanites go in (1.11.0, design 8). The first time in a world, three seconds you remember (and you keep
 * moving the whole time): the screen's edges go cyan with a rising hum, a low thrum, the title "Nanotech Body", the
 * energy bar sliding in, then the first-steps checklist. Later times, a one-second version: a quick cyan pulse and a hum.
 * Only how it looks and sounds: nothing about you changes during it.
 */
public final class BigMoment {
	private BigMoment() {
	}

	/** When it started (ms; -1: not running), and whether it's the big one. */
	private static long started = -1L;
	private static boolean first;
	/** Which of the timed beats have happened (bits). */
	private static int beats;

	public static void register() {
		HudElementRegistry.attachElementBefore(VanillaHudElements.CROSSHAIR, Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "big_moment"),
			graphics -> BigMoment.draw(graphics, graphics.deltaTracker()));
	}

	/** The world says your nanites went in. */
	public static void start(final boolean firstTime) {
		started = System.currentTimeMillis();
		first = firstTime;
		beats = 0;
	}

	private static double age() {
		return started < 0L ? -1.0 : (System.currentTimeMillis() - started) / 1000.0;
	}

	/** Every tick: the sounds and the title, each at its moment. */
	public static void tick(final Minecraft minecraft) {
		final double t = age();
		if (t < 0.0 || minecraft.player == null) {
			return;
		}
		if (!first) {
			if (beat(1, t >= 0.0)) {
				minecraft.player.playSound(SoundEvents.BEACON_ACTIVATE, 0.35F, 1.7F);
			}
			if (t > 1.2) {
				started = -1L;
			}
			return;
		}
		if (beat(1, t >= 0.5)) {
			minecraft.player.playSound(SoundEvents.BEACON_ACTIVATE, 0.6F, 1.25F); // the rising hum
		}
		if (beat(2, t >= 1.5)) {
			minecraft.player.playSound(SoundEvents.RESPAWN_ANCHOR_CHARGE, 0.5F, 0.6F); // a low thrum
		}
		if (beat(4, t >= 2.0)) {
			minecraft.gui.hud.setTimes(10, 50, 20);
			minecraft.gui.hud.setSubtitle(Txt.t("big_moment.subtitle", "The nanites are part of you now").withStyle(ChatFormatting.AQUA));
			minecraft.gui.hud.setTitle(Component.literal("Nanotech Body").withColor(0x7FE8FF));
		}
		if (beat(8, t >= 3.0)) {
			FirstSteps.start();
		}
		if (t > 3.5) {
			started = -1L;
		}
	}

	private static boolean beat(final int bit, final boolean due) {
		if (!due || (beats & bit) != 0) {
			return false;
		}
		beats |= bit;
		return true;
	}

	/**
	 * How far the energy bar has slid in (0 to 1): during the first moment it comes in at 2 seconds (see EnergyHud); 1
	 * the rest of the time.
	 */
	public static float energyIn() {
		final double t = age();
		if (t < 0.0 || !first) {
			return 1.0F;
		}
		return (float) Math.max(0.0, Math.min(1.0, (t - 2.0) / 0.4));
	}

	/** The cyan glow at the screen's edges: in over half a second, held, out at the end. */
	private static void draw(final GuiGraphicsExtractor graphics, final DeltaTracker delta) {
		final double t = age();
		if (t < 0.0) {
			return;
		}
		final double strength = first
			? (t < 0.5 ? 0.0 : t < 1.0 ? (t - 0.5) / 0.5 : t < 2.4 ? 1.0 : Math.max(0.0, 1.0 - (t - 2.4) / 0.8))
			: Math.max(0.0, Math.sin(Math.min(1.0, t / 0.9) * Math.PI)) * 0.6;
		if (strength <= 0.0) {
			return;
		}
		final int w = graphics.guiWidth();
		final int h = graphics.guiHeight();
		final int band = Math.max(24, h / 6);
		final int edge = (int) Math.round(0.42 * strength * 255.0) << 24 | 0x2FD8F0;
		final int clear = 0x002FD8F0;
		graphics.fillGradient(0, 0, w, band, edge, clear);
		graphics.fillGradient(0, h - band, w, h, clear, edge);
		// (the sides: thin bars that fade inwards, a few at a time, as gradients only run up and down)
		final int steps = 12;
		for (int i = 0; i < steps; i++) {
			final float k = 1.0F - i / (float) steps;
			final int color = (int) Math.round(0.42 * strength * k * k * 255.0) << 24 | 0x2FD8F0;
			final int x0 = i * band / steps / 2;
			final int x1 = (i + 1) * band / steps / 2;
			graphics.fill(x0, 0, x1, h, color);
			graphics.fill(w - x1, 0, w - x0, h, color);
		}
	}
}
