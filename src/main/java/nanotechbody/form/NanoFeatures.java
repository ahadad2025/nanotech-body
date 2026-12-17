package nanotechbody.form;

import java.util.List;

/** On/off switches, one bit each. Everything starts on (creative toy mode). */
public final class NanoFeatures {
	private NanoFeatures() {
	}

	public static final long MASTER = 1L;
	public static final long BLOCK = 1L << 1;
	public static final long BOAT = 1L << 2;
	public static final long GLIDER = 1L << 3;
	public static final long CUSHION = 1L << 4;
	public static final long SQUEEZE = 1L << 5;
	public static final long CLIMB = 1L << 6;
	public static final long BALL = 1L << 7;
	public static final long SWARM = 1L << 8;
	public static final long WALL = 1L << 9;
	public static final long BRIDGE = 1L << 10;
	public static final long TOOLS = 1L << 11;
	public static final long SAY = 1L << 12;
	public static final long SCAN = 1L << 13;
	public static final long SUIT = 1L << 14;
	public static final long THRUST = 1L << 15;
	public static final long MIMIC = 1L << 16;
	public static final long GRAPPLE = 1L << 17;
	/** Copying someone's skin copies the name over your head too (off: your own name stays). */
	public static final long COPY_NAME = 1L << 18;
	/** Copying a mob: double-tap crouch at one to become a nanite copy of it (that kind of mob then leaves you alone). */
	public static final long MOB_COPY = 1L << 19;
	/** Chameleon: crouch and hold still, and your cubes take on the colors of whatever is behind you. */
	public static final long CHAMELEON = 1L << 20;
	/** Superhero landing: hold crouch as you land a big fall, and you slam down with a shockwave that knocks mobs back. */
	public static final long LANDING = 1L << 21;
	/** Kinetic charge: hits you take charge your cubes; crouch and punch to let it all out as a blast. */
	public static final long KINETIC = 1L << 22;
	/** Decoy: half your cubes step off as a running copy of you that mobs chase; you're see-through until it comes back. */
	public static final long DECOY = 1L << 23;
	/** Giant and tiny: spread your cubes into a see-through giant, or pack them into a mini you. */
	public static final long SIZE = 1L << 24;
	/** Flow: the body pours up steps as you walk (no jumping), and up ledges as tall as you when you sprint at them. */
	public static final long FLOW = 1L << 25;
	/** Slip through: walk into anything with holes in it (bars, fences, leaves, doors and trapdoors with windows) and the cubes stream through. */
	public static final long SLIP = 1L << 26;
	public static final long SEEDS = 1L << 27; // move what you've put Seed Nanites into: lift, carry, set down, pour, throw, walk through, walk on
	/** The swarm shot: throw a ball of nanites that locks on, stings what you aimed at for a second, and flies back (see SwarmShotRules). */
	public static final long SWARM_SHOT = 1L << 28;
	/** Arrows slip through your cubes (the way you slip through bars): see ArrowRules. */
	public static final long ARROWS = 1L << 29;
	/**
	 * Riptide's water powers (1.9.0): swimming through the rain and faster underwater, gathered water, the rain wave and
	 * the rain curtain (see RiptideRules). Only with Riptide in your nanites. (One bit is left after this.)
	 */
	public static final long WATER = 1L << 30;
	/** The building platform (1.10.0; the last bit of the old int: from 1.12.0 the switches are a long). */
	public static final long PLATFORM = 1L << 31;
	/** Drops come to you (1.12.0): your pickup reach grows to 3 blocks, threads of cubes drawing them in. */
	public static final long PULL = 1L << 32;
	/** Take a whole vein (1.12.0): crouch and dig an ore (or a log) with the bare nanite hand, and the touching ones go too. */
	public static final long VEIN = 1L << 33;
	/** Markers for places (1.12.0): marks a block, seen through walls during a scan and on the wheel. */
	public static final long MARKER = 1L << 34;
	/** Listen for villages (1.12.0): stand still, and an echo points to the nearest villages. */
	public static final long LISTEN = 1L << 35;
	/**
	 * Eat junk (1.12.0): junk picked up while you already carry a full stack of it is eaten instead. The one switch that
	 * starts off (it destroys things): not in ALL.
	 */
	public static final long JUNK = 1L << 36;
	/** Share markers (1.12.0): teammates (the same scoreboard team) see your markers with theirs. Starts off: not in ALL. */
	public static final long SHARE_MARKERS = 1L << 37;
	/** The lava shell (1.13.0): fall into lava and your cubes harden into a shell that spits you out. */
	public static final long LAVA_SHELL = 1L << 38;
	/** The nanite cocoon (1.13.0): die with nanites in you and your things wait for you in a cocoon where you died. */
	public static final long COCOON = 1L << 39;
	/** Draw lightning (1.14.0): a lightning rod inside you draws a storm's lightning to you (off: it only grounds it). */
	public static final long LIGHTNING = 1L << 40;
	/** Long reach (1.19.5): your nanites stretch your reach for blocks 2 farther. */
	public static final long REACH = 1L << 41;
	/** Every switch this version knows (saved with the switches: a newer version turns on what this one didn't know). */
	public static final long KNOWN = (PLATFORM << 1) - 1 | PULL | VEIN | MARKER | LISTEN | JUNK | SHARE_MARKERS | LAVA_SHELL | COCOON | LIGHTNING | REACH;
	/** What 1.12.0 added: on for everyone coming from an older version (whatever else they'd switched). Not JUNK: it starts off. */
	public static final long NEW_IN_112 = PULL | VEIN | MARKER | LISTEN;

	public static final long ALL = MASTER | BLOCK | BOAT | GLIDER | CUSHION | SQUEEZE | CLIMB | BALL | SWARM | WALL | BRIDGE | TOOLS | SAY | SCAN | SUIT | THRUST | MIMIC
		| GRAPPLE | COPY_NAME | MOB_COPY | CHAMELEON | LANDING | KINETIC | DECOY | SIZE | FLOW | SLIP | SEEDS | SWARM_SHOT | ARROWS | WATER | PLATFORM
		| PULL | VEIN | MARKER | LISTEN | LAVA_SHELL | COCOON | LIGHTNING | REACH;
	/** "Everything on" from before climbing existed: saved players with that get climbing switched on too. */
	public static final long ALL_BEFORE_CLIMB = MASTER | BLOCK | BOAT | GLIDER | CUSHION | SQUEEZE;
	/** "Everything on" from before the ball existed: those players get the ball switched on too. */
	public static final long ALL_BEFORE_BALL = MASTER | BLOCK | BOAT | GLIDER | CUSHION | SQUEEZE | CLIMB;
	/** "Everything on" from before the swarm existed. */
	public static final long ALL_BEFORE_SWARM = MASTER | BLOCK | BOAT | GLIDER | CUSHION | SQUEEZE | CLIMB | BALL;
	/** "Everything on" from before the shield wall existed. */
	public static final long ALL_BEFORE_WALL = MASTER | BLOCK | BOAT | GLIDER | CUSHION | SQUEEZE | CLIMB | BALL | SWARM;
	/** "Everything on" from before the bridge existed. */
	public static final long ALL_BEFORE_BRIDGE = MASTER | BLOCK | BOAT | GLIDER | CUSHION | SQUEEZE | CLIMB | BALL | SWARM | WALL;
	/** "Everything on" from before nano tools existed. */
	public static final long ALL_BEFORE_TOOLS = MASTER | BLOCK | BOAT | GLIDER | CUSHION | SQUEEZE | CLIMB | BALL | SWARM | WALL | BRIDGE;
	/** "Everything on" from before body text existed. */
	public static final long ALL_BEFORE_SAY = MASTER | BLOCK | BOAT | GLIDER | CUSHION | SQUEEZE | CLIMB | BALL | SWARM | WALL | BRIDGE | TOOLS;
	/** "Everything on" from before the scan pulse existed. */
	public static final long ALL_BEFORE_SCAN = MASTER | BLOCK | BOAT | GLIDER | CUSHION | SQUEEZE | CLIMB | BALL | SWARM | WALL | BRIDGE | TOOLS | SAY;
	/** "Everything on" from before the suit existed. */
	public static final long ALL_BEFORE_SUIT = MASTER | BLOCK | BOAT | GLIDER | CUSHION | SQUEEZE | CLIMB | BALL | SWARM | WALL | BRIDGE | TOOLS | SAY | SCAN;
	/** "Everything on" from before thrusters existed. */
	public static final long ALL_BEFORE_THRUST = ALL_BEFORE_SUIT | SUIT;
	/** "Everything on" from before mimicking existed. */
	public static final long ALL_BEFORE_MIMIC = ALL_BEFORE_THRUST | THRUST;
	/** "Everything on" from before the grapple arm existed. */
	public static final long ALL_BEFORE_GRAPPLE = ALL_BEFORE_MIMIC | MIMIC;
	/** "Everything on" from before copying names existed. */
	public static final long ALL_BEFORE_COPY_NAME = ALL_BEFORE_GRAPPLE | GRAPPLE;
	/** "Everything on" from before mob copies existed. */
	public static final long ALL_BEFORE_MOB_COPY = ALL_BEFORE_COPY_NAME | COPY_NAME;
	/** "Everything on" from before the chameleon existed. */
	public static final long ALL_BEFORE_CHAMELEON = ALL_BEFORE_MOB_COPY | MOB_COPY;
	/** "Everything on" from before the superhero landing existed. */
	public static final long ALL_BEFORE_LANDING = ALL_BEFORE_CHAMELEON | CHAMELEON;
	/** "Everything on" from before the kinetic charge existed. */
	public static final long ALL_BEFORE_KINETIC = ALL_BEFORE_LANDING | LANDING;
	/** "Everything on" from before the decoy existed. */
	public static final long ALL_BEFORE_DECOY = ALL_BEFORE_KINETIC | KINETIC;
	/** "Everything on" from before giant and tiny existed. */
	public static final long ALL_BEFORE_SIZE = ALL_BEFORE_DECOY | DECOY;
	/** "Everything on" from before flowing and slipping through existed (1.0.0). */
	public static final long ALL_BEFORE_FLOW = ALL_BEFORE_SIZE | SIZE;
	/** "Everything on" from before 1.6.0's powers existed (1.1.0 to 1.5.0). */
	public static final long ALL_BEFORE_SWARM_SHOT = ALL_BEFORE_FLOW | FLOW | SLIP | SEEDS;
	/** "Everything on" from before the water powers existed (1.6.0 to 1.8.0). */
	public static final long ALL_BEFORE_WATER = ALL_BEFORE_SWARM_SHOT | SWARM_SHOT | ARROWS;
	/** "Everything on" from before the building platform existed (1.9.0). */
	public static final long ALL_BEFORE_PLATFORM = ALL_BEFORE_WATER | WATER;

	/**
	 * What cold stops (see ChillRules): every power that reshapes the body in a big way, and climbing. The rest (the
	 * glider, the soft landing (softer), the boat, the tools, the suit, the kinetic charge and landing, the scan, words,
	 * Seed Nanites, one-block steps) still work.
	 */
	public static final long CHILL_STOPS = SQUEEZE | SLIP | SIZE | BALL | SWARM | BRIDGE | DECOY | GRAPPLE | BLOCK | MIMIC | COPY_NAME | MOB_COPY
		| CHAMELEON | WALL | THRUST | SWARM_SHOT | CLIMB | ARROWS | PLATFORM;

	/**
	 * Switches saved before 1.12.0 (one int: see NanoState's codec): everything on then (in any older version) is
	 * everything on now, new powers included; otherwise 1.12.0's own powers start on, whatever else was switched.
	 */
	public static long upgrade(final long saved) {
		final long old = legacy(saved);
		return old == ALL ? ALL : old | ALL & ~0xFFFFFFFFL;
	}

	/**
	 * The switches as saved: the low half (every version), the high half (from 1.12.0), and which switches the saving
	 * version knew (from 1.12.0). Switches added since that version start as they do for everyone: on (the ones that start
	 * off, like Eat junk, stay off).
	 */
	public static long load(final int low, final java.util.Optional<Integer> high, final java.util.Optional<Long> seen) {
		if (high.isEmpty()) {
			return upgrade(low & 0xFFFFFFFFL); // (from before 1.12.0)
		}
		final long saved = (long) high.get() << 32 | low & 0xFFFFFFFFL;
		return saved | ALL & ~seen.orElse(KNOWN);
	}

	private static long legacy(final long saved) {
		return saved == (ALL & 0xFFFFFFFFL) ? ALL : saved == ALL_BEFORE_CLIMB || saved == ALL_BEFORE_BALL || saved == ALL_BEFORE_SWARM || saved == ALL_BEFORE_WALL || saved == ALL_BEFORE_BRIDGE
			|| saved == ALL_BEFORE_TOOLS || saved == ALL_BEFORE_SAY || saved == ALL_BEFORE_SCAN || saved == ALL_BEFORE_SUIT || saved == ALL_BEFORE_THRUST
			|| saved == ALL_BEFORE_MIMIC || saved == ALL_BEFORE_GRAPPLE || saved == ALL_BEFORE_COPY_NAME || saved == ALL_BEFORE_MOB_COPY || saved == ALL_BEFORE_CHAMELEON
			|| saved == ALL_BEFORE_LANDING || saved == ALL_BEFORE_KINETIC || saved == ALL_BEFORE_DECOY || saved == ALL_BEFORE_SIZE
			|| saved == ALL_BEFORE_FLOW || saved == ALL_BEFORE_SWARM_SHOT || saved == ALL_BEFORE_WATER || saved == ALL_BEFORE_PLATFORM ? ALL : saved;
	}

	/** Names used by the /nano chat command, in the order they're listed. */
	public static final List<String> NAMES = List.of("block", "boat", "glider", "cushion", "squeeze", "climb", "ball", "swarm", "wall", "bridge", "tools", "say", "scan", "suit", "thrust", "mimic", "grapple", "copyname", "mobcopy", "chameleon", "landing", "kinetic", "decoy", "size", "flow", "slip", "seeds", "swarmshot", "arrows", "water", "platform", "pull", "vein", "marker", "listen", "junk", "sharemarkers", "lavashell", "cocoon", "lightning", "reach");

	public static long byName(final String name) {
		return switch (name) {
			case "block" -> BLOCK;
			case "boat" -> BOAT;
			case "glider" -> GLIDER;
			case "cushion" -> CUSHION;
			case "squeeze" -> SQUEEZE;
			case "climb" -> CLIMB;
			case "ball" -> BALL;
			case "swarm" -> SWARM;
			case "wall" -> WALL;
			case "bridge" -> BRIDGE;
			case "tools" -> TOOLS;
			case "say" -> SAY;
			case "scan" -> SCAN;
			case "suit" -> SUIT;
			case "thrust" -> THRUST;
			case "mimic" -> MIMIC;
			case "grapple" -> GRAPPLE;
			case "copyname" -> COPY_NAME;
			case "mobcopy" -> MOB_COPY;
			case "chameleon" -> CHAMELEON;
			case "landing" -> LANDING;
			case "kinetic" -> KINETIC;
			case "decoy" -> DECOY;
			case "size" -> SIZE;
			case "flow" -> FLOW;
			case "slip" -> SLIP;
			case "seeds" -> SEEDS;
			case "swarmshot" -> SWARM_SHOT;
			case "arrows" -> ARROWS;
			case "water" -> WATER;
			case "platform" -> PLATFORM;
			case "pull" -> PULL;
			case "vein" -> VEIN;
			case "marker" -> MARKER;
			case "listen" -> LISTEN;
			case "junk" -> JUNK;
			case "sharemarkers" -> SHARE_MARKERS;
			case "lavashell" -> LAVA_SHELL;
			case "cocoon" -> COCOON;
			case "lightning" -> LIGHTNING;
			case "reach" -> REACH;
			case "all" -> MASTER;
			default -> 0;
		};
	}

	public static boolean has(final long features, final long bit) {
		return (features & MASTER) != 0 && (features & bit) != 0;
	}
}
