package nanotechbody.hive;

import nanotechbody.lost.Echo;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.syncher.SynchedEntityData.Builder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * One cube of the Hive's swarm's streams (1.29.0): it flies straight and fast, hits for a heart and a half (a heart before
 * 1.30.1; a shield stops it), and breaks up on whatever it hits. A block stops it; the swarm's own cubes never hurt the
 * swarm.
 */
public class HiveCube extends ThrowableProjectile {
	public static final float DAMAGE = 3.0F;
	private static final int LIFE = 50;
	private float damage = DAMAGE;
	private static final EntityDataAccessor<Boolean> PALE = SynchedEntityData.defineId(HiveCube.class, EntityDataSerializers.BOOLEAN);
	/** (Tests: how many cubes have hit something living.) */
	public static int hits;

	public HiveCube(final EntityType<? extends HiveCube> type, final Level level) {
		super(type, level);
	}

	public void setDamage(final float damage) {
		this.damage = damage;
	}

	@Override
	protected void defineSynchedData(final SynchedEntityData.Builder builder) {
		builder.define(PALE, false);
	}

	public void setPale() {
		this.entityData.set(PALE, true);
	}

	public boolean pale() {
		return this.entityData.get(PALE);
	}

	@Override
	protected double getDefaultGravity() {
		return 0.0;
	}

	@Override
	public void tick() {
		super.tick();
		if (this.tickCount > LIFE && !this.level().isClientSide()) {
			this.discard();
		}
	}

	@Override
	protected boolean canHitEntity(final Entity entity) {
		return !(entity instanceof HiveSwarm) && !(entity instanceof Echo) && !HiveHelp.called(entity) && super.canHitEntity(entity);
	}

	@Override
	protected void onHitEntity(final EntityHitResult hit) {
		super.onHitEntity(hit);
		if (this.level() instanceof ServerLevel level) {
			hits++;
			hit.getEntity().hurtServer(level, this.damageSources().mobProjectile(this, this.getOwner() instanceof LivingEntity owner ? owner : null),
				this.damage);
		}
	}

	@Override
	protected void onHit(final HitResult hit) {
		super.onHit(hit);
		if (this.level() instanceof ServerLevel level) {
			level.sendParticles(new DustParticleOptions(this.pale() ? 15001844 : 6091496, 0.7F), this.getX(), this.getY(), this.getZ(), 5, 0.08, 0.08, 0.08, 0.02);
			this.discard();
		}
	}
}
