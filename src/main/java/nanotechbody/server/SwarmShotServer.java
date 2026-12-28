package nanotechbody.server;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import nanotechbody.NanoDamage;
import nanotechbody.NanoSounds;
import nanotechbody.NanotechBody;
import nanotechbody.Txt;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.form.NanoState;
import nanotechbody.form.ShotHits;
import nanotechbody.form.SuitEnchants;
import nanotechbody.form.SuitEnchants.Part;
import nanotechbody.form.SwarmShotRules;
import nanotechbody.lost.Steps;
import nanotechbody.mixin.ItemEntityAccess;
import nanotechbody.net.NanoPayloads;
import nanotechbody.pickup.PickupFilter;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jspecify.annotations.Nullable;

/**
 * The world's side of the swarm shot (see {@link SwarmShotRules}): it checks the throw, pays for it, and moves every swarm
 * in the world: out to its target, stinging it for a second, and back into whoever threw it, bringing back anything lying
 * where it was. Everyone near sees it the same way (each step is sent as it starts; their games fly it in between).
 *
 * (1.31.0) The bow's enchantments on the suit's blast (or lent by a bow, crossbow or trident inside) work on it too, read
 * when it's thrown: Power (each sting half again as hard a level), Punch (its last sting knocks the target back), Flame (it
 * sets its target on fire), Channeling (in a thunderstorm, lightning on its target out under the sky), Multishot (two more
 * swarms for two more monsters near your aim, for the one throw), Piercing (it goes on to one more monster near the last, a
 * level, before it comes back; 1.32.0: neither ever goes for an animal you didn't aim at), Quick Charge (it flies out and stings quicker) and Loyalty (it flies back quicker, picks up from
 * farther round and puts it all straight into your inventory); and the hand's Impaling, more to sea creatures.
 */
public final class SwarmShotServer {
	private SwarmShotServer() {
	}

	/** Never picked up (a map maker's display): the game's own number for that. */
	private static final int NEVER = 32767;
	/** How long a swarm grabs something lying on the ground (or waits at an empty spot) before it heads back (ticks). */
	private static final int GRAB_TICKS = 8;
	/** How far the world tells players about a swarm (blocks). */
	private static final double SEEN = 96.0;

	/** One swarm in the world. */
	private static final class Swarm {
		final int id;
		final UUID owner;
		final int ownerId;
		final ResourceKey<Level> dimension;
		/** What it's after (an entity's id), or -1: a spot. */
		int target;
		/** Where it's headed with nothing to follow (or where its target was last). */
		Vec3 point;
		Vec3 pos;
		Vec3 speed;
		byte phase = SwarmShotRules.FLY;
		int ticks;
		/** Things it picked up to bring back, and experience orbs it's bringing in. */
		final List<ItemStack> carried = new ArrayList<>();
		final List<Integer> orbs = new ArrayList<>();
		boolean stung;
		/** Thrown at a spot on a block (no target): that block, to hit when it gets there (see ShotHits.blockHit). */
		@Nullable BlockHitResult wall;
		/** (1.31.0) What its thrower's enchantments give it (see the class's note), and the mobs it has stung so far. */
		float stingDamage = SwarmShotRules.STING_DAMAGE;
		int punch;
		boolean flame;
		boolean channeling;
		int hops;
		int quick;
		int loyalty;
		int impaling;
		int flags;
		boolean lit;
		/** (1.32.0) Thrown at a player (then it may go on to other players: see SwarmShotRules.picks). */
		boolean atPlayer;
		final Set<Integer> stungIds = new HashSet<>();

		Swarm(final int id, final ServerPlayer owner, final int target, final Vec3 point, final Vec3 from, final Vec3 speed) {
			this.id = id;
			this.owner = owner.getUUID();
			this.ownerId = owner.getId();
			this.dimension = owner.level().dimension();
			this.target = target;
			this.point = point;
			this.pos = from;
			this.speed = speed;
		}
	}

	private static final List<Swarm> SWARMS = new ArrayList<>();
	private static int nextId = 1;

	public static void init() {
		ServerPlayNetworking.registerGlobalReceiver(NanoPayloads.SwarmShot.TYPE, (payload, context) -> throwAt(context.player(), payload.entityId()));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			// (gone with you: anything it was bringing back is left where it was)
			final UUID gone = handler.getPlayer().getUUID();
			final Iterator<Swarm> it = SWARMS.iterator();
			while (it.hasNext()) {
				final Swarm swarm = it.next();
				if (swarm.owner.equals(gone)) {
					final ServerLevel level = server.getLevel(swarm.dimension);
					if (level != null) {
						drop(level, swarm, swarm.pos);
					}
					it.remove();
				}
			}
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			for (Swarm swarm : SWARMS) {
				final ServerLevel level = server.getLevel(swarm.dimension);
				if (level != null) {
					drop(level, swarm, swarm.pos);
				}
			}
			SWARMS.clear();
		});
	}

	/** Can this player throw one right now (switched on, a form it's thrown from)? */
	public static boolean free(final ServerPlayer player, final NanoState state) {
		return state.feature(NanoFeatures.SWARM_SHOT) && SwarmShotRules.throwsFrom(state.form()) && player.isAlive() && !player.isSpectator();
	}

	/** How many of this player's swarms are out. */
	public static int out(final ServerPlayer player) {
		int count = 0;
		for (Swarm swarm : SWARMS) {
			if (swarm.owner.equals(player.getUUID())) {
				count++;
			}
		}
		return count;
	}

	/** A throw: at this entity (if the player's game saw it under the crosshair, and it checks out), else at what the world finds. */
	public static void throwAt(final ServerPlayer player, final int entityId) {
		final NanoState state = NanoAttachments.get(player);
		if (!free(player, state)) {
			return;
		}
		if (out(player) >= SwarmShotRules.MAX_OUT) {
			player.sendOverlayMessage(Txt.t("swarm_shot.all_out", "All %s swarms are out", SwarmShotRules.MAX_OUT));
			return;
		}
		final ServerLevel level = player.level();
		final Vec3 eye = player.getEyePosition();
		final Vec3 look = player.getLookAngle();
		final BlockHitResult wall = SwarmShotRules.inTheWay(level, eye, eye.add(look.scale(SwarmShotRules.RANGE)), CollisionContext.of(player));
		final Vec3 blocked = wall != null ? wall.getLocation() : null;
		Entity target = null;
		if (entityId >= 0) {
			// (what your game saw: it's believed if it could be true)
			final Entity seen = level.getEntity(entityId);
			if (seen != null && SwarmShotRules.target(seen, player) && seen.distanceTo(player) <= SwarmShotRules.RANGE + 4.0
				&& SwarmShotRules.sees(player, seen) && SwarmShotRules.believable(eye, look, seen)) {
				target = seen;
			}
		}
		if (target == null) {
			target = SwarmShotRules.aim(player, eye, look, blocked, false);
		}
		final Vec3 point = target != null ? SwarmShotRules.middle(target)
			: blocked != null ? blocked.subtract(look.scale(0.4)) : eye.add(look.scale(SwarmShotRules.RANGE));
		if (!NanoServer.spendShot(player, nanotechbody.form.EnergyRules.SWARM_SHOT)) {
			return;
		}
		Steps.shot(player.getUUID());
		final Vec3 from = SwarmShotRules.hand(player);
		final int quick = SuitEnchants.level(player, Part.BLAST, Enchantments.QUICK_CHARGE);
		// (a little up at first: a throw)
		final Vec3 speed = look.scale(SwarmShotRules.flySpeed(quick)).add(0.0, 0.12, 0.0);
		final Swarm swarm = new Swarm(nextId++, player, target != null ? target.getId() : -1, point, from, speed);
		if (target == null) {
			swarm.wall = wall;
		}
		enchant(player, swarm);
		swarm.atPlayer = target instanceof Player;
		SWARMS.add(swarm);
		tell(level, player, swarm);
		if (SuitEnchants.level(player, Part.BLAST, Enchantments.MULTISHOT) > 0 && target != null && SwarmShotRules.stings(target, player)) {
			// Multishot: two more, for two more monsters near your aim
			for (Entity more : moreTargets(player, eye, look, target)) {
				if (out(player) >= SwarmShotRules.MAX_OUT) {
					break;
				}
				final Swarm extra = new Swarm(nextId++, player, more.getId(), SwarmShotRules.middle(more), from, speed);
				enchant(player, extra);
				extra.atPlayer = swarm.atPlayer;
				SWARMS.add(extra);
				tell(level, player, extra);
				multishots++;
			}
		}
		sound(level, from, NanoSounds.EXPEL, 0.55F, 1.5F);
		NanotechBody.event("[nanotech] {} threw a swarm shot at {}", player.getName().getString(), target != null
			? target.getType().getDescription().getString() : String.format(Locale.ROOT, "a spot %.0f blocks off", eye.distanceTo(point)));
	}

	/** (Tests: swarms that went on to another mob, Multishot's extra swarms, lightning called, and the last sting's damage.) */
	public static int hops;
	public static int multishots;
	public static int bolts;
	public static float lastSting;

	/** What its thrower's enchantments give a swarm (see the class's note). */
	private static void enchant(final ServerPlayer player, final Swarm swarm) {
		final nanotechbody.form.SuitEnchants.Part blast = nanotechbody.form.SuitEnchants.Part.BLAST;
		swarm.stingDamage = SwarmShotRules.stingDamage(nanotechbody.form.SuitEnchants.level(player, blast,
			net.minecraft.world.item.enchantment.Enchantments.POWER));
		swarm.punch = nanotechbody.form.SuitEnchants.level(player, blast, net.minecraft.world.item.enchantment.Enchantments.PUNCH);
		swarm.flame = nanotechbody.form.SuitEnchants.level(player, blast, net.minecraft.world.item.enchantment.Enchantments.FLAME) > 0;
		swarm.channeling = nanotechbody.form.SuitEnchants.level(player, blast, net.minecraft.world.item.enchantment.Enchantments.CHANNELING) > 0;
		swarm.hops = nanotechbody.form.SuitEnchants.level(player, blast, net.minecraft.world.item.enchantment.Enchantments.PIERCING);
		swarm.quick = nanotechbody.form.SuitEnchants.level(player, blast, net.minecraft.world.item.enchantment.Enchantments.QUICK_CHARGE);
		swarm.loyalty = nanotechbody.form.SuitEnchants.level(player, blast, net.minecraft.world.item.enchantment.Enchantments.LOYALTY);
		swarm.impaling = nanotechbody.form.SuitEnchants.level(player, nanotechbody.form.SuitEnchants.Part.HANDS,
			net.minecraft.world.item.enchantment.Enchantments.IMPALING);
		swarm.flags = SwarmShotRules.flags(swarm.flame, swarm.quick, swarm.loyalty);
	}

	/** Multishot: up to two more it may pick (see SwarmShotRules.picks) near your aim, nearest the crosshair first, not the one it's after. */
	private static List<Entity> moreTargets(final ServerPlayer player, final Vec3 eye, final Vec3 look, final Entity first) {
		final double cone = Math.cos(Math.toRadians(SwarmShotRules.MULTISHOT_CONE));
		final List<Entity> found = new ArrayList<>();
		for (Entity entity : player.level().getEntities(player, player.getBoundingBox().inflate(SwarmShotRules.CLOSE),
			e -> e != first && SwarmShotRules.picks(e, player, first instanceof net.minecraft.world.entity.player.Player))) {
			final Vec3 to = SwarmShotRules.middle(entity).subtract(eye);
			final double distance = to.length();
			if (distance > 1.0E-3 && distance <= SwarmShotRules.CLOSE && to.scale(1.0 / distance).dot(look) >= cone
				&& SwarmShotRules.sees(player, entity)) {
				found.add(entity);
			}
		}
		found.sort(java.util.Comparator.comparingDouble(e -> -SwarmShotRules.middle(e).subtract(eye).normalize().dot(look)));
		return found.size() > 2 ? found.subList(0, 2) : found;
	}

	/** Piercing: the next one it may pick (see SwarmShotRules.picks) near where it is, not one it has stung already, or null. */
	private static @Nullable Entity nextTarget(final ServerLevel level, final ServerPlayer owner, final Swarm swarm) {
		Entity best = null;
		double nearest = SwarmShotRules.HOP_REACH * SwarmShotRules.HOP_REACH;
		for (Entity entity : level.getEntities(owner, AABB.ofSize(swarm.pos, SwarmShotRules.HOP_REACH * 2.0, SwarmShotRules.HOP_REACH * 2.0,
			SwarmShotRules.HOP_REACH * 2.0), e -> e.isAlive() && !swarm.stungIds.contains(e.getId()) && SwarmShotRules.picks(e, owner, swarm.atPlayer))) {
			final double far = entity.distanceToSqr(swarm.pos);
			if (far < nearest) {
				nearest = far;
				best = entity;
			}
		}
		return best;
	}

	/** Its sting is over (or its mob is gone): on to the next mob with Piercing (bringing along what's lying here), else back. */
	private static void stingDone(final ServerLevel level, final @Nullable ServerPlayer owner, final Swarm swarm) {
		if (owner != null && swarm.hops > 0) {
			final Entity next = nextTarget(level, owner, swarm);
			if (next != null) {
				swarm.hops--;
				hops++;
				fetch(level, owner, swarm);
				swarm.target = next.getId();
				swarm.point = SwarmShotRules.middle(next);
				swarm.lit = false;
				start(level, owner, swarm, SwarmShotRules.FLY);
				return;
			}
		}
		start(level, owner, swarm, SwarmShotRules.BACK);
	}

	/** Every tick: every swarm moves on (after the players have moved). */
	public static void tick(final MinecraftServer server) {
		if (SWARMS.isEmpty()) {
			return;
		}
		final Iterator<Swarm> it = SWARMS.iterator();
		final List<Swarm> done = new ArrayList<>();
		while (it.hasNext()) {
			final Swarm swarm = it.next();
			final ServerLevel level = server.getLevel(swarm.dimension);
			if (level == null) {
				it.remove();
				continue;
			}
			final ServerPlayer owner = server.getPlayerList().getPlayer(swarm.owner);
			swarm.ticks++;
			switch (swarm.phase) {
				case SwarmShotRules.FLY -> fly(level, owner, swarm);
				case SwarmShotRules.STING -> sting(level, owner, swarm);
				case SwarmShotRules.BACK -> back(level, owner, swarm);
				default -> {
				}
			}
			if (swarm.phase == SwarmShotRules.GONE) {
				done.add(swarm);
			} else {
				fallback(level, owner, swarm);
			}
		}
		SWARMS.removeAll(done);
	}

	private static @Nullable Entity target(final ServerLevel level, final Swarm swarm) {
		if (swarm.target < 0) {
			return null;
		}
		final Entity entity = level.getEntity(swarm.target);
		return entity != null && entity.isAlive() && !entity.isRemoved() ? entity : null;
	}

	/** On the way out: after its target (or to its spot); it bursts where it hits a block. */
	private static void fly(final ServerLevel level, final @Nullable ServerPlayer owner, final Swarm swarm) {
		final Entity target = target(level, swarm);
		if (target != null) {
			swarm.point = SwarmShotRules.middle(target);
		} else {
			swarm.target = -1;
		}
		swarm.speed = SwarmShotRules.steer(swarm.pos, swarm.speed, swarm.point, SwarmShotRules.flySpeed(swarm.quick));
		final Vec3 next = swarm.pos.add(swarm.speed);
		if (next.distanceTo(swarm.point) <= SwarmShotRules.ARRIVE || swarm.pos.distanceTo(swarm.point) <= SwarmShotRules.ARRIVE) {
			swarm.pos = swarm.point;
			if (target == null && swarm.wall != null) {
				// at the block it was thrown at: what an arrow would do to it (a target block, a bell)
				ShotHits.blockHit(level, swarm.wall, owner, swarm.speed);
			}
			start(level, owner, swarm, SwarmShotRules.STING);
			return;
		}
		final BlockHitResult hit = SwarmShotRules.inTheWay(level, swarm.pos, next, CollisionContext.empty());
		if (hit != null) {
			// a wall in the way: it bursts there (and still gets its target, if that's right there)
			final net.minecraft.core.Direction side = hit.getDirection();
			swarm.pos = hit.getLocation().add(side.getStepX() * 0.25, side.getStepY() * 0.25, side.getStepZ() * 0.25);
			if (target == null || target.distanceToSqr(swarm.pos) > 9.0) {
				swarm.target = -1;
				swarm.point = swarm.pos;
				ShotHits.blockHit(level, hit, owner, swarm.speed); // (what an arrow would do to the block it burst on)
			}
			start(level, owner, swarm, SwarmShotRules.STING);
			return;
		}
		swarm.pos = next;
		if (swarm.ticks > SwarmShotRules.FLY_TIMEOUT || owner == null) {
			start(level, owner, swarm, SwarmShotRules.BACK);
		}
	}

	/** At its target: a second of stings (a mob), or a moment to grab what's lying there (anything else). */
	private static void sting(final ServerLevel level, final @Nullable ServerPlayer owner, final Swarm swarm) {
		final Entity target = target(level, swarm);
		final boolean mob = target != null && owner != null && SwarmShotRules.stings(target, owner);
		if (target != null) {
			if (target.distanceToSqr(swarm.pos) > 36.0) {
				// (it got away in a blink: an enderman, a teleport)
				start(level, owner, swarm, SwarmShotRules.BACK);
				return;
			}
			swarm.pos = SwarmShotRules.middle(target);
		} else if (swarm.target >= 0) {
			// what it was after is gone (killed, picked up): on to the next with Piercing, else back, with whatever's lying there
			swarm.target = -1;
			stingDone(level, owner, swarm);
			return;
		}
		if (target != null && owner != null && !mob && ShotHits.hittable(target)) {
			// an end crystal, a shulker bullet, a fireball, a wind charge: one hit, the way an arrow's, and back
			if (ShotHits.hit(level, target, nanotechbody.NanoDamage.of(level, nanotechbody.NanoDamage.SWARM_STING, null, owner))) {
				swarm.stung = true;
			}
			swarm.target = -1;
			start(level, owner, swarm, SwarmShotRules.BACK);
			return;
		}
		final int length = SwarmShotRules.stingTicks(swarm.quick);
		if (mob && SwarmShotRules.stingsOn(swarm.ticks, length) && target instanceof LivingEntity living) {
			final Vec3 motion = living.getDeltaMovement();
			living.damageCooldownTime = 0; // (each sting lands: the game would otherwise skip hits this close together)
			swarm.stungIds.add(living.getId());
			// Power, and the hand's Impaling to a sea creature
			final float damage = swarm.stingDamage + (swarm.impaling > 0 && living.is(net.minecraft.tags.EntityTypeTags.SENSITIVE_TO_IMPALING)
				? SwarmShotRules.IMPALING_STING * swarm.impaling : 0.0F);
			final boolean last = SwarmShotRules.sting(swarm.ticks, length) == SwarmShotRules.STINGS - 1;
			final net.minecraft.world.damagesource.DamageSource source = nanotechbody.NanoDamage.of(level, nanotechbody.NanoDamage.SWARM_STING, null, owner);
			if (living.hurtServer(level, source, damage)) {
				lastSting = damage;
				// (a swarm stings, it doesn't shove: no knockback; but with Punch its last sting knocks the mob back)
				living.setDeltaMovement(motion);
				swarm.stung = true;
				if (last && swarm.punch > 0 && living.isAlive()) {
					final Vec3 away = living.position().subtract(owner.position());
					living.knockback(0.5 + 0.5 * swarm.punch, -away.x, -away.z, source, damage);
				}
			}
			// Flame and Channeling: once, as it starts stinging
			if (!swarm.lit) {
				swarm.lit = true;
				if (swarm.flame && !living.fireImmune()) {
					living.igniteForSeconds(5.0F);
				}
				if (swarm.channeling && level.isThundering() && level.canSeeSky(living.blockPosition())
					&& living.position().subtract(owner.position()).horizontalDistance() > nanotechbody.form.KineticRules.BOLT_CLEAR) {
					final net.minecraft.world.entity.LightningBolt bolt = net.minecraft.world.entity.EntityTypes.LIGHTNING_BOLT.create(level,
						net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
					if (bolt != null) {
						bolt.snapTo(Vec3.atBottomCenterOf(living.blockPosition()));
						bolt.setCause(owner);
						level.addFreshEntity(bolt);
						level.playSound(null, living.getX(), living.getY(), living.getZ(), SoundEvents.TRIDENT_THUNDER, SoundSource.WEATHER, 5.0F, 1.0F);
						bolts++;
					}
				}
			}
			if (swarm.ticks <= 3) {
				sound(level, swarm.pos, SoundEvents.BEE_STING, 0.45F, 1.6F);
			}
		}
		if (swarm.ticks >= (mob ? length : GRAB_TICKS) || owner == null) {
			if (mob) {
				stingDone(level, owner, swarm);
			} else {
				start(level, owner, swarm, SwarmShotRules.BACK);
			}
		}
	}

	/** On the way back to whoever threw it (through anything in the way: it streams through gaps), and back into them. */
	private static void back(final ServerLevel level, final @Nullable ServerPlayer owner, final Swarm swarm) {
		if (owner == null || !owner.isAlive() || owner.level() != level || swarm.ticks > SwarmShotRules.BACK_TIMEOUT) {
			// can't get back: what it was bringing is left where it is
			drop(level, swarm, swarm.pos);
			start(level, owner, swarm, SwarmShotRules.GONE);
			return;
		}
		final Vec3 home = SwarmShotRules.home(owner);
		swarm.speed = SwarmShotRules.steer(swarm.pos, swarm.speed, home, SwarmShotRules.backSpeed(swarm.loyalty));
		swarm.pos = swarm.pos.add(swarm.speed);
		if (swarm.pos.distanceTo(home) > SwarmShotRules.HOME) {
			return;
		}
		// back in you: what it brought lands at your feet (and you pick it up the usual way, if there's room); with Loyalty,
		// it goes straight into your inventory (what doesn't fit lands at your feet)
		if (swarm.loyalty > 0) {
			swarm.carried.removeIf(stack -> {
				owner.getInventory().add(stack);
				return stack.isEmpty();
			});
		}
		drop(level, swarm, owner.position().add(0.0, 0.2, 0.0));
		for (int orbId : swarm.orbs) {
			final Entity orb = level.getEntity(orbId);
			if (orb instanceof ExperienceOrb && orb.isAlive()) {
				orb.teleportTo(owner.getX(), owner.getY() + 0.2, owner.getZ());
			}
		}
		sound(level, home, NanoSounds.ABSORB_SMALL, 0.35F, 1.0F);
		start(level, owner, swarm, SwarmShotRules.GONE);
	}

	/** A swarm starts something new: everyone near is told (heading back, it picks up what's lying around first). */
	private static void start(final ServerLevel level, final @Nullable ServerPlayer owner, final Swarm swarm, final byte phase) {
		swarm.phase = phase;
		swarm.ticks = 0;
		if (phase == SwarmShotRules.STING) {
			swarm.speed = Vec3.ZERO;
			sound(level, swarm.pos, NanoSounds.SCATTER, 0.5F, 1.6F);
			if (target(level, swarm) instanceof LivingEntity) {
				sound(level, swarm.pos, SoundEvents.BEE_LOOP_AGGRESSIVE, 0.6F, 1.7F);
			}
		}
		if (phase == SwarmShotRules.BACK) {
			swarm.speed = Vec3.ZERO;
			if (owner != null) {
				fetch(level, owner, swarm);
			}
			sound(level, swarm.pos, NanoSounds.GATHER, 0.4F, 1.6F);
		}
		if (owner != null) {
			tell(level, owner, swarm);
		} else {
			tellAround(level, swarm);
		}
	}

	/** Heading back: things lying around where it was come along (not ones only someone else may pick up, or ones you leave alone). */
	private static void fetch(final ServerLevel level, final ServerPlayer owner, final Swarm swarm) {
		final double reach = SwarmShotRules.fetchRadius(swarm.loyalty);
		int taken = 0;
		for (Entity entity : level.getEntities((Entity) null, AABB.ofSize(swarm.pos, reach * 2.0, reach * 2.0, reach * 2.0), SwarmShotRules::fetches)) {
			if (taken >= SwarmShotRules.FETCH_MAX || entity.distanceToSqr(swarm.pos) > reach * reach) {
				continue;
			}
			if (entity instanceof ItemEntity item) {
				final ItemEntityAccess access = (ItemEntityAccess) item;
				final UUID only = access.nanotech$target();
				if (access.nanotech$pickupDelay() == NEVER || only != null && !only.equals(owner.getUUID()) || item.getItem().isEmpty()
					// (1.19.5: not what you've told your nanites to leave alone)
					|| nanotechbody.pickup.PickupFilter.of(owner).leaves(item.getItem().getItem())) {
					continue;
				}
				swarm.carried.add(item.getItem().copy());
				item.discard();
				taken++;
			} else if (entity instanceof ExperienceOrb) {
				swarm.orbs.add(entity.getId());
				taken++;
			}
		}
	}

	/** Puts down what a swarm was bringing back, here. */
	private static void drop(final ServerLevel level, final Swarm swarm, final Vec3 at) {
		for (ItemStack stack : swarm.carried) {
			final ItemEntity item = new ItemEntity(level, at.x, at.y, at.z, stack);
			item.setDeltaMovement(Vec3.ZERO);
			item.setNoPickUpDelay();
			level.addFreshEntity(item);
		}
		swarm.carried.clear();
	}

	/** Who sees a swarm: everyone near it, and everyone who can see the player who threw it. */
	private static Set<ServerPlayer> watchers(final ServerLevel level, final @Nullable ServerPlayer owner, final Swarm swarm) {
		final Set<ServerPlayer> watchers = new HashSet<>(PlayerLookup.around(level, swarm.pos, SEEN));
		if (owner != null && owner.level() == level) {
			watchers.addAll(PlayerLookup.tracking(owner));
			watchers.add(owner);
		}
		return watchers;
	}

	private static NanoPayloads.SwarmFx fx(final Swarm swarm) {
		final List<ItemStack> shown = swarm.carried.size() <= 3 ? List.copyOf(swarm.carried) : List.copyOf(swarm.carried.subList(0, 3));
		return new NanoPayloads.SwarmFx(swarm.id, swarm.ownerId, swarm.target, swarm.phase, swarm.pos, swarm.point, shown, swarm.flags);
	}

	private static void tell(final ServerLevel level, final ServerPlayer owner, final Swarm swarm) {
		final NanoPayloads.SwarmFx fx = fx(swarm);
		for (ServerPlayer watcher : watchers(level, owner, swarm)) {
			if (ServerPlayNetworking.canSend(watcher, NanoPayloads.SwarmFx.TYPE)) {
				ServerPlayNetworking.send(watcher, fx);
			}
		}
	}

	private static void tellAround(final ServerLevel level, final Swarm swarm) {
		final NanoPayloads.SwarmFx fx = fx(swarm);
		for (ServerPlayer watcher : PlayerLookup.around(level, swarm.pos, SEEN)) {
			if (ServerPlayNetworking.canSend(watcher, NanoPayloads.SwarmFx.TYPE)) {
				ServerPlayNetworking.send(watcher, fx);
			}
		}
	}

	/** Anyone whose game doesn't have the mod still sees something: a trail of cyan specks where the swarm is. */
	private static void fallback(final ServerLevel level, final @Nullable ServerPlayer owner, final Swarm swarm) {
		if ((swarm.ticks & 1) != 0) {
			return;
		}
		final DustParticleOptions cyan = new DustParticleOptions(0x3FE0EE, 0.6F);
		final double spread = swarm.phase == SwarmShotRules.STING ? 0.45 : 0.12;
		for (ServerPlayer watcher : watchers(level, owner, swarm)) {
			if (!ServerPlayNetworking.canSend(watcher, NanoPayloads.SwarmFx.TYPE)) {
				level.sendParticles(watcher, cyan, false, false, swarm.pos.x, swarm.pos.y, swarm.pos.z, 4, spread, spread, spread, 0.0);
			}
		}
	}

	private static void sound(final ServerLevel level, final Vec3 at, final SoundEvent sound, final float volume, final float pitch) {
		level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch + (level.getRandom().nextFloat() - 0.5F) * 0.15F);
	}

	private static void sound(final ServerLevel level, final Vec3 at, final net.minecraft.core.Holder<SoundEvent> sound, final float volume, final float pitch) {
		sound(level, at, sound.value(), volume, pitch);
	}

	/** For the tests: what every swarm is doing. */
	public static String describe() {
		if (SWARMS.isEmpty()) {
			return "no swarms";
		}
		final StringBuilder out = new StringBuilder();
		for (Swarm swarm : SWARMS) {
			out.append(out.length() == 0 ? "" : "; ").append(String.format(java.util.Locale.ROOT, "#%d %s t%d at %.1f %.1f %.1f target %d carrying %d",
				swarm.id, switch (swarm.phase) {
					case SwarmShotRules.FLY -> "out";
					case SwarmShotRules.STING -> "stinging";
					case SwarmShotRules.BACK -> "back";
					default -> "gone";
				}, swarm.ticks, swarm.pos.x, swarm.pos.y, swarm.pos.z, swarm.target, swarm.carried.size()));
		}
		return out.toString();
	}

	/** For the tests: no swarms left over from before. */
	public static void clear() {
		SWARMS.clear();
	}
}
