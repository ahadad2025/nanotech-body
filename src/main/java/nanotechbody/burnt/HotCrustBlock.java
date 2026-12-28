package nanotechbody.burnt;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;

public class HotCrustBlock extends Block {
	public HotCrustBlock(final Properties properties) {
		super(properties);
	}

	@Override
	public void stepOn(final Level level, final BlockPos pos, final BlockState state, final Entity entity) {
		if (level instanceof ServerLevel server && !entity.isSteppingCarefully() && entity instanceof LivingEntity) {
			entity.hurtServer(server, server.damageSources().hotFloor(), 1.0F);
		}

		super.stepOn(level, pos, state, entity);
	}

	@Override
	public void animateTick(final BlockState state, final Level level, final BlockPos pos, final RandomSource random) {
		if (random.nextInt(14) == 0 && level.getBlockState(pos.above()).isAir()) {
			level.addParticle(
				random.nextInt(3) == 0 ? ParticleTypes.SMALL_FLAME : ParticleTypes.SMOKE,
				pos.getX() + random.nextDouble(),
				pos.getY() + 1.05,
				pos.getZ() + random.nextDouble(),
				0.0,
				0.03,
				0.0
			);
		}
	}
}
