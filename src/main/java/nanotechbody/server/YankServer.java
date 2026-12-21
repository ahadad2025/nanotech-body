package nanotechbody.server;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import nanotechbody.NanoSounds;
import nanotechbody.NanotechBody;
import nanotechbody.Txt;
import nanotechbody.form.EnergyRules;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.form.NanoForm;
import nanotechbody.form.NanoState;
import nanotechbody.form.YankRules;
import nanotechbody.net.NanoPayloads;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * The world's side of the grapple arm on a mob (see {@link YankRules}): it checks the grab (in reach, in plain sight,
 * a mob the arm may take), tells everyone so they see the arm go out, and reels the mob in to just in front of you,
 * quick while it's far and slowing as it gets close, a little up off the ground so it clears bumps on the way. It's
 * set down gently: no fall damage from the trip. A hostile mob takes a little damage the whole time the hand holds it.
 */
public final class YankServer {
	private YankServer() {
	}

	/** A pull in progress. */
	private static final class Run {
		final int target;
		final long start;
		int ticks;
		/** How fast it's moving the mob (follows the pull smoothly, so it doesn't jerk). */
		Vec3 speed = Vec3.ZERO;
		/** The closest it's been to the spot, and how many ticks since it last got closer (stuck behind something?). */
		double best = Double.MAX_VALUE;
		int stuck;
		/** How many times the hand has hurt the mob (a hostile one: see YankRules.hostile). */
		int squeezes;

		Run(final int target, final long start) {
			this.target = target;
			this.start = start;
		}
	}

	private static final Map<UUID, Run> RUNS = new HashMap<>();

	public static void init() {
		ServerPlayNetworking.registerGlobalReceiver(NanoPayloads.Yank.TYPE, (payload, context) -> start(context.player(), payload.entityId()));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> RUNS.remove(handler.getPlayer().getUUID()));
	}

	/**
	 * Is this player's arm free to grab a mob (the forms the grapple arm works in, but not while it's reeling you in)? In
	 * water too (1.30.1): a squid or a drowned is grabbed and pulled to you like anything else.
	 */
	private static boolean free(final ServerPlayer player, final NanoState state) {
		final NanoForm form = state.form();
		return state.feature(NanoFeatures.GRAPPLE) && !player.isSpectator() && !player.isPassenger() && !player.getAbilities().flying
			&& player.isAlive()
			&& (form == NanoForm.HUMAN || form == NanoForm.GLIDER || form == NanoForm.THRUST || form == NanoForm.CLIMB);
	}

	private static void start(final ServerPlayer player, final int entityId) {
		final NanoState state = NanoAttachments.get(player);
		if (!free(player, state) || RUNS.containsKey(player.getUUID())) {
			return;
		}
		final Entity target = player.level().getEntity(entityId);
		if (target == null || !YankRules.grabbable(target, player)) {
			return;
		}
		final double distance = player.getEyePosition().distanceTo(target.getBoundingBox().getCenter());
		if (distance < 2.0 || distance > YankRules.range() + 2.0 || !player.hasLineOfSight(target)) {
			return;
		}
		if (!NanoServer.spend(player, EnergyRules.GRAPPLE)) {
			return;
		}
		if (target instanceof nanotechbody.bloom.Lurker lurker) {
			// (1.25.0) grabbed in its sleep, a Lurker wakes (it would have stayed rooted to its block)
			lurker.wakeUp(player);
		}
		final long now = player.level().getGameTime();
		final Run run = new Run(entityId, now);
		run.speed = target.getDeltaMovement();
		RUNS.put(player.getUUID(), run);
		arm(player, entityId, now);
		sound(player, player.position(), NanoSounds.GRAPPLE_SHOOT, 0.8F);
		NanotechBody.event("{} grabbed a {} with the grapple arm", player.getName().getString(), target.getType().getDescription().getString());
	}

	/** Every tick, for every player: a pull in progress goes on (or ends). */
	public static void tick(final ServerPlayer player) {
		final Run run = RUNS.get(player.getUUID());
		if (run == null) {
			return;
		}
		run.ticks++;
		final Entity target = player.level().getEntity(run.target);
		if (target == null || !target.isAlive() || !free(player, NanoAttachments.get(player)) || !YankRules.grabbable(target, player)
			|| run.ticks > YankRules.timeout() || player.distanceTo(target) > YankRules.range() + 8.0) {
			end(player, run, target, false);
			return;
		}
		if (run.ticks < YankRules.SHOOT) {
			return; // the arm is still on its way out
		}
		if (run.ticks == YankRules.SHOOT) {
			// the hand grabs hold: a clank where it grabbed
			sound(player, target.getBoundingBox().getCenter(), NanoSounds.GRAPPLE_LATCH, 0.9F);
		}
		if (YankRules.squeezes(run.ticks) && target instanceof LivingEntity living && YankRules.hostile(target, player)) {
			// the hand squeezes: a hostile mob takes a little damage the whole time it's held (no knockback: the hand has it)
			final Vec3 motion = living.getDeltaMovement();
			if (living.hurtServer(player.level(), nanotechbody.NanoDamage.of(player.level(), nanotechbody.NanoDamage.GRAPPLE_SQUEEZE, null, player), YankRules.SQUEEZE_DAMAGE)) {
				run.squeezes++;
				living.setDeltaMovement(motion);
			}
			if (!living.isAlive()) {
				end(player, run, living, false);
				return;
			}
		}
		final double give = YankRules.give(target);
		if (give < 0.05) {
			// too big or too heavy to move: the hand holds on for a moment, then lets go
			if (run.ticks >= YankRules.SHOOT + YankRules.TUG) {
				player.sendOverlayMessage(Txt.t("nano_server.too_heavy", "Too heavy to pull"));
				end(player, run, target, false);
			}
			return;
		}
		final Vec3 spot = YankRules.spot(player);
		final Vec3 to = spot.subtract(target.position());
		final double distance = to.length();
		if (distance < YankRules.ARRIVE) {
			end(player, run, target, true);
			return;
		}
		if (distance < run.best - 0.05) {
			run.best = distance;
			run.stuck = 0;
		} else if (++run.stuck > 10) {
			end(player, run, target, false); // something's in the way
			return;
		}
		// quick while it's far, slowing for the last few blocks; a little lift while it's still out there clears bumps
		final double speed = Math.min(YankRules.REEL, 0.12 + distance * 0.18) * give;
		Vec3 want = to.scale(speed / distance);
		if (distance > 2.5) {
			want = want.add(0.0, 0.1 * give, 0.0);
		}
		run.speed = run.speed.add(want.subtract(run.speed).scale(0.5));
		target.setDeltaMovement(run.speed);
		target.syncVelocity = true; // (sent to whoever it is too: a player moves themselves)
		target.resetFallDistance();
	}

	/** The arm lets go (it got the mob here, it gave up, or you can't hold it any more). */
	private static void end(final ServerPlayer player, final Run run, final Entity target, final boolean arrived) {
		RUNS.remove(player.getUUID());
		if (target != null && target.isAlive()) {
			// set down gently where it is (most of its speed gone, nothing left over to fall from)
			if (run.ticks > YankRules.SHOOT) {
				target.setDeltaMovement(target.getDeltaMovement().scale(arrived ? 0.15 : 0.4));
				target.syncVelocity = true;
			}
			target.resetFallDistance();
		}
		arm(player, -1, player.level().getGameTime());
		if (run.ticks > YankRules.SHOOT && player.isAlive()) {
			sound(player, player.position(), NanoSounds.GRAPPLE_RELEASE, 0.7F);
		}
	}

	/** Tells everyone near (and the player) what the arm has hold of now, so they see it go out and pull. */
	private static void arm(final ServerPlayer player, final int entityId, final long start) {
		final NanoPayloads.YankArm arm = new NanoPayloads.YankArm(player.getId(), entityId, start);
		final Set<ServerPlayer> watchers = new HashSet<>(PlayerLookup.tracking(player));
		watchers.add(player);
		for (ServerPlayer watcher : watchers) {
			if (ServerPlayNetworking.canSend(watcher, NanoPayloads.YankArm.TYPE)) {
				ServerPlayNetworking.send(watcher, arm);
			}
		}
	}

	private static void sound(final ServerPlayer player, final Vec3 at, final SoundEvent sound, final float volume) {
		player.level().playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, 0.95F + player.getRandom().nextFloat() * 0.1F);
	}

	/** Is this player's arm reeling a mob in right now (tests)? */
	public static boolean pulling(final ServerPlayer player) {
		return RUNS.containsKey(player.getUUID());
	}

	/** How many times the hand has hurt the mob it's holding now (tests), or -1 if it isn't holding one. */
	public static int squeezes(final ServerPlayer player) {
		final Run run = RUNS.get(player.getUUID());
		return run == null ? -1 : run.squeezes;
	}
}
