package nanotechbody.client.look;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import nanotechbody.Txt;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.jspecify.annotations.Nullable;

/**
 * (1.33.3) The mod's lines over the hotbar that are wider than the screen go on two rows, as on Bedrock. The game draws a line on one row,
 * off both sides of the screen: in the window it opens with, a few English ones ran off, and two dozen in some other languages. Other
 * lines (the game's own, other mods') are left alone.
 */
public final class LongLine {
	private static final int WIDEST = 300;
	/** While the game draws the single rows, one after another. */
	public static boolean drawing;
	private static @Nullable Component last;
	private static int lastWide;
	private static @Nullable List<Component> lastRows;

	private LongLine() {
	}

	/** The line's rows, from the top; null if it fits on the screen or isn't one of the mod's. */
	public static @Nullable List<Component> rows(final @Nullable Component line, final int wide) {
		if (drawing || line == null) {
			return null;
		}
		if (line != last || wide != lastWide) {
			last = line;
			lastWide = wide;
			lastRows = split(line, wide);
		}
		return lastRows;
	}

	private static @Nullable List<Component> split(final Component line, final int wide) {
		final Font font = Minecraft.getInstance().font;
		if (font.width(line) <= wide - 10 || !ours(line)) {
			return null;
		}
		final List<Component> rows = new ArrayList<>();
		for (FormattedText part : font.getSplitter().splitLines(line, Math.min(WIDEST, wide - 40), Style.EMPTY)) {
			final MutableComponent row = Component.empty();
			part.visitWithoutResult((style, words) -> {
				row.append(Component.literal(words).withStyle(style));
				return Optional.empty();
			}, Style.EMPTY);
			rows.add(row);
		}
		return rows.size() > 1 ? rows : null;
	}

	private static boolean ours(final Component line) {
		if (line.getContents() instanceof TranslatableContents words && words.getKey().startsWith(Txt.PREFIX)) {
			return true;
		}
		for (Component part : line.getSiblings()) {
			if (ours(part)) {
				return true;
			}
		}
		return false;
	}
}
