package nanotechbody.server;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import nanotechbody.form.EnergyRules;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.net.NanoPayloads;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;

/**
 * A moment of lava protection (1.13.0): fall into lava with nanites in you (the switch on, and at least {@link #LEAST}
 * energy) and your cubes harden into a glowing shell for up to {@link #LONGEST} ticks. It comes up the moment the lava first
 * touches you, so not even that first burn gets through. Inside it lava and fire do you no harm, and it shoves you up and
 * back toward where you last stood (or the nearest bank); it costs {@link #COST} energy a second and cracks when that runs
 * out (then lava hurts as usual). Once out, your cubes smother the flames. Then it needs {@link #COOLDOWN} ticks before it
 * can come back: it saves you from a slip, not a swim.
 */
public final class LavaShellServer {
	private LavaShellServer() {
	}

	public static final float LEAST = 15.0F;
	public static final float COST = 15.0F;
	public static final int LONGEST = 40;
	public static final int COOLDOWN = 600;
	/** In the air when its time's up: this much longer (ticks). On firm ground: down after this many. */
	private static final int IN_THE_AIR = 20;
	/** (1.33.8) As long as it's taking you to a bank, it holds on for as much longer (on a slow computer, two seconds can be over halfway there). */
	private static final int ON_THE_WAY = 60;
	private static final int STAND = 10;
	/** How far the shell looks for a bank when it doesn't know where you last stood (blocks). */
	private static final int BANK = 6;

	/** Shells up now: until when (game time). */
	private static final Map<UUID, Long> SHELLS = new HashMap<>();
	/** Where each shell is pushing its player (none: straight up). */
	private static final Map<UUID, Vec3> TOWARD = new HashMap<>();
	/** When each player's shell can come back (game time). */
	private static final Map<UUID, Long> COOL = new HashMap<>();
	/** Where each player last stood out of lava. */
	private static final Map<UUID, Vec3> SAFE = new HashMap<>();
	/** The same, with no lava right beside. */
	private static final Map<UUID, Vec3> INLAND = new HashMap<>();
	/** How long each one has stood still on firm ground with the shell still up (ticks). */
	private static final Map<UUID, Integer> STOOD = new HashMap<>();
	/** Who's being held off the lava they were walking back into: which way, and until when. */
	private static final Map<UUID, Held> HELD = new HashMap<>();

	private record Held(double x, double z, long until) {
	}
	/** How fast each one's going up or down in the air (blocks a tick), while the shell carries them. */
	private static final Map<UUID, Double> RISE = new HashMap<>();

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(LavaShellServer::tick);
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			if (!(entity instanceof ServerPlayer player) || !source.is(DamageTypeTags.IS_FIRE)) {
				return true;
			}
			if (SHELLS.containsKey(player.getUUID())) {
				return false;
			}
			// the lava's first touch: the shell comes up now, before it burns
			return !((player.isInLava() || source.is(net.minecraft.world.damagesource.DamageTypes.LAVA)) && start(player));
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			SHELLS.remove(handler.player.getUUID());
			TOWARD.remove(handler.player.getUUID());
			SAFE.remove(handler.player.getUUID());
			INLAND.remove(handler.player.getUUID());
			STOOD.remove(handler.player.getUUID());
			HELD.remove(handler.player.getUUID());
			RISE.remove(handler.player.getUUID());
		});
	}

	/** Is this player's shell up right now? */
	public static boolean up(final ServerPlayer player) {
		return SHELLS.containsKey(player.getUUID());
	}

	/** Forgets the wait (for tests). */
	public static void forgetWait(final ServerPlayer player) {
		COOL.remove(player.getUUID());
	}

	/** Brings the shell up if it can: the switch on, enough energy, not waiting, and no other protection from fire. */
	private static boolean start(final ServerPlayer player) {
		final UUID id = player.getUUID();
		final long now = player.level().getGameTime();
		final Long cool = COOL.get(id);
		if (SHELLS.containsKey(id) || player.isSpectator() || player.isCreative() || !player.isAlive() || cool != null && now < cool
			|| player.hasEffect(MobEffects.FIRE_RESISTANCE) || !NanoAttachments.get(player).feature(NanoFeatures.LAVA_SHELL)
			|| !EnergyRules.affords(player, LEAST)
			|| player.isInvulnerableTo((ServerLevel) player.level(), player.level().damageSources().lava())) { // (1.33.8) (a world where fire harms nobody: nothing to keep off you)
			return false;
		}
		SHELLS.put(id, now + LONGEST);
		STOOD.remove(id);
		final Vec3 inland = INLAND.get(id);
		final Vec3 safe = firm(player, inland) && inland.distanceToSqr(player.position()) < 5.0 * 5.0 ? stepBack(player, inland) : firm(player, SAFE.get(id)) ? stepBack(player, SAFE.get(id)) : null; // (1.33.8) (dug away under you: to the nearest bank instead)
		if (safe != null && safe.distanceToSqr(player.position()) < 24.0 * 24.0) {
			TOWARD.put(id, safe);
		} else if (player.level() instanceof ServerLevel level) {
			final BlockPos bank = CocoonServer.bank(level, player.blockPosition(), BANK);
			if (bank != null) {
				TOWARD.put(id, Vec3.atBottomCenterOf(bank));
			} else {
				TOWARD.remove(id);
			}
		}
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.LAVA_EXTINGUISH, SoundSource.PLAYERS, 1.0F, 0.8F);
		tell(player, NanoPayloads.LavaShell.UP); // ("Your nanites took the heat", in the corner)
		push(player, true);
		nanotechbody.NanotechBody.event("[nanotech] {}'s lava shell came up at {}", player.getName().getString(), player.blockPosition().toShortString());
		return true;
	}

	private static void tick(final MinecraftServer server) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			final UUID id = player.getUUID();
			final long now = player.level().getGameTime();
			final Long until = SHELLS.get(id);
			if (until != null) {
				// up: it pays its way, and shoves you out and on to the bank. It stays up until you stand there (1.33.2: it used to
				// end over the bank, in the air, and you fell back in without it): in the air a second longer than its time
				final boolean lava = player.isInLava();
				final boolean ground = !lava && player.onGround();
				Held held = ground ? HELD.get(id) : null;
				if (ground && (held == null || now > held.until)) {
					held = walksIn(player, now); // (the key still held: no straight back in, for as long as it's up)
				}
				if (now > until + (ground ? 0 : TOWARD.containsKey(id) ? ON_THE_WAY : lava ? 0 : IN_THE_AIR) || (!ground || held != null) && !NanoServer.drain(player, COST / 20.0F)) {
					end(player, now <= until);
				} else if (lava) {
					STOOD.remove(id);
					HELD.remove(id);
					push(player, true);
				} else if (!ground) {
					HELD.remove(id);
					push(player, false);
				} else if (held != null) {
					RISE.remove(id);
					STOOD.remove(id);
					HELD.put(id, held);
					move(player, new Vec3(held.x, player.getDeltaMovement().y, held.z));
				} else if (!resting(player)) {
					STOOD.remove(id);
				} else if (STOOD.merge(id, 1, Integer::sum) >= STAND) {
					end(player, false);
				}
				continue;
			}
			if (player.isInLava()) {
				start(player);
			} else if (player.onGround() && !player.isOnFire()) {
				SAFE.put(id, player.position());
				if (!byLava(player)) {
					INLAND.put(id, player.position());
				}
			}
		}
	}

	/** (1.33.8) Is there still firm ground at that spot, and room for you (it wasn't dug away, and there's no lava there by now)? */
	private static boolean firm(final ServerPlayer player, final Vec3 spot) {
		if (spot == null || spot.distanceToSqr(player.position()) > 24.0 * 24.0) {
			return false;
		}
		final net.minecraft.world.phys.AABB there = player.getBoundingBox().move(spot.subtract(player.position())).deflate(0.01);
		return player.level().noCollision(player, there) && !player.level().containsAnyLiquid(there) && !player.level().noCollision(player, there.move(0.0, -0.2, 0.0));
	}

	/** That spot at the lava's edge, or a step farther from the lava, if there's firm ground there. */
	private static Vec3 stepBack(final ServerPlayer player, final Vec3 from) {
		if (from == null) {
			return null;
		}
		final Vec3 way = new Vec3(from.x - player.getX(), 0.0, from.z - player.getZ());
		if (way.lengthSqr() < 1.0E-4) {
			return from;
		}
		final Vec3 back = from.add(way.normalize());
		final BlockPos at = BlockPos.containing(back.x, back.y + 0.1, back.z);
		return free(player, at) && free(player, at.above()) && !free(player, at.below()) && player.level().getFluidState(at.below()).isEmpty() ? back : from;
	}

	private static boolean free(final ServerPlayer player, final BlockPos at) {
		return player.level().getFluidState(at).isEmpty() && player.level().getBlockState(at).getCollisionShape(player.level(), at).isEmpty();
	}

	/** Is there lava right beside this player (or just below)? */
	private static boolean byLava(final ServerPlayer player) {
		final BlockPos at = player.blockPosition();
		for (BlockPos pos : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 0, 1))) {
			if (player.level().getFluidState(pos).is(net.minecraft.tags.FluidTags.LAVA)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Back toward where you last stood out of the lava: up out of it (and on up to the bank's height, out of a pit), then in
	 * an arc over to the bank, with a hop off the air when it's farther than that. With nowhere known, the way's your own.
	 */
	private static void push(final ServerPlayer player, final boolean up) {
		final UUID id = player.getUUID();
		final Vec3 toward = TOWARD.get(id);
		final Vec3 going = player.getKnownMovement();
		Vec3 back = toward == null ? going : Vec3.ZERO;
		boolean low = up;
		if (toward != null) {
			final Vec3 way = new Vec3(toward.x - player.getX(), 0.0, toward.z - player.getZ());
			if (way.lengthSqr() > 1.0E-4) {
				back = way.normalize().scale(Math.min(0.32, way.length() * 0.5));
			}
			low |= player.getY() < toward.y + 0.2 && free(player, BlockPos.containing(player.getX(), player.getY() - 0.6, player.getZ()));
		}
		// (its own fall, tick by tick: what the player's game last said is a moment old, and with that they'd rise and rise)
		final double rise = low ? 0.42 : (RISE.getOrDefault(id, going.y) - 0.08) * 0.98;
		RISE.put(id, rise);
		move(player, new Vec3(back.x, rise, back.z));
	}

	private static void move(final ServerPlayer player, final Vec3 movement) {
		player.setDeltaMovement(movement);
		player.needsSync = true;
		player.syncVelocity = true; // (a player moves themselves: this is what sends it to their own game)
		player.fallDistance = 0.0F;
	}

	private static boolean resting(final ServerPlayer player) {
		final Vec3 going = player.getKnownMovement();
		return going.x * going.x + going.z * going.z < 0.03 * 0.03;
	}

	/** About to walk into lava from where they stand? Then it holds against that for a moment (null: they aren't). */
	private static Held walksIn(final ServerPlayer player, final long now) {
		final Vec3 going = player.getKnownMovement();
		final double speed = Math.sqrt(going.x * going.x + going.z * going.z);
		if (speed < 0.03) {
			return null;
		}
		for (double ahead = 0.3; ahead < 1.3; ahead += 0.2) {
			BlockPos at = BlockPos.containing(player.getX() + going.x / speed * ahead, player.getY() + 0.1, player.getZ() + going.z / speed * ahead);
			for (int down = 0; down < 5; down++, at = at.below()) {
				if (player.level().getFluidState(at).is(net.minecraft.tags.FluidTags.LAVA)) {
					final double hold = (speed > 0.23 ? 0.16 : 0.13) / speed; // (as much as a step gives you, running or walking)
					return new Held(-going.x * hold, -going.z * hold, now + 8L);
				}
				if (!player.level().getBlockState(at).getCollisionShape(player.level(), at).isEmpty()) {
					if (down == 0) {
						return null;
					}
					break;
				}
			}
		}
		return null;
	}

	/** The shell comes down: run out (cracked: energy gone) or done; then the wait. */
	private static void end(final ServerPlayer player, final boolean cracked) {
		SHELLS.remove(player.getUUID());
		HELD.remove(player.getUUID());
		RISE.remove(player.getUUID());
		TOWARD.remove(player.getUUID());
		COOL.put(player.getUUID(), player.level().getGameTime() + COOLDOWN);
		if (!player.isInLava()) {
			player.clearFire(); // (your cubes smother the flames)
		}
		if (cracked) {
			player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SHIELD_BREAK.value(), SoundSource.PLAYERS, 1.0F, 0.8F);
		}
		tell(player, cracked ? NanoPayloads.LavaShell.CRACKED : NanoPayloads.LavaShell.DOWN);
	}

	/** The glowing shell, for you and everyone who can see you. */
	private static void tell(final ServerPlayer player, final int state) {
		final NanoPayloads.LavaShell shell = new NanoPayloads.LavaShell(player.getId(), state);
		final Set<ServerPlayer> watchers = new HashSet<>(PlayerLookup.tracking(player));
		watchers.add(player);
		for (ServerPlayer watcher : watchers) {
			if (ServerPlayNetworking.canSend(watcher, NanoPayloads.LavaShell.TYPE)) {
				ServerPlayNetworking.send(watcher, shell);
			}
		}
	}
}
