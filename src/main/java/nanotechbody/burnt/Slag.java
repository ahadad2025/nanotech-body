package nanotechbody.burnt;

import nanotechbody.NanoSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData.Builder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

public class Slag extends ThrowableProjectile {
	public static final float DAMAGE = 3.0F;
	public static final float THROWN = 2.0F;
	private static final int LIFE = 120;

	public Slag(final EntityType<? extends Slag> type, final Level level) {
		super(type, level);
	}

	@Override
	protected void defineSynchedData(final Builder builder) {
	}

	@Override
	protected double getDefaultGravity() {
		return 0.04;
	}

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide()) {
			if (this.tickCount % 2 == 0) {
				this.level()
					.addParticle(
						this.random.nextInt(3) == 0 ? ParticleTypes.SMALL_FLAME : ParticleTypes.SMOKE, this.getX(), this.getY() + 0.1, this.getZ(), 0.0, 0.01, 0.0
					);
			}
		} else if (this.tickCount > 120 || this.isInWater()) {
			this.discard();
		}
	}

	private boolean spares(final Entity entity) {
		return entity instanceof Cinder && (this.getOwner() == null || this.getOwner() instanceof Cinder);
	}

	@Override
	protected boolean canHitEntity(final Entity entity) {
		return !this.spares(entity) && super.canHitEntity(entity);
	}

	@Override
	protected void onHitEntity(final EntityHitResult hit) {
		super.onHitEntity(hit);
		Entity entity = hit.getEntity();
		if (this.level() instanceof ServerLevel level) {
			LivingEntity by = this.getOwner() instanceof LivingEntity owner ? owner : null;
			if (entity.hurtServer(level, this.damageSources().mobProjectile(this, by), by instanceof Player ? 2.0F : 3.0F) && !entity.fireImmune()) {
				entity.igniteForSeconds(4.0F);
				if (entity instanceof LivingEntity living) {
					living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 0));
				}
			}
		}
	}

	@Override
	protected void onHitBlock(final BlockHitResult hit) {
		super.onHitBlock(hit);
		if (this.level() instanceof ServerLevel level) {
			BlockPos at = hit.getBlockPos().relative(hit.getDirection());
			BlockState splat = Burnt.SLAG_SPLAT.defaultBlockState();
			if (level.getBlockState(at).canBeReplaced()
				&& level.getFluidState(at).isEmpty()
				&& splat.canSurvive(level, at)
				&& !(this.getOwner() instanceof Player player && !player.mayInteract(level, at))) {
				level.setBlock(at, splat, 3);
			}
		}
	}

	@Override
	protected void onHit(final HitResult hit) {
		super.onHit(hit);
		if (this.level() instanceof ServerLevel level) {
			level.sendParticles(ParticleTypes.LAVA, this.getX(), this.getY(), this.getZ(), 5, 0.1, 0.1, 0.1, 0.0);
			this.playSound(NanoSounds.SLAG_SPLAT, 0.8F, 0.9F + this.random.nextFloat() * 0.3F);
			this.discard();
		}
	}
}
