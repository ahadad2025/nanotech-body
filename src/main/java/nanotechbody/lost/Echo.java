package nanotechbody.lost;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import nanotechbody.NanoSounds;
import nanotechbody.Versions;
import nanotechbody.hive.HiveContent;
import nanotechbody.hive.HiveCube;
import nanotechbody.server.Advance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent.BossBarColor;
import net.minecraft.world.BossEvent.BossBarOverlay;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The Echo, at the core of a Lost Signal (1.33.0): a pale shape of whoever came near, doing what they did four seconds ago
 * on the other side of the middle. At two thirds of its life a second one comes, two seconds behind you, and at one third a
 * third that does what you do as you do it. They have one life between them, and no blow takes more than a tenth of it.
 */
public class Echo extends Monster {
	private static final EntityDataAccessor<Boolean> OTHER = SynchedEntityData.defineId(Echo.class, EntityDataSerializers.BOOLEAN);
	public static final float HEALTH = 120.0F;
	/** At most this much from one blow, however hard. */
	public static final float MOST_BLOW = HEALTH / 10.0F;
	/** How far behind you each of the three is (ticks). */
	private static final int[] DELAYS = {Steps.BACK, 40, 0};
	/** Nothing hurts them for this long after another one has come (ticks). */
	public static final int SAFE = 40;
	public static final float BLOW = 6.0F;
	public static final double REACH = 3.2;
	public static final float TOUCH = 3.0F;
	public static final float SHOT = 4.0F;
	/** It gathers itself for this long before it does anything (ticks). */
	public static final int GATHERS = 40;
	/** It keeps to whoever is this near the middle (blocks), and goes when nobody has been for WAITS ticks. */
	public static final double FOLLOWS = 40.0;
	public static final int WAITS = 100;
	/** (For the tests.) */
	public static int blows;
	public static int hits;
	public static int shots;
	private @Nullable Vec3 middle;
	private @Nullable BlockPos core;
	private @Nullable UUID whom;
	/** The first one knows the others, they know it; which of them this is (0, 1 or 2). */
	private final List<Echo> others = new ArrayList<>();
	private @Nullable Echo first;
	private int nth;
	private long safeTill;
	private int alone;
	private int touched;
	private boolean told;
	private final ServerBossEvent bar;

	public Echo(final EntityType<? extends Echo> type, final Level level) {
		super(type, level);
		this.setNoGravity(true);
		this.noPhysics = true;
		this.xpReward = 40;
		this.bar = new ServerBossEvent(UUID.randomUUID(), this.getDisplayName(), BossBarColor.WHITE, BossBarOverlay.PROGRESS);
	}

	public static Builder createAttributes() {
		return Monster.createMonsterAttributes()
			.add(Attributes.MAX_HEALTH, HEALTH)
			.add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
			.add(Attributes.FOLLOW_RANGE, FOLLOWS)
			.add(Attributes.ATTACK_DAMAGE, BLOW);
	}

	static @Nullable Echo rise(final ServerLevel level, final BlockPos core, final ServerPlayer player) {
		Echo echo = Lost.ECHO.create(level, EntitySpawnReason.EVENT);
		if (echo == null) {
			return null;
		}

		echo.core = core.immutable();
		echo.middle = new Vec3(core.getX() + 0.5, core.getY(), core.getZ() + 0.5);
		echo.whom = player.getUUID();
		Vec3 at = echo.across(player.position());
		echo.snapTo(at.x, at.y, at.z, player.getYRot() + 180.0F, 0.0F);
		level.addFreshEntity(echo);
		level.playSound(null, at.x, at.y, at.z, NanoSounds.ECHO_RISE, SoundSource.HOSTILE, 2.0F, 1.0F);
		return echo;
	}

	@Override
	protected void defineSynchedData(final net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(OTHER, false);
	}

	public boolean other() {
		return this.entityData.get(OTHER);
	}

	public float gathered(final float partial) {
		return Math.min(1.0F, (this.tickCount + partial) / GATHERS);
	}

	/** Where it is while you're there: the first across the middle from you, the second across it one way only, the third the other way. */
	private Vec3 across(final Vec3 at) {
		final Vec3 mid = this.middle == null ? this.position() : this.middle;
		return new Vec3(this.nth == 2 ? at.x : 2.0 * mid.x - at.x, at.y, this.nth == 1 ? at.z : 2.0 * mid.z - at.z);
	}

	private float across(final float yaw) {
		return Mth.wrapDegrees(this.nth == 1 ? -yaw : this.nth == 2 ? 180.0F - yaw : yaw + 180.0F);
	}

	private static boolean fair(final ServerPlayer player) {
		return player.isAlive() && !player.isCreative() && !player.isSpectator();
	}

	private @Nullable ServerPlayer whom(final ServerLevel level) {
		Vec3 mid = this.middle;
		if (mid == null) {
			return null;
		}

		ServerPlayer nearest = null;
		double least = FOLLOWS * FOLLOWS;

		for (ServerPlayer player : level.players()) {
			double d = player.position().distanceToSqr(mid);
			if (fair(player) && d < FOLLOWS * FOLLOWS) {
				if (player.getUUID().equals(this.whom)) {
					return player;
				}

				if (d < least) {
					least = d;
					nearest = player;
				}
			}
		}

		return nearest;
	}

	@Override
	public void tick() {
		super.tick();
		if (!(this.level() instanceof ServerLevel level)) {
			if (this.random.nextInt(this.tickCount < GATHERS ? 1 : 6) == 0) {
				this.level().addParticle(ParticleTypes.END_ROD, this.getRandomX(0.7), this.getRandomY(), this.getRandomZ(0.7), 0.0, 0.01, 0.0);
			}
		} else if (!this.isDeadOrDying()) {
			if (this.middle == null) {
				this.middle = this.position();
			}

			if (!this.other() || this.first != null && this.first.isAlive()) {
				this.setDeltaMovement(Vec3.ZERO);
				ServerPlayer player = this.other() && this.first != null ? this.first.whom(level) : this.whom(level);
				if (player == null) {
					if (++this.alone >= WAITS && !this.other()) {
						this.leave(level);
					}
				} else {
					this.alone = 0;
					this.whom = player.getUUID();
					Steps.Step step = Steps.ago(this.whom, DELAYS[this.nth]);
					if (step != null && step.world() == level.dimension()) {
						Vec3 at = this.across(step.at());
						this.setPos(at.x, at.y, at.z);
						this.setYRot(this.across(step.yaw()));
						this.setXRot(step.pitch());
						this.setYHeadRot(this.getYRot());
						this.setShiftKeyDown(step.crouching());
						this.setPose(step.crouching() ? Pose.CROUCHING : Pose.STANDING);
						if (this.tickCount > GATHERS) {
							if (step.swung()) {
								this.strike(level);
							}

							if (step.shot()) {
								this.shoot(level);
							}

							this.touch(level);
						}

						if (!this.other()) {
							this.bar.setProgress(this.getHealth() / this.getMaxHealth());
						}
					}
				}
			} else {
				this.fade(level);
			}
		}
	}

	private void strike(final ServerLevel level) {
		blows++;
		Versions.swing(this);
		level.playSound(null, this.getX(), this.getY(), this.getZ(), NanoSounds.ECHO_SWING, SoundSource.HOSTILE, 0.6F, 0.9F + this.random.nextFloat() * 0.2F);
		Vec3 eye = this.getEyePosition();
		Vec3 look = this.getLookAngle();

		for (ServerPlayer player : level.players()) {
			if (fair(player)) {
				AABB box = player.getBoundingBox();
				Vec3 near = new Vec3(Math.clamp(eye.x, box.minX, box.maxX), Math.clamp(eye.y, box.minY, box.maxY), Math.clamp(eye.z, box.minZ, box.maxZ));
				Vec3 to = box.getCenter().subtract(eye);
				if (near.distanceToSqr(eye) <= REACH * REACH
					&& (to.lengthSqr() < 1.0 || to.normalize().dot(look) > 0.35)
					&& player.hurtServer(level, this.damageSources().mobAttack(this), BLOW)) {
					hits++;
				}
			}
		}
	}

	private void shoot(final ServerLevel level) {
		shots++;
		HiveCube cube = new HiveCube(HiveContent.HIVE_CUBE, level);
		cube.setOwner(this);
		cube.setPale();
		cube.setDamage(SHOT);
		Vec3 look = this.getLookAngle();
		Vec3 from = this.getEyePosition().add(look.scale(0.6)).add(0.0, -0.1, 0.0);
		cube.setPos(from.x, from.y, from.z);
		cube.shoot(look.x, look.y, look.z, 1.6F, 0.0F);
		level.addFreshEntity(cube);
		level.playSound(null, this.getX(), this.getY(), this.getZ(), NanoSounds.ECHO_SHOT, SoundSource.HOSTILE, 0.8F, 1.0F);
	}

	private void touch(final ServerLevel level) {
		if (this.touched > 0) {
			this.touched--;
		} else {
			for (ServerPlayer player : level.players()) {
				if (fair(player)
					&& player.getBoundingBox().intersects(this.getBoundingBox())
					&& player.hurtServer(level, this.damageSources().mobAttack(this), TOUCH)) {
					this.touched = 10;
				}
			}
		}
	}

	@Override
	public boolean hurtServer(final ServerLevel level, final DamageSource source, final float damage) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return super.hurtServer(level, source, damage);
		}

		if (source.getEntity() == null || source.getEntity() instanceof Echo || this.tickCount < GATHERS / 2
			|| level.getGameTime() < (this.first != null ? this.first : this).safeTill) {
			return false;
		}
		final float most = Math.min(damage, MOST_BLOW);
		if (!this.other()) {
			final boolean hurt = super.hurtServer(level, source, most);
			final int more = this.others.size();
			if (hurt && this.isAlive() && more < 2 && this.getHealth() <= HEALTH * (2 - more) / 3.0F) {
				this.split(level, more + 1);
			}
			return hurt;
		}
		// (one life between them: the first one's)
		final boolean hurt = this.first != null && this.first.isAlive() && this.first.hurtServer(level, source, most);
		if (hurt) {
			level.broadcastDamageEvent(this, source);
		}
		return hurt;
	}

	/** Another one comes: the second or the third. */
	private void split(final ServerLevel level, final int which) {
		final Echo one = Lost.ECHO.create(level, EntitySpawnReason.EVENT);
		if (one == null) {
			return;
		}
		one.entityData.set(OTHER, true);
		one.nth = which;
		one.core = this.core;
		one.middle = this.middle;
		one.whom = this.whom;
		one.first = this;
		one.xpReward = 0;
		one.snapTo(this.getX(), this.getY(), this.getZ(), this.getYRot(), this.getXRot());
		this.others.add(one);
		this.safeTill = level.getGameTime() + SAFE;
		level.addFreshEntity(one);
		level.playSound(null, this.getX(), this.getY(), this.getZ(), NanoSounds.ECHO_RISE, SoundSource.HOSTILE, 1.6F, 1.15F + 0.15F * which);
	}

	/** (For the tests: the ones that came after the first.) */
	public List<Echo> others() {
		return this.others;
	}

	private void fadeOthers(final ServerLevel level) {
		for (Echo one : this.others) {
			if (one.isAlive()) {
				one.fade(level);
			}
		}
	}

	private void fade(final ServerLevel level) {
		level.sendParticles(new DustParticleOptions(15001844, 1.2F), this.getX(), this.getY() + 0.9, this.getZ(), 50, 0.25, 0.5, 0.25, 0.0);
		level.playSound(null, this.getX(), this.getY(), this.getZ(), NanoSounds.ECHO_FADE, SoundSource.HOSTILE, 1.0F, 1.0F);
		this.discard();
	}

	private @Nullable SignalCoreBlockEntity home(final ServerLevel level) {
		return this.core != null && level.isLoaded(this.core) && level.getBlockEntity(this.core) instanceof SignalCoreBlockEntity home ? home : null;
	}

	private void leave(final ServerLevel level) {
		SignalCoreBlockEntity home = this.home(level);
		if (home != null) {
			home.left(level);
		}

		this.fadeOthers(level);
		this.fade(level);
	}

	@Override
	public void die(final DamageSource source) {
		if (this.level() instanceof ServerLevel level && !this.other() && !this.told) {
			this.told = true;
			this.fadeOthers(level);

			if (this.middle != null) {
				this.setPos(this.middle.x, this.middle.y + (this.core == null ? 0.0 : 1.05), this.middle.z);
			}

			SignalCoreBlockEntity home = this.home(level);
			if (home != null) {
				home.beaten(level);
			}

			Vec3 mid = this.middle;

			for (ServerPlayer player : List.copyOf(level.players())) {
				if (fair(player) && mid != null && player.position().distanceToSqr(mid) < FOLLOWS * FOLLOWS) {
					Advance.award(player, "deja_vu");
				}
			}
		}

		super.die(source);
	}

	@Override
	public void startSeenByPlayer(final ServerPlayer player) {
		super.startSeenByPlayer(player);
		if (!this.other()) {
			this.bar.addPlayer(player);
		}
	}

	@Override
	public void stopSeenByPlayer(final ServerPlayer player) {
		super.stopSeenByPlayer(player);
		this.bar.removePlayer(player);
	}

	@Override
	protected void onBelowWorld() {
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void doPush(final Entity entity) {
	}

	@Override
	public boolean removeWhenFarAway(final double distance) {
		return false;
	}

	@Override
	public boolean canUsePortal(final boolean passengers) {
		return false;
	}

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return NanoSounds.ECHO_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(final DamageSource source) {
		return NanoSounds.ECHO_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return NanoSounds.ECHO_DEATH;
	}
}
