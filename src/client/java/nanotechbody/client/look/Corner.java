package nanotechbody.client.look;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import nanotechbody.client.NanoSettings;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.effect.MobEffectInstance;

/**
 * (1.33.3) Other popular mods put their things at the top of the screen, too: Xaero's minimap in the left corner, and Jade's box about what
 * you're looking at (or WTHIT's, or The One Probe's) in the middle. While a map is in the left corner our lists are in the right one, and with
 * such a box in the middle the suit's compass goes under it (and under the boss bars, which that box makes room for).
 */
public final class Corner {
	private Corner() {
	}

	/** How tall such a box is with two rows, and a little air. */
	static final int BOX = 34;
	private static final String[] BOXES = {"jade", "wthit", "theoneprobe"};
	private static final String[] MAPS = {"xaerominimap", "xaerominimapfair", "xaerobetterpvp", "xaerobetterpvpfair"};
	private static int box = -1;
	private static int maps = -1;
	private static boolean map;
	private static long looked;
	private static long[] changed = {-1L, -1L, -1L};

	private static boolean loaded(final String... mods) {
		for (String mod : mods) {
			if (FabricLoader.getInstance().isModLoaded(mod)) {
				return true;
			}
		}
		return false;
	}

	/** Is there another mod's box about what you're looking at in the middle of the top? */
	static boolean box() {
		if (box < 0) {
			box = loaded(BOXES) ? 1 : 0;
		}
		return box == 1;
	}

	/** Are our lists in the right corner? (Control hints: 0 finds out by itself, 1 is left, 2 is right.) */
	public static boolean right() {
		return NanoSettings.hintSide == 2 || NanoSettings.hintSide == 0 && mapOnTheLeft();
	}

	/** Where a box this wide starts. */
	static int x(final int screen, final int width) {
		return right() ? screen - 6 - width : 6;
	}

	/** How far down the game's own pictures of your effects come in our corner (0: none there). */
	static int under() {
		final LocalPlayer player = Minecraft.getInstance().player;
		int end = 0;
		if (player != null && right()) {
			for (MobEffectInstance one : player.getActiveEffects()) {
				if (one.showIcon()) {
					end = Math.max(end, one.getEffect().value().isBeneficial() ? 31 : 57);
				}
			}
		}
		return end;
	}

	/** Xaero's minimap: it's in the left corner at the top unless its own settings say it's elsewhere, or off. Looked at again when they change. */
	private static boolean mapOnTheLeft() {
		if (maps < 0) {
			maps = loaded(MAPS) ? 1 : 0;
		}
		final long now = System.currentTimeMillis();
		if (maps == 1 && (now - looked > 3000L || now < looked)) {
			looked = now;
			final Path config = FabricLoader.getInstance().getConfigDir();
			final Path[] files = {config.resolve("xaerohud.txt"), config.resolve("xaerominimap.txt"), config.resolve("xaero/minimap/profiles/default.cfg")};
			final long[] times = new long[files.length];
			boolean same = true;
			for (int file = 0; file < files.length; file++) {
				times[file] = files[file].toFile().lastModified();
				same &= times[file] == changed[file];
			}
			if (!same) {
				changed = times;
				map = read(files);
			}
		}
		return map;
	}

	private static boolean read(final Path[] files) {
		boolean there = true;
		try {
			for (Path file : files) {
				if (Files.isRegularFile(file)) {
					for (String line : Files.readAllLines(file)) {
						if (line.contains("xaerominimap:minimap") || line.contains("gui.xaero_minimap;")) {
							there = !line.contains("centered=true") && !line.contains("fromRight=true") && !line.contains("fromBottom=true");
						} else if (line.strip().equals("display_minimap = false") || line.strip().equals("minimap:false")) {
							return false;
						}
					}
				}
			}
		} catch (IOException | RuntimeException e) {
			// (their files, in their own words: if they can't be read, the map's where it is out of the box)
			return there;
		}
		return there;
	}
}
