package nanotechbody.form;

import net.minecraft.world.entity.player.Player;

/**
 * Nanite energy: what the powers run on in survival (in creative, or in a world whose owner switched costs off with
 * /nanoworld costs off, everything is free, the way it always was).
 *
 * One pool of 100, and most powers barely touch it. Quick powers take a small lump (a decoy, a scan, a grapple shot);
 * the ones you stay in take a little every second (thrusters most, then the swarm, the shield wall, being a giant, a
 * mob copy), and while one of those is running the pool doesn't refill. The rest are free: the glider, the ball,
 * climbing, squeezing, slipping through, disguises, the boat, the chameleon, the suit, the tools, words, a skin copy,
 * and the landing and the kinetic blast (those run on your fall and on the hits you've taken). Out of energy, whatever
 * you're in ends safely: thrusters and the swarm turn into the glider in the air.
 *
 * Refilling: fast (20 a second, so empty to full in five seconds), half a second after you last spent any, whenever
 * you're on something; gliding (the glider, or an elytra), slower (5 a second); not otherwise up in the air. It comes from your food, like sprinting does, but only a little: a full
 * refill costs a quarter of a food point. Hungry (6 food or less, when you can't sprint either) it refills at half the
 * speed, and starving, not at all.
 */
public final class EnergyRules {
	private EnergyRules() {
	}

	public static final float MAX = 100.0F;
	/** Refill per tick (20 a second: empty to full in five seconds). */
	public static final float REFILL = 1.0F;
	/** Refill per tick while gliding (5 a second). */
	public static final float GLIDE_REFILL = 0.25F;
	/** No refill for this long after spending any (ticks). */
	public static final int REFILL_DELAY = 10;
	/** Food exhaustion per point refilled (4 exhaustion is one food point, so a full refill is a quarter of one). */
	public static final float EXHAUSTION = 0.01F;
	/** At or under this, the bar shows amber and a heads-up goes out. */
	public static final float LOW = 20.0F;
	/** At or under this much food (when sprinting stops too), it refills at half the speed; at 0 not at all. */
	public static final int HUNGRY = 6;
	/** How much slower it refills when hungry. */
	public static final float HUNGRY_SHARE = 0.5F;

	// what each power costs (per tick for the ones you stay in)
	public static final float THRUST_START = 1.0F;
	/** An elytra boost (the empty hand's right-click while gliding with an elytra inside). */
	public static final float ELYTRA_BOOST = 10.0F;
	public static final float THRUST = 1.0F / 20.0F;
	public static final float THRUST_BOOST = 2.5F / 20.0F;
	public static final float SWARM_START = 1.0F;
	public static final float SWARM = 0.5F / 20.0F;
	/** 1.9.0: cruising on thrusters (most of the boosters' speed for less: see ThrustRules), and the swarm on its boost. */
	public static final float THRUST_CRUISE = 1.75F / 20.0F;
	public static final float SWARM_BOOST = 1.5F / 20.0F;
	/** The building platform (1.10.0): 1 to raise it, then 0.3 a second (less than hovering on thrusters). */
	public static final float PLATFORM_START = 1.0F;
	public static final float PLATFORM = 0.3F / 20.0F;
	/** Cruise turns itself off with this much energy left, so it's never the cruise that drops you out of the sky. */
	public static final float CRUISE_LOW = 10.0F;
	public static final float WALL_START = 1.0F;
	public static final float WALL = 0.25F / 20.0F;
	/**
	 * A hit on your shield wall: this much energy for each point of damage (instead of your health: as much as landing a
	 * fall, see CUSHION_PER_DAMAGE), and each step it slides.
	 */
	public static final float WALL_HIT = 0.5F;
	public static final float WALL_SLIDE = 0.5F;
	public static final float MOB_START = 2.0F;
	public static final float MOB = 0.05F / 20.0F;
	public static final float GIANT_START = 4.0F;
	public static final float GIANT = 0.2F / 20.0F;
	public static final float TINY_START = 1.0F;
	public static final float DECOY = 8.0F;
	public static final float SCAN = 8.0F;
	public static final float GRAPPLE = 1.0F;
	/** A swarm shot (each throw: no cooldown, so this is all that holds it back). */
	public static final float SWARM_SHOT = 4.0F;
	public static final float BRIDGE_PER_BLOCK = 0.25F;
	/** Seeded things: lifting a mass (and a little for each block of it), and throwing it. Carrying it is free. */
	public static final float SEED_LIFT = 1.0F;
	public static final float SEED_PER_BLOCK = 0.1F;
	public static final float SEED_THROW = 1.0F;
	/** Taking a whole vein (1.12.0): each block that comes out after the one you dug yourself. */
	public static final float VEIN = 1.0F;
	/** Listening for villages (1.12.0), once the echo comes back. */
	public static final float LISTEN = 30.0F;
	/** A soft landing (and a ball's bounce, and a superhero landing): energy per point of fall damage it soaks up (1 a heart). */
	public static final float CUSHION_PER_DAMAGE = 0.5F;

	/**
	 * The most energy this player can have: the full pool, less what their markers out are holding (1.12.0) and what
	 * their Nanite Cocoons are holding (1.13.0).
	 */
	public static float max(final Player player) {
		return ceiling(player) - held(player);
	}

	/** How far past the most a strike of lightning on a rod inside you overcharges you (1.14.0), drained in 30 seconds. */
	public static final float OVERCHARGE = 50.0F;
	public static final int OVERCHARGE_DRAIN_TICKS = 600;

	/** The most energy there can be right now: the most, or more while overcharged. */
	public static float top(final Player player) {
		return max(player) + (NanoAttachments.overcharged(player) ? OVERCHARGE : 0.0F);
	}

	/** The pool's size: 100, or more with the Capacity upgrade (1.14.0; where powers cost energy). */
	public static float ceiling(final Player player) {
		return Upgrades.ceiling(Upgrades.level(player, Upgrades.Track.CAPACITY));
	}

	/**
	 * How much refills a tick (1.14.0): standing (or gliding), with the Refill upgrade, and a little more out in the
	 * sun (design 36: open sky over your head, by day, no rain).
	 */
	public static float refill(final Player player, final boolean gliding) {
		final int level = Upgrades.level(player, Upgrades.Track.REFILL);
		final float second = gliding ? Upgrades.glideRefill(level) : Upgrades.refill(level);
		// (1.27.0: a third faster out in a Bloom while it thunders)
		final float storm = (nanotechbody.bloom.Storms.stormy(player) ? nanotechbody.bloom.Storms.STORM_REFILL : 1.0F)
			// (1.28.0: twice as fast standing in a Nanite Pool)
			* (nanotechbody.bloom.NanitePoolBlock.in(player) ? nanotechbody.bloom.NanitePoolBlock.REFILL : 1.0F);
		return (second + (sunny(player) ? gliding ? SUN_GLIDE : SUN : 0.0F)) * storm / 20.0F;
	}

	/** Out in the sun's light: the sky over your head, by day, and clear weather. */
	public static boolean sunny(final Player player) {
		final net.minecraft.world.level.Level level = player.level();
		final net.minecraft.core.BlockPos head = net.minecraft.core.BlockPos.containing(player.getEyePosition());
		return level.dimensionType().hasSkyLight() && level.isBrightOutside() && !level.isRaining() && level.canSeeSky(head);
	}

	/** Out in the sun, the refill's extra a second (1.14.0, design 36): standing, and gliding. */
	public static final float SUN = 2.0F;
	public static final float SUN_GLIDE = 1.0F;

	/** The thrusters' boost a tick (1.14.0: less with the Thrust upgrade). */
	public static float thrustBoost(final Player player) {
		return Upgrades.boost(Upgrades.level(player, Upgrades.Track.THRUST)) / 20.0F;
	}

	/** Energy for each point of damage a landing or a hit on the shield wall soaks up (1.14.0: less with Toughness). */
	public static float perDamage(final Player player) {
		return Upgrades.perDamage(Upgrades.level(player, Upgrades.Track.TOUGHNESS));
	}

	/** What's held out of the pool right now (markers, cocoons): nothing where powers are free. */
	public static float held(final Player player) {
		if (!fair(player)) {
			return 0.0F;
		}
		final java.util.List<net.minecraft.core.GlobalPos> cocoons = player.getAttached(NanoAttachments.COCOONS);
		return Markers.held(player) + (cocoons == null ? 0.0F : cocoons.size() * COCOON);
	}

	/** Each Nanite Cocoon out there holds this much of the pool (1.13.0). */
	public static final float COCOON = 30.0F;

	/** Do this player's powers cost energy (survival or adventure, in a world that hasn't switched costs off)? */
	public static boolean fair(final Player player) {
		return !WorldPowers.freePlay && !player.isCreative() && !player.isSpectator();
	}

	/** The energy a player has (full when costs don't apply to them). */
	public static float energy(final Player player) {
		return fair(player) ? NanoAttachments.energy(player) : MAX;
	}

	/** Can this player afford this right now (always, when costs don't apply)? */
	public static boolean affords(final Player player, final float cost) {
		return !fair(player) || NanoAttachments.energy(player) >= cost - 1.0E-3F;
	}

	/** What staying in this form (and size) costs per tick right now (0: nothing, and the pool refills). */
	public static float upkeep(final NanoState state, final int size, final boolean boosting) {
		return upkeep(state, size, boosting, false);
	}

	/** The same, cruising on thrusters or not (1.9.0). */
	public static float upkeep(final NanoState state, final int size, final boolean boosting, final boolean cruising) {
		return upkeep(state, size, boosting, cruising, THRUST_BOOST);
	}

	/** The same for this player (1.14.0: their Thrust upgrade makes the boost cheaper). */
	public static float upkeep(final Player player, final NanoState state, final int size, final boolean boosting, final boolean cruising) {
		return upkeep(state, size, boosting, cruising, thrustBoost(player));
	}

	private static float upkeep(final NanoState state, final int size, final boolean boosting, final boolean cruising, final float boost) {
		float upkeep = switch (state.form()) {
			case THRUST -> cruising ? Math.max(THRUST, THRUST_CRUISE * boost / THRUST_BOOST) : boosting ? boost : THRUST; // (1.33.8) (the Thrust upgrade counts for cruising, too: it used to cost more than the boost from level III on)
			case SWARM -> boosting ? SWARM_BOOST : SWARM;
			case WALL -> WALL;
			case MOB -> MOB;
			case PLATFORM -> PLATFORM;
			default -> 0.0F;
		};
		if (size == SizeRules.GIANT) {
			upkeep += GIANT;
		}
		return upkeep;
	}
}
