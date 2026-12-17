package nanotechbody.client.beacon;

import nanotechbody.NanotechBody;
import nanotechbody.client.NanoSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/**
 * (1.19.5) While a Nanite Beacon's signal is reaching your nanites: a little antenna just right of the energy bar's
 * row, its waves lighting up one after another each time a signal comes in (every 4 seconds), fading once they stop.
 */
public final class SignalHud {
	private SignalHud() {
	}

	private static final Identifier ANTENNA = Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "hud/beacon_signal");
	private static final Identifier WAVES = Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "hud/beacon_signal_waves");
	/** Seconds the icon stays after the last signal. */
	private static final float STAY = 6.0F;
	private static long last = -1L;
	private static int beacons;

	static void received(final int count) {
		// (a soft blip when the signal first reaches you, not with every one)
		if (!showing()) {
			final Minecraft minecraft = Minecraft.getInstance();
			minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
				net.minecraft.core.Holder.direct(nanotechbody.NanoSounds.BEACON_PULSE), 1.0F, 0.35F));
		}
		last = System.nanoTime();
		beacons = count;
	}

	public static void clear() {
		last = -1L;
	}

	/** Getting a signal now (for tests)? */
	public static boolean showing() {
		return last >= 0L && (System.nanoTime() - last) / 1.0E9F < STAY;
	}

	static void draw(final GuiGraphicsExtractor graphics) {
		final Minecraft minecraft = Minecraft.getInstance();
		final LocalPlayer player = minecraft.player;
		if (player == null || last < 0L || !NanoSettings.enabled) {
			return;
		}
		final float since = (System.nanoTime() - last) / 1.0E9F;
		if (since > STAY) {
			return;
		}
		final float alpha = Math.clamp((STAY - since) / 1.5F, 0.0F, 1.0F);
		final int x = graphics.guiWidth() / 2 + 93;
		final int y = graphics.guiHeight() - 39 - 9;
		graphics.blitSprite(GuiPipeline.TEXTURED, ANTENNA, x, y, 9, 9, ARGB.white(alpha * 0.9F));
		// the waves: lit in turn just after a signal, then a soft steady glow
		final float lit = since < 0.6F ? 1.0F - since / 0.6F : 0.0F;
		final float glow = 0.35F + 0.65F * lit;
		graphics.blitSprite(GuiPipeline.TEXTURED, WAVES, x, y, 9, 9, ARGB.white(alpha * glow));
		if (beacons > 1) {
			graphics.pose().pushMatrix();
			graphics.pose().translate(x + 8.0F, y + 5.0F);
			graphics.pose().scale(0.5F, 0.5F);
			graphics.text(minecraft.font, String.valueOf(beacons), 0, 0, ARGB.color(Math.round(alpha * 255.0F), 0x7FE8FF), true);
			graphics.pose().popMatrix();
		}
	}
}
