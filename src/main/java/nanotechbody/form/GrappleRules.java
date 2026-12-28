package nanotechbody.form;

import it.unimi.dsi.fastutil.longs.Long2DoubleMap;
import nanotechbody.form.SuitEnchants.Part;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The grapple arm: right-click a far block with an empty hand and your arm shoots out as a strand of
 * cubes and grabs the spot. These rules run wherever the player's movement is worked out (your own game,
 * for your own player), through {@code PlayerMixin}.
 *
 * (1.32.0) Hold the button down and it holds on until you let go of it. What it grabbed is up above you: it gets you off
 * your feet and you swing from it. Gravity swings you, the strand doesn't stretch, you swing the way you look (the movement
 * keys turn you and push you on), and the strand takes itself in to keep your feet off the ground. It's too level with you to
 * swing from: it hauls you along to it, until it isn't. Jump reels you all the way in and crouch lets out more strand (or
 * keeps you on your feet). Let go, and you fly on with the speed you have. Nothing makes it let go by itself. (From the power
 * wheel, with no button to hold, it holds on until you right-click.) A mob holds you just as well as a block does: you're
 * hauled to it or swing from it, and go where it goes. (A double-click is the other way round, the mob pulled to you: see
 * YankRules.)
 *
 * Where reeling in takes you depends on what it grabbed:
 *  - the top of a block: onto that spot
 *  - the side of a block with open space above it (a ledge, the top of a cliff): up and over the edge, onto the top
 *  - the side of a block in the middle of a wall: up against the wall, hands at the spot (and the wall
 *    climber takes over, if it's on)
 *  - the underside of a block: up under it, and you hang there
 *  - a mob: up to it
 *
 * The pull is quick (20 blocks a second at most) and slows down for the last couple of blocks, so you
 * arrive instead of slamming in. The strand catches you while it holds, so there's no fall damage from it.
 */
public final class GrappleRules {
	private GrappleRules() {
	}

	/**
	 * How far the arm reaches (blocks): 160 (1.32.0; 64 from 1.16.1, 32 before), or whatever the world's op set with
	 * /nanoworld grapple (see WorldPowers.grappleRange; each player's game is told it).
	 */
	public static double range() {
		return WorldPowers.grappleRange;
	}
	/** How long the arm takes to reach out and grab (ticks) before it starts to pull. */
	public static final int SHOOT = 3;
	/** Top pulling speed (blocks per tick): 20 blocks a second. */
	public static final double REEL = 1.0;
	/** How quickly the speed follows the pull: the share of the difference made up each tick. */
	private static final double FOLLOW = 0.3;
	/** Close enough to where it was pulling you (blocks): you've arrived. */
	public static final double ARRIVE = 0.7;

	/** Where the strand pulls on you: your hands, this far up from your feet (blocks). */
	public static final double HANDS = 1.6;
	/** The strand at its shortest (blocks from your hands to the spot). */
	public static final double SHORTEST = 0.4;
	/** Crouch held lets out this much more strand a tick (blocks): 6 a second. */
	public static final double LET_OUT = 0.3;
	/** On the strand in the air: gravity (blocks a tick, each tick), the share of your speed the air leaves you each tick, your push. */
	public static final double GRAVITY = 0.08;
	public static final double AIR_KEEP = 0.99;
	/** Nothing pressed for this long (ticks), and the air leaves you less than that: you settle down and hang there. */
	private static final int IDLE = 30;
	private static final double IDLE_KEEP = 0.965;
	private static final double RISES_TO = 0.8;
	private static final double SLOWEST_THROUGH = 0.95;
	private static final double FASTEST_THROUGH = 1.55;
	private static final double MORE_EACH = 0.06;
	private static final double MOST_EVER = 2.1;
	private static final double POWER = 0.085;
	private static final double HOP_SHARE = 0.26;
	private static final double HOP_LEAST = 1.1;
	public static final double HOP_MOST = 6.0;
	private static final double HOP_ON = 0.62;
	private static final double BRAKES = 0.94;
	private static final double HIGHER = 0.12;
	private static final double HIGHER_FROM = 8.0;
	private static final double HIGHER_MOST = 3.0;
	/**
	 * The movement keys push you on this much a tick (blocks a tick), once you're well under the spot: not at all where the strand's
	 * too flat to swing on (see SLANT_NONE), all of it from this steep; and only up to this fast (what's more, falling gives you).
	 */
	public static final double PUMP = 0.015;
	/** In water: gravity, the speed kept each tick, and the most speed (blocks a tick). */
	public static final double WATER_GRAVITY = 0.02;
	public static final double WATER_KEEP = 0.85;
	public static final double WATER_FASTEST = 0.8;
	/** The fastest you go on the strand (blocks a tick): 60 blocks a second. */
	public static final double FASTEST = 3.0;
	/**
	 * (1.32.0) The suit's Quick Charge makes the arm shoot out sooner (a tick a level) and reel a quarter faster a level;
	 * Riptide makes it reel a quarter faster a level in water and in the rain.
	 */
	public static final double FASTER = 0.25;

	/** How long this player's arm takes to reach out and grab (ticks): SHOOT, or sooner with Quick Charge. */
	public static int shoot(final Player player) {
		return Math.max(1, SHOOT - SuitEnchants.level(player, SuitEnchants.Part.BLAST, net.minecraft.world.item.enchantment.Enchantments.QUICK_CHARGE));
	}

	/** How many times as fast as usual this player's arm reels (1, or more with Quick Charge, and Riptide where it's wet). */
	public static double faster(final Player player) {
		double levels = SuitEnchants.level(player, SuitEnchants.Part.BLAST, net.minecraft.world.item.enchantment.Enchantments.QUICK_CHARGE);
		if (player.isInWater() || RiptideRules.inRain(player)) {
			levels += SuitEnchants.level(player, SuitEnchants.Part.BLAST, net.minecraft.world.item.enchantment.Enchantments.RIPTIDE);
		}
		return 1.0 + FASTER * levels;
	}

	/** Two clicks this close together (ticks, 0.4 seconds) are a double-click: it pulls a mob to you. */
	public static final int DOUBLE = 8;
	/** A click at a mob, the button still down this long after it (ticks): not the first of two, but one click, held: you're on its strand. */
	public static final int HELD = 4;
	/**
	 * A swing keeps off the ground: the arm takes the strand in and pays it out so that the arc you swing on dips to where your
	 * feet clear what's under you (and what's coming, this many ticks ahead, less this much for each of them) by this much, right under the spot, and no further below
	 * where you grabbed on than this. So the arc's stretched, wider than it's deep: as wide coming in as takes it through where
	 * you grabbed on, and going out by this much at most (or this wide, blocks). And it never turns you up steeper than this
	 * (degrees): from there on the strand pays out, and you go straight on. See swung.
	 */
	private static final double CLEAR = 1.0;
	private static final double[] AHEAD = {3.0, 6.0, 10.0};
	private static final double RISES = 0.3;
	/** Something wide in the way this many ticks ahead (a house, a hillside) counts as ground too, up to this much higher than you. */
	private static final double LOOKS = 11.0;
	private static final double OVER = 12.0;
	/** How far down it looks for the ground (blocks from your hands). */
	private static final double DEEP = 12.0;
	private static final double DIVE = 7.0;
	private static final double SHALLOWEST = 3.0;
	private static final double WIDEST_IN = 30.0;
	private static final double WIDER_OUT = 1.8;
	private static final double WIDE_OUT = 6.0;
	private static final double STEEPEST = 45.0;
	/**
	 * The arc turns you without slowing you down, up to this sharp a turn (degrees); a right-angled one stops you. Off it (the
	 * ground's come up), you're put back this share of the way a tick, no faster than this and that much of your own speed.
	 */
	private static final double KEEPS = 45.0;
	private static final double PUT_SHARE = 0.6;
	private static final double PUT = 0.25;
	private static final double PUT_FAST = 0.35;
	/**
	 * How steeply a strand has to slant up (its rise a block of its length) to swing from it. Any flatter, and it hauls you in, up
	 * to this fast (blocks a tick: 14 blocks a second; jump, reeling, is quicker), a little more each tick: at its full speed
	 * under the first of these, not at all from the second.
	 */
	private static final double SLANT_NONE = 0.18;
	private static final double SLANT_FULL = 0.36;
	public static final double SWING_SLANT = 0.34;
	public static final double HAUL = 0.85;
	private static final double HAUL_UP = 0.08;
	public static final double STRAIGHT_UP = 50.0;
	/** The movement keys turn you, swinging and flying on, by this much a tick at most (degrees): you go where you look. */
	private static final double TURN = 4.0;
	private static final double TURN_FLYING = 3.0;
	/** Let go of in the air, you fly on with your speed: the share of it the air leaves you each tick, and how hard you brake. */
	private static final double FLY_KEEP = 0.99;
	private static final double STEER = 0.03;
	/**
	 * Letting go on the way up with the forward key held, the arm throws you on, not up: a climb steeper than this is turned down
	 * by this much at most (degrees; you're just as fast). So letting go a bit late still gets you along.
	 */
	private static final double THROW_CLIMB = 35.0;
	private static final double THROW_TURN = 25.0;
	/** Slower than this along the ground (blocks a tick), and it's an ordinary fall again. */
	private static final double FLY_SLOWEST = 0.22;
	/** On your feet, a mob going off with the strand tugs you along this hard at most (blocks a tick, each tick). */
	private static final double TUG = 0.5;
	/** Reeled in against something low in the way: you're lifted over it, this fast at least (blocks a tick). */
	private static final double HOP = 0.3;

	/** Reeling in costs this much energy a tick (fair play): a twentieth of one a block at full speed. */
	public static final float REEL_COST = 0.05F;
	/** It lets go if you're somehow this much further than its reach from the spot (teleported, say). */
	public static final double LOST = 24.0;

	/** (1.32.0) A strand you're on: how long it is (blocks from your hands to the spot), and what it does for you by itself. */
	private static final class Strand {
		double length;
		/** The arc it swings you on (see swung): still to be worked out, from where you are; is there room for one; how deep below the spot at most, how stretched. */
		boolean fresh = true;
		boolean swings;
		double deepest;
		double stretch = 1.0;
		/** How it moved you last tick, and how much of that was only to keep you on the arc, not speed. */
		Vec3 moved = Vec3.ZERO;
		Vec3 put = Vec3.ZERO;
		/** How long you've been on it, and how long with no movement key pressed (ticks). */
		int age;
		int idle;
		/** Too flat to swing from so far: it hauls you in (see HAUL). */
		boolean hauls = true;
		double goal = Double.NaN;
		@Nullable Vec3 way;
		boolean back;
		boolean hops;
		double roof = 6.0;
		boolean pulls;
		/** Minds the ground (see CLEAR), till you let out more yourself. */
		boolean clears = true;
		/** How far you swing straight on, the way you're going (1), instead of round the spot (0): it takes the keys to steer. */
		double straight;

		Strand(final double length) {
			this.length = length;
		}

		/** Your speed, out of how you moved last tick (which something in the way may have stopped, one way or another). */
		Vec3 speed(final Vec3 now) {
			return new Vec3(now.x == 0.0 && this.moved.x != 0.0 ? 0.0 : now.x - this.put.x, now.y == 0.0 && this.moved.y != 0.0 ? 0.0 : now.y - this.put.y,
				now.z == 0.0 && this.moved.z != 0.0 ? 0.0 : now.z - this.put.z);
		}

		/** Nothing put right (it isn't swinging you this tick). */
		void still() {
			this.moved = Vec3.ZERO;
			this.put = Vec3.ZERO;
		}
	}

	/** (1.32.0, your own game) The strand you're on, how long it is, and the hold it's for. */
	private static Strand on = new Strand(0.0);
	public static double strand;
	public static long strandStart = Long.MIN_VALUE;
	public static boolean pullsNext;
	/** Where the strand hung from a tick ago (a mob moves about). */
	private static Vec3 anchorWas = Vec3.ZERO;
	/** (1.32.0, your own game) You've let go in the air, and you're flying on with the speed the swing gave you. */
	public static boolean flying;
	/** The strand moved you last tick: when it doesn't any more, you've only just let go. */
	private static boolean swinging;
	/** Reeling in (jump held) or letting out (crouch held) this tick, and whether there's the energy for the arm to haul you by itself. */
	public static boolean reelIn;
	public static boolean letOut;
	public static boolean strong = true;
	/** The arm hauled you along this tick (see HAUL). */
	public static boolean hauled;

	/**
	 * Your own game's side (your own player only): the hold you've just let go of, so the strand stops holding you
	 * at once instead of a moment later when the world answers.
	 */
	public static long releasedStart = Long.MIN_VALUE;

	/** Where this player's grapple arm has hold, if it has hold of anything right now. */
	public static @Nullable GrappleHold hold(final Player player) {
		final NanoState state = NanoAttachments.get(player);
		if (state.form() != NanoForm.GRAPPLE || !state.feature(NanoFeatures.GRAPPLE) || player.isSpectator() || player.isPassenger()) {
			return null;
		}
		return state.grapple().orElse(null);
	}

	/** Is this player being reeled in (or reaching out to grab) right now? */
	public static boolean grappling(final Player player) {
		return hold(player) != null;
	}

	public static boolean pulling(final GrappleHold hold) {
		return strandStart == hold.start() && on.pulls && strong;
	}

	/** How long ago the arm was fired (ticks, the world's clock). */
	public static long elapsed(final Player player, final GrappleHold hold) {
		return player.level().getGameTime() - hold.start();
	}

	/** Can you stand in this block (nothing to bump into)? */
	private static boolean open(final Level level, final BlockPos pos) {
		return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
	}

	/** Did it grab the side of a block with room to stand on top (a ledge, the top of a cliff)? */
	public static boolean ledge(final Level level, final GrappleHold hold) {
		return hold.face().getAxis().isHorizontal() && open(level, hold.block().above()) && open(level, hold.block().above(2));
	}

	/** Did it grab a wall (the side of a block with more wall above it)? */
	public static boolean wall(final Level level, final GrappleHold hold) {
		return hold.face().getAxis().isHorizontal() && !ledge(level, hold);
	}

	/**
	 * Where the strand hangs from now: the spot on the block it grabbed, or the middle of the mob it holds (null if that
	 * mob's gone, or not here).
	 */
	public static @Nullable Vec3 anchor(final Level level, final GrappleHold hold) {
		if (!hold.onMob()) {
			return hold.point();
		}
		final net.minecraft.world.entity.Entity mob = level.getEntity(hold.entity());
		return mob == null || !mob.isAlive() ? null : mob.getBoundingBox().getCenter();
	}

	/** Where your feet are being pulled to. */
	public static Vec3 target(final Level level, final GrappleHold hold) {
		if (hold.onMob()) {
			// up to the mob: just short of its side nearest you, at its feet
			final net.minecraft.world.entity.Entity mob = level.getEntity(hold.entity());
			if (mob == null) {
				return hold.point();
			}
			return mob.position();
		}
		final Vec3 p = hold.point();
		final Direction face = hold.face();
		if (face == Direction.UP) {
			return p.add(0.0, 0.02, 0.0);
		}
		if (face == Direction.DOWN) {
			return p.add(0.0, -1.95, 0.0);
		}
		final double nx = face.getStepX();
		final double nz = face.getStepZ();
		if (ledge(level, hold)) {
			// up and over the edge: feet onto the top of the block, a little way in
			return new Vec3(p.x - nx * 0.55, hold.block().getY() + 1.02, p.z - nz * 0.55);
		}
		// up against the wall, hands at the spot it grabbed (aimed a little into the wall, so you end up touching it)
		return new Vec3(p.x + nx * 0.2, p.y - 1.3, p.z + nz * 0.2);
	}

	/** How far you still are from where you're being pulled (blocks). */
	public static double distance(final Player player, final GrappleHold hold) {
		return target(player.level(), hold).distanceTo(player.position());
	}

	/** One tick of the pull: toward the target, slowing down over the last couple of blocks, eased from the speed you have ({@code now}). */
	public static Vec3 pull(final Player player, final GrappleHold hold, final Vec3 now) {
		final Vec3 toward = target(player.level(), hold).subtract(player.position());
		final double distance = toward.length();
		if (distance < 1.0E-4) {
			return now.scale(1.0 - FOLLOW);
		}
		final double speed = Math.min(REEL * faster(player), 0.18 + distance * 0.3);
		final Vec3 want = toward.scale(speed / distance);
		return now.add(want.subtract(now).scale(FOLLOW));
	}

	/**
	 * This tick's movement while grappling (for {@code PlayerMixin}), or null to move the normal way: nothing
	 * has hold, the arm is still reaching out, you're standing with the strand slack (you walk as usual: the
	 * strand pays out after you), or (in your own game) you've already let go. {@code input} is the walking
	 * input the game would have moved you by (strafe, up, forward).
	 */
	public static @Nullable Vec3 travel(final Player player, final Vec3 input) {
		if (!player.isLocalPlayer()) {
			return null; // (only your own game moves you)
		}
		final GrappleHold hold = hold(player);
		if (hold == null || releasedStart == hold.start() || elapsed(player, hold) < shoot(player)) {
			final boolean letGo = swinging;
			swinging = false;
			return flying ? fly(player, input, letGo) : null;
		}
		flying = !player.onGround();
		final Vec3 motion = swing(player, hold, input);
		swinging = motion != null;
		return motion;
	}

	/**
	 * (1.32.0) One tick in the air after letting go: you fly on with the speed the swing gave you, falling as anything does, and
	 * the movement keys turn you (they don't make you faster). The game would brake you to a stop within a second, too soon to
	 * reach the next spot. Null once that's over: you've landed, slowed down, or you're in water, gliding, climbing and so on.
	 */
	private static @Nullable Vec3 fly(final Player player, final Vec3 input, final boolean letGo) {
		Vec3 v = player.getDeltaMovement();
		if (letGo) {
			v = on.speed(v);
		}
		final NanoForm form = NanoAttachments.get(player).form();
		if (player.onGround() || player.isInWater() || player.isInLava() || player.isFallFlying() || player.onClimbable() || player.isPassenger()
			|| player.getAbilities().flying || form != NanoForm.HUMAN && form != NanoForm.GRAPPLE || v.horizontalDistance() < FLY_SLOWEST
			|| player.hasEffect(net.minecraft.world.effect.MobEffects.LEVITATION) || player.hasEffect(net.minecraft.world.effect.MobEffects.SLOW_FALLING)) {
			flying = false;
			return null;
		}
		final Vec3 push = push(player, input);
		if (letGo) {
			v = thrown(v, push);
		}
		final double before = v.horizontalDistance() * FLY_KEEP;
		final Vec3 turned = turned(v, push, TURN_FLYING);
		double x = turned.x * FLY_KEEP + push.x * STEER;
		double z = turned.z * FLY_KEEP + push.z * STEER;
		final double after = Math.hypot(x, z);
		if (after > before) {
			x *= before / after;
			z *= before / after;
		}
		return new Vec3(x, (v.y - GRAVITY) * 0.98, z);
	}

	/** Just let go of on the way up, pushing the way you're going: thrown on more than up (see THROW_CLIMB). */
	private static Vec3 thrown(final Vec3 v, final Vec3 push) {
		final double level = v.horizontalDistance();
		final double climb = Math.toDegrees(Math.atan2(v.y, level));
		if (climb <= THROW_CLIMB || level < 0.05 || v.x * push.x + v.z * push.z <= 0.0) {
			return v;
		}
		final double to = Math.toRadians(Math.max(THROW_CLIMB, climb - THROW_TURN));
		final double fast = v.length();
		return new Vec3(v.x / level * fast * Math.cos(to), fast * Math.sin(to), v.z / level * fast * Math.cos(to));
	}

	/** This speed turned (level) toward where the keys push you, by so many degrees at most; pushing back against it doesn't turn it. */
	private static Vec3 turned(final Vec3 v, final Vec3 push, final double most) {
		final double level = v.horizontalDistance();
		if (level < 0.1 || push.lengthSqr() < 1.0E-6) {
			return v;
		}
		double by = Math.atan2(push.x, push.z) - Math.atan2(v.x, v.z);
		by = by > Math.PI ? by - Math.PI * 2.0 : by < -Math.PI ? by + Math.PI * 2.0 : by;
		if (Math.abs(by) > Math.toRadians(100.0)) {
			return v;
		}
		final double way = Math.atan2(v.x, v.z) + Math.clamp(by, -Math.toRadians(most), Math.toRadians(most));
		return new Vec3(Math.sin(way) * level, v.y, Math.cos(way) * level);
	}

	/** Where the movement keys push you, level, no longer than 1. */
	private static Vec3 push(final Player player, final Vec3 input) {
		final double strafe = Math.clamp(input.x, -1.0, 1.0);
		final double forward = Math.clamp(input.z, -1.0, 1.0);
		if (strafe == 0.0 && forward == 0.0) {
			return Vec3.ZERO;
		}
		final double yaw = Math.toRadians(player.getYRot());
		final double sin = Math.sin(yaw);
		final double cos = Math.cos(yaw);
		final Vec3 push = new Vec3(strafe * cos - forward * sin, 0.0, forward * cos + strafe * sin);
		return push.scale(1.0 / Math.max(1.0, push.length()));
	}

	/**
	 * (1.32.0) One tick on the strand, holding on. Jump reels you in the way the old pull did (the strand follows you in), crouch
	 * lets more out; else you're hauled along, or swing (see swung). Null on your feet, where it can't do either (what it
	 * has is low down and you've got to it, say, or you're crouching): you walk as usual, and the strand pays out after you (but
	 * a mob going off with it tugs you along).
	 */
	public static @Nullable Vec3 swing(final Player player, final GrappleHold hold, final Vec3 input) {
		Level level = player.level();
		hauled = false;
		Vec3 anchor = anchor(level, hold);
		if (anchor == null) {
			return null;
		}

		Vec3 hands = player.position().add(0.0, 1.6, 0.0);
		double now = hands.distanceTo(anchor);
		Vec3 keys = push(player, input);
		if (strandStart != hold.start()) {
			strandStart = hold.start();
			on = new GrappleRules.Strand(Math.min(now, range() + 2.0));
			on.straight = 1.0;
			on.roof = headroom(player);
			on.pulls = pullsNext;
			anchorWas = anchor;
		}

		boolean pushing = keys.lengthSqr() > 0.0025;
		Vec3 push = pushing ? keys : (on.back ? Vec3.ZERO : lookWay(player));
		Vec3 before = anchorWas;
		anchorWas = anchor;
		boolean water = player.isInWater();
		boolean there = arrived(player, hold);
		Vec3 v = player.getDeltaMovement();
		if ((reelIn || on.pulls && strong && !letOut) && !there) {
			v = over(player, target(level, hold), pull(player, hold, on.speed(v)));
			on.length = Math.max(0.4, Math.min(on.length, hands.add(v).distanceTo(anchor)));
			on.fresh = true;
			on.goal = Double.NEGATIVE_INFINITY;
			on.hops = false;
			on.still();
			strand = on.length;
			hauled = !reelIn;
			return fastest(v, water ? 0.8 * faster(player) : 3.0);
		}

		if (letOut) {
			if (on.clears) {
				on.clears = false;
				on.length = now;
			}

			on.length = Math.min(range() + 2.0, on.length + 0.3);
			on.swings = false;
			on.fresh = false;
			on.stretch = 1.0;
			on.hauls = false;
			on.pulls = false;
		}

		double floor = on.clears && !water ? Math.max(floor(player, hands, v, null, anchor.y), coming(player, hands, v, anchor.y)) : Double.NEGATIVE_INFINITY;
		on.hauls = on.hauls && !there && hauls(player, hands, anchor, floor);
		if (!player.onGround() || on.hauls && strong || on.clears && !letOut && anchor.y > floor + 1.0 && !water) {
			on.straight = Math.clamp(on.straight + (!pushing && on.back ? -0.1 : 0.15), 0.0, 1.0);
			if (pushing && !on.back && !on.hops && v.x * keys.x + v.z * keys.z < -0.3 * v.horizontalDistance()) {
				v = new Vec3(v.x * 0.94, v.y, v.z * 0.94);
				on.goal = Double.NEGATIVE_INFINITY;
			}

			hauled = on.hauls && strong;
			Vec3 carried = anchor.subtract(before);
			if (carried.lengthSqr() > 4.0) {
				carried = Vec3.ZERO;
				on.fresh = on.clears;
			}

			v = swung(hands, v, anchor, on, push, water, floor, 0.85 * faster(player), hauled, carried);
			strand = on.clears ? now : on.length;
			return hauled ? over(player, target(level, hold), v) : v;
		} else {
			on.length = Math.max(on.length, Math.min(now, hands.distanceTo(before)));
			on.fresh = on.clears;
			on.still();
			strand = on.length;
			double over = now - on.length;
			if (over > 0.02) {
				player.setDeltaMovement(v.add(anchor.subtract(hands).scale(Math.min(over, 0.5) / now)));
			}

			return null;
		}
	}

	/** Up against something on the way to this spot, that isn't a drop: up over it (see HOP). */
	private static Vec3 over(final Player player, final Vec3 target, final Vec3 v) {
		final Vec3 toward = target.subtract(player.position());
		return player.horizontalCollision && -toward.y < toward.horizontalDistance() ? new Vec3(v.x, Math.max(v.y, HOP), v.z) : v;
	}

	/**
	 * Does the strand still haul you in? Not once it's steep enough to swing from, and there's room to (on your feet with what it
	 * has not far enough up to lift you off them, it goes on till you're under it). In water, where nothing swings, all the way.
	 */
	private static boolean hauls(final Player player, final Vec3 hands, final Vec3 anchor, final double floor) {
		final Vec3 to = anchor.subtract(hands);
		return player.isInWater() || to.y < to.length() * SLANT_FULL
			|| player.onGround() && anchor.y <= floor + 1.0 && to.horizontalDistance() > 1.0;
	}

	/**
	 * (1.32.0) The same for the world, which keeps no strand: is this player being hauled in by a hold that has done nothing
	 * else yet? It costs what reeling in does.
	 */
	public static boolean hauls(final Player player, final GrappleHold hold, final Vec3 anchor) {
		final Vec3 hands = player.position().add(0.0, HANDS, 0.0);
		return !arrived(player, hold) && hauls(player, hands, anchor, player.onGround() ? hands.y + CLEAR : Double.NEGATIVE_INFINITY);
	}

	private static double floor(final Player player, final Vec3 hands, final Vec3 v, @Nullable final Long2DoubleMap seen, final double spot) {
		double top = ground(player, hands, seen);

		for (double ticks : AHEAD) {
			top = Math.max(top, ground(player, hands.add(v.x * ticks, ticks * 0.3, v.z * ticks), seen) - ticks * 0.3);
		}

		return top + 1.6 + 1.0 + Math.clamp((spot - top - 8.0) * 0.12, 0.0, 3.0);
	}

	public static double headroom(final Player player) {
		Vec3 eye = player.getEyePosition();
		BlockHitResult hit = player.level().clip(new ClipContext(eye, eye.add(0.0, 7.0, 0.0), Block.COLLIDER, Fluid.NONE, player));
		return hit.getType() == Type.BLOCK && !player.level().getBlockState(hit.getBlockPos()).is(BlockTags.LEAVES)
			? Math.max(0.0, hit.getLocation().y - eye.y - 0.25)
			: 6.0;
	}

	public static Vec3 lookWay(final Player player) {
		double yaw = Math.toRadians(player.getYRot());
		return new Vec3(-Math.sin(yaw), 0.0, Math.cos(yaw));
	}

	/**
	 * Something wide in the way not far ahead (a house, a hillside; not a tree, you go round those): how high your hands have to be
	 * by now to get over it in time. Minus infinity if there's nothing, or it's too high to get over under a strand that hangs from
	 * {@code under}.
	 */
	private static double coming(final Player player, final Vec3 hands, final Vec3 v, final double under) {
		final double fast = v.horizontalDistance();
		if (fast < 0.3) {
			return Double.NEGATIVE_INFINITY;
		}
		final Vec3 way = new Vec3(v.x / fast, 0.0, v.z / fast);
		double far = 0.0;
		Vec3 at = hands;
		for (int side = -1; side <= 1; side++) {
			final Vec3 from = hands.add(way.z * side * 1.2, -0.8, -way.x * side * 1.2);
			final var hit = player.level().clip(new net.minecraft.world.level.ClipContext(from, from.add(way.scale(fast * LOOKS + 1.0)),
				net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, player));
			if (hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) {
				return Double.NEGATIVE_INFINITY;
			}
			far = Math.max(far, hit.getLocation().distanceTo(from));
			if (side == 0) {
				at = hit.getLocation();
			}
		}
		final Vec3 over = new Vec3(at.x + way.x * 0.6, hands.y + OVER, at.z + way.z * 0.6);
		final var top = player.level().clip(new net.minecraft.world.level.ClipContext(over, over.add(0.0, -OVER - 2.0, 0.0),
			net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, player));
		if (top.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK || top.isInside() || top.getLocation().y + HANDS + CLEAR + 1.0 >= under) {
			return Double.NEGATIVE_INFINITY;
		}
		return top.getLocation().y + HANDS + CLEAR - RISES * far / fast;
	}

	/** The top of the ground (or the water) below here, or minus infinity if there's none near. */
	private static double ground(final Player player, final Vec3 from, final it.unimi.dsi.fastutil.longs.@Nullable Long2DoubleMap seen) {
		final BlockPos at = BlockPos.containing(from);
		final long key = BlockPos.asLong(at.getX(), at.getY() >> 1, at.getZ());
		if (seen != null && seen.containsKey(key)) {
			return seen.get(key);
		}
		final var hit = player.level().clip(new net.minecraft.world.level.ClipContext(from, from.add(0.0, -DEEP, 0.0),
			net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.ANY, player));
		final double top = hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK && !hit.isInside() ? hit.getLocation().y : Double.NEGATIVE_INFINITY;
		if (seen != null) {
			seen.put(key, top);
		}
		return top;
	}

	/**
	 * One tick on the strand: from where your hands are and your speed, to how you move (the strand's own changes with it).
	 *
	 * The air (or the water), gravity and your keys, which turn you and push you on. Just grabbed, it gets you going toward the
	 * spot; too flat to swing from, it hauls you in, up to {@code haul} blocks a tick.
	 *
	 * Then the arc. A plain pendulum's is round, as deep below the spot as the strand is long. Where the ground
	 * ({@code floor}: as low as your hands may go) is nearer than that, the arm takes the strand in as you come down and pays it out
	 * as you go up, so that it's an ellipse instead: only as deep as there's room for, as wide as takes it through where you
	 * grabbed on. You can't get outside it: where you would, it turns you along it (you keep your speed). It's the arc the way
	 * you're going, whatever's to the side of that: past a tree a few blocks off to the side you swing straight on, instead of
	 * round into it, till you let go of the keys (then you swing round and settle under it).
	 */
	private static Vec3 swung(final Vec3 hands, final Vec3 speed, final Vec3 anchor, final GrappleRules.Strand on, final Vec3 push, final boolean water, final double floor, final double haul, final boolean hauls, final Vec3 carried) {
		on.age++;
		boolean pushing = push.horizontalDistance() > 0.001;
		Vec3 turned = turned(on.speed(speed), push, 4.0);
		on.idle = pushing ? 0 : on.idle + 1;
		double keep = on.idle > 30 ? 0.965 : 0.99;
		Vec3 v = turned.scale(water ? 0.85 : keep);
		double falls = water ? 0.02 : 0.08 * keep;
		Vec3 to = anchor.subtract(hands);
		double far = Math.max(0.5, to.length());
		double level = to.horizontalDistance();
		double slant = to.y / far;
		double room = anchor.y - floor;
		if (!water && on.clears && Double.isNaN(on.goal) && room > 1.0 && to.y > 0.0) {
			Vec3 go = pushing
				? new Vec3(push.x, 0.0, push.z).scale(1.0 / push.horizontalDistance())
				: (level > 0.001 ? new Vec3(to.x / level, 0.0, to.z / level) : new Vec3(0.0, 0.0, 1.0));
			on.way = go;
			double depth = Math.min(far, Math.min(room, Math.max(3.0, to.y + 7.0)));
			double came = Math.sqrt(v.lengthSqr() + 0.16 * Math.max(0.0, hands.y - (anchor.y - depth)));
			double through = Math.min(2.1, Math.max(Math.clamp(Math.sqrt(0.128 * depth), 0.95, 1.55), came + 0.06));
			on.goal = through * through * 0.5 + 0.08 * (anchor.y - depth);
			if (hands.y < floor - 0.5) {
				double rise = Math.max(0.3, Math.min(on.roof, Math.clamp(room * 0.26, 1.1, 6.0)));
				double up = Math.sqrt(0.16 * rise) + falls;
				double ticks = up / 0.08;
				double along = Math.max(v.x * go.x + v.z * go.z, Math.min(0.62, Math.max(0.25, level * 0.45 / ticks)));
				v = new Vec3(go.x * along, Math.max(v.y, up), go.z * along);
				on.hops = true;
			}
		}

		if (on.way != null && !on.hops && v.x * on.way.x + v.z * on.way.z < -0.02) {
			on.back = true;
		}

		if (water) {
			v = v.add(push.scale(0.015));
		} else if (!Double.isNaN(on.goal) && !on.hops) {
			double size = v.length();
			double missing = on.goal - (size * size * 0.5 + 0.08 * hands.y);
			if (missing > 0.0 && size > 0.02 && (!on.back || pushing && v.x * push.x + v.z * push.z > 0.0)) {
				v = v.scale(Math.min(size + 0.085, Math.sqrt(size * size + 2.0 * missing)) / size);
			}
		}

		if (hauls && (water || level > 0.001)) {
			double share = !water && !(room <= 1.0) ? 1.0 - Math.clamp((slant - 0.18) / 0.18, 0.0, 1.0) : 1.0;
			Vec3 way = water ? to.scale(1.0 / far) : new Vec3(to.x / level, 0.0, to.z / level);
			double closing = v.dot(way);
			double want = Math.min(Math.min(haul * share, closing + 0.08), far);
			if (want > closing) {
				v = v.add(way.scale(want - closing));
			}
		}

		v = v.subtract(carried);
		double fast = v.horizontalDistance();
		Vec3 ahead = fast > 0.05 ? new Vec3(v.x / fast, 0.0, v.z / fast) : (level > 0.001 ? new Vec3(to.x / level, 0.0, to.z / level) : new Vec3(0.0, 0.0, 1.0));
		double along = -to.dot(ahead);
		double across = -(to.x * ahead.z - to.z * ahead.x);
		double round = 1.0 - on.straight;
		double out = Math.sqrt(along * along + round * across * across);
		if (on.hops) {
			v = v.add(0.0, -falls, 0.0);
			if (v.y <= 0.04) {
				on.hops = false;
				on.fresh = true;
			}

			on.put = Vec3.ZERO;
			on.moved = v.add(carried);
			return on.moved;
		} else {
			boolean swings = !water && on.clears && room > 1.0;
			if (swings != on.swings) {
				on.swings = swings;
				on.fresh = on.clears;
			}

			if (on.fresh) {
				on.length = Math.max(0.4, Math.hypot(out, to.y));
				on.deepest = Math.max(3.0, Math.max(0.0, to.y) + 7.0);
			}

			double depth = swings ? Math.min(on.length, Math.min(room, on.deepest)) : on.length;
			if (on.fresh) {
				on.fresh = false;
				double down = Math.clamp(to.y / depth, 0.0, 0.995);
				on.stretch = depth < on.length ? Math.clamp(out / (depth * Math.sqrt(1.0 - down * down)), 1.0, 30.0) : 1.0;
			}

			if (along > 0.0) {
				on.stretch = Math.min(on.stretch, Math.max(1.8, 6.0 / depth));
			}

			if (!pushing && out < depth) {
				on.stretch = on.stretch + (1.0 - on.stretch) * 0.1;
			}

			v = fastest(v, water ? 0.8 : 3.0);
			GrappleRules.Arc arc = GrappleRules.Arc.of(on.stretch, depth, round, !swings);
			GrappleRules.Place here = new GrappleRules.Place(along, across, -to.y);
			GrappleRules.Place moves = new GrappleRules.Place(v.dot(ahead), 0.0, v.y);
			GrappleRules.Place next = here.plus(moves.along, 0.0, moves.up - falls);
			on.put = Vec3.ZERO;
			if (!arc.outside(next)) {
				v = v.add(0.0, -falls, 0.0);
			} else {
				GrappleRules.Place onIt = arc.nearest(next);
				double off = moves.along * onIt.wayAlong + moves.up * onIt.wayUp;
				double fastAt = 0.25 + 0.35 * fast;
				if (off - falls * onIt.wayUp > 0.0) {
					GrappleRules.Place flat = new GrappleRules.Place(moves.along - onIt.wayAlong * off, -onIt.wayAcross * off, moves.up - onIt.wayUp * off);
					double kept = flat.size();
					double full = moves.size();
					double lost = off <= 0.0 ? 1.0 : Math.clamp((Math.toDegrees(Math.atan2(off, kept)) - 45.0) / 45.0, 0.0, 1.0);
					double keeps = full * (1.0 - lost) + kept * lost;
					GrappleRules.Place turn = flat.times(kept < 1.0E-6 ? 0.0 : keeps / kept)
						.plus(falls * onIt.wayUp * onIt.wayAlong, falls * onIt.wayUp * onIt.wayAcross, falls * onIt.wayUp * onIt.wayUp - falls);
					double goes = turn.size();
					GrappleRules.Place way = turn;
					if (goes > 1.0E-6 && full > 1.0E-6 && moves.along * turn.along + moves.up * turn.up > 0.0) {
						way = new GrappleRules.Place(moves.along / full + turn.along / goes, turn.across / goes, moves.up / full + turn.up / goes);
						way = way.times(goes / Math.max(1.0E-6, way.size()));
					}

					GrappleRules.Place then = here.plus(way.along, way.across, way.up);
					GrappleRules.Place there = arc.nearest(then);
					double still = way.along * there.wayAlong + way.across * there.wayAcross + way.up * there.wayUp;
					GrappleRules.Place goesOn = new GrappleRules.Place(
						way.along - there.wayAlong * still, way.across - there.wayAcross * still, way.up - there.wayUp * still
					);
					goesOn = goesOn.times(goes / Math.max(1.0E-6, goesOn.size()));
					GrappleRules.Place fix = new GrappleRules.Place(there.along - then.along, there.across - then.across, there.up - then.up);
					double size = fix.size();
					boolean in = fix.along * there.wayAlong + fix.across * there.wayAcross + fix.up * there.wayUp < 0.0;
					double share = size < 1.0E-9 ? 0.0 : (in ? Math.min(size > 0.15 ? 0.6 : 1.0, fastAt / size) : Math.min(1.0, 0.2 / size));
					v = inWorld(goesOn, ahead);
					on.put = inWorld(way.plus(fix.along * share, fix.across * share, fix.up * share), ahead).subtract(v);
				} else {
					v = v.add(0.0, -falls, 0.0);
					GrappleRules.Place fix = new GrappleRules.Place(onIt.along - next.along, onIt.across - next.across, onIt.up - next.up);
					on.put = inWorld(fix.times(Math.min(0.6, fastAt / Math.max(1.0E-9, fix.size()))), ahead);
				}
			}

			on.moved = v.add(carried).add(on.put);
			return on.moved;
		}
	}

	/** This (along the way you're going, across it, and up) in the world's own directions. */
	private static Vec3 inWorld(final Place place, final Vec3 ahead) {
		return new Vec3(ahead.x * place.along + ahead.z * place.across, place.up, ahead.z * place.along - ahead.x * place.across);
	}

	public static double swingFrom(final Player player, final Vec3 anchor, final Long2DoubleMap seen, final double roof) {
		Vec3 hands = player.position().add(0.0, 1.6, 0.0);
		Vec3 start = hands;
		Vec3 v = player.getDeltaMovement();
		GrappleRules.Strand trial = new GrappleRules.Strand(hands.distanceTo(anchor));
		trial.straight = 1.0;
		trial.roof = roof;
		double haul = 0.85 * faster(player);
		Vec3 ahead = lookWay(player);
		EntityDimensions size = player.getDimensions(Pose.STANDING);
		double fastestUp = 0.0;
		double lowest = hands.y;
		double coming = Double.NEGATIVE_INFINITY;
		int t = 0;

		while (t < 60) {
			trial.hauls = trial.hauls && anchor.y - hands.y < hands.distanceTo(anchor) * 0.36;
			coming = t % 3 == 0 ? coming(player, hands, v, anchor.y) : coming + 0.3;
			v = swung(hands, v, anchor, trial, ahead, false, Math.max(floor(player, hands, v, seen, anchor.y), coming), haul, trial.hauls, Vec3.ZERO);
			hands = hands.add(v);
			lowest = Math.min(lowest, hands.y);
			if (++t % 2 == 0 && bumps(player, size, hands)) {
				return -1.0;
			}

			fastestUp = Math.max(fastestUp, v.y);
			if (fastestUp > 0.15 && v.y < fastestUp * 0.9 && hands.subtract(anchor).dot(ahead) > 0.0) {
				break;
			}
		}

		double dip = start.y - lowest;
		double swing = 0.15 * Math.min(12.0, dip + Math.min(hands.y - lowest, dip + 3.0));
		double gone = hands.subtract(start).dot(ahead);
		double fast = v.dot(ahead);
		int flies = (int)(Math.max(0.0, v.y) / 0.08) + (hands.y > start.y - 1.0 ? 4 : 0);

		for (int k = 1; k <= flies; k++) {
			v = new Vec3(v.x * 0.99, (v.y - 0.08) * 0.98, v.z * 0.99);
			hands = hands.add(v);
			if (k % 2 == 0 && bumps(player, size, hands)) {
				return (gone + fast * k) / (t + k + 20) + swing * 0.5;
			}
		}

		return (gone + fast * flies) / (t + flies + 5) + swing;
	}

	/** Somewhere, seen from the spot the strand's on: along the way you're going, across it, and up (and the way straight out from the arc there). */
	private static final class Place {
		final double along;
		final double across;
		final double up;
		double wayAlong;
		double wayAcross;
		double wayUp;

		Place(final double along, final double across, final double up) {
			this.along = along;
			this.across = across;
			this.up = up;
		}

		Place plus(final double more, final double side, final double higher) {
			return new Place(this.along + more, this.across + side, this.up + higher);
		}

		Place times(final double by) {
			return new Place(this.along * by, this.across * by, this.up * by);
		}

		double size() {
			return Math.sqrt(this.along * this.along + this.across * this.across + this.up * this.up);
		}
	}

	/**
	 * The arc a strand swings you on, seen from the spot: an ellipse this wide and this deep, up to where it's STEEPEST ({@code turnOut}
	 * out and {@code turnUp} up), and straight on from there. Sideways counts as much as {@code round} (0: only how far along you are
	 * does). Or a {@code plain} pendulum's, round all the way.
	 */
	private record Arc(double wide, double deep, double round, boolean plain, double turnOut, double turnUp) {
		private static final double COS = Math.cos(Math.toRadians(STEEPEST));
		private static final double SIN = Math.sin(Math.toRadians(STEEPEST));

		static Arc of(final double stretch, final double deep, final double round, final boolean plain) {
			final double turn = Math.atan(stretch * SIN / COS);
			return new Arc(stretch * deep, deep, round, plain, stretch * deep * Math.sin(turn), -deep * Math.cos(turn));
		}

		private double out(final Place at) {
			return Math.sqrt(at.along * at.along + this.round * at.across * at.across);
		}

		/** Is it past where the arc goes straight on? */
		private boolean straight(final double out, final double up) {
			return !this.plain && (out - this.turnOut) * COS + (up - this.turnUp) * SIN > 0.0;
		}

		boolean outside(final Place at) {
			final double out = this.out(at);
			if (this.straight(out, at.up)) {
				return (out - this.turnOut) * SIN - (at.up - this.turnUp) * COS > 0.0;
			}
			return (this.plain || at.up < 0.0) && out * out / (this.wide * this.wide) + at.up * at.up / (this.deep * this.deep) > 1.0;
		}

		/** The nearest place on it, and which way is straight out from there. */
		Place nearest(final Place at) {
			final double from = this.out(at);
			double out = from;
			double up = at.up;
			double wayOut;
			double wayUp;
			if (this.straight(out, up)) {
				final double off = (out - this.turnOut) * SIN - (up - this.turnUp) * COS;
				out -= off * SIN;
				up += off * COS;
				wayOut = SIN;
				wayUp = -COS;
			} else {
				wayOut = 0.0;
				wayUp = -1.0;
				for (int k = 0; k < 6; k++) {
					final double past = out * out / (this.wide * this.wide) + up * up / (this.deep * this.deep) - 1.0;
					wayOut = 2.0 * out / (this.wide * this.wide);
					wayUp = 2.0 * up / (this.deep * this.deep);
					final double square = wayOut * wayOut + wayUp * wayUp;
					if (square < 1.0E-12) {
						break;
					}
					out -= wayOut * past / square;
					up -= wayUp * past / square;
				}
			}
			// (out is along and across together: each takes its share of the change)
			final double alongShare = from < 1.0E-9 ? 1.0 : at.along / from;
			final double acrossShare = from < 1.0E-9 ? 0.0 : this.round * at.across / from;
			final Place place = new Place(at.along + (out - from) * alongShare, at.across + (out - from) * acrossShare, up);
			final double x = wayOut * alongShare;
			final double z = wayOut * acrossShare;
			final double size = Math.max(1.0E-12, Math.sqrt(x * x + z * z + wayUp * wayUp));
			place.wayAlong = x / size;
			place.wayAcross = z / size;
			place.wayUp = wayUp / size;
			return place;
		}
	}

	/** What a real swing (down and up again) is worth over skimming along the ground, a block of it, and how many blocks count. */
	private static final double SWINGY = 0.15;
	private static final double SWINGY_MOST = 12.0;

	/** Would you be in the way of something, with your hands here? */
	private static boolean bumps(final Player player, final net.minecraft.world.entity.EntityDimensions size, final Vec3 hands) {
		return !player.level().noCollision(player, size.makeBoundingBox(hands.x, hands.y - HANDS, hands.z).deflate(0.05));
	}

	/** No faster than the strand allows (60 blocks a second; slower in water). */
	private static Vec3 fastest(final Vec3 v, final double most) {
		final double speed = v.length();
		return speed > most ? v.scale(most / speed) : v;
	}

	/** The mob this hold is on (null: it's on a block, or the mob's gone). */
	public static net.minecraft.world.entity.@Nullable Entity mob(final Level level, final GrappleHold hold) {
		return hold.onMob() ? level.getEntity(hold.entity()) : null;
	}

	/** Have you got there (close enough, or standing on the top it pulled you onto, or up against the wall or ceiling)? */
	public static boolean arrived(final Player player, final GrappleHold hold) {
		final Level level = player.level();
		final Vec3 target = target(level, hold);
		final double distance = target.distanceTo(player.position());
		if (hold.onMob()) {
			// up against the mob (or as close as its size lets you get)
			final net.minecraft.world.entity.Entity mob = level.getEntity(hold.entity());
			final double reach = mob == null ? ARRIVE : mob.getBbWidth() * 0.5 + 0.9;
			return distance < reach || player.horizontalCollision && distance < reach + 1.0;
		}
		if (wall(level, hold)) {
			// only once you're touching the wall (so the wall climber can take hold)
			return player.horizontalCollision && distance < 1.6 || distance < 0.3;
		}
		if (hold.face() == Direction.UP || ledge(level, hold)) {
			// onto the top: not there until your feet are up level with it (in leaves, which you can slip into, being
			// close isn't being on top yet: let go there, and you'd sink into them)
			if (player.getY() < target.y - 0.3) {
				return false;
			}
			final double flat = Math.hypot(target.x - player.getX(), target.z - player.getZ());
			return distance < ARRIVE || player.onGround() && flat < 1.2;
		}
		if (distance < ARRIVE) {
			return true;
		}
		if (hold.face() == Direction.DOWN) {
			return player.verticalCollision && player.getDeltaMovement().y >= 0.0 && distance < 1.6;
		}
		return player.horizontalCollision && distance < 1.6;
	}
}
