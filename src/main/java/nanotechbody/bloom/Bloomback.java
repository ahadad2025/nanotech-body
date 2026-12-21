package nanotechbody.bloom;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * A Bloomback (1.24.0): the Nanite Bloom's grazer, a gentle, blocky beast with a little garden of Bloom Moss and Cube
 * Blooms growing on its back. It wanders the Bloom in small herds by day, and now and then a Cube Bloom takes root where
 * it stands. Brush its back (as an armadillo's) and a Glow Nanite comes loose, but that's its garden gone: it grows back
 * in five minutes, or at once if you feed it a Cube Bloom. Cube Blooms are what it follows, and what it breeds on.
 */
public class Bloomback extends Animal {
	private static final EntityDataAccessor<Boolean> BARE = SynchedEntityData.defineId(Bloomback.class, EntityDataSerializers.BOOLEAN);
	/** How long its garden takes to grow back (ticks). */
	public static final int REGROW = 6000;
	/** About how often (one tick in this many) a Cube Bloom takes root under it. */
	public static final int PLANTS = 1500;

	private int regrow;
	/** (client) Ticks left of lowering its head to graze. */
	public int grazing;

	public Bloomback(final EntityType<? extends Bloomback> type, final Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Animal.createAnimalAttributes().add(Attributes.MAX_HEALTH, 14.0).add(Attributes.MOVEMENT_SPEED, 0.2).add(Attributes.TEMPT_RANGE, 10.0);
	}

	/** Where one may come on its own: on the Bloom's moss (or grass), in the light. */
	public static boolean canSpawn(final EntityType<Bloomback> type, final LevelAccessor level, final EntitySpawnReason reason, final BlockPos pos,
		final RandomSource random) {
		final BlockState below = level.getBlockState(pos.below());
		return (below.is(Bloom.BLOOM_MOSS) || below.is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK)) && level.getRawBrightness(pos, 0) > 8;
	}

	@Override
	protected void defineSynchedData(final SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(BARE, false);
	}

	/** Brushed bare: its garden not grown back yet. */
	public boolean bare() {
		return this.entityData.get(BARE);
	}

	public void setBare(final boolean bare) {
		this.entityData.set(BARE, bare);
		this.regrow = bare ? REGROW : 0;
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(1, new PanicGoal(this, 1.5));
		this.goalSelector.addGoal(2, new BreedGoal(this, 1.0));
		this.goalSelector.addGoal(3, new TemptGoal(this, 1.1, this::isFood, false));
		this.goalSelector.addGoal(4, new FollowParentGoal(this, 1.1));
		this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.9));
		this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 6.0F));
		this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
	}

	@Override
	public boolean isFood(final ItemStack stack) {
		return stack.is(Bloom.CUBE_BLOOM_ITEM);
	}

	@Override
	public @Nullable AgeableMob getBreedOffspring(final ServerLevel level, final AgeableMob partner) {
		return BloomMobs.BLOOMBACK.create(level, EntitySpawnReason.BREEDING);
	}

	@Override
	public void finalizeSpawnChildFromBreeding(final ServerLevel level, final Animal partner, final @Nullable AgeableMob child) {
		// (1.25.0) "Green thumb", for whoever fed them (asked first: breeding forgets who it was)
		final net.minecraft.server.level.ServerPlayer one = this.getLoveCause();
		final net.minecraft.server.level.ServerPlayer two = partner.getLoveCause();
		super.finalizeSpawnChildFromBreeding(level, partner, child);
		for (net.minecraft.server.level.ServerPlayer cause : new net.minecraft.server.level.ServerPlayer[] {one, two}) {
			if (cause != null) {
				nanotechbody.server.Advance.award(cause, "green_thumb");
			}
		}
	}

	@Override
	public InteractionResult mobInteract(final Player player, final InteractionHand hand) {
		final ItemStack held = player.getItemInHand(hand);
		// (1.25.0) the Nanite Brush combs a garden as well as a plain brush does
		if ((held.is(Items.BRUSH) || held.is(nanotechbody.gadget.Gadgets.NANITE_BRUSH)) && !this.bare() && !this.isBaby()) {
			if (this.level() instanceof ServerLevel server) {
				this.spawnAtLocation(server, new ItemStack(nanotechbody.gadget.Gadgets.GLOW_NANITES), 1.4F);
				this.setBare(true);
				held.hurtAndBreak(16, player, hand);
				if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
					nanotechbody.server.Advance.award(sp, "garden_party");
				}
				this.level().playSound(null, this, nanotechbody.NanoSounds.BLOOMBACK_BRUSH, SoundSource.NEUTRAL, 1.0F, 1.0F);
			}
			return InteractionResult.SUCCESS;
		}
		if (this.bare() && this.isFood(held)) {
			// a Cube Bloom grows its garden back at once
			if (this.level() instanceof ServerLevel) {
				held.consume(1, player);
				this.setBare(false);
				this.level().playSound(null, this, nanotechbody.NanoSounds.BLOOMBACK_REGROW, SoundSource.NEUTRAL, 1.0F, 1.0F);
				this.level().broadcastEntityEvent(this, (byte) 7);
			}
			return InteractionResult.SUCCESS;
		}
		return super.mobInteract(player, hand);
	}

	@Override
	public void handleEntityEvent(final byte event) {
		if (event == 7) {
			for (int i = 0; i < 7; i++) {
				this.level().addParticle(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER, this.getRandomX(0.6), this.getY() + this.getBbHeight(),
					this.getRandomZ(0.6), 0.0, 0.05, 0.0);
			}
			return;
		}
		super.handleEntityEvent(event);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (this.level().isClientSide()) {
			if (this.grazing > 0) {
				this.grazing--;
			} else if (this.onGround() && this.random.nextInt(400) == 0) {
				this.grazing = 40;
			}
			return;
		}
		if (this.bare()) {
			if (--this.regrow <= 0) {
				this.setBare(false);
				this.playSound(nanotechbody.NanoSounds.BLOOMBACK_REGROW, 0.8F, 1.0F);
			}
		} else if (!this.isBaby() && this.random.nextInt(PLANTS) == 0) {
			this.plant();
		}
	}

	/** A Cube Bloom takes root where it stands (on Bloom Moss, and not where two are growing already). */
	private void plant() {
		// (1.25.0) like a snow golem's trail: not when mobs may not change the world
		if (!(this.level() instanceof ServerLevel server) || !server.getGameRules().get(net.minecraft.world.level.gamerules.GameRules.MOB_GRIEFING)) {
			return;
		}
		final BlockPos at = this.blockPosition();
		if (!this.level().getBlockState(at).isAir() || !this.level().getBlockState(at.below()).is(Bloom.BLOOM_MOSS)) {
			return;
		}
		int near = 0;
		for (BlockPos pos : BlockPos.betweenClosed(at.offset(-2, -1, -2), at.offset(2, 1, 2))) {
			if (this.level().getBlockState(pos).is(Bloom.CUBE_BLOOM) && ++near >= 2) {
				return;
			}
		}
		this.level().setBlockAndUpdate(at, Bloom.CUBE_BLOOM.defaultBlockState());
	}

	@Override
	protected void addAdditionalSaveData(final ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("Bare", this.bare());
		output.putInt("Regrow", this.regrow);
	}

	@Override
	protected void readAdditionalSaveData(final ValueInput input) {
		super.readAdditionalSaveData(input);
		this.entityData.set(BARE, input.getBooleanOr("Bare", false));
		this.regrow = input.getIntOr("Regrow", 0);
	}

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return nanotechbody.NanoSounds.BLOOMBACK_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(final DamageSource source) {
		return nanotechbody.NanoSounds.BLOOMBACK_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return nanotechbody.NanoSounds.BLOOMBACK_DEATH;
	}

	@Override
	protected void playStepSound(final BlockPos pos, final BlockState state) {
		this.playSound(SoundEvents.ARMADILLO_STEP, 0.15F, 0.8F);
	}

	@Override
	public float getVoicePitch() {
		// (its own sounds are pitched for an adult: a little one's higher)
		return this.isBaby() ? 1.4F : 0.95F + this.random.nextFloat() * 0.1F;
	}
}
