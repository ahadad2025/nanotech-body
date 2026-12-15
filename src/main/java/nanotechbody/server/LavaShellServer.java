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
			return !(player.isInLava() && start(player));
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			SHELLS.remove(handler.player.getUUID());
			TOWARD.remove(handler.player.getUUID());
			SAFE.remove(handler.player.getUUID());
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
			|| !EnergyRules.affords(player, LEAST)) {
			return false;
		}
		SHELLS.put(id, now + LONGEST);
		final Vec3 safe = SAFE.get(id);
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
				// up: it pays its way, and shoves you out (and on over the lava to the bank, if you come out above it)
				if (now > until || !NanoServer.drain(player, COST / 20.0F)) {
					end(player, now <= until);
				} else if (player.isInLava()) {
					push(player, true);
				} else if (!player.onGround() && overLava(player)) {
					push(player, false);
				} else {
					end(player, false);
				}
				continue;
			}
			if (player.isInLava()) {
				start(player); // (in case nothing has burnt yet)
			} else if (player.onGround() && !player.isOnFire()) {
				SAFE.put(id, player.position());
			}
		}
	}

	/** Is there lava under this player (before anything solid, a few blocks down)? */
	private static boolean overLava(final ServerPlayer player) {
		final BlockPos.MutableBlockPos pos = player.blockPosition().mutable();
		for (int down = 0; down < 6; down++, pos.move(net.minecraft.core.Direction.DOWN)) {
			if (player.level().getFluidState(pos).is(net.minecraft.tags.FluidTags.LAVA)) {
				return true;
			}
			if (!player.level().getBlockState(pos).getCollisionShape(player.level(), pos).isEmpty()) {
				return false;
			}
		}
		return false;
	}

	/**
	 * Back toward where you last stood out of the lava (straight up when there's nowhere known): in the lava, up and back;
	 * above it, on over it as you fall.
	 */
	private static void push(final ServerPlayer player, final boolean up) {
		final Vec3 toward = TOWARD.get(player.getUUID());
		Vec3 back = Vec3.ZERO;
		if (toward != null) {
			final Vec3 way = new Vec3(toward.x - player.getX(), 0.0, toward.z - player.getZ());
			if (way.lengthSqr() > 1.0E-4) {
				back = way.normalize().scale(Math.min(0.32, way.length() * 0.5));
			}
		}
		player.setDeltaMovement(back.x, up ? 0.42 : player.getKnownMovement().y, back.z);
		player.needsSync = true;
		player.syncVelocity = true; // (a player moves themselves: this is what sends it to their own game)
		player.fallDistance = 0.0F;
	}

	/** The shell comes down: run out (cracked: energy gone) or done; then the wait. */
	private static void end(final ServerPlayer player, final boolean cracked) {
		SHELLS.remove(player.getUUID());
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
