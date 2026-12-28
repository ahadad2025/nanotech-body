package nanotechbody;

import java.util.Optional;
import java.util.function.Function;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.sounds.BlockSoundSet;
import net.minecraft.world.level.block.state.BlockState;

/** The nanites' own sounds (made for this mod: little metallic pings, rushes of air, hums). */
public final class NanoSounds {
	private NanoSounds() {
	}

	/** Changing form: a rush of cubes and a snap as they lock in. */
	public static final SoundEvent SHIFT = register("shift");
	/** The glider wing opening. */
	public static final SoundEvent GLIDE = register("glide");
	/** The climber's strands grabbing a wall. */
	public static final SoundEvent GRAB = register("grab");
	/** One strand grabbing a new spot while climbing (quiet). */
	public static final SoundEvent STRAND = register("strand");
	/** Cubes knocked off by a hit. */
	public static final SoundEvent HIT = register("hit");
	/** Splatting against a wall. */
	public static final SoundEvent SPLAT = register("splat");
	/** Absorbing nanites, then the body booting up. */
	public static final SoundEvent ABSORB = register("absorb");
	/** Taking the nanites back out. */
	public static final SoundEvent EXPEL = register("expel");
	/** Taking a thing in (1.8.0): pixels coming apart, a zip up the arm, a magnetic snap (played by each game, in time with the look). */
	public static final SoundEvent INSIDE_IN = register("inside_in");
	/** Taking a thing out (1.8.0): cubes pouring down the arm, printing it layer by layer, a glint. */
	public static final SoundEvent INSIDE_OUT = register("inside_out");
	/** Dying: the light goes out. */
	public static final SoundEvent POWER_DOWN = register("powerdown");
	/** The ball bouncing off the ground or a wall. */
	public static final SoundEvent BOUNCE = register("bounce");
	/** The ball rolling along (a loop; loudness and pitch follow its speed). */
	public static final SoundEvent ROLL = register("roll");
	/** Coming apart into the swarm: a burst of cubes scattering into the air. */
	public static final SoundEvent SCATTER = register("scatter");
	/** Pulling back together out of the swarm. */
	public static final SoundEvent GATHER = register("gather");
	/** The swarm buzzing (a loop; louder and higher the faster it flies). */
	public static final SoundEvent SWARM = register("swarm");
	public static final SoundEvent NANITES_EATING = register("nanites_eating");
	public static final SoundEvent TOOL_SHIFT = register("tool_shift");
	public static final SoundEvent ABSORB_SMALL = register("absorb_small");
	/** The shield wall spreading out and locking into place. */
	public static final SoundEvent WALL_UP = register("wall_up");
	/** Something hitting the shield wall (an arrow, a fist). */
	public static final SoundEvent WALL_HIT = register("wall_hit");
	/** The scan pulse: every cube pings at once, like sonar. */
	public static final SoundEvent SCAN = register("scan");
	/** Suiting up: plates locking into place from the chest out, then the helmet sealing. */
	public static final SoundEvent SUIT_UP = register("suit_up");
	/** Taking the suit off: the plates letting go. */
	public static final SoundEvent SUIT_DOWN = register("suit_down");
	/** The thrusters lighting: a deep thump, a rushing whoosh and a whine spinning up. */
	public static final SoundEvent THRUST_START = register("thrust_start");
	/** The jets burning (a loop; louder and higher the faster you fly). */
	public static final SoundEvent THRUST_LOOP = register("thrust_loop");
	/** The thrusters cutting out: the whine spinning down and the roar guttering out. */
	public static final SoundEvent THRUST_STOP = register("thrust_stop");
	/** Copying someone's skin: a shimmering wave running down the body as every cube changes color. */
	public static final SoundEvent MIMIC = register("mimic");
	/** Going back to your own skin: the same wave, running back up. */
	public static final SoundEvent UNMIMIC = register("unmimic");
	/** The grapple arm shooting out: a fast rising zip with a rattle of cubes. */
	public static final SoundEvent GRAPPLE_SHOOT = register("grapple_shoot");
	/** The grapple arm's hand grabbing hold: a sharp metal clank. */
	public static final SoundEvent GRAPPLE_LATCH = register("grapple_latch");
	/** Being reeled in (a loop; louder and higher the faster you go). */
	public static final SoundEvent GRAPPLE_REEL = register("grapple_reel");
	/** Letting go: the arm zipping back in. */
	public static final SoundEvent GRAPPLE_RELEASE = register("grapple_release");
	/** Blending in (the chameleon): a soft, rising shimmer that fades away. */
	public static final SoundEvent CHAMELEON_ON = register("chameleon_on");
	/** Coming back into view: a quick falling ripple. */
	public static final SoundEvent CHAMELEON_OFF = register("chameleon_off");
	/** A superhero landing: a heavy thud into the ground, then the rush of cubes bursting out across it. */
	public static final SoundEvent LANDING_SLAM = register("landing_slam");
	/** Kinetic charge: a hit soaking into the nanites. */
	public static final SoundEvent KINETIC_CHARGE = register("kinetic_charge");
	/** Kinetic charge: as full as it gets. */
	public static final SoundEvent KINETIC_FULL = register("kinetic_full");
	/** Kinetic charge let out: a punch of air and a violet crackle tearing outward. */
	public static final SoundEvent KINETIC_BLAST = register("kinetic_blast");
	/** Decoy: half your cubes stepping off as a copy of you. */
	public static final SoundEvent DECOY_SPLIT = register("decoy_split");
	/** Decoy: its cubes flying back to you. */
	public static final SoundEvent DECOY_RETURN = register("decoy_return");
	/** Giant: the cubes spreading out into a giant. */
	public static final SoundEvent SIZE_GROW = register("size_grow");
	/** Tiny (or back down from a giant): the cubes packing in. */
	public static final SoundEvent SIZE_SHRINK = register("size_shrink");
	/** Not enough energy for a power (only you hear it). */
	public static final SoundEvent ENERGY_LOW = register("energy_low");
	/** A power ending because the energy ran out. */
	public static final SoundEvent ENERGY_OUT = register("energy_out");
	/** A Nanite Swarm humming, scattering as it's hit, falling apart, and picking at someone. */
	public static final SoundEvent NANITE_SWARM_AMBIENT = register("nanite_swarm.ambient");
	public static final SoundEvent NANITE_SWARM_HURT = register("nanite_swarm.hurt");
	public static final SoundEvent NANITE_SWARM_DEATH = register("nanite_swarm.death");
	public static final SoundEvent NANITE_SWARM_STING = register("nanite_swarm.sting");

	/** (1.19.5) A beacon coming apart into cubes and clicking back together as a Nanite Beacon (about 3.3 s). */
	public static final SoundEvent BEACON_TRANSFORM = register("beacon_transform");
	/** (1.19.5) The Nanite Beacon's beam bursting up: a low boom and a bright rising shimmer. */
	public static final SoundEvent BEACON_IGNITE = register("beacon_ignite");
	/** (1.19.5) A Nanite Beacon set down from its item clicking together. */
	public static final SoundEvent BEACON_PLACE = register("beacon_place");
	/** (1.19.5) A working Nanite Beacon's hum (every 4 seconds, like a beacon's). */
	public static final SoundEvent BEACON_HUM = register("beacon_hum");
	/** (1.19.5) Its beam coming on, going out. */
	public static final SoundEvent BEACON_ON = register("beacon_on");
	public static final SoundEvent BEACON_OFF = register("beacon_off");
	/** (1.19.5) A power paid for, or a custom effect set. */
	public static final SoundEvent BEACON_SET = register("beacon_set");
	/** (1.19.5) Its signal going out, faint (played by the games near it, in time with the ring up its beam). */
	public static final SoundEvent BEACON_PULSE = register("beacon_pulse");
	/** (1.19.5) The Nanite Bloom's life: a Sentry's alarm, a Shardling locking on and firing, a Glimmer's chime, a Tumbler's clack. */
	public static final SoundEvent SENTRY_ALARM = register("sentry_alarm");
	public static final SoundEvent SENTRY_HUM = register("sentry_hum");
	public static final SoundEvent SHARDLING_CHARGE = register("shardling_charge");
	public static final SoundEvent SHARDLING_VOLLEY = register("shardling_volley");
	public static final SoundEvent GLIMMER_CHIME = register("glimmer_chime");
	public static final SoundEvent TUMBLER_CLACK = register("tumbler_clack");
	public static final SoundEvent GLIMMER_HURT = register("glimmer_hurt");
	public static final SoundEvent GLIMMER_DEATH = register("glimmer_death");
	public static final SoundEvent TUMBLER_HURT = register("tumbler_hurt");
	public static final SoundEvent TUMBLER_DEATH = register("tumbler_death");
	public static final SoundEvent SHARDLING_AMBIENT = register("shardling_ambient");
	public static final SoundEvent SHARDLING_HURT = register("shardling_hurt");
	public static final SoundEvent SHARDLING_DEATH = register("shardling_death");
	public static final SoundEvent SHARD_HIT = register("shard_hit");
	public static final SoundEvent SENTRY_HURT = register("sentry_hurt");
	public static final SoundEvent SENTRY_DEATH = register("sentry_death");
	// (1.25.0) the Bloomback's and the Lurker's own (before, they borrowed the armadillo's and the shulker's)
	public static final SoundEvent BLOOMBACK_AMBIENT = register("bloomback_ambient");
	public static final SoundEvent BLOOMBACK_HURT = register("bloomback_hurt");
	public static final SoundEvent BLOOMBACK_DEATH = register("bloomback_death");
	public static final SoundEvent BLOOMBACK_BRUSH = register("bloomback_brush");
	public static final SoundEvent BLOOMBACK_REGROW = register("bloomback_regrow");
	public static final SoundEvent LURKER_OPEN = register("lurker_open");
	public static final SoundEvent CINDER_OPEN = register("cinder_open");
	public static final SoundEvent CINDER_CLOSE = register("cinder_close");
	public static final SoundEvent CINDER_AIM = register("cinder_aim");
	public static final SoundEvent CINDER_THROW = register("cinder_throw");
	public static final SoundEvent CINDER_CRACK = register("cinder_crack");
	public static final SoundEvent CINDER_AMBIENT = register("cinder_ambient");
	public static final SoundEvent CINDER_HURT = register("cinder_hurt");
	public static final SoundEvent CINDER_DEATH = register("cinder_death");
	public static final SoundEvent SLAG_SPLAT = register("slag_splat");
	public static final SoundEvent SIGNAL_CALL = register("signal_call");
	public static final SoundEvent PALE_SET = register("pale_set");
	public static final SoundEvent PALE_FALL = register("pale_fall");
	public static final SoundEvent ECHO_RISE = register("echo_rise");
	public static final SoundEvent ECHO_SWING = register("echo_swing");
	public static final SoundEvent ECHO_SHOT = register("echo_shot");
	public static final SoundEvent ECHO_FADE = register("echo_fade");
	public static final SoundEvent ECHO_AMBIENT = register("echo_ambient");
	public static final SoundEvent ECHO_HURT = register("echo_hurt");
	public static final SoundEvent ECHO_DEATH = register("echo_death");
	public static final SoundEvent STEP_BACK = register("step_back");
	public static final SoundEvent LURKER_CLOSE = register("lurker_close");
	public static final SoundEvent LURKER_BITE = register("lurker_bite");
	public static final SoundEvent LURKER_AMBIENT = register("lurker_ambient");
	public static final SoundEvent LURKER_HURT = register("lurker_hurt");
	public static final SoundEvent LURKER_HURT_CLOSED = register("lurker_hurt_closed");
	public static final SoundEvent LURKER_DEATH = register("lurker_death");
	/** (1.25.0) Now and then in the Bloom: soft chimes far off, the moss stirring (the biome's ambient additions). */
	public static final SoundEvent BLOOM_ADDITIONS = register("ambient.bloom.additions");
	/** (1.25.0) A Sentry Eye seeing something, and losing sight of it. */
	/** (1.27.0) Lightning charging the Lattice, a charge fading, and its crackle while charged; a Storm Sentry's bolt coming. */
	public static final SoundEvent LATTICE_CHARGE = register("lattice_charge");
	public static final SoundEvent LATTICE_FADE = register("lattice_fade");
	public static final SoundEvent LATTICE_CRACKLE = register("lattice_crackle");
	public static final SoundEvent STORM_SENTRY_CHARGE = register("storm_sentry_charge");
	public static final SoundEvent SENTRY_EYE_ON = register("sentry_eye_on");
	public static final SoundEvent SENTRY_EYE_OFF = register("sentry_eye_off");
	/** (1.25.0) A Moss Trap snapping shut on something, and settling back down (a Lurker's sounds, its own subtitles). */
	public static final SoundEvent MOSS_TRAP_SNAP = register("moss_trap_snap");
	public static final SoundEvent MOSS_TRAP_RESET = register("moss_trap_reset");
	/** (1.28.0) Nightbloom, the Bloom's music disc (its jukebox song: data/nanotechbody/jukebox_song/nightbloom.json). */
	public static final SoundEvent MUSIC_DISC_NIGHTBLOOM = register("music_disc.nightbloom");
	/** (1.32.1) Four more music discs. */
	public static final SoundEvent MUSIC_DISC_DAYBLOOM = register("music_disc.daybloom");
	public static final SoundEvent MUSIC_DISC_DEEP_BLOOM = register("music_disc.deep_bloom");
	public static final SoundEvent MUSIC_DISC_BLOOMBACK = register("music_disc.bloomback");
	public static final SoundEvent MUSIC_DISC_OVERCHARGE = register("music_disc.overcharge");
	/** (1.32.1) The Bloom's own music: Daybloom, Nightbloom after dark (see the client's BloomMusic), and Deep Bloom in the caves. */
	public static final SoundEvent MUSIC_BLOOM = register("music.nanite_bloom");
	public static final SoundEvent MUSIC_BLOOM_NIGHT = register("music.nanite_bloom.night");
	public static final SoundEvent MUSIC_DEEP_BLOOM = register("music.deep_bloom");

	public static void init() {
		// the fields above register themselves when this class loads
	}


	// A block's own sounds. Since Minecraft 26.4 they're data (a "block sound set" the world looks up), so they need the
	// world to read them; a block with none falls back to stone's.

	/** The sound of this block being put down. */
	public static SoundEvent placeOf(final LevelReader level, final BlockState state) {
		return of(level, state, BlockSoundSet::placeSound, SoundEvents.STONE.placeSound());
	}

	/** The sound of this block breaking. */
	public static SoundEvent breakOf(final LevelReader level, final BlockState state) {
		return of(level, state, BlockSoundSet::breakSound, SoundEvents.STONE.breakSound());
	}

	/** The sound of hitting this block. */
	public static SoundEvent hitOf(final LevelReader level, final BlockState state) {
		return of(level, state, BlockSoundSet::hitSound, SoundEvents.STONE.hitSound());
	}

	/** The sound of a step on this block. */
	public static SoundEvent stepOf(final LevelReader level, final BlockState state) {
		return of(level, state, BlockSoundSet::stepSound, SoundEvents.STONE.stepSound());
	}

	private static SoundEvent of(final LevelReader level, final BlockState state,
			final Function<BlockSoundSet, Optional<Holder<SoundEvent>>> which, final Optional<Holder<SoundEvent>> fallback) {
		return which.apply(state.getSounds(level)).or(() -> fallback).map(Holder::value).orElseThrow();
	}

	private static SoundEvent register(final String name) {
		final Identifier id = Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}
}
