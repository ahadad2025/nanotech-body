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
		/** The bridge's wave view (1.9.0: off unless switched on; until then it was on by default, saved as waveView). */
		Boolean bridgeView = null;
		boolean labels = true;
		boolean hints = true;
		int hintSide = 0;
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
		/** (1.18.0) Has a page of the power wheel been turned yet (until then, its middle says you can scroll for more)? */
		boolean wheelTurned = false;
		/** Has anything been taken into the nanites yet (until then, holding something they can take shows how)? */
		boolean tookIn = false;
		/** The suit's colors (SuitColors numbers: 0 the suit's own, 1 to 16 the dyes white to black). */
		int suitPlates = 0;
		int suitLights = 0;
		/** How you look to everyone (Looks, packed: the firework's picture, where what's inside shows, the suit's style...). */
		int looks = 0;
		/** 1.23.0: more of how you look (LooksMore, packed: the footsteps). */
		int looksMore = 0;
		/** 1.23.0: a soft ping when a threat arrow comes up, and the visor's clock and the biome you come into. */
		boolean threatPing = true;
		boolean visorClock = true;
		/** 1.9.0: the one-time messages already shown (Once bits), so each shows once and never again. */
		int shownOnce = 0;
		/** 1.9.0: the kinds of thing the "your nanites can take this in" hint has already had its turn for (InsideKind bits). */
		int takeInHinted = 0;
		/** 1.9.0: Simple controls (fewer combos and holds, for trackpads); false is Classic. */
		boolean simpleControls = false;
		/** 1.9.0: a quick tap of the power wheel's key uses the last power picked on it. */
		boolean tapRepeats = true;
		boolean wheelKeepsPick = false;
		/** 1.9.0: flying on thrusters or as the swarm, the energy bar's number is the flight time left. */
		boolean flightTime = true;
		/** A fast ball's trail of cubes (1.15.0). */
		boolean trail = true;
		/** 1.20.0: the visor's sky view, up in the air. */
		boolean skyView = true;
		/** 1.21.0: how far the visor's zoom closes in (2, 4 or 8). */
		int zoom = 4;
		/** 1.22.0: the visor's threat arrows. */
		boolean threats = true;
		/** 1.9.0: the swarm shot's aiming mark around a mob you'd hit. */
		boolean aimMark = true;
		/** 1.9.0: the last power picked on the power wheel (what a tap of its key repeats). */
		String lastPower = "";
		/** 1.9.0: the game's own toggle crouch (1) and toggle sprint (2) as they were before Simple controls went on. */
		int simpleToggles = 0;
		/** 1.9.0: which shared keys the key clash message last listed (it's said once for them, not every start). */
		int clashesTold = 0;
		/** 1.11.0: the first-steps checklist (FirstSteps bits): which are done, whether it's started, whether it's finished. */
		int firstSteps = 0;
		/** 1.11.0: the mod's items found so far (ids, for the Handbook's entries). */
		String found = "";
		/** 1.16.0: the controls these were last moved over to (missing: from before 1.16.0; see ControlsMove). */
		Integer controls = null;
	}

	/** One-time messages (bits of shownOnce). */
	public static final class Once {
		private Once() {
		}

		/** The key clash warning (now once ever; the powers screen has a Change keys button). */
		public static final int KEY_CLASH = 1;
		/** The first Seed Nanites picked up: what they're for. */
		public static final int SEED_NANITES = 1 << 1;
		/** The first copper smelted with no nanites in you: what it makes. */
		public static final int COPPER = 1 << 2;
		/** The scan's colour key, after the first scan. */
		public static final int SCAN_KEY = 1 << 3;
		/** Simple controls suggested (once). */
		public static final int SIMPLE = 1 << 4;
		/** 1.12.0: the first drop drawn in to you. */
		public static final int PULL = 1 << 5;
		/** 1.12.0: the first ore or log dug with the bare nanite hand without crouching (crouch to take the whole vein). */
		public static final int VEIN = 1 << 6;
		/** 1.13.0: the first lava shell (how long it lasts, and the wait). */
		public static final int LAVA_SHELL = 1 << 7;
		/** 1.16.0: the note in chat about the new keys, after moving older settings over. */
		public static final int CONTROLS = 1 << 8;
	}

	/** Has this one-time message been shown yet? */
	public static boolean shown(final int once) {
		return (shownOnce & once) != 0;
	}

	/** Marks a one-time message as shown (and saves it). */
	public static void markShown(final int once) {
		if ((shownOnce & once) == 0) {
			shownOnce |= once;
			save();
		}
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
			waveView = Boolean.TRUE.equals(saved.bridgeView);
			labels = saved.labels;
			hints = saved.hints;
			hintSide = saved.hintSide;
			wheelUsed = saved.wheelUsed;
			wheelTurned = saved.wheelTurned;
			tookIn = saved.tookIn;
			shownOnce = saved.shownOnce;
			takeInHinted = saved.takeInHinted;
			simpleControls = saved.simpleControls;
			tapRepeats = saved.tapRepeats;
			wheelKeepsPick = saved.wheelKeepsPick;
			flightTime = saved.flightTime;
			trail = saved.trail;
			skyView = saved.skyView;
			zoom = saved.zoom == 2 || saved.zoom == 8 ? saved.zoom : 4;
			threats = saved.threats;
			aimMark = saved.aimMark;
			lastPower = saved.lastPower == null ? "" : saved.lastPower;
			simpleToggles = saved.simpleToggles;
			clashesTold = saved.clashesTold;
			firstSteps = saved.firstSteps;
			found = saved.found == null ? "" : saved.found;
			final int known = saved.gesturesKnown != null ? saved.gesturesKnown : nanotechbody.form.Gestures.ALL_BEFORE_SWARM_SHOT;
			gestures = saved.gestures == null ? nanotechbody.form.Gestures.DEFAULTS
				: saved.gestures & nanotechbody.form.Gestures.ALL | nanotechbody.form.Gestures.ALL & ~known;
			controls = saved.controls == null ? 0 : saved.controls;
			if (controls < CONTROLS && gestures == nanotechbody.form.Gestures.ALL) {
				// 1.16.0: from before, with every gesture still on: the combos go off (their powers have keys now). Any switched
				// off by hand mean they were looked at, so they stay as they are
				gestures = nanotechbody.form.Gestures.DEFAULTS;
				combosMoved = true;
			}
			nanotechbody.form.Gestures.clientGlide = gesture(nanotechbody.form.Gestures.GLIDE);
			detail = saved.detail;
			cubeHands = saved.cubeHands;
			cubeArmor = saved.cubeArmor;
			cubeMannequins = saved.cubeMannequins;
			suitPlates = nanotechbody.form.SuitColors.valid(saved.suitPlates);
			suitLights = nanotechbody.form.SuitColors.validLights(saved.suitLights);
			looks = nanotechbody.form.Looks.clean(saved.looks);
			looksMore = nanotechbody.form.LooksMore.clean(saved.looksMore);
			threatPing = saved.threatPing;
			visorClock = saved.visorClock;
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
		saved.bridgeView = waveView;
		saved.labels = labels;
		saved.hints = hints;
		saved.hintSide = hintSide;
		saved.wheelUsed = wheelUsed;
		saved.wheelTurned = wheelTurned;
		saved.tookIn = tookIn;
		saved.shownOnce = shownOnce;
		saved.takeInHinted = takeInHinted;
		saved.simpleControls = simpleControls;
		saved.tapRepeats = tapRepeats;
		saved.wheelKeepsPick = wheelKeepsPick;
		saved.flightTime = flightTime;
		saved.trail = trail;
		saved.skyView = skyView;
		saved.zoom = zoom;
		saved.threats = threats;
		saved.aimMark = aimMark;
		saved.lastPower = lastPower;
		saved.simpleToggles = simpleToggles;
		saved.clashesTold = clashesTold;
		saved.firstSteps = firstSteps;
		saved.found = found;
		saved.controls = controls;
		saved.gestures = gestures;
		saved.gesturesKnown = nanotechbody.form.Gestures.ALL;
		saved.detail = detail;
		saved.cubeHands = cubeHands;
		saved.cubeArmor = cubeArmor;
		saved.cubeMannequins = cubeMannequins;
		saved.suitPlates = suitPlates;
		saved.suitLights = suitLights;
		saved.looks = looks;
		saved.looksMore = looksMore;
		saved.threatPing = threatPing;
		saved.visorClock = visorClock;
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
	/** More of how you look to everyone (1.23.0, see LooksMore: the footsteps), sent with it. */
	public static volatile int looksMore = 0;
	/** A soft ping when a threat arrow comes up (1.23.0, see ThreatArrows). */
	public static volatile boolean threatPing = true;
	/** The visor's clock, and the name of a biome you come into (1.23.0, see SuitHud). */
	public static volatile boolean visorClock = true;

	/** The first-steps checklist (1.11.0, see FirstSteps). */
	public static volatile int firstSteps = 0;

	/** The mod's items found so far (1.11.0, for the Handbook): their ids, comma separated. */
	private static volatile String found = "";

	/** An item of the mod's carried: found (saved if it's new). */
	public static void found(final String id) {
		if (!found(id, false)) {
			found = found.isEmpty() ? id : found + "," + id;
			save();
		}
	}

	/** Has it been found? (the second argument only tells this apart from marking it found) */
	public static boolean found(final String id, final boolean unused) {
		return ("," + found + ",").contains("," + id + ",");
	}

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
	public static volatile boolean waveView = false;
	/** Show the form's name for a moment when you change form ("Ball form", "Scout swarm"...). */
	public static volatile boolean labels = true;
	/** The list of what your keys do in the form you're in (top-left corner). */
	public static volatile boolean hints = true;
	/** (1.33.3) The corner the hints are in: 0 finds one by itself (left, or right while another mod's map is in the left), 1 is left, 2 is right. */
	public static volatile int hintSide = 0;
	/** The power wheel has been opened at least once (until then the hints remind you of its key, even in your own body). */
	public static volatile boolean wheelUsed = false;
	/** 1.18.0: a page of the power wheel has been turned at least once (until then its middle says you can scroll for more). */
	public static volatile boolean wheelTurned = false;
	/** Something has been taken into the nanites at least once (until then the hints say how, holding something they can take). */
	public static volatile boolean tookIn = false;
	/** 1.9.0 (see Saved). */
	public static volatile int shownOnce = 0;
	public static volatile int takeInHinted = 0;
	public static volatile boolean simpleControls = false;
	public static volatile boolean tapRepeats = true;
	/**
	 * The power wheel keeps the last power you pointed at picked when the pointer moves off it (the middle lets go of it),
	 * and letting go of the key uses it (1.16.1; off: only the one under the pointer is picked).
	 */
	public static volatile boolean wheelKeepsPick = false;
	public static volatile boolean flightTime = true;
	/** A fast ball leaves a short trail of its cubes, yours and other players' (1.15.0). */
	public static volatile boolean trail = true;
	/** The visor's sky view up in the air (1.20.0, see SkyView). */
	public static volatile boolean skyView = true;
	/** How far the visor's zoom closes in: 2, 4 or 8 times (1.21.0, see VisorZoom). */
	public static volatile int zoom = 4;
	/** The visor's arrows to creatures after you, out of view (1.22.0, see ThreatArrows). */
	public static volatile boolean threats = true;
	public static volatile boolean aimMark = true;
	public static volatile String lastPower = "";
	public static volatile int simpleToggles = 0;
	public static volatile int clashesTold = 0;
	/** The gestures that start powers with the game's own keys, each switched on or off (Gestures bits). */
	public static volatile int gestures = nanotechbody.form.Gestures.DEFAULTS;
	/** The controls the settings have been moved over to (1.16.0, see ControlsMove): CONTROLS once they have. */
	public static volatile int controls = 0;
	public static final int CONTROLS = 16;
	/** The combos were switched off by the move over to 1.16.0's controls, this time playing (for its note in chat). */
	public static volatile boolean combosMoved = false;

	/** The suit's colors, plates and lights (SuitColors numbers); everyone sees them. */
	public static volatile int suitPlates = 0;
	public static volatile int suitLights = 0;

	/** Picks the suit's colors: kept here, and the world told (so everyone sees them). */
	public static void setSuitColors(final int plates, final int lights) {
		suitPlates = nanotechbody.form.SuitColors.valid(plates);
		suitLights = nanotechbody.form.SuitColors.validLights(lights);
		NanoInput.sendSuitColors();
	}

	/** Simple controls (1.9.0): on, the combos are off whatever their own switches say (see Gestures.COMBOS). */
	public static boolean gesture(final int bit) {
		if (simpleControls && (bit & nanotechbody.form.Gestures.COMBOS) != 0) {
			return false;
		}
		return ownGesture(bit);
	}

	/** A gesture's own switch, Simple controls or not. */
	public static boolean ownGesture(final int bit) {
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
