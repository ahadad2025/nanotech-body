package nanotechbody.water;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * Solid water: gathered water your nanites hold together, set where you wanted it (see HeldWater). Solid enough to
 * stand on, gone at a touch (it gives nothing back), and never real water: it doesn't flow, and nothing can be filled
 * from it. Rain water lasts as long as it rains; sea water about a minute. Then it splashes down and is gone, and in a
 * place where water boils away (the Nether) it never lasts at all. Something on fire that steps on it is put out.
 */
public class SolidWaterBlock extends Block {
	/** Rain water (lasts while it rains) or sea water (lasts about a minute). */
	public static final BooleanProperty RAIN = BooleanProperty.create("rain");
	/** How often rain water looks whether it's still raining (ticks), and how long sea water lasts (ticks, give or take). */
	public static final int RAIN_CHECK = 20;
	public static final int SEA_LASTS = 1200;

	public SolidWaterBlock(final Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(RAIN, true));
	}

	@Override
	protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(RAIN);
	}

	@Override
	protected void onPlace(final BlockState state, final Level level, final BlockPos pos, final BlockState oldState, final boolean movedByPiston) {
		if (!oldState.is(this)) {
			level.scheduleTick(pos, this, state.getValue(RAIN) ? RAIN_CHECK : SEA_LASTS - 200 + level.getRandom().nextInt(400));
		}
	}

	@Override
	protected void tick(final BlockState state, final ServerLevel level, final BlockPos pos, final RandomSource random) {
		if (state.getValue(RAIN) && level.isRaining() && !WaterRules.boilsAway(level, pos)) {
			level.scheduleTick(pos, this, RAIN_CHECK); // still raining: it holds
			return;
		}
		splash(level, pos);
	}

	/** It splashes down and is gone (no water is left behind). */
	public static void splash(final ServerLevel level, final BlockPos pos) {
		level.removeBlock(pos, false);
		level.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 10, 0.35, 0.3, 0.35, 0.1);
		level.sendParticles(ParticleTypes.FALLING_WATER, pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, 6, 0.4, 0.2, 0.4, 0.0);
		if (level.getRandom().nextInt(3) == 0) {
			level.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.4F, 1.1F + level.getRandom().nextFloat() * 0.3F);
		}
	}

	/** (Next to more of it, no side is drawn between them: one body of water, not a stack of glass.) */
	@Override
	protected boolean skipRendering(final BlockState state, final BlockState adjacent, final net.minecraft.core.Direction direction) {
		return adjacent.is(this) || super.skipRendering(state, adjacent, direction);
	}

	/** Anything on fire that steps on it is put out. */
	@Override
	public void stepOn(final Level level, final BlockPos pos, final BlockState state, final Entity entity) {
		if (entity.isOnFire()) {
			entity.clearFire();
		}
		super.stepOn(level, pos, state, entity);
	}
}
