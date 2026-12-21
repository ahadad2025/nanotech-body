package nanotechbody.client.look;

import nanotechbody.Txt;
import nanotechbody.client.NanoSettings;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.ARGB;

/**
 * Chilled (see ChillRules): a snowflake and an icy bar by the hotbar that empties as the chill wears off (it stays full
 * while you're in powder snow), with the seconds left, and frost creeping in at the edges of the screen. It sits where
 * the energy bar does, just above it when that's showing too.
 */
public final class ChillHud {
	private ChillHud() {
	}

	private static final int ICE = 0xA8ECFF;
	private static final int FROST = 0xC8ECFF;

	/** (1.30.1) Shaken loose (The Unbound's spear): cubes flying apart from the core, in the swarm's cyan. */
	private static final int LOOSE = 0x5CF2E8;
	private static final String[] SCATTER = {
		"##...##",
		"##...##",
		".......",
		"...#...",
		".......",
		"##...##",
		"##...##",
	};

	/** The chill's end the bar was last measured against, and how long it was then (ticks): the bar empties from there. */
	private static long endsSeen;
	private static float total = 1.0F;

	/** The snowflake, a row at a time (7 by 7). */
	private static final String[] FLAKE = {
		"...#...",
		".#.#.#.",
		"..###..",
		"#######",
		"..###..",
		".#.#.#.",
		"...#...",
	};

	public static void draw(final GuiGraphicsExtractor graphics) {
		final Minecraft minecraft = Minecraft.getInstance();
		final LocalPlayer player = minecraft.player;
		if (player == null || minecraft.level == null || !NanoSettings.enabled) {
			endsSeen = 0L;
			return;
		}
		final NanoState state = NanoAttachments.get(player);
		if (!state.chilled()) {
			endsSeen = 0L;
			return;
		}
		final float now = minecraft.level.getGameTime() + minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		final float left = Math.max(0.0F, state.chillEnds() - now);
		if (state.chillEnds() != endsSeen) {
			// a new chill (or a longer one: powder snow keeps topping it up, so the bar stays full in it)
			endsSeen = state.chillEnds();
			total = Math.max(1.0F, left);
		}
		final float fade = Math.clamp(left / 6.0F, 0.0F, 1.0F); // the frost melts away over the last moment
		// (1.30.1) shaken loose by The Unbound's spear, not the cold: no frost, the scattered cubes, the swarm's cyan
		final boolean loose = NanoAttachments.loose(player);
		final String[] glyph = loose ? SCATTER : FLAKE;
		final int tint = loose ? LOOSE : ICE;
		if (!loose) {
			edges(graphics, fade);
		}

		final int xRight = graphics.guiWidth() / 2 + 91;
		final int y = EnergyHud.rowY(graphics, player) - (EnergyHud.drawn ? 9 : 0);
		final int left0 = xRight - 81;
		final int alpha = Math.round(255 * Math.max(0.35F, fade));
		// the snowflake, with a dark edge so it shows on snow too
		for (int row = 0; row < glyph.length; row++) {
			for (int column = 0; column < glyph[row].length(); column++) {
				if (glyph[row].charAt(column) == '#') {
					graphics.fill(left0 + column + 1, y + row, left0 + column + 2, y + row + 1, ARGB.color(alpha / 2, 0x10, 0x20, 0x28));
				}
			}
		}
		for (int row = 0; row < glyph.length; row++) {
			for (int column = 0; column < glyph[row].length(); column++) {
				if (glyph[row].charAt(column) == '#') {
					graphics.fill(left0 + column, y - 1 + row, left0 + column + 1, y + row,
						ARGB.color(alpha, loose ? row == 3 && column == 3 ? 0xFFFFFF : LOOSE : row == 3 || column == 3 ? 0xFFFFFF : ICE));
				}
			}
		}
		// the bar: a dark track and the ice, emptying as the chill wears off
		final int barLeft = left0 + 9;
		final int barRight = xRight - 1;
		graphics.fill(barLeft - 1, y, barRight + 1, y + 6, ARGB.color(Math.round(200 * fade + 40), 0x08, 0x0C, 0x10));
		final int filled = Math.round((barRight - barLeft) * Math.clamp(left / total, 0.0F, 1.0F));
		if (filled > 0) {
			graphics.fill(barLeft, y + 1, barLeft + filled, y + 5, ARGB.color(alpha, tint));
			graphics.fill(barLeft, y + 1, barLeft + filled, y + 2, ARGB.color(alpha, 0xFFFFFF));
		}
		// the seconds left, after the bar
		final String seconds = Txt.s("chill.seconds", "%ss", String.format(java.util.Locale.ROOT, "%.1f", left / 20.0F));
		graphics.text(minecraft.font, seconds, barRight + 4, y - 1, ARGB.color(alpha, tint), true);
	}

	/** Frost creeping in at the edges of the screen: strongest at the very edge, fading inward. */
	private static void edges(final GuiGraphicsExtractor graphics, final float fade) {
		final int width = graphics.guiWidth();
		final int height = graphics.guiHeight();
		final int bands = 6;
		final int band = 3;
		for (int k = 0; k < bands; k++) {
			final int a = Math.round((60 - k * 10) * fade);
			if (a <= 0) {
				continue;
			}
			final int color = ARGB.color(a, FROST);
			final int in = k * band;
			graphics.fill(in, in, width - in, in + band, color);
			graphics.fill(in, height - in - band, width - in, height - in, color);
			graphics.fill(in, in + band, in + band, height - in - band, color);
			graphics.fill(width - in - band, in + band, width - in, height - in - band, color);
		}
	}
}
