package nanotechbody.bloom;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A Nanite Pool (1.28.0): a pool of loose, glowing nanites in the floor of the Deep Bloom, knee deep. You wade through
 * it slowly; standing in it, the nanites in you refill twice as fast; the Bloom's creatures and nanite mobs mend in it.
 * An empty bucket scoops it up (a Bucket of Nanites), to pour out wherever you like, as powder snow.
 */
public class NanitePoolBlock extends Block implements BucketPickup {
	/**
	 * Wading through it: the block's speed factor (about 0.6 of your walking speed: like soul sand's, kept each tick, so
	 * you keep some way on, unlike a cobweb's catch) and its jump factor.
	 */
	public static final float WADE = 0.75F;
	public static final float WADE_JUMP = 0.8F;
	/** Health a mending creature gets back a tick (1 a second). */
	public static final float MEND = 0.05F;
	/** Energy refills this much faster while you stand in it. */
	public static final float REFILL = 2.0F;

	public NanitePoolBlock(final Properties properties) {
		super(properties);
	}

	@Override
	protected void entityInside(final BlockState state, final Level level, final BlockPos pos, final Entity entity, final InsideBlockEffectApplier effects,
		final boolean intersects) {
		if (!level.isClientSide() && entity instanceof LivingEntity living && living.isAlive() && living.getHealth() < living.getMaxHealth()
			&& (BloomMobs.bloomCreature(living) || nanotechbody.mob.NaniteMobs.is(living))) {
			living.heal(MEND);
		}
	}

	/** Standing in a Nanite Pool (your feet in one)? */
	public static boolean in(final Player player) {
		final Level level = player.level();
		return level.getBlockState(player.blockPosition()).getBlock() instanceof NanitePoolBlock
			|| level.getBlockState(BlockPos.containing(player.getX(), player.getY() + 0.3, player.getZ())).getBlock() instanceof NanitePoolBlock;
	}

	@Override
	public void animateTick(final BlockState state, final Level level, final BlockPos pos, final RandomSource random) {
		if (random.nextInt(5) == 0 && level.getBlockState(pos.above()).isAir()) {
			level.addParticle(ParticleTypes.GLOW, pos.getX() + random.nextDouble(), pos.getY() + 1.02, pos.getZ() + random.nextDouble(), 0.0, 0.02, 0.0);
		}
	}

	@Override
	public ItemStack pickupBlock(final LivingEntity user, final LevelAccessor level, final BlockPos pos, final BlockState state) {
		level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL_IMMEDIATE);
		if (!level.isClientSide()) {
			level.levelEvent(2001, pos, Block.getId(state));
		}
		return new ItemStack(Bloom.NANITE_POOL_BUCKET);
	}

	@Override
	public Optional<SoundEvent> getPickupSound() {
		return Optional.of(SoundEvents.BUCKET_FILL_POWDER_SNOW);
	}
}
