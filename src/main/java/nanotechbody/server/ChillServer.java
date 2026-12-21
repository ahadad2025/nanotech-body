package nanotechbody.server;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import nanotechbody.NanotechBody;
import nanotechbody.Txt;
import nanotechbody.form.ChillRules;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoState;
import nanotechbody.form.WorldPowers;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * The chill (see ChillRules), on the world's side: cold hitting a nanite body, the chill wearing off, and warmth or a
 * jolt ending it early. While it lasts, the body's state says so (NanoState.chillEnds): that's what stops the powers,
 * on both sides, and what each player's game draws (the frost on the cubes, the snowflake by the hotbar).
 */
public final class ChillServer {
	private ChillServer() {
	}

	/** Per player: how many chills in the current run, and when the last one started (game tick). */
	private static final Map<UUID, long[]> RUNS = new HashMap<>();
	/** Per player: when they were last told it's too cold (so trying again and again doesn't flood the screen). */
	private static final Map<UUID, Long> TOLD = new HashMap<>();

	/** Can cold get to this player's nanites (a nanite body, in a world that has the chill on, not in creative)? */
	private static boolean coldable(final ServerPlayer player) {
		return !WorldPowers.noChill && NanoAttachments.get(player).absorbed() && !player.isCreative() && !player.isSpectator();
	}

	/** A cold hit (a snowball, an ice ball, a Stray's arrow, a Frostbite's freezing touch): this player's nanites chill. */
	public static void chill(final ServerPlayer player, final String what) {
		if (!coldable(player)) {
			return;
		}
		final long now = player.level().getGameTime();
		final long[] run = RUNS.computeIfAbsent(player.getUUID(), id -> new long[] {-1L, Long.MIN_VALUE / 2});
		// right after another chill, a shorter one; a while unhit, a full one again
		run[0] = now - run[1] > ChillRules.CHAIN_RESET ? 0 : run[0] + 1;
		run[1] = now;
		hold(player, now + ChillRules.length((int) run[0]), what);
	}

	/** Keeps this player chilled until at least {@code until} (a longer chill already on stays as it is). */
	private static void hold(final ServerPlayer player, final long until, final String what) {
		final NanoState state = NanoAttachments.get(player);
		if (state.chilled() && state.chillEnds() >= until) {
			return;
		}
		final boolean fresh = !state.chilled();
		NanoState next = state.withChill(until);
		if (fresh) {
			next = ontoGlider(player, state, next);
		}
		// (1.30.1) a cold chill that lasts past a shake-loose is the cold from here on
		if (NanoAttachments.loose(player)) {
			player.setAttached(NanoAttachments.LOOSE, 0);
		}
		NanoServer.setForm(player, next);
		if (fresh) {
			final ServerLevel level = player.level();
			level.sendParticles(ParticleTypes.SNOWFLAKE, player.getX(), player.getY() + player.getBbHeight() * 0.55, player.getZ(), 26,
				player.getBbWidth() * 0.45, player.getBbHeight() * 0.3, player.getBbWidth() * 0.45, 0.02);
			level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_HURT_FREEZE, SoundSource.PLAYERS, 0.8F, 1.35F);
			level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BUCKET_FILL_POWDER_SNOW, SoundSource.PLAYERS, 0.9F, 1.2F);
			player.sendOverlayMessage(Txt.t("chill.chilled", "Chilled: your nanites are too cold to reshape").withStyle(ChatFormatting.AQUA));
			NanotechBody.event("[nanotech] {} was chilled by {} ({} ticks)", player.getName().getString(), what, until - level.getGameTime());
		}
	}

	/** Up in the air on thrusters or as the swarm when the nanites stop: the glider catches you (as when energy runs out). */
	private static NanoState ontoGlider(final ServerPlayer player, final NanoState state, final NanoState next) {
		final nanotechbody.form.NanoForm form = state.form();
		if ((form == nanotechbody.form.NanoForm.THRUST || form == nanotechbody.form.NanoForm.SWARM)
			&& state.feature(nanotechbody.form.NanoFeatures.GLIDER) && !player.onGround() && !player.isInWater() && !player.isPassenger()
			&& player.level().noCollision(player, player.getBoundingBox().expandTowards(0.0, -3.0, 0.0))) {
			player.resetFallDistance();
			player.startFallFlying();
			return next.withForm(nanotechbody.form.NanoForm.GLIDER);
		}
		return next;
	}

	/** (1.30.1) How long The Unbound's spear shakes a nanite body loose (ticks). */
	public static final int LOOSE_TICKS = 50;
	/** (Tests: how many times someone's been shaken loose.) */
	public static int loosened;

	/**
	 * (1.30.1) Hit by The Unbound's spear with nanites in: they shake loose, and for a moment can't hold a big shape. The
	 * same powers stop as in a chill (the shield wall comes down, thrusters cut out to the glider, the swarm, the ball, a
	 * giant or a tiny body go back), but it isn't the cold: it comes whatever the world's chill setting, and warmth, water
	 * or a big fall don't end it early. A longer chill already on keeps its length (it reads as shaken loose meanwhile).
	 */
	public static void loosen(final ServerPlayer player, final int ticks, final String what) {
		final NanoState state = NanoAttachments.get(player);
		if (!state.absorbed() || player.isCreative() || player.isSpectator()) {
			return;
		}
		final long until = player.level().getGameTime() + ticks;
		NanoState next = state.chilled() && state.chillEnds() >= until ? state : state.withChill(until);
		next = ontoGlider(player, state, next);
		player.setAttached(NanoAttachments.LOOSE, 1);
		NanoServer.setForm(player, next);
		loosened++;
		final ServerLevel level = player.level();
		final double y = player.getY() + player.getBbHeight() * 0.55;
		level.sendParticles(new net.minecraft.core.particles.DustParticleOptions(0x5CF2E8, 0.8F), player.getX(), y, player.getZ(), 30,
			player.getBbWidth() * 0.5, player.getBbHeight() * 0.35, player.getBbWidth() * 0.5, 0.15);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), y, player.getZ(), 12, player.getBbWidth() * 0.4, player.getBbHeight() * 0.3,
			player.getBbWidth() * 0.4, 0.2);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), nanotechbody.hive.HiveContent.SHAKEN_LOOSE, SoundSource.PLAYERS, 1.0F, 1.0F);
		player.sendOverlayMessage(Txt.t("chill.loose", "Shaken loose: no big shapes, no suit armor and no healing for a moment").withStyle(ChatFormatting.AQUA));
		NanotechBody.event("[nanotech] {} was shaken loose by {} ({} ticks)", player.getName().getString(), what, ticks);
	}

	/**
	 * Nanites taken in before they'd thawed (see NaniteChill): the rest of their chill, at the usual speed in you, from
	 * wherever they got to (warmth ends it early, as always).
	 */
	public static void fromNanites(final ServerPlayer player, final int ticks) {
		if (ticks <= 0 || !coldable(player)) {
			return;
		}
		hold(player, player.level().getGameTime() + ticks, "nanites taken in still chilled");
	}

	/** Warmed up (Medical Nanites, a kinetic charge let off, lava, fire, a big fall): the chill is over. */
	public static void warm(final ServerPlayer player, final String why) {
		final NanoState state = NanoAttachments.get(player);
		if (!state.chilled() || NanoAttachments.loose(player)) {
			return;
		}
		NanoServer.setForm(player, state.withChill(0L));
		final ServerLevel level = player.level();
		level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + player.getBbHeight() * 0.5, player.getZ(), 10,
			player.getBbWidth() * 0.4, player.getBbHeight() * 0.3, player.getBbWidth() * 0.4, 0.01);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.35F, 1.7F);
		NanotechBody.event("[nanotech] {} warmed up ({})", player.getName().getString(), why);
	}

	/** Every tick, for every player (before their powers): powder snow and freezing keep a chill on; warmth and water end it early. */
	public static void tick(final ServerPlayer player) {
		final NanoState state = NanoAttachments.get(player);
		final long now = player.level().getGameTime();
		// (1.30.1) shaken loose by The Unbound's spear: only time ends it (whatever the world's chill setting)
		if (NanoAttachments.loose(player)) {
			if (!state.chilled() || player.isCreative() || player.isSpectator()) {
				player.setAttached(NanoAttachments.LOOSE, 0);
			} else {
				if (now >= state.chillEnds()) {
					NanoServer.setForm(player, state.withChill(0L));
					player.setAttached(NanoAttachments.LOOSE, 0);
					player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.35F,
						2.0F);
				}
				return;
			}
		}
		if (!state.absorbed() || player.isCreative() || player.isSpectator() || WorldPowers.noChill) {
			// (nanites out: a chill they had went out with them, onto the item; creative, spectating or the chill off for
			// the world: no chill at all)
			if (state.chillEnds() != 0L) {
				NanoServer.setForm(player, state.withChill(0L));
			}
			return;
		}
		// in powder snow, or freezing (a Frostbite's touch, on 26.4): chilled for as long as it lasts, and a moment after
		if (player.isInPowderSnow || nanotechbody.Versions.freezing(player)) {
			hold(player, now + ChillRules.POWDER_SNOW, player.isInPowderSnow ? "powder snow" : "freezing");
		}
		final NanoState now2 = NanoAttachments.get(player);
		if (!now2.chilled()) {
			return;
		}
		if (player.isInLava() || player.isOnFire()) {
			warm(player, player.isInLava() ? "lava" : "fire");
			return;
		}
		if (player.isInWater() && now2.chillEnds() > now + ChillRules.WATER_LEFT) {
			NanoServer.setForm(player, now2.withChill(now + ChillRules.WATER_LEFT));
			return;
		}
		if (now >= now2.chillEnds()) {
			// worn off
			NanoServer.setForm(player, now2.withChill(0L));
			player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.35F, 2.0F);
		}
	}

	/** Landed from a fall this high: a big one shakes the cold off (a smaller one some of it). */
	public static void landed(final ServerPlayer player, final double fallDistance) {
		final NanoState state = NanoAttachments.get(player);
		if (!state.chilled() || NanoAttachments.loose(player)) {
			return;
		}
		final long now = player.level().getGameTime();
		final int left = (int) Math.max(0L, state.chillEnds() - now);
		final int after = ChillRules.afterFall(left, fallDistance);
		NanotechBody.event("[nanotech] {} landed chilled from {} blocks: {} ticks of chill left -> {}", player.getName().getString(),
			String.format(java.util.Locale.ROOT, "%.1f", fallDistance), left, after);
		if (after <= 0) {
			warm(player, "a fall");
		} else if (after < left) {
			NanoServer.setForm(player, state.withChill(now + after));
		}
	}

	/** A power this player tried was stopped by the cold: tell them (now and then, not every try). */
	public static void tooCold(final ServerPlayer player) {
		final long now = player.level().getGameTime();
		final Long last = TOLD.get(player.getUUID());
		if (last != null && now - last < 20L) {
			return;
		}
		TOLD.put(player.getUUID(), now);
		if (NanoAttachments.loose(player)) {
			player.sendOverlayMessage(Txt.t("chill.still_loose", "Still shaken loose!").withStyle(ChatFormatting.AQUA));
			return;
		}
		player.sendOverlayMessage(Txt.t("chill.too_cold", "Too cold to reshape!").withStyle(ChatFormatting.AQUA));
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_HURT_FREEZE, SoundSource.PLAYERS, 0.35F, 1.7F);
	}

	/** How many snowballs stack (16 in the plain game): they're what chills nanites, so they come by the stack. */
	public static final int SNOWBALL_STACK = 64;

	public static void init() {
		net.fabricmc.fabric.api.item.v1.DefaultItemComponentEvents.MODIFY.register(context -> context.modify(net.minecraft.world.item.Items.SNOWBALL,
			builder -> builder.set(net.minecraft.core.component.DataComponents.MAX_STACK_SIZE, SNOWBALL_STACK)));
		net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			RUNS.remove(handler.getPlayer().getUUID());
			TOLD.remove(handler.getPlayer().getUUID());
		});
	}
}
