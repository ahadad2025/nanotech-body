package nanotechbody.base;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import nanotechbody.Txt;
import nanotechbody.bloom.Lurker;
import nanotechbody.burnt.Cinder;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * What a dome switched on does: hostile mobs can't come in (pushed back at its walls and roof, and out of it when it
 * forms), shots from outside stop at it, nothing inside is hurt from outside, and only its owner and the players they
 * let in can break, place or use things inside it, or touch the animals, villagers and things standing there.
 */
public final class DomeGuard {
	private DomeGuard() {
	}

	/** Mobs from a spawner (a mob farm inside your base): they're yours to keep. */
	public static final String FROM_SPAWNER = "nanotech_spawner";
	private static final DustParticleOptions SPARK = new DustParticleOptions(0x5CF2E8, 1.0F);
	/** Who was last told they can't change things here, and when (once a second at most). */
	private static final Map<UUID, Integer> TOLD = new HashMap<>();
	/** The player the last "may not interact" was for this tick (the game then says "build height", we say why). */
	static @Nullable Player deniedNow;
	static int deniedAt = -1;

	public static void init() {
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			BaseLimits.current = BaseLimits.of(server);
			for (ServerLevel level : server.getAllLevels()) {
				Bases.get(level);
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			BaseLimits.current = BaseLimits.DEFAULT;
			Bases.forget();
			TOLD.clear();
			deniedNow = null;
		});
		ServerTickEvents.END_SERVER_TICK.register(DomeGuard::tick);
		ServerLivingEntityEvents.ALLOW_DAMAGE.register(DomeGuard::allowDamage);
		UseBlockCallback.EVENT.register(DomeGuard::useBlock);
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> useEntity(player, level, entity));
	}

	// ---------------------------------------------------------------- who's kept out

	/** Is this a hostile mob the dome keeps out (not one that's someone's: named, on a lead, riding, being cured, from a spawner)? */
	public static boolean kept(final Entity entity, final Dome dome) {
		if (!(entity instanceof Mob mob) || !(entity instanceof Enemy)) {
			return false;
		}
		if (mob.hasCustomName() || mob.isLeashed() || mob.isPassenger() || mob.entityTags().contains(FROM_SPAWNER)) {
			return false;
		}
		return !(mob instanceof net.minecraft.world.entity.monster.zombie.ZombieVillager villager && villager.isConverting());
	}

	// ---------------------------------------------------------------- every tick

	private static void tick(final MinecraftServer server) {
		for (ServerLevel level : server.getAllLevels()) {
			final Bases bases = Bases.loaded(level);
			if (bases == null) {
				continue;
			}
			if (server.getTickCount() % 100 == 0) {
				Rods.check(level);
			}
			for (Dome dome : bases.guarding()) {
				guard(level, dome, server.getTickCount());
			}
			BasePayloads.tick(level, bases);
		}
	}

	private static void guard(final ServerLevel level, final Dome dome, final int tick) {
		// shots: every tick (they're fast)
		for (Projectile shot : level.getEntitiesOfClass(Projectile.class, dome.box.inflate(8.0))) {
			if (shot.isRemoved() || Domes.friendly(shot, dome) || shot instanceof ThrownEnderpearl && shot.getOwner() instanceof Player) {
				continue;
			}
			final Vec3 at = shot.position();
			final boolean in = dome.contains(at);
			if (!in && dome.contains(at.add(shot.getDeltaMovement()))) {
				stop(level, dome, shot);
			} else if (in && shot.getOwner() != null && !dome.contains(shot.getOwner().position())) {
				// it appeared inside, sent from outside (a fireball let go just past the wall)
				stop(level, dome, shot);
			}
		}
		if (tick % 2 != 0) {
			return;
		}
		// hostile mobs: pushed back at the walls, and out if they're in
		for (Mob mob : level.getEntitiesOfClass(Mob.class, dome.box.inflate(3.0), mob -> mob instanceof Enemy)) {
			if (!kept(mob, dome)) {
				continue;
			}
			final Vec3 middle = mob.getBoundingBox().getCenter();
			if (dome.contains(middle) || dome.contains(mob.position())) {
				pushOut(level, dome, mob, false);
			} else {
				final Vec3 heading = mob.getDeltaMovement();
				final Vec3 next = middle.add(heading.x * 3.0, heading.y * 3.0, heading.z * 3.0);
				if (dome.contains(next) || dome.touches(mob.getBoundingBox().inflate(0.3))) {
					bounce(level, dome, mob, middle);
				}
			}
		}
	}

	/** A mob at the wall, heading in: it bounces back off it. */
	private static void bounce(final ServerLevel level, final Dome dome, final Mob mob, final Vec3 at) {
		final Vec3 out = dome.surfaceNormal(at);
		final Vec3 v = mob.getDeltaMovement();
		final double inward = v.dot(out);
		Vec3 now = inward < 0.0 ? v.subtract(out.scale(2.0 * inward)) : v;
		now = now.add(out.scale(0.12));
		mob.setDeltaMovement(now);
		mob.needsSync = true;
		if (mob.tickCount % 10 == 0) {
			ripple(level, dome, at, 0);
		}
	}

	/**
	 * A hostile mob is inside: out through the nearest wall (or up through the roof) to a free spot, or, if there's
	 * none (deep in the ground under the base), gone in a puff of nanites.
	 */
	static void pushOut(final ServerLevel level, final Dome dome, final Mob mob, final boolean quiet) {
		if (mob instanceof nanotechbody.bloom.Lurker lurker && nanotechbody.bloom.Lurker.disguised(lurker)) {
			// (1.25.0) a Lurker asleep inside a new dome is shoved awake, not carried out as a block of moss
			lurker.wakeUp(null);
		}

		if (mob instanceof Cinder cinder) {
			cinder.wake(null);
		}
		final Vec3 middle = mob.getBoundingBox().getCenter();
		final double half = mob.getBbWidth() / 2.0 + 0.7;
		final Vec3 out = dome.outward(middle);
		for (int step = 0; step <= 8; step++) {
			final Vec3 spot = dome.wayOut(middle, half + step);
			for (int dy : new int[] {0, 1, -1, 2, -2, 3}) {
				final Vec3 feet = new Vec3(spot.x, spot.y - mob.getBbHeight() / 2.0 + dy, spot.z);
				final AABB box = mob.getDimensions(mob.getPose()).makeBoundingBox(feet);
				if (!dome.touches(box) && level.noCollision(mob, box) && level.isLoaded(BlockPos.containing(feet))) {
					mob.teleportTo(feet.x, feet.y, feet.z);
					mob.setDeltaMovement(out.scale(0.35).add(0.0, 0.1, 0.0));
					mob.needsSync = true;
					mob.getNavigation().stop();
					if (!quiet) {
						ripple(level, dome, middle, 1);
					}
					return;
				}
			}
		}
		level.sendParticles(SPARK, middle.x, middle.y, middle.z, 24, mob.getBbWidth() / 2.0, mob.getBbHeight() / 2.0, mob.getBbWidth() / 2.0, 0.02);
		level.playSound(null, middle.x, middle.y, middle.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 0.8F, 0.6F);
		mob.discard();
	}

	/** A dome just went up: every hostile mob inside goes out. */
	static void clearOut(final ServerLevel level, final Dome dome) {
		for (Mob mob : level.getEntitiesOfClass(Mob.class, dome.box, mob -> mob instanceof Enemy)) {
			if (kept(mob, dome) && dome.contains(mob.getBoundingBox().getCenter())) {
				pushOut(level, dome, mob, true);
			}
		}
	}

	/** A shot from outside meets the dome: arrows bounce off and drop, everything else fizzles out. */
	private static void stop(final ServerLevel level, final Dome dome, final Projectile shot) {
		final Vec3 at = shot.position();
		ripple(level, dome, at, 2);
		level.sendParticles(SPARK, at.x, at.y, at.z, 10, 0.15, 0.15, 0.15, 0.02);
		if (shot instanceof AbstractArrow && !(shot.getOwner() instanceof Mob)) {
			// a player's arrow or trident: it bounces back off the wall, to land outside
			final Vec3 out = dome.surfaceNormal(at);
			final Vec3 v = shot.getDeltaMovement();
			shot.setDeltaMovement(v.subtract(out.scale(2.0 * Math.min(0.0, v.dot(out)))).scale(0.25));
			shot.setPos(at.add(out.scale(0.3)));
			shot.needsSync = true;
			return;
		}
		shot.discard();
	}

	/** A ripple on the dome where something met it (kind 0 a mob at the wall, 1 a mob put out, 2 a shot). */
	static void ripple(final ServerLevel level, final Dome dome, final Vec3 at, final int kind) {
		BasePayloads.ripple(level, at, kind);
		if (kind == 2) {
			level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 0.5F, 1.8F);
		}
	}

	// ---------------------------------------------------------------- damage

	private static boolean allowDamage(final LivingEntity victim, final DamageSource source, final float amount) {
		final Dome dome = Domes.guardAt(victim.level(), victim.getBoundingBox().getCenter());
		if (dome == null) {
			return true;
		}
		final Entity by = source.getEntity();
		// nothing inside is hurt by a hostile mob outside (a creeper's blast, a warden's boom, a shot that got through)
		if (by instanceof Enemy && by != victim && !dome.contains(by.getBoundingBox().getCenter())) {
			return false;
		}
		// ...or by a blast outside
		if (source.is(DamageTypeTags.IS_EXPLOSION) && source.getSourcePosition() != null && !dome.contains(source.getSourcePosition())) {
			return false;
		}
		// players who aren't let in can't hurt the animals, villagers, pets and armor stands inside
		if (by instanceof Player player && !(victim instanceof Player) && !(victim instanceof Enemy) && !Domes.trusted(player, dome)) {
			told(player, dome);
			return false;
		}
		return true;
	}

	// ---------------------------------------------------------------- using things

	/** Right-click on a block inside: only for players let in (on a game too, so nothing seems to happen first). */
	private static InteractionResult useBlock(final Player player, final Level level, final net.minecraft.world.InteractionHand hand,
		final BlockHitResult hit) {
		if (player.isSpectator()) {
			return InteractionResult.PASS;
		}
		final BlockPos pos = hit.getBlockPos();
		Dome dome = Domes.guardAt(level, pos);
		if (dome == null || Domes.trusted(player, dome)) {
			// where a block from the hand would go
			dome = Domes.guardAt(level, pos.relative(hit.getDirection()));
			if (dome == null || Domes.trusted(player, dome) || player.getItemInHand(hand).isEmpty()) {
				return InteractionResult.PASS;
			}
		}
		told(player, dome);
		return InteractionResult.FAIL;
	}

	/** Right-click on something inside (an item frame, an armor stand, an animal, a boat): only for players let in. Traders are fine. */
	private static InteractionResult useEntity(final Player player, final Level level, final Entity entity) {
		if (player.isSpectator() || entity instanceof Player || entity instanceof AbstractVillager || entity instanceof Enemy) {
			return InteractionResult.PASS;
		}
		final Dome dome = Domes.guardAt(level, entity.getBoundingBox().getCenter());
		if (dome == null || Domes.trusted(player, dome)) {
			return InteractionResult.PASS;
		}
		told(player, dome);
		return InteractionResult.FAIL;
	}

	/** For the game's own "may this player change this block" (Level.mayInteract): false inside a dome they're not let into. */
	public static boolean mayChange(final Player player, final ServerLevel level, final BlockPos pos) {
		final Dome dome = Domes.guardAt(level, pos);
		if (dome == null || Domes.trusted(player, dome)) {
			return true;
		}
		deniedNow = player;
		deniedAt = level.getServer().getTickCount();
		told(player, dome);
		return false;
	}

	/** "This is so-and-so's base", once a second at most (on a game, only what the server says). */
	static void told(final Player player, final Dome dome) {
		if (!(player instanceof ServerPlayer serverPlayer)) {
			if (player.level().isClientSide()) {
				BaseClientHooks.told(player, dome);
			}
			return;
		}
		final int now = serverPlayer.level().getServer().getTickCount();
		final Integer last = TOLD.get(player.getUUID());
		if (last != null && now - last < 20) {
			return;
		}
		TOLD.put(player.getUUID(), now);
		serverPlayer.sendOverlayMessage(Txt.t("base.not_yours", "This is %s's base: they can let you in at one of its rods", dome.ownerName)
			.withStyle(ChatFormatting.AQUA));
	}

	/** The game is about to say "build height" for a click a dome refused this tick: say that instead. */
	public static boolean refusedJustNow(final ServerPlayer player) {
		return deniedNow == player && deniedAt == player.level().getServer().getTickCount();
	}

	/** Is this spot inside a dome switched on that `from` isn't in (fluids flowing in, pistons pushing in...)? */
	public static boolean crossesIn(final Level level, final BlockPos from, final BlockPos to) {
		final List<Dome> domes = Domes.guarding(level);
		if (domes.isEmpty()) {
			return false;
		}
		for (Dome dome : domes) {
			if (dome.contains(to) && !dome.contains(from)) {
				return true;
			}
		}
		return false;
	}

	/** Explosions: blocks inside a dome switched on never break. */
	public static boolean shields(final Level level, final BlockPos pos) {
		final List<Dome> domes = Domes.guarding(level);
		if (domes.isEmpty()) {
			return false;
		}
		for (Dome dome : domes) {
			if (dome.contains(pos)) {
				return true;
			}
		}
		return false;
	}

	/** Explosions: is this entity inside a dome the blast isn't in (so it's untouched)? */
	public static boolean shieldsFrom(final Entity entity, final Vec3 blast) {
		final List<Dome> domes = Domes.guarding(entity.level());
		if (domes.isEmpty()) {
			return false;
		}
		final Vec3 middle = entity.getBoundingBox().getCenter();
		for (Dome dome : domes) {
			if (dome.contains(middle) && !dome.contains(blast)) {
				return true;
			}
		}
		return false;
	}

	public static Component refusedMessage(final Dome dome) {
		return Txt.t("base.not_yours", "This is %s's base: they can let you in at one of its rods", dome.ownerName);
	}
}
