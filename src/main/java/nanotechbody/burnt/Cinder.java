package nanotechbody.burnt;

import java.util.EnumSet;
import nanotechbody.NanoSounds;
import nanotechbody.Versions;
import nanotechbody.server.Advance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public class Cinder extends Monster {
	public static final byte ASLEEP = 0;
	public static final byte AWAKE = 1;
	public static final byte AIMING = 2;
	public static final byte CRACKED = 3;
	private static final EntityDataAccessor<Byte> STATE = SynchedEntityData.defineId(Cinder.class, EntityDataSerializers.BYTE);
	public static final double WAKES = 5.0;
	public static final double WAKES_SNEAKING = 2.0;
	public static final int AIM = 14;
	public static final int REST = 44;
	public static final int CRACKS = 60;
	public static final int SETTLES = 160;
	public static final float SHUT = 0.35F;
	public static final float COLD = 4.0F;
	private int stateTicks;
	private int rest;
	private int idle;
	private float open;
	private float openBefore;
	private float heat;
	private float heatBefore;

	public Cinder(final EntityType<? extends Cinder> type, final Level level) {
		super(type, level);
		this.xpReward = 8;
	}

	public static Builder createAttributes() {
		return Monster.createMonsterAttributes()
			.add(Attributes.MAX_HEALTH, 22.0)
			.add(Attributes.ARMOR, 2.0)
			.add(Attributes.MOVEMENT_SPEED, 0.17)
			.add(Attributes.FOLLOW_RANGE, 18.0)
			.add(Attributes.KNOCKBACK_RESISTANCE, 0.6);
	}

	public static boolean canSpawn(final EntityType<Cinder> type, final ServerLevelAccessor level, final EntitySpawnReason reason, final BlockPos pos, final RandomSource random) {
		if (level.getDifficulty() == Difficulty.PEACEFUL) {
			return false;
		}

		BlockState below = level.getBlockState(pos.below());
		return reason != EntitySpawnReason.NATURAL || below.is(Burnt.SLAGCRUST);
	}

	@Override
	protected void defineSynchedData(final net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(STATE, (byte)0);
	}

	public byte state() {
		return this.entityData.get(STATE);
	}

	private void setState(final byte state) {
		this.entityData.set(STATE, state);
		this.stateTicks = 0;
	}

	public boolean asleep() {
		return this.state() == 0;
	}

	public float open(final float partial) {
		return this.openBefore + (this.open - this.openBefore) * partial;
	}

	public float heat(final float partial) {
		return this.heatBefore + (this.heat - this.heatBefore) * partial;
	}

	public void standUp() {
		this.entityData.set(STATE, (byte)1);
		this.open = 1.0F;
		this.openBefore = 1.0F;
	}

	@Override
	public @Nullable SpawnGroupData finalizeSpawn(final ServerLevelAccessor level, final DifficultyInstance difficulty, final EntitySpawnReason reason, @Nullable final SpawnGroupData data) {
		this.settle();
		return super.finalizeSpawn(level, difficulty, reason, data);
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(1, new Cinder.ThrowGoal(this));
		this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
		this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<Player>(this, Player.class, true) {
			@Override
			public boolean canUse() {
				return !Cinder.this.asleep() && super.canUse();
			}
		});
	}

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide()) {
			this.openBefore = this.open;
			this.open = this.open + ((this.asleep() ? 0.0F : 1.0F) - this.open) * 0.3F;
			this.heatBefore = this.heat;
			this.heat = this.heat + ((this.state() == 2 ? 1.0F : 0.0F) - this.heat) * 0.25F;
			if (!this.asleep() && this.random.nextInt(this.state() == 3 ? 2 : 12) == 0) {
				this.level()
					.addParticle(
						this.state() == 3 ? ParticleTypes.CLOUD : ParticleTypes.SMALL_FLAME,
						this.getRandomX(0.4),
						this.getY() + 0.6,
						this.getRandomZ(0.4),
						0.0,
						0.03,
						0.0
					);
			}
		} else {
			this.stateTicks++;
			if (this.rest > 0) {
				this.rest--;
			}

			if (this.asleep()) {
				this.sleep();
			} else {
				if (this.state() == 3 && this.stateTicks >= 60) {
					this.setState((byte)1);
					this.rest = 22;
				}

				LivingEntity target = this.getTarget();
				if (target != null && target.isAlive()) {
					this.idle = 0;
				} else if (++this.idle >= 160 && this.onGround() && this.state() == 1) {
					this.settle();
					this.playSound(NanoSounds.CINDER_CLOSE, 0.9F, 1.0F);
				}
			}
		}
	}

	private void sleep() {
		this.setDeltaMovement(0.0, Math.min(0.0, this.getDeltaMovement().y), 0.0);
		this.getNavigation().stop();
		this.setYRot(0.0F);
		this.yBodyRot = 0.0F;
		this.yHeadRot = 0.0F;
		if (this.tickCount % 5 == 0) {
			Player near = this.level()
				.getNearestPlayer(
					this.getX(),
					this.getY(),
					this.getZ(),
					5.0,
					one -> one instanceof Player p
						&& p.isAlive()
						&& !p.isCreative()
						&& !p.isSpectator()
						&& Math.abs(p.getY() - this.getY()) < 4.0
						&& (!p.isDiscrete() || p.distanceToSqr(this) < 4.0)
				);
			if (near != null && this.hasLineOfSight(near)) {
				this.wake(near);
			}
		}
	}

	private void settle() {
		BlockPos at = this.blockPosition();
		this.snapTo(at.getX() + 0.5, this.getY(), at.getZ() + 0.5, 0.0F, 0.0F);
		this.yBodyRot = 0.0F;
		this.yHeadRot = 0.0F;
		this.setTarget(null);
		this.setState((byte)0);
		this.idle = 0;
	}

	public void wake(@Nullable final LivingEntity who) {
		if (this.asleep()) {
			this.setState((byte)1);
			this.idle = 0;
			this.rest = 16;
			this.playSound(NanoSounds.CINDER_OPEN, 1.0F, 1.0F);
			if (this.level() instanceof ServerLevel level) {
				level.sendParticles(ParticleTypes.LAVA, this.getX(), this.getY() + 0.6, this.getZ(), 6, 0.2, 0.1, 0.2, 0.0);
			}

			if (who != null && !(who instanceof Player p && (p.isCreative() || p.isSpectator()))) {
				this.setTarget(who);
			}
		}
	}

	private static boolean cold(final DamageSource source) {
		return source.is(DamageTypeTags.IS_FREEZING)
			|| source.is(DamageTypes.DROWN)
			|| source.getDirectEntity() instanceof Projectile thrown && (Versions.coldProjectile(thrown) || Versions.waterBottle(thrown));
	}

	@Override
	public boolean isSensitiveToWater() {
		return true;
	}

	@Override
	public boolean hurtServer(final ServerLevel level, final DamageSource source, final float damage) {
		LivingEntity by = source.getEntity() instanceof LivingEntity living ? living : null;
		if (cold(source)) {
			boolean hurt = super.hurtServer(level, source, Math.max(damage, 4.0F));
			if (this.isAlive() && this.state() != 3) {
				this.wake(by);
				this.setState((byte)3);
				this.playSound(NanoSounds.CINDER_CRACK, 1.2F, 0.9F + this.random.nextFloat() * 0.2F);
				if (this.level() instanceof ServerLevel here) {
					here.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() + 0.7, this.getZ(), 14, 0.3, 0.2, 0.3, 0.03);
				}

				if (by instanceof ServerPlayer player) {
					Advance.award(player, "chill_out");
				}
			}

			return hurt;
		} else {
			boolean shut = this.asleep();
			boolean hurt = super.hurtServer(level, source, this.state() == 3 ? damage * 2.0F : (shut ? damage * 0.35F : damage));
			if (shut && this.isAlive()) {
				this.wake(by);
			}

			return hurt;
		}
	}

	private void fling(final ServerLevel level, final LivingEntity target) {
		int many = level.getDifficulty() == Difficulty.HARD ? 3 : (level.getDifficulty() == Difficulty.NORMAL ? 2 : 1);
		Vec3 from = this.position().add(0.0, 0.95, 0.0);

		for (int k = 0; k < many; k++) {
			Slag slag = new Slag(Burnt.SLAG, level);
			slag.setOwner(this);
			slag.setPos(from.x, from.y, from.z);
			Vec3 aim = target.position().add(0.0, target.getBbHeight() * 0.45, 0.0).subtract(from);
			double flat = aim.horizontalDistance();
			slag.shoot(aim.x, aim.y + flat * (0.16 + flat * 0.006), aim.z, 0.95F, k == 0 ? 3.0F : 11.0F);
			level.addFreshEntity(slag);
		}

		this.playSound(NanoSounds.CINDER_THROW, 1.0F, 0.9F + this.random.nextFloat() * 0.2F);
		this.setState((byte)1);
		this.rest = 44;
	}

	@Override
	public boolean canBeCollidedWith(@Nullable final Entity entity) {
		return this.asleep() && this.isAlive();
	}

	@Override
	public boolean isPushable() {
		return !this.asleep() && super.isPushable();
	}

	@Override
	public boolean isPreventingPlayerRest(final ServerLevel level, final Player player) {
		return !this.asleep();
	}

	@Override
	protected void addAdditionalSaveData(final ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("Asleep", this.asleep());
	}

	@Override
	protected void readAdditionalSaveData(final ValueInput input) {
		super.readAdditionalSaveData(input);
		this.entityData.set(STATE, Byte.valueOf((byte)(input.getBooleanOr("Asleep", true) ? 0 : 1)));
	}

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return this.asleep() ? null : NanoSounds.CINDER_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(final DamageSource source) {
		return NanoSounds.CINDER_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return NanoSounds.CINDER_DEATH;
	}

	@Override
	protected void playStepSound(final BlockPos pos, final BlockState state) {
		this.playSound(SoundEvents.MAGMA_CUBE_SQUISH_SMALL, 0.2F, 0.7F);
	}

	@Override
	public void playAmbientSound() {
		if (!this.asleep()) {
			super.playAmbientSound();
		}
	}

	private static final class ThrowGoal extends Goal {
		private final Cinder cinder;

		ThrowGoal(final Cinder cinder) {
			this.cinder = cinder;
			this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			LivingEntity target = this.cinder.getTarget();
			return !this.cinder.asleep() && target != null && target.isAlive();
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void stop() {
			this.cinder.getNavigation().stop();
			if (this.cinder.state() == 2) {
				this.cinder.setState((byte)1);
			}
		}

		@Override
		public void tick() {
			LivingEntity target = this.cinder.getTarget();
			if (target != null && this.cinder.level() instanceof ServerLevel level) {
				byte state = this.cinder.state();
				if (state == 3) {
					this.cinder.getNavigation().stop();
				} else {
					this.cinder.getLookControl().setLookAt(target, 30.0F, 30.0F);
					boolean sees = this.cinder.hasLineOfSight(target);
					double away = this.cinder.distanceToSqr(target);
					if (state == 2) {
						this.cinder.getNavigation().stop();
						if (this.cinder.stateTicks >= 14) {
							if (sees) {
								this.cinder.fling(level, target);
							} else {
								this.cinder.setState((byte)1);
								this.cinder.rest = 14;
							}
						}
					} else {
						if (sees && !(away > 144.0)) {
							this.cinder.getNavigation().stop();
							if (this.cinder.rest == 0) {
								this.cinder.setState((byte)2);
								this.cinder.playSound(NanoSounds.CINDER_AIM, 0.8F, 1.0F);
							}
						} else if (this.cinder.tickCount % 10 == 0) {
							this.cinder.getNavigation().moveTo(target, 1.0);
						}
					}
				}
			}
		}
	}
}
