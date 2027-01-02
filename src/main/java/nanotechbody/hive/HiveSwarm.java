package nanotechbody.hive;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import nanotechbody.NanoDamage;
import nanotechbody.NanoSounds;
import nanotechbody.bloom.Bloom;
import nanotechbody.bloom.NanitePoolBlock;
import nanotechbody.form.NanoAttachments;
import nanotechbody.item.NanoItems;
import nanotechbody.server.ChillServer;
import nanotechbody.server.NanoServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.BossEvent.BossBarColor;
import net.minecraft.world.BossEvent.BossBarOverlay;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.AbstractThrownPotion;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The Unbound, the Hive's swarm (1.29.0): the nanites of a whole Hive in one huge cloud round a glowing
 * core, 400 health (300 before 1.30.1) and a boss bar. It rises out of the arena's four pools (see HiveRules) and stays in its Hive:
 * <ul>
 * <li>it circles the arena, sends streams of cubes (HiveCube) at you, and now and then dives through the middle at you;</li>
 * <li>(1.30.1) every so often it draws its cubes in tight and throws a spear of them at you: a line of light shows where
 * (it follows you, then locks half a second before it strikes). Like the Warden's sonic boom, armor, Protection and a
 * shield don't stop it, only Resistance does; a block in the way does. A nanite body it hits is shaken loose for a moment
 * (see ChillServer.loosen: the shield wall comes down, thrusters cut out, the big shapes end), whatever the world's settings;</li>
 * <li>(1.30.1) the more hurt it is, the sooner each attack comes round again (up to 40% sooner near the end; its spear 25%);</li>
 * <li>hurt, it pours itself into one of the pools to mend; a pool frozen with snowballs or powder snow (see
 * NanitePoolBlock) can't be used for 30 seconds, and freezing the one it's in throws it out, stunned and hurt;</li>
 * <li>like the Nanite Swarm, fire burns it twice as fast, a splash water bottle breaks a piece off it, arrows half go through;</li>
 * <li>at half its health it splits into three, which hunt you on their own and, every so often, try to join up again
 * (each of them a third of the whole: its own boss bar); joined back into one it mends at the pools again, and splits
 * again a while later;</li>
 * <li>hide from it behind blocks and it seeps through them to you, picking the blocks round you apart as it comes;</li>
 * <li>(1.32.0) at three quarters, half and a quarter of its health it calls the Hive's other nanites up out of the pools
 * that aren't frozen (see HiveHelp).</li>
 * </ul>
 * Beaten (the last piece of it), it leaves a Swarm Heart, and the Hive Vault opens for everyone there.
 */
public class HiveSwarm extends Monster {
	private static final EntityDataAccessor<Integer> SIZE = SynchedEntityData.defineId(HiveSwarm.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> MODE = SynchedEntityData.defineId(HiveSwarm.class, EntityDataSerializers.INT);

	/** What it's doing (synced, for drawing). */
	public static final int RISING = 0;
	public static final int CIRCLING = 1;
	public static final int WINDUP = 2;
	public static final int DIVING = 3;
	public static final int TO_POOL = 4;
	public static final int POURING = 5;
	public static final int STUNNED = 6;
	public static final int SEEPING = 7;
	public static final int HUNTING = 8;
	public static final int GATHERING = 9;
	/** (1.30.1) Drawing its spear in and aiming it. */
	public static final int CHARGING = 10;

	/** Health: the whole of it, and a third (each piece after it splits). */
	public static final float WHOLE = 400.0F;
	public static final float THIRD = WHOLE / 3.0F;
	/** It rises out of the pools for this long (ticks; it can't be hurt meanwhile). */
	public static final int RISE = 70;
	/** Circling: how far out from the arena's middle, how high over its floor, how fast round (radians a tick). */
	static final double CIRCLE_OUT = 7.0;
	public static final double CIRCLE_UP = 4.5;
	static final double CIRCLE_TURN = 0.03;
	/** A stream: this many cubes, this many ticks apart, this often (ticks, from-to). */
	static final int STREAM_CUBES = 6;
	static final int STREAM_GAP = 3;
	static final int STREAM_MIN = 45;
	static final int STREAM_MORE = 35;
	static final double CUBE_SPEED = 1.15;
	/** A dive: this often (from-to), its wind-up, its speed and how hard it hits. */
	static final int DIVE_MIN = 150;
	static final int DIVE_MORE = 70;
	static final int DIVE_WINDUP = 22;
	static final double DIVE_SPEED = 1.0;
	public static final float DIVE_HIT = 20.0F;
	/** (1.31.0) How long a dive into a nanite body shakes it loose (ticks). */
	public static final int DIVE_LOOSE = 30;
	/** (1.31.0) A dive into a nanite body: it lands with no suit armor, so it hits for this rather than the whole of DIVE_HIT. */
	public static final float DIVE_ON_NANITES = 10.0F;
	/** Mending: below this much of its health, no sooner than this after the last time; how long it pours and how much a tick. */
	static final float MEND_BELOW = 0.75F;
	static final int MEND_AGAIN = 300;
	static final int POUR = 70;
	public static final float POUR_MEND = 0.6F;
	/** Thrown out of a pool that freezes under it: stunned this long, hurt this much. */
	static final int STUN = 50;
	public static final float COLD_HURT = 10.0F;
	/** Out of sight this long (ticks), it seeps toward you through whatever's in the way; its bite there, and how often. */
	static final int HIDDEN = 60;
	static final double SEEP_SPEED = 0.32;
	public static final float SEEP_BITE = 8.0F;
	/**
	 * A piece: its bite (and how often), how far out it circles you, how often it darts in (ticks, of which it darts for
	 * DART), and the time it gathers to join up again (of every CYCLE ticks).
	 */
	public static final float PIECE_BITE = 6.0F;
	static final int PIECE_BITE_EVERY = 15;
	static final double PIECE_OUT = 4.0;
	static final int DART_EVERY = 50;
	static final int DART = 16;
	static final int CYCLE = 300;
	static final int GATHER_FROM = 200;
	/** Joined up again, it splits again this long after. */
	static final int SPLIT_AGAIN = 300;
	/** Hurt by: fire, twice as much; a splash water bottle, this much; arrows and the like, this much of it; while it pours or is stunned, this much more. */
	public static final float FIRE_HURTS = 2.0F;
	public static final float SPLASH_WATER = 12.0F;
	public static final float SHOTS_HURT = 0.75F;
	public static final float OPEN_HURTS = 1.5F;
	/**
	 * (1.30.1) Its spear: the first this long after it rises, then this often (from-to); how long it follows you with it,
	 * then holds it still before it strikes (ticks); how far it reaches, how near the line it hits, and how hard.
	 */
	static final int LANCE_FIRST = 100;
	static final int LANCE_MIN = 120;
	static final int LANCE_MORE = 60;
	public static final int LANCE_AIM = 20;
	public static final int LANCE_LOCK = 10;
	public static final double LANCE_REACH = 24.0;
	public static final double LANCE_WIDTH = 0.8;
	public static final float LANCE_HIT = 12.0F;
	/** (1.30.1) Its attacks come round this much sooner at no health left (in step with how hurt it is); its spear, this much. */
	static final float PACE_LEAST = 0.6F;
	static final float LANCE_PACE_LEAST = 0.75F;
	/** (1.30.1) After a dive or a spear, the other waits at least this long (ticks). */
	static final int BREATHER = 40;
	/** How far from its Hive's middle it goes (blocks), and how far it looks for someone. */
	static final double LEASH = 24.0;
	static final double ROOM = 13.0;
	static final int OUT = 100;
	static final int APART = 160;
	static final double SEES = 32.0;

	/** The arena's middle (its home), its pieces' shared id, when it last mended. */
	private @Nullable BlockPos home;
	private UUID group = UUID.randomUUID();
	private long lastMend = -10000L;
	/** What it's doing and for how long; the circle's angle and way round; countdowns. */
	private int mode = CIRCLING;
	private int modeTicks;
	private double angle;
	private double turn = 1.0;
	private int streamIn = STREAM_MIN;
	private int streamLeft;
	private int diveIn = DIVE_MIN;
	private int lanceIn = LANCE_FIRST;
	private @Nullable Vec3 lanceWay;
	private @Nullable Vec3 diveFrom;
	private @Nullable Vec3 diveWay;
	private boolean diveHit;
	private int pool = -1;
	private int hidden;
	private int seen;
	private int biteIn;
	private int splitIn = -1;
	/** Split up now; split up at least once (the half-health split only happens once: after that it splits again by time). */
	private boolean split;
	private boolean splitOnce;
	private int noOneNear;
	private int outFor;
	private boolean homing;
	private int apart = -10000;
	/** (1.32.0) How many times it has called for help (all its pieces keep the same count), and how soon it may again (ticks). */
	private int calls;
	private int callIn;
	/** (A piece just split off: it flies apart for this many ticks before it hunts.) */
	private int burst;
	private final ServerBossEvent bar;
	/** (Drawing: ticks in the current mode, as the client counts them.) */
	private int shownMode = -1;
	private int shownTicks;

	public HiveSwarm(final EntityType<? extends HiveSwarm> type, final Level level) {
		super(type, level);
		this.setNoGravity(true);
		this.xpReward = 50;
		this.setPersistenceRequired();
		this.bar = new ServerBossEvent(UUID.randomUUID(), this.getDisplayName(), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.PROGRESS);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
			.add(Attributes.MAX_HEALTH, WHOLE)
			.add(Attributes.ARMOR, 6.0)
			.add(Attributes.FLYING_SPEED, 0.6)
			.add(Attributes.MOVEMENT_SPEED, 0.3)
			.add(Attributes.ATTACK_DAMAGE, DIVE_HIT)
			.add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
			.add(Attributes.FOLLOW_RANGE, SEES);
	}

	@Override
	protected void defineSynchedData(final SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(SIZE, 3);
		builder.define(MODE, RISING);
	}

	// ---------------------------------------------------------------- what it is

	/** How much of the whole this is, in thirds (3 the whole, 1 a piece). */
	public int size() {
		return this.entityData.get(SIZE);
	}

	private void setSize(final int size) {
		this.entityData.set(SIZE, Math.clamp(size, 1, 3));
		this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(THIRD * this.size());
		this.refreshDimensions();
	}

	/** What it's doing (both sides). */
	public int mode() {
		return this.entityData.get(MODE);
	}

	/** (Client: how long it's been doing it, in ticks.) */
	public int shownTicks() {
		return this.shownTicks;
	}

	private void setMode(final int mode) {
		this.mode = mode;
		this.modeTicks = 0;
		this.entityData.set(MODE, mode);
		this.noPhysics = mode == SEEPING;
	}

	public @Nullable BlockPos home() {
		return this.home;
	}

	public UUID group() {
		return this.group;
	}

	/** (Tests: the pool it's going to or pouring into (-1 none); dives started and dives that hit; put its last mending long ago.) */
	public int poolIndex() {
		return this.pool;
	}

	public static int dives;
	public static int diveHits;
	/** (Tests: how the last dive ended, and how near its middle came to its target's.) */
	public static String diveEnd = "";
	public static double diveNearest;
	public static String diveTrace = "";
	public static int seeps;
	public static int seepBites;
	/** (Tests: spears thrown, and those that hit someone; how much the last hit took off them; where the last one ended.) */
	public static int lances;
	public static int lanceHits;
	public static float lanceTook;
	public static String lanceTrace = "";

	public void mendAnytime() {
		this.lastMend = -10000L;
	}

	/** (Tests: its spear next, as soon as it's circling with you in sight; no dive for a while.) */
	public void spearNow() {
		this.lanceIn = 0;
		this.diveIn = Math.max(this.diveIn, 80);
	}

	/** (Tests: how many times it has called for help.) */
	public int calls() {
		return this.calls;
	}

	/** (Tests: no spear for a while.) */
	public void spearLater() {
		this.lanceIn = 100000;
	}

	/** Made to rise out of its Hive's pools: home is the arena's middle. */
	public static @Nullable HiveSwarm rise(final ServerLevel level, final BlockPos middle) {
		final HiveSwarm swarm = HiveContent.HIVE_SWARM.create(level, EntitySpawnReason.EVENT);
		if (swarm == null) {
			return null;
		}
		swarm.home = middle.immutable();
		swarm.snapTo(middle.getX() + 0.5, middle.getY() + 0.5, middle.getZ() + 0.5, 0.0F, 0.0F);
		swarm.setMode(RISING);
		swarm.setHealth(swarm.getMaxHealth());
		level.addFreshEntity(swarm);
		level.playSound(null, middle, HiveContent.SWARM_RISE, SoundSource.HOSTILE, 4.0F, 1.0F);
		return swarm;
	}

	@Override
	protected EntityDimensions getDefaultDimensions(final Pose pose) {
		return super.getDefaultDimensions(pose).scale(this.size() / 3.0F);
	}

	@Override
	public void onSyncedDataUpdated(final EntityDataAccessor<?> data) {
		super.onSyncedDataUpdated(data);
		if (SIZE.equals(data)) {
			this.refreshDimensions();
		}
	}

	// ---------------------------------------------------------------- every tick

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide()) {
			final int mode = this.mode();
			if (mode != this.shownMode) {
				this.shownMode = mode;
				this.shownTicks = 0;
			} else {
				this.shownTicks++;
			}
		}
	}

	/** (1.30.1) How soon its attacks come round: 1 unhurt, down to PACE_LEAST with no health left. */
	public float pace() {
		return PACE_LEAST + (1.0F - PACE_LEAST) * Math.clamp(this.getHealth() / this.getMaxHealth(), 0.0F, 1.0F);
	}

	/** A wait of from-to ticks, sooner the more hurt it is. */
	private int paced(final int min, final int more) {
		return Math.max(10, Math.round((min + this.getRandom().nextInt(more)) * this.pace()));
	}

	/** ...and its spear's (it comes round sooner too, but not as much). */
	private int lancePaced() {
		final float pace = LANCE_PACE_LEAST + (1.0F - LANCE_PACE_LEAST) * Math.clamp(this.getHealth() / this.getMaxHealth(), 0.0F, 1.0F);
		return Math.max(10, Math.round((LANCE_MIN + this.getRandom().nextInt(LANCE_MORE)) * pace));
	}

	/** Its flight: straight where it's steered (no gravity), a little drag. */
	@Override
	public void travel(final Vec3 input) {
		if (this.isRemoved()) {
			return;
		}
		this.move(MoverType.SELF, this.getDeltaMovement());
		this.setDeltaMovement(this.getDeltaMovement().scale(0.91));
	}

	private Vec3 homeAt() {
		final BlockPos home = this.home != null ? this.home : this.blockPosition();
		return new Vec3(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
	}

	/** Steer toward a spot: easing toward that velocity (speed in blocks a tick), slowing as it gets there. */
	private void steer(final Vec3 to, final double speed, final double ease) {
		final Vec3 from = this.getBoundingBox().getCenter();
		final Vec3 way = to.subtract(from);
		final double far = way.length();
		final Vec3 want = far < 1.0E-4 ? Vec3.ZERO : way.scale(Math.min(speed, far * 0.25) / far);
		this.setDeltaMovement(this.getDeltaMovement().add(want.subtract(this.getDeltaMovement()).scale(ease)));
	}

	private boolean good(final @Nullable LivingEntity target) {
		if (target == null || !target.isAlive() || target.isRemoved() || target instanceof HiveSwarm || target.level() != this.level()) {
			return false;
		}
		if (target instanceof Player player && (player.isCreative() || player.isSpectator())) {
			return false;
		}
		return target.distanceToSqr(this.homeAt()) < (LEASH + 8.0) * (LEASH + 8.0);
	}

	private @Nullable LivingEntity pickTarget(final ServerLevel level) {
		if (this.good(this.getTarget())) {
			return this.getTarget();
		}
		Player best = null;
		double nearest = SEES * SEES;
		for (ServerPlayer player : level.players()) {
			if (this.good(player)) {
				final double far = player.distanceToSqr(this);
				if (far < nearest) {
					nearest = far;
					best = player;
				}
			}
		}
		if (best != null) {
			return best;
		}
		final LivingEntity hurt = this.getLastHurtByMob();
		return this.good(hurt) ? hurt : null;
	}

	/** The others of its kind it split into, still about. */
	public List<HiveSwarm> pieces() {
		final List<HiveSwarm> out = new ArrayList<>();
		for (HiveSwarm other : this.level().getEntitiesOfClass(HiveSwarm.class, this.getBoundingBox().inflate(64.0),
			s -> s != this && s.isAlive() && s.group.equals(this.group))) {
			out.add(other);
		}
		return out;
	}

	@Override
	protected void customServerAiStep(final ServerLevel level) {
		super.customServerAiStep(level);
		this.modeTicks++;
		// caught inside blocks (out of its seeping, say), its cubes find their way out through them
		this.noPhysics = this.mode == SEEPING || this.mode != RISING && !level.noCollision(this, this.getBoundingBox().deflate(0.15));
		if (this.tickCount % 10 == 0 || this.getTarget() != null && !this.good(this.getTarget())) {
			this.setTarget(this.pickTarget(level));
		}
		final LivingEntity target = this.getTarget();
		// someone near or not (with no one about for a while, it slowly mends)
		this.noOneNear = target == null ? this.noOneNear + 1 : 0;
		if (this.noOneNear > 200 && this.tickCount % 20 == 0 && this.mode != RISING) {
			this.heal(2.0F);
		}
		final boolean whole = !this.split || this.pieces().isEmpty();
		switch (this.mode) {
			case RISING -> this.rising(level);
			case CIRCLING -> this.circling(level, target);
			case WINDUP -> this.windup(target);
			case DIVING -> this.diving(level, target);
			case TO_POOL -> this.toPool(level);
			case POURING -> this.pouring(level);
			case STUNNED -> this.stunned();
			case SEEPING -> this.seeping(level, target);
			case HUNTING -> this.hunting(level, target, whole);
			case GATHERING -> this.gathering(level, whole);
			case CHARGING -> this.charging(level, target);
			default -> this.setMode(CIRCLING);
		}
		// out of sight too long: it comes through the blocks to you
		if (target != null && this.mode != RISING && this.mode != SEEPING && this.mode != POURING && this.mode != STUNNED && this.mode != TO_POOL
			&& this.mode != CHARGING) {
			this.hidden = this.hasLineOfSight(target) ? 0 : this.hidden + 1;
			if (this.hidden > HIDDEN && target.distanceToSqr(this.homeAt()) < LEASH * LEASH) {
				this.hidden = 0;
				this.seen = 0;
				seeps++;
				this.setMode(SEEPING);
			}
		}

		Vec3 middle = this.homeAt();
		this.outFor = this.home != null && this.mode != 0 && Math.hypot(this.getX() - middle.x, this.getZ() - middle.z) > 13.0 ? this.outFor + 1 : 0;
		if (this.outFor > 100 && !this.homing && this.mode != 6) {
			this.homing = true;
			this.pool = -1;
			this.streamLeft = 0;
			this.setMode(7);
		}
		// (1.32.0) the more it's hurt, the more of the Hive's others it calls up
		if (this.callIn > 0) {
			this.callIn--;
		} else if (this.calls < HiveHelp.CALLS && this.tickCount % 10 == 0 && this.mode != RISING && target != null) {
			this.callHelp(level);
		}
		// joined back into one: split again a while later
		if (this.splitIn > 0 && --this.splitIn == 0 && this.size() >= 2 && this.mode != POURING && this.mode != TO_POOL) {
			this.splitUp(level);
		}
		// never far from home
		if (this.home != null && this.distanceToSqr(this.homeAt()) > (LEASH + 4.0) * (LEASH + 4.0) && this.mode != SEEPING) {
			this.setTarget(null);
			this.steer(this.homeAt().add(0.0, CIRCLE_UP, 0.0), 0.6, 0.2);
		}
		this.bar.setProgress(this.getHealth() / this.getMaxHealth());
	}

	/** At three quarters, half and a quarter of its health (all its pieces' together) it calls: once each in a fight, however much it mends. */
	private void callHelp(final ServerLevel level) {
		final List<HiveSwarm> others = this.pieces();
		float left = this.getHealth();
		for (HiveSwarm other : others) {
			if (other.getId() < this.getId()) {
				return; // (one of its pieces does the calling)
			}
			left += other.getHealth();
		}
		if (left > WHOLE * (1.0F - (this.calls + 1.0F) / (HiveHelp.CALLS + 1.0F))) {
			return;
		}
		this.calls++;
		this.callIn = HiveHelp.AGAIN;
		for (HiveSwarm other : others) {
			other.calls = this.calls;
			other.callIn = this.callIn;
		}
		if (HiveHelp.call(level, this) > 0) {
			this.playSound(HiveContent.SWARM_ROAR, 4.0F, 1.3F);
		}
	}

	private void rising(final ServerLevel level) {
		final Vec3 home = this.homeAt();
		final double k = Math.min(1.0, this.modeTicks / (double) RISE);
		final double y = home.y + 0.5 + (CIRCLE_UP - 0.5 - this.getBbHeight() * 0.5) * k * k * (3.0 - 2.0 * k);
		this.setDeltaMovement(Vec3.ZERO);
		this.setPos(home.x, y, home.z);
		if (this.modeTicks % 10 == 0 && this.home != null) {
			for (int k2 = 0; k2 < 4; k2++) {
				final BlockPos pool = this.home.offset(HivePiece.DX[k2] * HivePiece.POOL_OUT, -1, HivePiece.DZ[k2] * HivePiece.POOL_OUT);
				level.sendParticles(net.minecraft.core.particles.ParticleTypes.GLOW, pool.getX() + 0.5, pool.getY() + 1.0, pool.getZ() + 0.5, 6, 0.6, 0.2, 0.6,
					0.05);
			}
		}
		if (this.modeTicks >= RISE) {
			this.angle = Math.atan2(this.getZ() - home.z, this.getX() - home.x);
			this.setMode(CIRCLING);
			this.playSound(HiveContent.SWARM_ROAR, 4.0F, 1.0F);
		}
	}

	private void circling(final ServerLevel level, final @Nullable LivingEntity target) {
		final Vec3 home = this.homeAt();
		if (this.getRandom().nextInt(400) == 0) {
			this.turn = -this.turn;
		}
		this.angle += this.turn * CIRCLE_TURN * (this.streamLeft > 0 ? 0.5 : 1.0);
		final double out = target == null ? 2.0 : CIRCLE_OUT * Math.sqrt(this.size() / 3.0);
		final double up = CIRCLE_UP + Math.sin(this.tickCount * 0.05) * 1.2;
		this.steer(new Vec3(home.x + Math.cos(this.angle) * out, home.y + up, home.z + Math.sin(this.angle) * out), 0.45, 0.12);
		if (target == null) {
			return;
		}
		this.getLookControl().setLookAt(target, 30.0F, 30.0F);
		// mend when it's hurt (only whole: its pieces have to join up first)
		if (this.getHealth() < this.getMaxHealth() * MEND_BELOW && level.getGameTime() - this.lastMend > MEND_AGAIN && this.pieces().isEmpty()) {
			final int pool = this.nearestPool(level);
			if (pool >= 0) {
				this.pool = pool;
				this.streamLeft = 0;
				this.setMode(TO_POOL);
				return;
			}
		}
		// (1.30.1) its spear (whole only, between streams)
		if (--this.lanceIn <= 0 && this.streamLeft == 0 && this.hasLineOfSight(target) && this.pieces().isEmpty()) {
			this.lanceIn = this.lancePaced();
			this.diveIn = Math.max(this.diveIn, BREATHER + LANCE_AIM + LANCE_LOCK);
			this.lanceWay = null;
			this.setMode(CHARGING);
			this.playSound(HiveContent.SWARM_LANCE_CHARGE, 4.0F, 1.0F);
			return;
		}
		this.streams(level, target, STREAM_CUBES, HiveCube.DAMAGE);
		if (--this.diveIn <= 0 && this.hasLineOfSight(target)) {
			this.diveIn = this.paced(DIVE_MIN, DIVE_MORE);
			this.lanceIn = Math.max(this.lanceIn, BREATHER + DIVE_WINDUP);
			this.streamLeft = 0;
			this.setMode(WINDUP);
			this.playSound(HiveContent.SWARM_DIVE, 3.0F, 0.8F);
		}
	}

	/** Its streams: every so often (in sight), a run of cubes at where you'll be. */
	private void streams(final ServerLevel level, final LivingEntity target, final int cubes, final float damage) {
		if (this.streamLeft > 0) {
			if (this.modeTicks % STREAM_GAP == 0) {
				this.streamLeft--;
				this.shoot(level, target, damage);
			}
			return;
		}
		if (--this.streamIn <= 0 && this.hasLineOfSight(target)) {
			this.streamIn = this.paced(STREAM_MIN, STREAM_MORE);
			this.streamLeft = cubes;
			this.playSound(HiveContent.SWARM_STREAM, 2.5F, 0.9F + this.getRandom().nextFloat() * 0.2F);
		}
	}

	private void shoot(final ServerLevel level, final LivingEntity target, final float damage) {
		final Vec3 from = this.getBoundingBox().getCenter();
		final Vec3 at = target.getBoundingBox().getCenter();
		final double time = at.distanceTo(from) / CUBE_SPEED;
		final Vec3 lead = at.add(target.getDeltaMovement().multiply(1.0, 0.0, 1.0).scale(time * 0.8));
		final Vec3 way = lead.subtract(from).normalize();
		final HiveCube cube = HiveContent.HIVE_CUBE.create(level, EntitySpawnReason.TRIGGERED);
		if (cube == null) {
			return;
		}
		final Vec3 start = from.add(way.scale(this.getBbWidth() * 0.45));
		cube.setPos(start.x, start.y, start.z);
		cube.setOwner(this);
		cube.setDamage(damage);
		cube.shoot(way.x, way.y, way.z, (float) CUBE_SPEED, 2.5F);
		level.addFreshEntity(cube);
	}

	private void windup(final @Nullable LivingEntity target) {
		this.setDeltaMovement(this.getDeltaMovement().scale(0.8));
		if (target == null) {
			this.setMode(CIRCLING);
			return;
		}
		this.getLookControl().setLookAt(target, 30.0F, 30.0F);
		if (this.modeTicks >= DIVE_WINDUP) {
			// (aimed so its middle passes through yours, but no lower than it can go: it sweeps along the floor through you)
			this.diveFrom = this.getBoundingBox().getCenter();
			final Vec3 at = target.getBoundingBox().getCenter();
			final double low = target.getY() + this.getBbHeight() * 0.5 - 0.2;
			this.diveWay = new Vec3(at.x, Math.max(at.y, low), at.z).subtract(this.diveFrom).normalize();
			this.diveHit = false;
			dives++;
			diveNearest = Double.MAX_VALUE;
			diveTrace = String.format(java.util.Locale.ROOT, "from %.1f %.1f %.1f at %.1f %.1f %.1f;", this.diveFrom.x, this.diveFrom.y, this.diveFrom.z,
				target.getBoundingBox().getCenter().x, target.getBoundingBox().getCenter().y, target.getBoundingBox().getCenter().z);
			this.setMode(DIVING);
		}
	}

	// ---------------------------------------------------------------- its spear (1.30.1)

	/** Where a spear from here this way ends: the first block in the way, or as far as it reaches. */
	private Vec3 lanceEnd(final ServerLevel level, final Vec3 from, final Vec3 way) {
		final Vec3 far = from.add(way.scale(LANCE_REACH));
		final net.minecraft.world.phys.BlockHitResult hit = level.clip(new net.minecraft.world.level.ClipContext(from, far,
			net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, this));
		return hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? far : hit.getLocation();
	}

	/**
	 * Drawing its spear in: it follows you for LANCE_AIM ticks, then holds still for LANCE_LOCK and strikes. The line it'll
	 * strike along shows in light the whole time: dim and thin while it follows you, bright once it's locked.
	 */
	private void charging(final ServerLevel level, final @Nullable LivingEntity target) {
		this.setDeltaMovement(this.getDeltaMovement().scale(0.75));
		final Vec3 from = this.getBoundingBox().getCenter();
		if (this.modeTicks <= LANCE_AIM || this.lanceWay == null) {
			if (!this.good(target)) {
				this.lanceWay = null;
				this.setMode(CIRCLING);
				return;
			}
			this.getLookControl().setLookAt(target, 30.0F, 30.0F);
			final Vec3 way = target.getBoundingBox().getCenter().subtract(from);
			this.lanceWay = way.lengthSqr() > 1.0E-4 ? way.normalize() : new Vec3(0.0, -1.0, 0.0);
		}
		final boolean locked = this.modeTicks > LANCE_AIM;
		if (this.modeTicks % 2 == 0 || locked) {
			final Vec3 end = this.lanceEnd(level, from, this.lanceWay);
			final double length = end.distanceTo(from);
			final net.minecraft.core.particles.DustParticleOptions dust = new net.minecraft.core.particles.DustParticleOptions(locked ? 0xE8FFFF : 0x7CF7EE,
				locked ? 1.1F : 0.8F);
			for (double d = 1.0; d < length; d += locked ? 0.45 : 0.6) {
				final Vec3 at = from.add(this.lanceWay.scale(d));
				level.sendParticles(dust, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
			}
		}
		if (this.modeTicks >= LANCE_AIM + LANCE_LOCK) {
			this.strike(level, from, this.lanceWay);
			this.lanceWay = null;
			this.angle = Math.atan2(this.getZ() - this.homeAt().z, this.getX() - this.homeAt().x);
			this.setMode(CIRCLING);
		}
	}

	/** The spear strikes: everyone along the line (near enough it) is hit, and a nanite body is shaken loose. */
	private void strike(final ServerLevel level, final Vec3 from, final Vec3 way) {
		final Vec3 end = this.lanceEnd(level, from, way);
		lances++;
		lanceTrace = String.format(java.util.Locale.ROOT, "from %.1f %.1f %.1f to %.1f %.1f %.1f (%.1f blocks)", from.x, from.y, from.z, end.x, end.y,
			end.z, end.distanceTo(from));
		this.playSound(HiveContent.SWARM_LANCE, 5.0F, 1.0F);
		final net.minecraft.core.particles.DustParticleOptions dust = new net.minecraft.core.particles.DustParticleOptions(0x5CF2E8, 1.4F);
		final double length = end.distanceTo(from);
		for (double d = 0.8; d < length; d += 0.3) {
			final Vec3 at = from.add(way.scale(d));
			level.sendParticles(dust, at.x, at.y, at.z, 2, 0.06, 0.06, 0.06, 0.02);
		}
		level.sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, end.x, end.y, end.z, 14, 0.25, 0.25, 0.25, 0.25);
		final AABB along = new AABB(from, end).inflate(LANCE_WIDTH + 1.0);
		for (LivingEntity hit : level.getEntitiesOfClass(LivingEntity.class, along, e -> e != this && !(e instanceof HiveSwarm) && e.isAlive()
			&& !HiveHelp.called(e) && !(e instanceof Player p && (p.isCreative() || p.isSpectator())))) {
			final AABB box = hit.getBoundingBox().inflate(LANCE_WIDTH);
			if (!box.contains(from) && box.clip(from, end).isEmpty()) {
				continue;
			}
			final float before = hit.getHealth() + hit.getAbsorptionAmount();
			if (hit.hurtServer(level, NanoDamage.of(level, NanoDamage.UNBINDING, this, this), LANCE_HIT)) {
				lanceHits++;
			}
			lanceTook = before - hit.getHealth() - hit.getAbsorptionAmount();
			if (hit instanceof ServerPlayer player) {
				nanotechbody.server.ChillServer.loosen(player, nanotechbody.server.ChillServer.LOOSE_TICKS, "The Unbound's spear");
			}
		}
	}

	private void diving(final ServerLevel level, final @Nullable LivingEntity target) {
		// meeting the floor (or the dome), it slides along it rather than stopping
		if (this.verticalCollision && this.diveWay != null && this.modeTicks > 1) {
			final Vec3 flat = new Vec3(this.diveWay.x, 0.0, this.diveWay.z);
			this.diveWay = flat.lengthSqr() > 1.0E-4 ? flat.normalize() : this.diveWay;
		}
		final Vec3 way = this.diveWay != null ? this.diveWay : Vec3.ZERO;
		this.setDeltaMovement(way.scale(DIVE_SPEED));
		if (!this.diveHit) {
			for (LivingEntity hit : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(0.3),
				e -> e != this && !(e instanceof HiveSwarm) && !HiveHelp.called(e) && e.isAlive()
					&& !(e instanceof Player p && (p.isCreative() || p.isSpectator())))) {
				// (1.31.0) its touch unbinds nanites: a nanite body it dives into is shaken loose first, so the dive lands with
				// no suit armor to take it (a softer dive: half of one into a plain player's armor)
				final boolean nanites = hit instanceof ServerPlayer player && nanotechbody.form.NanoAttachments.get(player).absorbed()
					&& !player.isCreative() && !player.isSpectator();
				if (nanites) {
					nanotechbody.server.ChillServer.loosen((ServerPlayer) hit, DIVE_LOOSE, "The Unbound's dive");
					nanotechbody.server.NanoServer.suitArmorOff((ServerPlayer) hit);
				}
				if (hit.hurtServer(level, NanoDamage.of(level, NanoDamage.NANITE_SWARM, this, this), nanites ? DIVE_ON_NANITES : DIVE_HIT)) {
					hit.push(way.x * 1.2, 0.35, way.z * 1.2);
					this.diveHit = true;
					diveHits++;
				}
			}
		}
		if (target != null) {
			diveNearest = Math.min(diveNearest, this.getBoundingBox().getCenter().distanceTo(target.getBoundingBox().getCenter()));
		}
		final boolean far = this.diveFrom == null || this.getBoundingBox().getCenter().distanceTo(this.diveFrom) > 26.0;
		final boolean past = target != null && this.diveFrom != null && this.getBoundingBox().getCenter().distanceTo(this.diveFrom)
			> target.getBoundingBox().getCenter().distanceTo(this.diveFrom) + 5.0;
		if (this.modeTicks > 40 || far || past || this.horizontalCollision && this.modeTicks > 2) {
			diveEnd = this.modeTicks > 40 ? "time" : far ? "far" : past ? "past you" : "wall";
			final Vec3 c = this.getBoundingBox().getCenter();
			diveTrace += String.format(java.util.Locale.ROOT, " ended at %.1f %.1f %.1f after %d ticks", c.x, c.y, c.z, this.modeTicks);
			this.angle = Math.atan2(this.getZ() - this.homeAt().z, this.getX() - this.homeAt().x);
			this.setMode(this.split && !this.pieces().isEmpty() ? HUNTING : CIRCLING);
		}
	}

	// ---------------------------------------------------------------- the pools

	/** Can it mend in pool k (there, with most of its nanites, not frozen)? */
	public boolean poolUsable(final Level level, final int k) {
		if (this.home == null) {
			return false;
		}
		final BlockPos middle = this.home.offset(HivePiece.DX[k] * HivePiece.POOL_OUT, -1, HivePiece.DZ[k] * HivePiece.POOL_OUT);
		int there = 0;
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				final BlockState state = level.getBlockState(middle.offset(dx, 0, dz));
				if (state.is(Bloom.NANITE_POOL)) {
					if (nanotechbody.bloom.NanitePoolBlock.frozen(state)) {
						return false;
					}
					there++;
				}
			}
		}
		return there >= 5;
	}

	private int nearestPool(final Level level) {
		int best = -1;
		double nearest = Double.MAX_VALUE;
		for (int k = 0; k < 4; k++) {
			if (this.poolUsable(level, k)) {
				final double far = this.poolAt(k).distanceToSqr(this.position());
				if (far < nearest) {
					nearest = far;
					best = k;
				}
			}
		}
		return best;
	}

	/** Pool k's surface (its middle). */
	private Vec3 poolAt(final int k) {
		final Vec3 home = this.homeAt();
		return new Vec3(home.x + HivePiece.DX[k] * HivePiece.POOL_OUT, home.y - 0.1, home.z + HivePiece.DZ[k] * HivePiece.POOL_OUT);
	}

	private void toPool(final ServerLevel level) {
		if (this.pool < 0 || !this.poolUsable(level, this.pool)) {
			this.pool = this.nearestPool(level);
			if (this.pool < 0) {
				this.lastMend = level.getGameTime();
				this.setMode(CIRCLING);
				return;
			}
		}
		final Vec3 over = this.poolAt(this.pool).add(0.0, this.getBbHeight() * 0.5 + 0.3, 0.0);
		this.steer(over, 0.55, 0.2);
		if (this.getBoundingBox().getCenter().distanceTo(over) < 1.2 || this.modeTicks > 160) {
			this.setMode(POURING);
			this.playSound(HiveContent.SWARM_POUR, 3.0F, 0.9F);
		}
	}

	private void pouring(final ServerLevel level) {
		if (this.pool < 0 || !this.poolUsable(level, this.pool)) {
			// the pool froze (or went) under it: thrown out, stunned, and the cold hurts
			this.lastMend = level.getGameTime();
			this.setMode(STUNNED);
			this.hurtServer(level, this.damageSources().freeze(), COLD_HURT);
			this.playSound(HiveContent.SWARM_HURT, 3.0F, 0.6F);
			HiveRules.thrownOut(this);
			return;
		}
		final Vec3 in = this.poolAt(this.pool).add(0.0, this.getBbHeight() * 0.3, 0.0);
		this.steer(in, 0.3, 0.3);
		this.heal(POUR_MEND);
		if (this.modeTicks % 5 == 0) {
			final Vec3 at = this.poolAt(this.pool);
			level.sendParticles(net.minecraft.core.particles.ParticleTypes.GLOW, at.x, at.y + 0.9, at.z, 4, 0.8, 0.1, 0.8, 0.02);
		}
		if (this.modeTicks >= POUR || this.getHealth() >= this.getMaxHealth()) {
			this.lastMend = level.getGameTime();
			this.pool = -1;
			this.setMode(CIRCLING);
		}
	}

	private void stunned() {
		this.setDeltaMovement(this.getDeltaMovement().multiply(0.6, 1.0, 0.6).add(0.0, -0.04, 0.0));
		if (this.modeTicks >= STUN) {
			this.setMode(this.split && !this.pieces().isEmpty() ? HUNTING : CIRCLING);
		}
	}

	// ---------------------------------------------------------------- hiding from it

	private void seeping(final ServerLevel level, final @Nullable LivingEntity target) {
		if (this.homing) {
			Vec3 way = this.homeAt().add(0.0, 4.5, 0.0).subtract(this.getBoundingBox().getCenter());
			double far = way.length();
			this.setDeltaMovement(far < 0.5 ? Vec3.ZERO : way.scale(Math.min(0.44799999999999995, far) / far));
			if (Math.hypot(way.x, way.z) < 8.0 && level.noCollision(this, this.getBoundingBox())) {
				this.homing = false;
				this.hidden = 0;
				this.angle = Math.atan2(this.getZ() - this.homeAt().z, this.getX() - this.homeAt().x);
				this.setMode(this.split && !this.pieces().isEmpty() ? 8 : 1);
			}
			return; // (on its way home: nobody there counts; with nobody there at all this used to stop the game)
		} else if (target == null) {
			this.setMode(this.split && !this.pieces().isEmpty() ? HUNTING : CIRCLING);
			return;
		}
		final Vec3 to = target.getBoundingBox().getCenter();
		final Vec3 way = to.subtract(this.getBoundingBox().getCenter());
		final double far = way.length();
		this.setDeltaMovement(far < 0.5 ? Vec3.ZERO : way.scale(Math.min(SEEP_SPEED, far) / far));
		if (this.getBoundingBox().inflate(0.4).intersects(target.getBoundingBox()) && --this.biteIn <= 0) {
			this.biteIn = 20;
			seepBites++;
			target.hurtServer(level, NanoDamage.of(level, NanoDamage.NANITE_SWARM, this, this), SEEP_BITE);
		}
		// it picks apart the blocks round you as it comes (where the game lets mobs break blocks)
		if (this.modeTicks % 10 == 0 && level.getGameRules().get(GameRules.MOB_GRIEFING) && far < 6.0) {
			HiveRules.pickApart(level, this, BlockPos.containing(to));
		}
		this.seen = this.hasLineOfSight(target) ? this.seen + 1 : 0;
		if (this.seen > 20 && level.noCollision(this, this.getBoundingBox())) {
			this.setMode(this.split && !this.pieces().isEmpty() ? HUNTING : CIRCLING);
		}
	}

	// ---------------------------------------------------------------- split in three

	private void splitUp(final ServerLevel level) {
		final int pieces = this.size();
		if (pieces < 2) {
			return;
		}
		final float each = this.getHealth() / pieces;
		this.split = true;
		this.splitOnce = true;
		this.splitIn = -1;
			this.apart = this.tickCount;
		this.setSize(1);
		this.setHealth(each);
		this.setMode(HUNTING);
		final Vec3 at = this.getBoundingBox().getCenter();
		for (int i = 0; i < pieces; i++) {
			final double a = this.getRandom().nextDouble() * Math.PI * 2.0;
			final Vec3 out = new Vec3(Math.cos(a) * 0.7, 0.25, Math.sin(a) * 0.7);
			if (i == 0) {
				this.setDeltaMovement(out);
				this.burst = 20;
				continue;
			}
			final HiveSwarm piece = HiveContent.HIVE_SWARM.create(level, EntitySpawnReason.EVENT);
			if (piece == null) {
				continue;
			}
			piece.home = this.home;
			piece.group = this.group;
			piece.split = true;
			piece.splitOnce = true;
			piece.lastMend = this.lastMend;
			piece.calls = this.calls;
			piece.callIn = this.callIn;
						piece.apart = piece.tickCount;
			piece.setSize(1);
			piece.setHealth(each);
			piece.snapTo(at.x, at.y - piece.getBbHeight() * 0.5, at.z, this.getYRot(), 0.0F);
			piece.setMode(HUNTING);
			piece.setDeltaMovement(out);
			piece.burst = 20;
			piece.setTarget(this.getTarget());
			level.addFreshEntity(piece);
		}
		this.playSound(HiveContent.SWARM_SPLIT, 4.0F, 1.0F);
	}

	private void hunting(final ServerLevel level, @Nullable final LivingEntity target, final boolean whole) {
		if (whole) {
			this.becomeWhole(level);
		} else if (level.getGameTime() % 300L >= 200L && this.tickCount - this.apart > 160) {
			this.setMode(9);
		} else if (this.burst > 0) {
			this.burst--;
		} else if (target == null) {
			double a = this.getId() * 2.1 + this.tickCount * 0.03;
			this.steer(this.homeAt().add(Math.cos(a) * 4.0, 4.5, Math.sin(a) * 4.0), 0.4, 0.1);
		} else {
			this.getLookControl().setLookAt(target, 30.0F, 30.0F);
			Vec3 at = target.getBoundingBox().getCenter();
			if ((level.getGameTime() + this.getId() * 17L) % 50L < 16L) {
				this.steer(at, 0.65, 0.25);
			} else {
				double a = this.getId() * 2.1 + this.tickCount * 0.045;
				this.steer(at.add(Math.cos(a) * 4.0, 1.2 + Math.sin(this.tickCount * 0.07) * 0.6, Math.sin(a) * 4.0), 0.45, 0.15);
			}

			if (--this.biteIn <= 0 && this.getBoundingBox().inflate(0.4).intersects(target.getBoundingBox())) {
				this.biteIn = 15;
				target.hurtServer(level, NanoDamage.of(level, NanoDamage.NANITE_SWARM, this, this), 6.0F);
			}

			if (this.distanceTo(target) > 4.0) {
				this.streams(level, target, 3, 2.25F);
			}
		}
	}

	private void gathering(final ServerLevel level, final boolean whole) {
		if (whole) {
			this.becomeWhole(level);
			return;
		}
		if (level.getGameTime() % CYCLE < GATHER_FROM) {
			this.setMode(HUNTING);
			return;
		}
		final List<HiveSwarm> pieces = this.pieces();
		Vec3 middle = this.getBoundingBox().getCenter();
		for (HiveSwarm piece : pieces) {
			middle = middle.add(piece.getBoundingBox().getCenter());
		}
		middle = middle.scale(1.0 / (pieces.size() + 1));
		this.steer(middle, 0.55, 0.2);
		// touching another piece: the one with the lower number takes the other in
		for (HiveSwarm piece : pieces) {
			if (this.getId() < piece.getId() && this.getBoundingBox().inflate(0.5).intersects(piece.getBoundingBox())) {
				final float health = this.getHealth() + piece.getHealth();
				this.setSize(this.size() + piece.size());
				this.setHealth(health);
				this.calls = Math.max(this.calls, piece.calls);
				piece.discard();
				this.playSound(HiveContent.SWARM_JOIN, 3.0F, 1.0F);
				level.sendParticles(net.minecraft.core.particles.ParticleTypes.GLOW, this.getX(), this.getY() + this.getBbHeight() * 0.5, this.getZ(), 20, 0.6,
					0.6, 0.6, 0.05);
				break;
			}
		}
	}

	private void becomeWhole(final ServerLevel level) {
		this.split = false;
		this.splitIn = this.size() >= 2 ? SPLIT_AGAIN : -1;
		this.angle = Math.atan2(this.getZ() - this.homeAt().z, this.getX() - this.homeAt().x);
		this.setMode(CIRCLING);
	}

	// ---------------------------------------------------------------- hurt

	@Override
	public boolean hurtServer(final ServerLevel level, final DamageSource source, final float amount) {
		// a snowball on it while it pours into a pool freezes the pool under it (and that throws it out)
		if (source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball) {
			if (this.mode == POURING && this.pool >= 0 && this.home != null) {
				nanotechbody.bloom.NanitePoolBlock.freeze(level, this.home.offset(HivePiece.DX[this.pool] * HivePiece.POOL_OUT, -1,
					HivePiece.DZ[this.pool] * HivePiece.POOL_OUT));
			}
			return false;
		}
		if (this.mode == RISING || source.is(DamageTypeTags.IS_DROWNING) || source.is(DamageTypeTags.IS_FALL)
			|| source.getEntity() instanceof HiveSwarm || source.getDirectEntity() instanceof HiveCube
			|| source.getEntity() != null && HiveHelp.called(source.getEntity())) {
			return false;
		}
		if (source.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL)) {
			return false;
		}
		float hurt = amount;
		if (source.is(DamageTypeTags.IS_FIRE)) {
			hurt *= FIRE_HURTS;
		} else if (splashedWithWater(source)) {
			hurt = SPLASH_WATER;
		} else if (source.is(DamageTypeTags.IS_PROJECTILE)) {
			hurt *= SHOTS_HURT;
		}
		if (this.mode == POURING || this.mode == STUNNED) {
			hurt *= OPEN_HURTS;
		}
		final boolean hit = super.hurtServer(level, source, hurt);
		// at half its health, the whole of it splits in three
		if (hit && this.isAlive() && !this.splitOnce && this.size() == 3 && this.getHealth() <= WHOLE * 0.5F) {
			this.splitUp(level);
		}
		return hit;
	}

	private static boolean splashedWithWater(final DamageSource source) {
		if (!(source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.throwableitemprojectile.AbstractThrownPotion potion)) {
			return false;
		}
		final net.minecraft.world.item.alchemy.PotionContents contents = potion.getItem().get(net.minecraft.core.component.DataComponents.POTION_CONTENTS);
		return contents != null && contents.is(net.minecraft.world.item.alchemy.Potions.WATER);
	}

	@Override
	public boolean isSensitiveToWater() {
		return true;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean canBeCollidedWith(final @Nullable Entity entity) {
		return false;
	}

	@Override
	public boolean causeFallDamage(final double fallDistance, final float multiplier, final DamageSource source) {
		return false;
	}

	@Override
	public boolean removeWhenFarAway(final double distance) {
		return false;
	}

	@Override
	public boolean canUsePortal(final boolean allowPassengers) {
		return false;
	}

	// ---------------------------------------------------------------- beaten

	/** Is this the last of it (no other piece of it about)? */
	private boolean last() {
		return this.pieces().isEmpty();
	}

	@Override
	public void die(final DamageSource source) {
		final boolean last = this.last();
		super.die(source);
		if (last && this.level() instanceof ServerLevel level && this.home != null) {
			HiveRules.beaten(level, this);
		}
	}

	@Override
	protected void dropCustomDeathLoot(final ServerLevel level, final DamageSource source, final boolean recentlyHit) {
		super.dropCustomDeathLoot(level, source, recentlyHit);
		if (this.last()) {
			final net.minecraft.world.entity.item.ItemEntity heart = this.spawnAtLocation(level, new ItemStack(Bloom.SWARM_HEART));
			if (heart != null) {
				heart.setExtendedLifetime();
				heart.setGlowingTag(true);
			}
			this.spawnAtLocation(level, new ItemStack(nanotechbody.item.NanoItems.SEED_NANITES, 4 + this.getRandom().nextInt(4)));
		} else {
			this.spawnAtLocation(level, new ItemStack(nanotechbody.item.NanoItems.SEED_NANITES, 1 + this.getRandom().nextInt(2)));
		}
	}

	@Override
	protected int getBaseExperienceReward(final ServerLevel level) {
		return this.last() ? 250 : 15;
	}

	// ---------------------------------------------------------------- its boss bar

	@Override
	public void startSeenByPlayer(final ServerPlayer player) {
		super.startSeenByPlayer(player);
		this.bar.addPlayer(player);
	}

	@Override
	public void stopSeenByPlayer(final ServerPlayer player) {
		super.stopSeenByPlayer(player);
		this.bar.removePlayer(player);
	}

	@Override
	public void setCustomName(final net.minecraft.network.chat.@Nullable Component name) {
		super.setCustomName(name);
		this.bar.setName(this.getDisplayName());
	}

	/** (Tests: who can see its bar.) */
	public int barSeenBy() {
		return this.bar.getPlayers().size();
	}

	// ---------------------------------------------------------------- saved

	@Override
	protected void addAdditionalSaveData(final ValueOutput output) {
		super.addAdditionalSaveData(output);
		if (this.home != null) {
			output.store("Home", BlockPos.CODEC, this.home);
		}
		output.store("Group", UUIDUtil.CODEC, this.group);
		output.putInt("Size", this.size());
		output.putInt("Mode", this.mode);
		output.putBoolean("Split", this.split);
		output.putBoolean("SplitOnce", this.splitOnce);
		output.putInt("SplitIn", this.splitIn);
		output.putLong("LastMend", this.lastMend);
		output.putInt("Calls", this.calls);
	}

	@Override
	protected void readAdditionalSaveData(final ValueInput input) {
		super.readAdditionalSaveData(input);
		this.home = input.read("Home", BlockPos.CODEC).orElse(null);
		this.group = input.read("Group", UUIDUtil.CODEC).orElse(this.group);
		this.entityData.set(SIZE, Math.clamp(input.getIntOr("Size", 3), 1, 3));
		this.split = input.getBooleanOr("Split", false);
		this.splitOnce = input.getBooleanOr("SplitOnce", this.split);
		this.splitIn = input.getIntOr("SplitIn", -1);
		this.lastMend = input.getLongOr("LastMend", -10000L);
		this.calls = input.getIntOr("Calls", 0);
		final int mode = input.getIntOr("Mode", CIRCLING);
		this.setMode(mode == RISING || mode == SEEPING || mode == CHARGING ? CIRCLING : mode);
		if (this.hasCustomName()) {
			this.bar.setName(this.getDisplayName());
		}
	}

	// ---------------------------------------------------------------- sounds

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return HiveContent.SWARM_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(final DamageSource source) {
		return HiveContent.SWARM_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return this.last() ? HiveContent.SWARM_DEATH : NanoSounds.NANITE_SWARM_DEATH;
	}

	@Override
	protected float getSoundVolume() {
		return 3.0F;
	}

	@Override
	public int getAmbientSoundInterval() {
		return 60;
	}

	@Override
	protected void playStepSound(final BlockPos pos, final BlockState state) {
	}

	@Override
	public void checkDespawn() {
		if (this.level().getDifficulty() == Difficulty.PEACEFUL) {
			this.discard();
		}
	}
}
