package nanotechbody.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import nanotechbody.NanotechBody;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Client-side switches for the cube body. Changed with the /nano chat command, and saved to
 * config/nanotechbody-client.json so they stay the way you set them.
 */
public final class NanoSettings {
	private NanoSettings() {
	}

	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("nanotechbody-client.json");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	/** What gets saved (field names are what you see in the file). */
	private static final class Saved {
		boolean enabled = true;
		float cubeFill = 0.84F;
		boolean shimmer = true;
		boolean glow = true;
		boolean climbView = true;
		boolean waveView = true;
		boolean labels = true;
		boolean hints = true;
		/** Gestures switched on (Gestures bits); missing in older settings files, so null means all on. */
		Integer gestures = null;
		/** Which gestures there were when this was saved: any newer one starts switched on (missing: from before the swarm shot's). */
		Integer gesturesKnown = null;
		boolean detail = true;
		boolean cubeHands = true;
		boolean cubeArmor = true;
		boolean cubeMannequins = false;
		String quality = "normal";
		/** Has the power wheel been opened yet (until then, your own body shows a reminder of its key)? */
		boolean wheelUsed = false;
		/** Has anything been taken into the nanites yet (until then, holding something they can take shows how)? */
		boolean tookIn = false;
		/** The suit's colors (SuitColors numbers: 0 the suit's own, 1 to 16 the dyes white to black). */
		int suitPlates = 0;
		int suitLights = 0;
		/** How you look to everyone (Looks, packed: the firework's picture, where what's inside shows, the suit's style...). */
		int looks = 0;
	}

	/** Reads the saved settings (if there are any). */
	public static void load() {
		if (!Files.exists(FILE)) {
			return;
		}
		try {
			final Saved saved = GSON.fromJson(Files.readString(FILE), Saved.class);
			if (saved == null) {
				return;
			}
			enabled = saved.enabled;
			cubeFill = Math.max(0.5F, Math.min(1.0F, saved.cubeFill));
			shimmer = saved.shimmer;
			glow = saved.glow;
			climbView = saved.climbView;
			waveView = saved.waveView;
			labels = saved.labels;
			hints = saved.hints;
			wheelUsed = saved.wheelUsed;
			tookIn = saved.tookIn;
			final int known = saved.gesturesKnown != null ? saved.gesturesKnown : nanotechbody.form.Gestures.ALL_BEFORE_SWARM_SHOT;
			gestures = saved.gestures == null ? nanotechbody.form.Gestures.ALL
				: saved.gestures & nanotechbody.form.Gestures.ALL | nanotechbody.form.Gestures.ALL & ~known;
			nanotechbody.form.Gestures.clientGlide = gesture(nanotechbody.form.Gestures.GLIDE);
			detail = saved.detail;
			cubeHands = saved.cubeHands;
			cubeArmor = saved.cubeArmor;
			cubeMannequins = saved.cubeMannequins;
			suitPlates = nanotechbody.form.SuitColors.valid(saved.suitPlates);
			suitLights = nanotechbody.form.SuitColors.valid(saved.suitLights);
			looks = nanotechbody.form.Looks.clean(saved.looks);
			final int level = nanotechbody.client.voxel.VoxelLevels.byName(saved.quality == null ? "" : saved.quality);
			quality = level >= 0 ? level : nanotechbody.client.voxel.VoxelLevels.NORMAL;
		} catch (IOException | RuntimeException e) {
			NanotechBody.LOG.warn("Couldn't read {}: {}", FILE, e.toString());
		}
	}

	/** Writes the settings as they are now. */
	public static void save() {
		final Saved saved = new Saved();
		saved.enabled = enabled;
		saved.cubeFill = cubeFill;
		saved.shimmer = shimmer;
		saved.glow = glow;
		saved.climbView = climbView;
		saved.waveView = waveView;
		saved.labels = labels;
		saved.hints = hints;
		saved.wheelUsed = wheelUsed;
		saved.tookIn = tookIn;
		saved.gestures = gestures;
		saved.gesturesKnown = nanotechbody.form.Gestures.ALL;
		saved.detail = detail;
		saved.cubeHands = cubeHands;
		saved.cubeArmor = cubeArmor;
		saved.cubeMannequins = cubeMannequins;
		saved.suitPlates = suitPlates;
		saved.suitLights = suitLights;
		saved.looks = looks;
		saved.quality = nanotechbody.client.voxel.VoxelLevels.NAMES[quality];
		try {
			Files.createDirectories(FILE.getParent());
			Files.writeString(FILE, GSON.toJson(saved));
		} catch (IOException | RuntimeException e) {
			NanotechBody.LOG.warn("Couldn't save {}: {}", FILE, e.toString());
		}
	}

	/** How you look to everyone (see Looks: packed), picked on the Look page and sent to the world (see NanoInput.sendLooks). */
	public static volatile int looks = 0;

	/** Master switch: draw players as nanite cubes. */
	public static volatile boolean enabled = true;

	/** How much of each pixel-sized slot a cube fills (1.0 = no gaps between cubes). */
	public static volatile float cubeFill = 0.84F;

	/** How far away players switch to fewer, bigger cubes: 0 high (never), 1 normal, 2 low (sooner). */
	public static volatile int quality = 1;

	/** Gentle per-cube breathing and brightness flicker, so the body reads as alive nanotech. */
	public static volatile boolean shimmer = true;

	/** Draw your own first-person arm as cubes too. */
	public static volatile boolean cubeHands = true;

	/** Turn armor into cubes as well (colors come from the armor's own texture). */
	public static volatile boolean cubeArmor = true;

	/** The nanites' cyan light: between the cubes, sweeping bands, flying cubes, sparks and shockwaves. */
	public static volatile boolean glow = true;
	/** Climbing in first person, the view eases back off the wall so you can see your goo crawl. */
	public static volatile boolean climbView = true;
	/** Riding your bridge's wave, the view sits just behind and above the wave (off: plain first person). */
	public static volatile boolean waveView = true;
	/** Show the form's name for a moment when you change form ("Ball form", "Scout swarm"...). */
	public static volatile boolean labels = true;
	/** The list of what your keys do in the form you're in (top-left corner). */
	public static volatile boolean hints = true;
	/** The power wheel has been opened at least once (until then the hints remind you of its key, even in your own body). */
	public static volatile boolean wheelUsed = false;
	/** Something has been taken into the nanites at least once (until then the hints say how, holding something they can take). */
	public static volatile boolean tookIn = false;
	/** The gestures that start powers with the game's own keys, each switched on or off (Gestures bits). */
	public static volatile int gestures = nanotechbody.form.Gestures.ALL;

	/** The suit's colors, plates and lights (SuitColors numbers); everyone sees them. */
	public static volatile int suitPlates = 0;
	public static volatile int suitLights = 0;

	/** Picks the suit's colors: kept here, and the world told (so everyone sees them). */
	public static void setSuitColors(final int plates, final int lights) {
		suitPlates = nanotechbody.form.SuitColors.valid(plates);
		suitLights = nanotechbody.form.SuitColors.valid(lights);
		NanoInput.sendSuitColors();
	}

	public static boolean gesture(final int bit) {
		return (gestures & bit) != 0;
	}

	/** Switches a gesture on or off: kept here, and the world told (it checks the bridge's and the climber's itself). */
	public static void setGesture(final int bit, final boolean on) {
		gestures = on ? gestures | bit : gestures & ~bit;
		nanotechbody.form.Gestures.clientGlide = gesture(nanotechbody.form.Gestures.GLIDE);
		NanoInput.sendGestures();
	}

	/** The machined look of each cube up close (a bright top edge and shaded sides). */
	public static volatile boolean detail = true;

	/** Draw mannequins (player-shaped display statues) as nanite cubes too. */
	public static volatile boolean cubeMannequins = false;
}
