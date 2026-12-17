package nanotechbody.bloom;

import java.util.ArrayList;
import java.util.List;
import nanotechbody.NanoSounds;
import nanotechbody.form.ChameleonRules;
import nanotechbody.form.FormRules;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A Sentry (1.19.5): a floating lantern of dark plates with one lens, keeping watch over the Bloom at night. It sweeps a
 * searchlight to and fro; catch you in it and the light goes red, a siren sounds, you glow for ten seconds, and every
 * Shardling within 32 blocks comes for you. It never fights: it backs away if you come close. Its light doesn't see you
 * disguised as a block, blended in (the chameleon), as a swarm or a mob, or invisible; a decoy in its light draws the
 * alarm off you. Drops Glow Nanites.
 */
public class Sentry extends Monster {
	/** Its light: how far it reaches, how wide (half the cone, degrees), how far down it looks, and how far it sweeps. */
	public static final double REACH = 16.0;
	public static final float WIDE = 17.0F;
	public static final float DOWN = 32.0F;
	public static final float SWEEP = 55.0F;
	/** How long an alarm lasts, how long its catch glows, how far it calls Shardlings, and the time between alarms. */
	public static final int ALARM = 60;
	public static final int GLOW = 200;
	public static final double CALLS = 32.0;
	private static final int BETWEEN = 140;
	private static final EntityDataAccessor<Integer> ALARMED = SynchedEntityData.defineId(Sentry.class, EntityDataSerializers.INT);

	private int quiet;
	private @Nullable BlockPos home;

	public Sentry(final EntityType<? extends Sentry> type, final Level level) {
		super(type, level);
		this.moveControl = new FlyingMoveControl(this, 10, true);
		this.setNoGravity(true);
		this.xpReward = 5;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 20.0).add(Attributes.ARMOR, 6.0).add(Attributes.FLYING_SPEED, 0.22)
			.add(Attributes.MOVEMENT_SPEED, 0.2).add(Attributes.FOLLOW_RANGE, 16.0);
	}

	/** Where one may come on its own: in the dark (as any monster), and only now and then. */
	public static boolean canSpawn(final EntityType<Sentry> type, final ServerLevelAccessor level, final EntitySpawnReason reason, final BlockPos pos,
		final RandomSource random) {
		return Monster.checkMonsterSpawnRules(type, level, reason, pos, random) && (reason != EntitySpawnReason.NATURAL || random.nextInt(3) == 0);
	}

	@Override
	protected PathNavigation createNavigation(final Level level) {
		final FlyingPathNavigation navigation = new FlyingPathNavigation(this, level);
		navigation.setCanOpenDoors(false);
		navigation.setCanFloat(true);
		return navigation;
	}

	@Override
	protected void defineSynchedData(final SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(ALARMED, 0);
	}

	/** Ticks of alarm left (0: calm). */
	public int alarmed() {
		return this.entityData.get(ALARMED);
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(6, new WaterAvoidingRandomFlyingGoal(this, 0.5));
	}

	/** Where its lens points now: its own way, swept to and fro (the same on the world and on each game). */
	public static Vec3 lens(final float yaw, final long gameTime, final int id, final float partial) {
		final double t = (gameTime + id * 37L + partial) * (Math.PI * 2.0 / 160.0);
		final float sweep = (float) Math.sin(t) * SWEEP;
		return Vec3.directionFromRotation(DOWN, yaw + sweep);
	}

	/** Where its lens is (in front of its middle). */
	public Vec3 lensAt(final float partial) {
		return this.getPosition(partial).add(0.0, this.getBbHeight() * 0.5, 0.0);
	}

	@Override
	public void tick() {
		super.tick();
		if (!(this.level() instanceof ServerLevel level)) {
			return;
		}
		if (this.home == null) {
			this.home = this.blockPosition();
		}
		final int alarm = this.alarmed();
		if (alarm > 0) {
			this.entityData.set(ALARMED, alarm - 1);
		}
		if (this.quiet > 0) {
			this.quiet--;
		}
		// hover 3 to 6 blocks over the ground
		final int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, this.getBlockX(), this.getBlockZ());
		final double over = this.getY() - ground;
		if (over < 3.0) {
			this.setDeltaMovement(this.getDeltaMovement().add(0.0, 0.03, 0.0));
		} else if (over > 6.0) {
			this.setDeltaMovement(this.getDeltaMovement().add(0.0, -0.02, 0.0));
		}
		// back away from anyone close
		final Player near = level.getNearestPlayer(this, 4.5);
		if (near != null && !near.isSpectator() && !near.isCreative()) {
			final Vec3 away = this.position().subtract(near.position()).multiply(1.0, 0.0, 1.0);
			if (away.lengthSqr() > 1.0E-4) {
				this.setDeltaMovement(this.getDeltaMovement().add(away.normalize().scale(0.04)));
			}
		}
		if (this.tickCount % 4 == 0 && this.quiet == 0) {
			this.watch(level);
		}
	}

	/** Looks along its light for anyone (or a decoy) in it. */
	private void watch(final ServerLevel level) {
		final Vec3 from = this.lensAt(1.0F);
		final Vec3 dir = lens(this.getYRot(), level.getGameTime(), this.getId(), 0.0F);
		final List<LivingEntity> seen = new ArrayList<>();
		for (LivingEntity one : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(REACH),
			e -> e != this && e.isAlive() && (e instanceof Player || nanotechbody.server.DecoyPower.isDecoy(e)))) {
			if (one instanceof Player player && (player.isSpectator() || player.isCreative() || hidden(player))) {
				continue;
			}
			final Vec3 to = one.getBoundingBox().getCenter().subtract(from);
			final double distance = to.length();
			if (distance > REACH || distance < 0.5) {
				continue;
			}
			final double cos = to.scale(1.0 / distance).dot(dir);
			if (cos < Math.cos(Math.toRadians(WIDE))) {
				continue;
			}
			if (level.clip(new ClipContext(from, one.getEyePosition(), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS) {
				continue;
			}
			seen.add(one);
		}
		if (!seen.isEmpty()) {
			this.alarm(level, seen.getFirst());
		}
	}

	/** Can its light not make this player out (disguised, blended in, a swarm or a mob, invisible)? */
	public static boolean hidden(final Player player) {
		final NanoForm form = NanoAttachments.get(player).form();
		return player.isInvisible() || FormRules.hiddenFromMobs(player) || ChameleonRules.blending(player) || form == NanoForm.MOB;
	}

	/** Caught: the alarm, the glow, and every Shardling near comes. */
	private void alarm(final ServerLevel level, final LivingEntity caught) {
		this.entityData.set(ALARMED, ALARM);
		this.quiet = BETWEEN;
		this.playSound(NanoSounds.SENTRY_ALARM, 2.5F, 1.0F);
		if (caught instanceof Player) {
			caught.addEffect(new MobEffectInstance(MobEffects.GLOWING, GLOW, 0, false, false, true), this);
		}
		for (Shardling shardling : level.getEntitiesOfClass(Shardling.class, this.getBoundingBox().inflate(CALLS), Shardling::isAlive)) {
			shardling.setTarget(caught);
		}
	}

	@Override
	public void setTarget(final @Nullable LivingEntity target) {
		// (it never goes after anyone itself)
	}

	@Override
	public boolean hurtServer(final ServerLevel level, final DamageSource source, final float damage) {
		final boolean hurt = super.hurtServer(level, source, damage);
		if (hurt && source.getEntity() instanceof LivingEntity attacker && this.quiet == 0) {
			this.alarm(level, attacker);
		}
		return hurt;
	}

	@Override
	protected void checkFallDamage(final double y, final boolean onGround, final BlockState onState, final BlockPos pos) {
	}

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return NanoSounds.SENTRY_HUM;
	}

	@Override
	protected SoundEvent getHurtSound(final DamageSource source) {
		return NanoSounds.SENTRY_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return NanoSounds.SENTRY_DEATH;
	}

	@Override
	public int getAmbientSoundInterval() {
		return 120;
	}

	/** (How bright its light is, for drawing: steadier while calm.) */
	public static float flicker(final long gameTime, final int id) {
		return 0.9F + 0.1F * Mth.sin((gameTime + id) * 0.7F);
	}
}
