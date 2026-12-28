package nanotechbody.lost;

import nanotechbody.NanoSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import org.jspecify.annotations.Nullable;

public class SignalCoreBlock extends Block implements EntityBlock {
	public SignalCoreBlock(final Properties properties) {
		super(properties);
	}

	@Override
	public @Nullable BlockEntity newBlockEntity(final BlockPos pos, final BlockState state) {
		return new SignalCoreBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(final Level level, final BlockState state, final BlockEntityType<T> type) {
		return !level.isClientSide() && type == Lost.SIGNAL_CORE_ENTITY ? (BlockEntityTicker<T>) (BlockEntityTicker<SignalCoreBlockEntity>) SignalCoreBlockEntity::serverTick : null;
	}

	@Override
	public void animateTick(final BlockState state, final Level level, final BlockPos pos, final RandomSource random) {
		if (random.nextInt(3) == 0) {
			level.addParticle(
				ParticleTypes.END_ROD,
				pos.getX() + 0.2 + random.nextDouble() * 0.6,
				pos.getY() + 1.02,
				pos.getZ() + 0.2 + random.nextDouble() * 0.6,
				0.0,
				0.03 + random.nextDouble() * 0.03,
				0.0
			);
		}

		if (random.nextInt(60) == 0) {
			level.playLocalSound(
				pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, NanoSounds.SIGNAL_CALL, SoundSource.BLOCKS, 0.7F, 0.9F + random.nextFloat() * 0.2F, false
			);
		}
	}
}
