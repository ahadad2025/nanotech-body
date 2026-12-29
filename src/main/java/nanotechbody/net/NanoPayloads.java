package nanotechbody.net;

import java.util.List;
import nanotechbody.NanotechBody;
import nanotechbody.form.Markers.Marker;
import nanotechbody.pickup.PickupFilter;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.phys.Vec3;

/**
 * Messages from a player's game to the world (client to server). The server always
 * double-checks them, so a modified client can't do anything a normal one couldn't.
 */
public final class NanoPayloads {
	private NanoPayloads() {
	}

	/** "Turn me into the block at this spot" (sent on a double-crouch). */
	public record Disguise(BlockPos pos) implements CustomPacketPayload {
		public static final Type<Disguise> TYPE = new Type<>(id("disguise"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Disguise> CODEC =
			StreamCodec.composite(BlockPos.STREAM_CODEC, Disguise::pos, Disguise::new);

		@Override
		public Type<Disguise> type() {
			return TYPE;
		}
	}

	/** A simple request with no extra data, like "snap to the grid" or "change back". */
	public record Action(int action) implements CustomPacketPayload {
		public static final int SNAP = 0;
		public static final int UNDISGUISE = 1;
		public static final int SQUEEZE = 2;
		public static final int EXPEL = 3;
		/** Roll up into a ball (sprinting, then crouch). */
		public static final int BALL = 4;
		/** Stand back up out of the ball (crouch again). */
		public static final int UNBALL = 5;
		/** Come apart into the scout swarm (crouch + jump). */
		public static final int SWARM = 6;
		/** Pull back together out of the swarm (crouch + jump again). */
		public static final int UNSWARM = 7;
		/** Spread out into the shield wall (the wall key went down). */
		public static final int WALL = 8;
		/** Pull the wall back in (the wall key came up). */
		public static final int UNWALL = 9;
		/** Suit up, or take the suit off (the suit key). */
		public static final int SUIT = 10;
		/** Light the thrusters (jump twice quickly in the air, or jump while gliding). */
		public static final int THRUST = 11;
		/** Cut the thrusters (jump twice quickly while flying on them). */
		public static final int UNTHRUST = 12;
		/** Go back to your own skin (double-tap crouch while copying someone's). */
		public static final int UNMIMIC = 13;
		/** Let go of the grapple arm's hold. */
		public static final int UNGRAPPLE = 14;
		/** The grapple arm has reeled you up to a wall: the wall climber takes over, if it's on. */
		public static final int GRAPPLE_ARRIVED = 15;
		/** Stop copying a mob: back to your own body. */
		public static final int UNMOB = 16;
		/** Crouch + punch with kinetic charge stored: let it all out as a blast. */
		public static final int KINETIC = 17;
		/** Send a decoy out, or (one already out) call it back. */
		public static final int DECOY = 18;
		/** The size key: giant (or, crouching, tiny), or back to your own size. */
		public static final int SIZE = 19;
		/** The ball key: roll up from where you stand (no sprint needed). */
		public static final int BALL_KEY = 20;
		/** The glider key: open the glider in mid-air (no fall needed first). */
		public static final int GLIDE = 21;
		/** The kinetic blast key: let the charge out (no crouch needed). */
		public static final int KINETIC_KEY = 22;
		/** The bridge key: stretch a bridge across the gap in front of you. */
		public static final int BRIDGE = 23;
		/** The wall climber key: grab the wall in front of you. */
		public static final int CLIMB = 24;
		/** The power wheel's giant: grow (whether or not crouch is held). */
		public static final int SIZE_GIANT = 25;
		/** The power wheel's tiny: shrink (whether or not crouch is held). */
		public static final int SIZE_TINY = 26;
		/** The power wheel's let go: off the wall. */
		public static final int UNCLIMB = 27;
		/** A charged ball rolled hard into something: let the charge out into it (the world checks). */
		public static final int BOWL = 28;
		/** A scan pulse went out (your game draws it): where powers cost energy, the world takes its cost. */
		public static final int SCAN = 29;
		/** The suit key with an enchanted book in hand: the suit soaks up its enchantments (see SuitEnchants). */
		public static final int SOAK = 30;
		/** Crouch key + suit key with something in hand: the nanites take it in (or swap it for the one of its kind inside). */
		public static final int TAKE_IN = 31;
		/** Take the nanites out; what's inside that doesn't fit in your inventory drops at your feet (you said so). */
		public static final int EXPEL_DROP = 32;
		/** Take the nanites out; what's inside that doesn't fit in your inventory stays with the nanites. */
		public static final int EXPEL_KEEP = 33;
		/** The empty hand's right-click while gliding with an elytra inside: a boost (see ElytraServer). */
		public static final int ELYTRA_BOOST = 34;
		/** Riding your bridge's wave: jump pops you out, standing on it (see BridgeRide). */
		public static final int BRIDGE_STAND = 35;
		/** Riptide: you leapt out of the water like a dolphin (the world poses you swimming through the leap, see RiptideRules). */
		public static final int RIPTIDE_LEAP = 36;
		/** Gathered water (see water.WaterServer): gather it (holding some: the next shape), set it, throw it, let it go... */
		public static final int WATER_GATHER = 37;
		public static final int WATER_SET = 38;
		public static final int WATER_THROW = 39;
		public static final int WATER_LET_GO = 40;
		public static final int WATER_NEARER = 41;
		public static final int WATER_FARTHER = 42;
		public static final int WATER_STRETCH = 43;
		public static final int WATER_SQUASH = 44;
		/** ...and its shape: WATER_SHAPE_FIRST plus the shape's number (see water.WaterShape). */
		public static final int WATER_SHAPE_FIRST = 45;
		public static final int WATER_SHAPE_LAST = 48;
		/** Cruise on thrusters (1.9.0): flying on by itself at most of the boosters' speed, for less; and off again. */
		public static final int CRUISE = 49;
		public static final int UNCRUISE = 50;
		/** The building platform (1.10.0): raise it under you (or take it in, on it). */
		public static final int PLATFORM = 51;
		/** Take the platform in (jump twice on it). */
		public static final int UNPLATFORM = 52;
		/** Slide the platform a block (a direction key tapped twice): PLATFORM_SLIDE + the way (south 0, west 1, north 2, east 3). */
		public static final int PLATFORM_SLIDE = 53;
		/** The first-steps checklist is done (1.11.0): "Up and away". (57: the slides take 53 to 56.) */
		public static final int FIRST_STEPS_DONE = 57;
		/** Listen for villages (1.12.0): stand still a moment (see server ListenServer). */
		public static final int LISTEN = 58;
		/** The power wheel is open (1.12.0): teammates' shared markers, please (see server MarkerServer). */
		public static final int TEAM_MARKERS = 59;
		/** Riptide (1.16.1): Control + Space in the rain, and the rain holds you up (see RiptideRules.hold). */
		public static final int RAIN_SWIM = 60;
		/** (1.27.0) As a swarm, jump while touching Lattice: ride it (the world checks); crouch, or the end of the line: off. */
		public static final int LATTICE_RIDE = 61;
		public static final int LATTICE_OFF = 62;
		/** (1.30.0) Crouch and the suit key, empty-handed, looking at a friend: share energy with them, or stop (see ShareServer). */
		public static final int SHARE = 63;
		/** (1.30.0) Jumped twice while the rain held you: it lets go (until you land), for the thrusters or the glider. */
		public static final int RAIN_LET_GO = 64;
		/** (1.32.0) The grapple arm has hold of a mob: a double-click (pull it to you), letting go of the button, one click held (it holds you). */
		public static final int YANK_PULL = 65;
		public static final int UNYANK = 66;
		public static final int YANK_HOLD = 67;
		public static final int GRAPPLE_PULLS = 68;
		public static final int WATER_MORE = 69;
		public static final int STEP_BACK = 70;

		public static final Type<Action> TYPE = new Type<>(id("action"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Action> CODEC =
			StreamCodec.composite(ByteBufCodecs.VAR_INT, Action::action, Action::new);

		@Override
		public Type<Action> type() {
			return TYPE;
		}
	}

	/** Player to world: which gestures this player has switched on (Gestures bits); sent on joining and on any change. */
	public record GestureBits(int bits) implements CustomPacketPayload {
		public static final Type<GestureBits> TYPE = new Type<>(id("gestures"));
		public static final StreamCodec<RegistryFriendlyByteBuf, GestureBits> CODEC =
			StreamCodec.composite(ByteBufCodecs.VAR_INT, GestureBits::bits, GestureBits::new);

		@Override
		public Type<GestureBits> type() {
			return TYPE;
		}
	}

	/** Flip one of the /nano switches (feature bit, on or off). */
	/** The suit's colors as the player picked them (see SuitColors: plates and lights, packed). */
	public record SuitColorPick(int packed) implements CustomPacketPayload {
		public static final Type<SuitColorPick> TYPE = new Type<>(id("suit_colors"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SuitColorPick> CODEC =
			StreamCodec.composite(ByteBufCodecs.VAR_INT, SuitColorPick::packed, SuitColorPick::new);

		@Override
		public Type<SuitColorPick> type() {
			return TYPE;
		}
	}

	public record Toggle(long feature, boolean on) implements CustomPacketPayload {
		public static final Type<Toggle> TYPE = new Type<>(id("toggle"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Toggle> CODEC =
			StreamCodec.composite(ByteBufCodecs.VAR_LONG, Toggle::feature, ByteBufCodecs.BOOL, Toggle::on, Toggle::new);

		@Override
		public Type<Toggle> type() {
			return TYPE;
		}
	}

	/**
	 * World to players: someone with a nanite body hit a wall while gliding (speed in blocks per
	 * second, and which way they were flying). Their cubes splat out farther the faster they hit.
	 */
	public record Splat(int entityId, float speed, float dirX, float dirZ) implements CustomPacketPayload {
		public static final Type<Splat> TYPE = new Type<>(id("splat"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Splat> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, Splat::entityId,
			ByteBufCodecs.FLOAT, Splat::speed,
			ByteBufCodecs.FLOAT, Splat::dirX,
			ByteBufCodecs.FLOAT, Splat::dirZ,
			Splat::new
		);

		@Override
		public Type<Splat> type() {
			return TYPE;
		}
	}

	/**
	 * World to players: someone with a nanite body just made a superhero landing ({@code power} 0 to 1, by how far they
	 * fell; {@code radius}: how far the shockwave reached, in blocks). They drop to one knee and their legs burst out.
	 */
	/** A soft landing (the cushion, instead of a hard fall): the body gives at the knees and a few cubes splash out (power 0 to 1). */
	public record SoftLanding(int entityId, float power) implements CustomPacketPayload {
		public static final Type<SoftLanding> TYPE = new Type<>(id("soft_landing"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SoftLanding> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, SoftLanding::entityId,
			ByteBufCodecs.FLOAT, SoftLanding::power,
			SoftLanding::new
		);

		@Override
		public Type<SoftLanding> type() {
			return TYPE;
		}
	}

	public record Slam(int entityId, float power, float radius) implements CustomPacketPayload {
		public static final Type<Slam> TYPE = new Type<>(id("slam"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Slam> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, Slam::entityId,
			ByteBufCodecs.FLOAT, Slam::power,
			ByteBufCodecs.FLOAT, Slam::radius,
			Slam::new
		);

		@Override
		public Type<Slam> type() {
			return TYPE;
		}
	}

	/**
	 * World to players: someone let their kinetic charge out as a blast ({@code power} 0 to 1, how full it was;
	 * {@code reach} how far it went, in blocks; {@code spread} how wide, in degrees either side of where they looked;
	 * {@code flame}: Flame set it alight). Their body flashes violet as the light rushes out.
	 */
	public record Blast(int entityId, float power, float reach, float spread, boolean flame) implements CustomPacketPayload {
		public static final Type<Blast> TYPE = new Type<>(id("blast"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Blast> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, Blast::entityId,
			ByteBufCodecs.FLOAT, Blast::power,
			ByteBufCodecs.FLOAT, Blast::reach,
			ByteBufCodecs.FLOAT, Blast::spread,
			ByteBufCodecs.BOOL, Blast::flame,
			Blast::new
		);

		@Override
		public Type<Blast> type() {
			return TYPE;
		}
	}

	/**
	 * World to players: a decoy has gone back to the player it's a copy of ({@code ownerId}): it fell to pieces at
	 * ({@code x}, {@code y}, {@code z}) and its cubes fly back from there. {@code torn}: it was torn apart (rather than
	 * called back or out of time).
	 */
	/** World to players: the powers switched off for everyone in this world (feature bits; see WorldPowers). */
	/** What this world's owner has set for everyone: the powers switched off, and the world's flags (see WorldPowers). */
	public record WorldOff(long off, int flags, int grapple) implements CustomPacketPayload {
		public static final Type<WorldOff> TYPE = new Type<>(id("world_off"));
		public static final StreamCodec<RegistryFriendlyByteBuf, WorldOff> CODEC =
			StreamCodec.composite(ByteBufCodecs.VAR_LONG, WorldOff::off, ByteBufCodecs.VAR_INT, WorldOff::flags, ByteBufCodecs.VAR_INT,
				WorldOff::grapple, WorldOff::new);

		@Override
		public Type<WorldOff> type() {
			return TYPE;
		}
	}

	public record DecoyBack(int ownerId, float x, float y, float z, boolean torn) implements CustomPacketPayload {
		public static final Type<DecoyBack> TYPE = new Type<>(id("decoy_back"));
		public static final StreamCodec<RegistryFriendlyByteBuf, DecoyBack> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, DecoyBack::ownerId,
			ByteBufCodecs.FLOAT, DecoyBack::x,
			ByteBufCodecs.FLOAT, DecoyBack::y,
			ByteBufCodecs.FLOAT, DecoyBack::z,
			ByteBufCodecs.BOOL, DecoyBack::torn,
			DecoyBack::new
		);

		@Override
		public Type<DecoyBack> type() {
			return TYPE;
		}
	}

	/** "Spell this out with my body" ({@code /nano say}, {@code /nano emote}, the emote key); the world cleans it again. */
	public record Say(String text) implements CustomPacketPayload {
		public static final Type<Say> TYPE = new Type<>(id("say"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Say> CODEC =
			StreamCodec.composite(ByteBufCodecs.stringUtf8(64), Say::text, Say::new);

		@Override
		public Type<Say> type() {
			return TYPE;
		}
	}

	/** "Copy this player's (or mannequin's) skin" (sent on a double-crouch while looking at them). */
	/** Copy the mob with this id (double-tap crouch while looking at it). */
	public record CopyMob(int entityId) implements CustomPacketPayload {
		public static final Type<CopyMob> TYPE = new Type<>(id("copy_mob"));
		public static final StreamCodec<RegistryFriendlyByteBuf, CopyMob> CODEC =
			StreamCodec.composite(ByteBufCodecs.VAR_INT, CopyMob::entityId, CopyMob::new);

		@Override
		public Type<CopyMob> type() {
			return TYPE;
		}
	}

	public record Mimic(int entityId) implements CustomPacketPayload {
		public static final Type<Mimic> TYPE = new Type<>(id("mimic"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Mimic> CODEC =
			StreamCodec.composite(ByteBufCodecs.VAR_INT, Mimic::entityId, Mimic::new);

		@Override
		public Type<Mimic> type() {
			return TYPE;
		}
	}

	/** Right-clicked a far block with an empty hand: the grapple arm grabs this spot (the world checks it can see it). */
	/** Player to world: the grapple arm at a far mob, to grab it (see YankRules). */
	public record Yank(int entityId) implements CustomPacketPayload {
		public static final Type<Yank> TYPE = new Type<>(id("yank"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Yank> CODEC =
			StreamCodec.composite(ByteBufCodecs.VAR_INT, Yank::entityId, Yank::new);

		@Override
		public Type<Yank> type() {
			return TYPE;
		}
	}

	/**
	 * World to players: this player's grapple arm has had hold of this mob since this tick (the world's clock) and is
	 * reeling it in; a mob of -1: it's let go. Everyone sees the arm reach out and pull at the same moment.
	 */
	public record YankArm(int playerId, int entityId, long start) implements CustomPacketPayload {
		public static final Type<YankArm> TYPE = new Type<>(id("yank_arm"));
		public static final StreamCodec<RegistryFriendlyByteBuf, YankArm> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, YankArm::playerId,
			ByteBufCodecs.VAR_INT, YankArm::entityId,
			ByteBufCodecs.VAR_LONG, YankArm::start,
			YankArm::new
		);

		@Override
		public Type<YankArm> type() {
			return TYPE;
		}
	}

	/**
	 * A nanite spider's strand (see mob.NaniteMobTricks): from the spider ({@code from}) to whoever it shot it at
	 * ({@code to}), reaching them in {@code shoot} ticks and pulling them in until {@code total} ticks (0: it's let go).
	 */
	/** An arrow slipped through a nanite body: which arrow, where it went in (the world) and which way it was going. */
	public record ArrowThrough(int entityId, int arrowId, float x, float y, float z, float dirX, float dirY, float dirZ) implements CustomPacketPayload {
		public static final Type<ArrowThrough> TYPE = new Type<>(id("arrow_through"));
		public static final StreamCodec<RegistryFriendlyByteBuf, ArrowThrough> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, ArrowThrough::entityId,
			ByteBufCodecs.VAR_INT, ArrowThrough::arrowId,
			ByteBufCodecs.FLOAT, ArrowThrough::x,
			ByteBufCodecs.FLOAT, ArrowThrough::y,
			ByteBufCodecs.FLOAT, ArrowThrough::z,
			ByteBufCodecs.FLOAT, ArrowThrough::dirX,
			ByteBufCodecs.FLOAT, ArrowThrough::dirY,
			ByteBufCodecs.FLOAT, ArrowThrough::dirZ,
			ArrowThrough::new
		);

		@Override
		public Type<ArrowThrough> type() {
			return TYPE;
		}
	}

	public record Strand(int from, int to, int shoot, int total) implements CustomPacketPayload {
		public static final Type<Strand> TYPE = new Type<>(id("strand"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Strand> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, Strand::from,
			ByteBufCodecs.VAR_INT, Strand::to,
			ByteBufCodecs.VAR_INT, Strand::shoot,
			ByteBufCodecs.VAR_INT, Strand::total,
			Strand::new
		);

		@Override
		public Type<Strand> type() {
			return TYPE;
		}
	}

	public record Grapple(Vec3 point) implements CustomPacketPayload {
		public static final Type<Grapple> TYPE = new Type<>(id("grapple"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Grapple> CODEC =
			StreamCodec.composite(Vec3.STREAM_CODEC, Grapple::point, Grapple::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/**
	 * World to players: a block dug with a nano tool broke and what it dropped went straight into the digger's inventory;
	 * their other arm grabs it from where it popped out ({@code x}, {@code y}, {@code z}), see DropGrab and GrabLook.
	 */
	public record Grab(int playerId, float x, float y, float z, java.util.List<ItemStack> items) implements CustomPacketPayload {
		public static final Type<Grab> TYPE = new Type<>(id("grab"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Grab> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, Grab::playerId,
			ByteBufCodecs.FLOAT, Grab::x,
			ByteBufCodecs.FLOAT, Grab::y,
			ByteBufCodecs.FLOAT, Grab::z,
			ItemStack.STREAM_CODEC.apply(ByteBufCodecs.list(3)), Grab::items,
			Grab::new
		);

		@Override
		public Type<Grab> type() {
			return TYPE;
		}
	}

	/** Player to world: throw a swarm shot at this (an entity's id, or -1: at the spot you're looking at). See SwarmShotRules. */
	public record SwarmShot(int entityId) implements CustomPacketPayload {
		public static final Type<SwarmShot> TYPE = new Type<>(id("swarm_shot"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SwarmShot> CODEC =
			StreamCodec.composite(ByteBufCodecs.VAR_INT, SwarmShot::entityId, SwarmShot::new);

		@Override
		public Type<SwarmShot> type() {
			return TYPE;
		}
	}

	/**
	 * World to players: a swarm shot started doing something new (flying out, stinging, flying back, gone: see
	 * SwarmShotRules), from where it is now; what it's after (an entity's id, or -1), where it's headed when there's no
	 * entity to follow, and on the way back what it's bringing (up to 3 things, to draw in it).
	 */
	/** (1.31.0: flags, see SwarmShotRules.flags: Flame, and the Quick Charge and Loyalty it flies with.) */
	public record SwarmFx(int swarm, int ownerId, int targetId, byte phase, Vec3 at, Vec3 point, java.util.List<ItemStack> carried, int flags)
		implements CustomPacketPayload {
		public static final Type<SwarmFx> TYPE = new Type<>(id("swarm_fx"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SwarmFx> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, SwarmFx::swarm,
			ByteBufCodecs.VAR_INT, SwarmFx::ownerId,
			ByteBufCodecs.VAR_INT, SwarmFx::targetId,
			ByteBufCodecs.BYTE, SwarmFx::phase,
			Vec3.STREAM_CODEC, SwarmFx::at,
			Vec3.STREAM_CODEC, SwarmFx::point,
			ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list(3)), SwarmFx::carried,
			ByteBufCodecs.VAR_INT, SwarmFx::flags,
			SwarmFx::new
		);

		@Override
		public Type<SwarmFx> type() {
			return TYPE;
		}
	}

	/** "Switch this suit enchantment on (or off)" (from the power wheel; see SuitEnchanting.toggle). */
	public record SuitEnchant(net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment> enchantment, boolean on)
		implements CustomPacketPayload {
		public static final Type<SuitEnchant> TYPE = new Type<>(id("suit_enchant"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SuitEnchant> CODEC = StreamCodec.composite(
			net.minecraft.world.item.enchantment.Enchantment.STREAM_CODEC, SuitEnchant::enchantment, ByteBufCodecs.BOOL, SuitEnchant::on, SuitEnchant::new);

		@Override
		public Type<SuitEnchant> type() {
			return TYPE;
		}
	}

	/**
	 * Player to world, from the Inside you page (see Inside): take one thing out (value: its kind), the "Keep items with
	 * nanites" switch (value: 1 on, 0 off), or what an empty hand's right-click does (value: the choice); or an empty
	 * hand's right-click using what's inside (value: the choice, plus 16 times the use's number, see NanoUse).
	 */
	public record InsideAct(int act, int value) implements CustomPacketPayload {
		public static final int TAKE_OUT = 0;
		public static final int KEEP = 1;
		public static final int RIGHT_CLICK = 2;
		public static final int USE = 3;
		/** What an empty hand's left-click does with a spear inside (value: NanoUse.LEFT_SPEAR or LEFT_BLADE). */
		public static final int LEFT_CLICK = 4;
		/** Open the pocket (the shulker box inside, see PocketServer). */
		public static final int POCKET = 5;
		/** Feed an upgrade track from the inventory (1.14.0; value: Upgrades.Track's ordinal, see UpgradeServer). */
		public static final int FEED = 6;

		public static final Type<InsideAct> TYPE = new Type<>(id("inside"));
		public static final StreamCodec<RegistryFriendlyByteBuf, InsideAct> CODEC =
			StreamCodec.composite(ByteBufCodecs.VAR_INT, InsideAct::act, ByteBufCodecs.VAR_INT, InsideAct::value, InsideAct::new);

		@Override
		public Type<InsideAct> type() {
			return TYPE;
		}
	}

	/** World to a player: the empty hand's use of something inside, with this number, has ended (or never started). */
	public record HandUseStop(int seq) implements CustomPacketPayload {
		public static final Type<HandUseStop> TYPE = new Type<>(id("hand_use_stop"));
		public static final StreamCodec<RegistryFriendlyByteBuf, HandUseStop> CODEC =
			StreamCodec.composite(ByteBufCodecs.VAR_INT, HandUseStop::seq, HandUseStop::new);

		@Override
		public Type<HandUseStop> type() {
			return TYPE;
		}
	}

	/**
	 * World to player: your bridge is up and you ride its wave (see BridgeRide on your side): where it starts (where you
	 * stood), the way it runs (flat), how far, and its blocks from your end to the far one.
	 */
	public record BridgeRide(net.minecraft.world.phys.Vec3 start, float dirX, float dirZ, float length,
		java.util.List<net.minecraft.core.BlockPos> blocks) implements CustomPacketPayload {
		public static final Type<BridgeRide> TYPE = new Type<>(id("bridge_ride"));
		public static final StreamCodec<RegistryFriendlyByteBuf, BridgeRide> CODEC = StreamCodec.composite(
			net.minecraft.world.phys.Vec3.STREAM_CODEC, BridgeRide::start, ByteBufCodecs.FLOAT, BridgeRide::dirX, ByteBufCodecs.FLOAT, BridgeRide::dirZ,
			ByteBufCodecs.FLOAT, BridgeRide::length, net.minecraft.core.BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(256)), BridgeRide::blocks, BridgeRide::new);

		@Override
		public Type<BridgeRide> type() {
			return TYPE;
		}
	}

	/** World to players: this player just soaked an enchanted book into their suit (its light pours into them, see SoakLook). */
	public record Soak(int playerId, boolean mainHand) implements CustomPacketPayload {
		public static final Type<Soak> TYPE = new Type<>(id("soak"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Soak> CODEC =
			StreamCodec.composite(ByteBufCodecs.VAR_INT, Soak::playerId, ByteBufCodecs.BOOL, Soak::mainHand, Soak::new);

		@Override
		public Type<Soak> type() {
			return TYPE;
		}
	}

	/** Your nanites just went in (1.11.0): the first time in this world it's the big moment (see client BigMoment). */
	public record TakeIn(boolean first) implements CustomPacketPayload {
		public static final Type<TakeIn> TYPE = new Type<>(id("take_in"));
		public static final StreamCodec<RegistryFriendlyByteBuf, TakeIn> CODEC =
			StreamCodec.composite(ByteBufCodecs.BOOL, TakeIn::first, TakeIn::new);

		@Override
		public Type<TakeIn> type() {
			return TYPE;
		}
	}

	/** A player started drawing in a drop (1.12.0): the thread of cubes between them (see server PullServer, client PullLook). */
	public record Pull(int player, int item) implements CustomPacketPayload {
		public static final Type<Pull> TYPE = new Type<>(id("pull"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Pull> CODEC =
			StreamCodec.composite(ByteBufCodecs.VAR_INT, Pull::player, ByteBufCodecs.VAR_INT, Pull::item, Pull::new);

		@Override
		public Type<Pull> type() {
			return TYPE;
		}
	}

	/** The blocks of a vein (or a tree) about to come out one after another (1.12.0): lit for a moment (see server VeinServer). */
	public record Vein(java.util.List<net.minecraft.core.BlockPos> blocks) implements CustomPacketPayload {
		public static final Type<Vein> TYPE = new Type<>(id("vein"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Vein> CODEC =
			StreamCodec.composite(net.minecraft.core.BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(64)), Vein::blocks, Vein::new);

		@Override
		public Type<Vein> type() {
			return TYPE;
		}
	}

	/** Where home is from here (1.12.0), sent with each scan: what kind of place (see server HomeServer) and where. */
	public record Home(int kind, net.minecraft.core.BlockPos pos) implements CustomPacketPayload {
		public static final Type<Home> TYPE = new Type<>(id("home"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Home> CODEC =
			StreamCodec.composite(ByteBufCodecs.VAR_INT, Home::kind, net.minecraft.core.BlockPos.STREAM_CODEC, Home::pos, Home::new);

		@Override
		public Type<Home> type() {
			return TYPE;
		}
	}

	/**
	 * What listening for villages came to (1.12.0, see server ListenServer): heard (with where they are: none means nothing
	 * out there), spoiled by moving, still the wait (seconds left), or not enough energy.
	 */
	public record Listened(int how, int value, java.util.List<net.minecraft.core.BlockPos> villages) implements CustomPacketPayload {
		public static final Type<Listened> TYPE = new Type<>(id("listened"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Listened> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Listened::how,
			ByteBufCodecs.VAR_INT, Listened::value, net.minecraft.core.BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(8)), Listened::villages, Listened::new);

		@Override
		public Type<Listened> type() {
			return TYPE;
		}
	}

	/** (1.22.0) The creatures near you that are after you right now, nearest first (see server ThreatServer): for the visor's threat arrows. */
	public record Threats(java.util.List<Integer> ids) implements CustomPacketPayload {
		public static final Type<Threats> TYPE = new Type<>(id("threats"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Threats> CODEC =
			StreamCodec.composite(ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(16)), Threats::ids, Threats::new);

		@Override
		public Type<Threats> type() {
			return TYPE;
		}
	}

	/** Put a marker in a block, take one back, or rename one (1.12.0, see server MarkerServer: ADD, REMOVE, RENAME). */
	public record MarkerEdit(int act, net.minecraft.core.BlockPos pos, String name) implements CustomPacketPayload {
		public static final Type<MarkerEdit> TYPE = new Type<>(id("marker_edit"));
		public static final StreamCodec<RegistryFriendlyByteBuf, MarkerEdit> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, MarkerEdit::act,
			net.minecraft.core.BlockPos.STREAM_CODEC, MarkerEdit::pos, ByteBufCodecs.stringUtf8(64), MarkerEdit::name, MarkerEdit::new);

		@Override
		public Type<MarkerEdit> type() {
			return TYPE;
		}
	}

	/** Your junk kinds, as set on the powers screen (1.12.0, see server JunkServer). */
	public record JunkSet(java.util.List<net.minecraft.world.item.Item> kinds) implements CustomPacketPayload {
		public static final Type<JunkSet> TYPE = new Type<>(id("junk_set"));
		public static final StreamCodec<RegistryFriendlyByteBuf, JunkSet> CODEC = StreamCodec.composite(
			ByteBufCodecs.registry(net.minecraft.core.registries.Registries.ITEM).apply(ByteBufCodecs.list(9)), JunkSet::kinds, JunkSet::new);

		@Override
		public Type<JunkSet> type() {
			return TYPE;
		}
	}

	/** What your nanites pick up, leave and eat, as set in the pickup screen (1.19.5, see pickup PickupFilter). */
	public record PickupSet(nanotechbody.pickup.PickupFilter filter) implements CustomPacketPayload {
		public static final Type<PickupSet> TYPE = new Type<>(id("pickup_set"));
		public static final StreamCodec<RegistryFriendlyByteBuf, PickupSet> CODEC = nanotechbody.pickup.PickupFilter.STREAM_CODEC
			.map(PickupSet::new, PickupSet::filter);

		@Override
		public Type<PickupSet> type() {
			return TYPE;
		}
	}

	/** Teammates' shared markers (1.12.0, see server MarkerServer): whose each is, and for how long to show them (seconds). */
	public record TeamMarkers(java.util.List<String> owners, java.util.List<nanotechbody.form.Markers.Marker> markers, int seconds,
		java.util.List<Integer> colors) implements CustomPacketPayload {
		public static final Type<TeamMarkers> TYPE = new Type<>(id("team_markers"));
		public static final StreamCodec<RegistryFriendlyByteBuf, TeamMarkers> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(64)), TeamMarkers::owners,
			nanotechbody.form.Markers.Marker.STREAM_CODEC.apply(ByteBufCodecs.list(64)), TeamMarkers::markers,
			ByteBufCodecs.VAR_INT, TeamMarkers::seconds,
			// (1.30.0: each marker in its owner's light color)
			ByteBufCodecs.INT.apply(ByteBufCodecs.list(64)), TeamMarkers::colors, TeamMarkers::new);

		@Override
		public Type<TeamMarkers> type() {
			return TYPE;
		}
	}

	/** Your nanites ate some junk (1.12.0): how much of that kind today (the junk screen shows it). */
	public record JunkAte(net.minecraft.world.item.Item item, int today) implements CustomPacketPayload {
		public static final Type<JunkAte> TYPE = new Type<>(id("junk_ate"));
		public static final StreamCodec<RegistryFriendlyByteBuf, JunkAte> CODEC = StreamCodec.composite(
			ByteBufCodecs.registry(net.minecraft.core.registries.Registries.ITEM), JunkAte::item, ByteBufCodecs.VAR_INT, JunkAte::today, JunkAte::new);

		@Override
		public Type<JunkAte> type() {
			return TYPE;
		}
	}

	/**
	 * A player's lava shell came up, came down, or cracked (out of energy) (1.13.0, see server LavaShellServer): the glowing
	 * shell around them, and for them the note in the corner.
	 */
	public record LavaShell(int entity, int state) implements CustomPacketPayload {
		public static final int DOWN = 0;
		public static final int UP = 1;
		public static final int CRACKED = 2;
		public static final Type<LavaShell> TYPE = new Type<>(id("lava_shell"));
		public static final StreamCodec<RegistryFriendlyByteBuf, LavaShell> CODEC =
			StreamCodec.composite(ByteBufCodecs.VAR_INT, LavaShell::entity, ByteBufCodecs.VAR_INT, LavaShell::state, LavaShell::new);

		@Override
		public Type<LavaShell> type() {
			return TYPE;
		}
	}

	/** How the player looks to everyone, as they picked it on the Look page (see Looks: packed). */
	/** (1.23.0) Your game to the world: more of your look (see LooksMore), sent with LookPick. */
	public record LookMorePick(int packed) implements CustomPacketPayload {
		public static final Type<LookMorePick> TYPE = new Type<>(id("looks_more"));
		public static final StreamCodec<RegistryFriendlyByteBuf, LookMorePick> CODEC =
			StreamCodec.composite(ByteBufCodecs.VAR_INT, LookMorePick::packed, LookMorePick::new);

		@Override
		public Type<LookMorePick> type() {
			return TYPE;
		}
	}

	public record LookPick(int packed) implements CustomPacketPayload {
		public static final Type<LookPick> TYPE = new Type<>(id("looks"));
		public static final StreamCodec<RegistryFriendlyByteBuf, LookPick> CODEC =
			StreamCodec.composite(ByteBufCodecs.VAR_INT, LookPick::packed, LookPick::new);

		@Override
		public Type<LookPick> type() {
			return TYPE;
		}
	}

	/**
	 * World to players: a digital firework (an elytra's boost, see FireworkLook): a stream of the player's cubes shoots
	 * from where they boosted to where it bursts ({@code ticks} from now) into the picture they picked (see Looks), and
	 * streams back to them.
	 */
	public record Firework(int playerId, net.minecraft.world.phys.Vec3 from, net.minecraft.world.phys.Vec3 at, int ticks, int picture)
		implements CustomPacketPayload {
		public static final Type<Firework> TYPE = new Type<>(id("firework"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Firework> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, Firework::playerId, net.minecraft.world.phys.Vec3.STREAM_CODEC, Firework::from,
			net.minecraft.world.phys.Vec3.STREAM_CODEC, Firework::at, ByteBufCodecs.VAR_INT, Firework::ticks, ByteBufCodecs.VAR_INT, Firework::picture,
			Firework::new);

		@Override
		public Type<Firework> type() {
			return TYPE;
		}
	}

	/**
	 * A thing going into a player's nanites ({@code in}), coming out ({@code out}, into their hand when {@code toHand}), or
	 * both at once (a swap), for everyone's game to show (TakeLook, 1.8.0): lifting off the palm and spiralling up the
	 * arm into them, or pouring down the arm and printing in the hand.
	 */
	public record InsideFx(int playerId, ItemStack in, ItemStack out, boolean offHand, boolean toHand) implements CustomPacketPayload {
		public static final Type<InsideFx> TYPE = new Type<>(id("inside_fx"));
		public static final StreamCodec<RegistryFriendlyByteBuf, InsideFx> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, InsideFx::playerId, ItemStack.OPTIONAL_STREAM_CODEC, InsideFx::in, ItemStack.OPTIONAL_STREAM_CODEC, InsideFx::out,
			ByteBufCodecs.BOOL, InsideFx::offHand, ByteBufCodecs.BOOL, InsideFx::toHand, InsideFx::new);

		@Override
		public Type<InsideFx> type() {
			return TYPE;
		}
	}

	/**
	 * Something of a player's grew an enchantment level (1.8.0): a thing inside them or worn, or the nanites themselves
	 * ({@code item} is then the Nanites item). Everyone's game shows the moment (UpgradeLook): the thing lifts out above
	 * them, a ring of light, its cubes reshuffle, a chime, and the new level floats up.
	 */
	public record UpgradeFx(int playerId, ItemStack item, int level) implements CustomPacketPayload {
		public static final Type<UpgradeFx> TYPE = new Type<>(id("upgrade_fx"));
		public static final StreamCodec<RegistryFriendlyByteBuf, UpgradeFx> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, UpgradeFx::playerId, ItemStack.OPTIONAL_STREAM_CODEC, UpgradeFx::item, ByteBufCodecs.VAR_INT, UpgradeFx::level,
			UpgradeFx::new);

		@Override
		public Type<UpgradeFx> type() {
			return TYPE;
		}
	}

	/**
	 * (1.33.1) A player asked their Swarm Compass the way: a pinch of nanites lifts out of it and flies off in that direction
	 * (one block long), as everyone near sees (CompassLook).
	 */
	public record CompassFx(int playerId, float x, float y, float z) implements CustomPacketPayload {
		public static final Type<CompassFx> TYPE = new Type<>(id("compass_fx"));
		public static final StreamCodec<RegistryFriendlyByteBuf, CompassFx> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, CompassFx::playerId, ByteBufCodecs.FLOAT, CompassFx::x, ByteBufCodecs.FLOAT, CompassFx::y, ByteBufCodecs.FLOAT,
			CompassFx::z, CompassFx::new);

		@Override
		public Type<CompassFx> type() {
			return TYPE;
		}
	}

	public static void register() {
		PayloadTypeRegistry.clientboundPlay().register(Splat.TYPE, Splat.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Grab.TYPE, Grab.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Soak.TYPE, Soak.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(HandUseStop.TYPE, HandUseStop.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(BridgeRide.TYPE, BridgeRide.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Slam.TYPE, Slam.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(SoftLanding.TYPE, SoftLanding.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Blast.TYPE, Blast.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(DecoyBack.TYPE, DecoyBack.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(WorldOff.TYPE, WorldOff.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(YankArm.TYPE, YankArm.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Strand.TYPE, Strand.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ArrowThrough.TYPE, ArrowThrough.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(SwarmFx.TYPE, SwarmFx.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Disguise.TYPE, Disguise.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Action.TYPE, Action.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Toggle.TYPE, Toggle.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(SuitEnchant.TYPE, SuitEnchant.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(GestureBits.TYPE, GestureBits.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(SuitColorPick.TYPE, SuitColorPick.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(LookPick.TYPE, LookPick.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(LookMorePick.TYPE, LookMorePick.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(TakeIn.TYPE, TakeIn.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Pull.TYPE, Pull.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Vein.TYPE, Vein.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Home.TYPE, Home.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Listened.TYPE, Listened.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Threats.TYPE, Threats.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(MarkerEdit.TYPE, MarkerEdit.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(JunkSet.TYPE, JunkSet.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(PickupSet.TYPE, PickupSet.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(JunkAte.TYPE, JunkAte.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(TeamMarkers.TYPE, TeamMarkers.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(LavaShell.TYPE, LavaShell.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Firework.TYPE, Firework.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(InsideFx.TYPE, InsideFx.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(UpgradeFx.TYPE, UpgradeFx.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(CompassFx.TYPE, CompassFx.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Say.TYPE, Say.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Mimic.TYPE, Mimic.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(CopyMob.TYPE, CopyMob.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Grapple.TYPE, Grapple.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Yank.TYPE, Yank.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(SwarmShot.TYPE, SwarmShot.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(InsideAct.TYPE, InsideAct.CODEC);
	}

	private static Identifier id(final String path) {
		return Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, path);
	}
}
