package nanotechbody.form;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;

/**
 * Riptide in your nanites (soaked from a book, or lent by a Riptide trident inside you; it switches with Channeling,
 * like the other clashes): water powers. You never turn into water: the nanites move water, and move like it.
 * - out in the rain, Control + Space (or sprinting off the ground) and the rain holds you, the way water does: W swims
 *   where you look, Space rises, crouch dives, and with nothing held you sink slowly (see airSwimming; 1.16.1: before,
 *   it only held you while you sprinted, and stopping dropped you out of the sky);
 * - underwater, you swim much faster, and breaking the surface fast you leap out like a dolphin (see fastSwim, leap);
 * - the trident inside, with Riptide, launches you the game's own way (in water or rain).
 * The cold stops all of it, and there's no rain in the Nether (or water to gather there).
 *
 * These run wherever the player's movement is worked out (your own game, for your own player), through
 * mixin.LivingEntityMixin and mixin.PlayerMixin; the pose (swimming through the air) on both sides, so everyone sees it.
 */
public final class RiptideRules {
	private RiptideRules() {
	}

	/** Swimming through the rain: the speed you swim at (blocks per tick, 7 a second), and how quickly it follows your look. */
	public static final double AIR_SWIM = 0.35;
	public static final double AIR_FOLLOW = 0.12;
	/** With nothing held, swimming in the rain you sink slowly (blocks per tick). */
	public static final double AIR_SINK = 0.03;
	/** Held by the rain: Space rises and crouch dives (blocks per tick). */
	public static final double AIR_RISE = 0.16;
	public static final double AIR_DIVE = 0.3;
	/** Started from the ground, the jump has this long (ticks) to get you up before being on the ground lets go. */
	private static final int HOLD_GRACE = 6;
	/** Underwater with Riptide: the speed you swim at (blocks per tick, 11 a second), and how quickly you reach it. */
	public static final double WATER_SWIM = 0.7;
	public static final double WATER_FOLLOW = 0.12;
	/** The dolphin leap: how fast you must be going (blocks per tick), how far up you must be looking, and the leap's push up. */
	public static final double LEAP_SPEED = 0.3;
	public static final double LEAP_LOOK = 0.2;
	public static final double LEAP_UP = 0.72;
	public static final double LEAP_FORWARD = 1.25;
	/** A leap lasts at most this long (ticks) in the air, and the next can't come sooner than this after one starts. */
	public static final int LEAP_MAX = 60;
	public static final int LEAP_GAP = 16;

	/** Is Riptide on in this player's nanites (and the nanites in them, not chilled)? */
	public static boolean on(final Player player) {
		final NanoState state = NanoAttachments.get(player);
		return state.feature(NanoFeatures.WATER) && !state.chilled() && !player.isSpectator()
			&& SuitEnchants.level(player, SuitEnchants.Part.BLAST, Enchantments.RIPTIDE) > 0;
	}

	/** Is rain falling on this player (out under the sky, where it rains)? */
	public static boolean inRain(final Player player) {
		final net.minecraft.world.level.Level level = player.level();
		return level.isRainingAt(player.blockPosition())
			|| level.isRainingAt(net.minecraft.core.BlockPos.containing(player.getX(), player.getBoundingBox().maxY, player.getZ()));
	}

	/**
	 * In the rain, for the shield wall: you stand inside it, so its blocks are over your head and keep the rain off you;
	 * what counts is the rain falling on the wall's top (2 blocks up).
	 */
	public static boolean inRainOverWall(final Player player) {
		return inRain(player) || player.level().isRainingAt(net.minecraft.core.BlockPos.containing(player.getX(), player.getY() + 2.0, player.getZ()));
	}

	/** Called on your own game when you leap out (set up there: it tells the world, so everyone sees the leap). */
	public static java.util.function.Consumer<Player> onLeap = player -> {
	};

	/** Players the rain is holding up (1.16.1): the tick it took hold, on each side (your own game, and the world). */
	private static final Map<UUID, Long> HELD_HERE = new HashMap<>();
	private static final Map<UUID, Long> HELD_WORLD = new HashMap<>();

	private static Map<UUID, Long> held(final Player player) {
		return player.level().isClientSide() ? HELD_HERE : HELD_WORLD;
	}

	/**
	 * Could the rain hold this player up right now? Riptide on, out in the rain, out of the water, in your own shape (not
	 * gliding, flying on thrusters, riding or a ball), with the energy for it where powers cost energy.
	 */
	public static boolean mayRainSwim(final Player player) {
		if (player.isInWater() || player.isPassenger() || player.isFallFlying() || player.getAbilities().flying || player.isAutoSpinAttack()
			|| player.isSpectator()) {
			return false;
		}
		final NanoForm form = NanoAttachments.get(player).form();
		// (out of energy, where powers cost it, you just fall)
		return form == NanoForm.HUMAN && on(player) && inRain(player) && EnergyRules.affords(player, nanotechbody.water.WaterRules.RAIN_SWIM_COST);
	}

	/** The rain takes hold of you (Control + Space in the rain; see NanoInput, and on the world's side the RAIN_SWIM action). */
	public static void hold(final Player player) {
		letGoSet(player).remove(player.getUUID());
		held(player).put(player.getUUID(), player.level().getGameTime());
	}

	/** (1.30.0) Those the rain let go of in the air (two quick jumps: see NanoInput.rainTakeOff), until they land: here and in the world. */
	private static final java.util.Set<UUID> LET_GO_HERE = java.util.concurrent.ConcurrentHashMap.newKeySet();
	private static final java.util.Set<UUID> LET_GO_WORLD = java.util.concurrent.ConcurrentHashMap.newKeySet();

	private static java.util.Set<UUID> letGoSet(final Player player) {
		return player.level().isClientSide() ? LET_GO_HERE : LET_GO_WORLD;
	}

	/**
	 * (1.30.0) The rain lets go of you (two quick jumps in it: the thrusters or the glider take you instead), and won't take
	 * hold again by itself (sprinting through it) until you've landed.
	 */
	public static void letGo(final Player player) {
		held(player).remove(player.getUUID());
		letGoSet(player).add(player.getUUID());
	}

	/** Let go of in the air and not landed since? (Landing, or water, clears it.) */
	private static boolean lettingGo(final Player player) {
		final java.util.Set<UUID> set = letGoSet(player);
		if (!set.contains(player.getUUID())) {
			return false;
		}
		if (player.onGround() || player.isInWater()) {
			set.remove(player.getUUID());
			return false;
		}
		return true;
	}

	/**
	 * Swimming through the rain: once the rain holds you (Control + Space in it, or sprinting off the ground in it), it
	 * keeps holding you until you land, go into water, leave the rain, change shape or run out of energy.
	 */
	public static boolean airSwimming(final Player player) {
		final Map<UUID, Long> held = held(player);
		final Long since = held.get(player.getUUID());
		if (since == null) {
			// (sprinting off the ground in the rain still swims, as it always has)
			if (player.isSprinting() && !player.onGround() && mayRainSwim(player) && !lettingGo(player)) {
				hold(player);
				return true;
			}
			return false;
		}
		final long age = player.level().getGameTime() - since;
		if (age < 0 || !mayRainSwim(player) || player.onGround() && age > HOLD_GRACE) {
			held.remove(player.getUUID());
			return false;
		}
		return !player.onGround();
	}

	/**
	 * One tick of swimming through the rain, eased toward from the speed you have ({@code now}): W swims where you look
	 * (the sideways keys steer a little); without it you tread the rain, sinking slowly, and the keys drift you a little.
	 * Space ({@code up}) rises, crouch ({@code down}) dives, the way they do in water.
	 */
	public static Vec3 airSwim(final Player player, final Vec3 input, final Vec3 now, final boolean up, final boolean down) {
		final Vec3 look = player.getViewVector(1.0F);
		final float yaw = player.getYRot() * Mth.DEG_TO_RAD;
		final Vec3 left = new Vec3(Mth.cos(yaw), 0.0, Mth.sin(yaw));
		Vec3 target;
		if (input.z > 0.0) {
			target = look.add(left.scale(input.x * 0.4)).normalize().scale(AIR_SWIM);
		} else {
			final Vec3 flat = new Vec3(look.x, 0.0, look.z);
			final Vec3 back = flat.lengthSqr() > 1.0E-4 ? flat.normalize().scale(input.z * 0.08) : Vec3.ZERO;
			target = left.scale(input.x * 0.1).add(back).add(0.0, -AIR_SINK, 0.0);
		}
		if (up && !down) {
			target = new Vec3(target.x, Math.max(target.y, 0.0) + AIR_RISE, target.z);
		} else if (down && !up) {
			target = new Vec3(target.x, Math.min(target.y, 0.0) - AIR_DIVE, target.z);
		}
		return now.add(target.subtract(now).scale(AIR_FOLLOW));
	}

	/** Swimming underwater with Riptide on (the game's own swimming: sprinting in water). */
	public static boolean fastSwim(final Player player) {
		return player.isSwimming() && player.isInWater() && on(player);
	}

	/** One tick of swimming with Riptide: faster along your look. */
	public static Vec3 waterSwim(final Player player, final Vec3 now) {
		final Vec3 target = player.getViewVector(1.0F).scale(WATER_SWIM);
		return now.add(target.subtract(now).scale(WATER_FOLLOW));
	}

	// ------------------------------------------------------------------ the dolphin leap

	/** Players leaping out of the water right now: the tick each leap began (on each side: your game, and the world). */
	private static final Map<UUID, Long> LEAPING = new HashMap<>();

	/**
	 * Should this tick's swim (just worked out: {@code now}) leap out of the water? Swimming fast with Riptide, looking
	 * up, the head just out of the water.
	 */
	public static boolean leapsNow(final Player player, final Vec3 now) {
		if (!player.isSwimming() || !on(player) || player.isEyeInFluid(FluidTags.WATER) || player.getViewVector(1.0F).y < LEAP_LOOK
			|| now.length() < LEAP_SPEED) {
			return false;
		}
		final Long began = LEAPING.get(player.getUUID());
		return began == null || player.level().getGameTime() - began >= LEAP_GAP;
	}

	/** The leap's push: up out of the water and on along the way you were going. */
	public static Vec3 leap(final Vec3 now) {
		return new Vec3(now.x * LEAP_FORWARD, Math.max(now.y, LEAP_UP), now.z * LEAP_FORWARD);
	}

	/** A leap began (here: your game; or the world, told by it). */
	public static void leapt(final Player player) {
		LEAPING.put(player.getUUID(), player.level().getGameTime());
	}

	/** Is this player in a dolphin leap (in the air after leaping out, not back in the water or on the ground yet)? */
	public static boolean leaping(final Player player) {
		final Long began = LEAPING.get(player.getUUID());
		if (began == null) {
			return false;
		}
		final long since = player.level().getGameTime() - began;
		if (since > 2 && (player.isInWater() || player.onGround()) || since > LEAP_MAX || since < 0) {
			LEAPING.remove(player.getUUID());
			return false;
		}
		return true;
	}

	/** Gone (logged out): forget them. */
	public static void forget(final Player player) {
		LEAPING.remove(player.getUUID());
		held(player).remove(player.getUUID());
		letGoSet(player).remove(player.getUUID());
	}

	/** Should this player be posed swimming (through the rain, or leaping like a dolphin)? */
	public static boolean swimPose(final Player player) {
		return !player.isInWater() && (airSwimming(player) || leaping(player));
	}
}
