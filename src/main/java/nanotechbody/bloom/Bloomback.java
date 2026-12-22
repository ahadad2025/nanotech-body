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
public class Bloomback extends Animal implements net.minecraft.world.entity.ItemSteerable {
	private static final EntityDataAccessor<Boolean> BARE = SynchedEntityData.defineId(Bloomback.class, EntityDataSerializers.BOOLEAN);
	/** (1.26.0) How long its trot lasts (a Cube Bloom on a Stick's boost, as a pig's). */
	private static final EntityDataAccessor<Integer> BOOST_TIME = SynchedEntityData.defineId(Bloomback.class, EntityDataSerializers.INT);
	/** (1.27.0) In storm bloom: lightning burst its garden into full bloom (brighter, crackling); brushed, it gives three. */
	private static final EntityDataAccessor<Boolean> STORM = SynchedEntityData.defineId(Bloomback.class, EntityDataSerializers.BOOLEAN);
	/** Glow Nanites a brush gets from a garden in storm bloom. */
	public static final int STORM_NANITES = 3;
	/** (1.26.0) The light its garden casts round a rider at night. */
	public static final int LIGHT = 12;
	private final net.minecraft.world.entity.ItemBasedSteering steering = new net.minecraft.world.entity.ItemBasedSteering(this.entityData, BOOST_TIME);
	/** (1.26.0) Where its light is now (a light block it set down), and one left from before a reload, to take back. */
	private @Nullable BlockPos light;
	private @Nullable BlockPos staleLight;
	/** How long its garden takes to grow back (ticks). */
	public static final int REGROW = 6000;
	/** About how often (one tick in this many) a Cube Bloom takes root under it. */
	public static final int PLANTS = 1500;

	private int regrow;
	/** (1.27.0) Ticks left in which the fire a strike leaves round it can't take hold. */
	private int struck;
	/** (client) Ticks left of lowering its head to graze. */
	public int grazing;

	public Bloomback(final EntityType<? extends Bloomback> type, final Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Animal.createAnimalAttributes().add(Attributes.MAX_HEALTH, 14.0).add(Attributes.MOVEMENT_SPEED, 0.2).add(Attributes.TEMPT_RANGE, 10.0)
			.add(Attributes.STEP_HEIGHT, 1.0);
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
		builder.define(BOOST_TIME, 0);
		builder.define(STORM, false);
	}

	/** (1.32.1) One brushed garden in so many has the Bloomback music disc in it. */
	public static final int DISC_IN = 24;
	public static final int DISC_IN_STORM = 8;
	/** Brushed bare: its garden not grown back yet. */
	public boolean bare() {
		return this.entityData.get(BARE);
	}

	/** (1.27.0) In storm bloom? */
	public boolean storm() {
		return this.entityData.get(STORM);
	}

	public void setStorm(final boolean storm) {
		this.entityData.set(STORM, storm);
	}

	/** (1.27.0) Lightning doesn't hurt it: its garden bursts into storm bloom (grown back at once, if it was bare). */
	@Override
	public void thunderHit(final ServerLevel level, final net.minecraft.world.entity.LightningBolt bolt) {
		if (this.bare()) {
			this.setBare(false);
		}
		if (!this.storm()) {
			this.setStorm(true);
			this.playSound(nanotechbody.NanoSounds.LATTICE_CHARGE, 1.2F, 1.2F);
			level.broadcastEntityEvent(this, (byte) 7);
		}
		this.clearFire();
		this.struck = 100;
	}

	@Override
	public boolean hurtServer(final ServerLevel level, final DamageSource source, final float damage) {
		// (1.27.0) a strike only blooms it: the fire it leaves round it doesn't take hold for a few seconds
		if (this.struck > 0 && source.is(net.minecraft.tags.DamageTypeTags.IS_FIRE)) {
			this.clearFire();
			return false;
		}
		return super.hurtServer(level, source, damage);
	}

	public void setBare(final boolean bare) {
		this.entityData.set(BARE, bare);
		this.regrow = bare ? REGROW : 0;
	}

	// ---------------------------------------------------------------- (1.26.0) riding it

	@Override
	public void onSyncedDataUpdated(final EntityDataAccessor<?> accessor) {
		if (BOOST_TIME.equals(accessor) && this.level().isClientSide()) {
			this.steering.onSynced();
		}
		super.onSyncedDataUpdated(accessor);
	}

	@Override
	public boolean canUseSlot(final net.minecraft.world.entity.EquipmentSlot slot) {
		return slot != net.minecraft.world.entity.EquipmentSlot.SADDLE ? super.canUseSlot(slot) : this.isAlive() && !this.isBaby();
	}

	@Override
	protected boolean canDispenserEquipIntoSlot(final net.minecraft.world.entity.EquipmentSlot slot) {
		return slot == net.minecraft.world.entity.EquipmentSlot.SADDLE ? this.isAlive() && !this.isBaby() : super.canDispenserEquipIntoSlot(slot);
	}

	@Override
	public net.minecraft.core.Holder<SoundEvent> getSaddleEquipSound() {
		return net.minecraft.world.entity.Saddleable.DEFAULT_EQUIP_SOUND;
	}

	/** Whoever's in front, holding a Cube Bloom on a Stick, steers it (as a pig with a carrot on a stick). */
	@Override
	public net.minecraft.world.entity.@Nullable LivingEntity getControllingPassenger() {
		if (this.isSaddled() && this.getFirstPassenger() instanceof Player player && player.isHolding(Bloom.CUBE_BLOOM_ON_A_STICK)) {
			return player;
		}
		return super.getControllingPassenger();
	}

	@Override
	protected void tickRidden(final Player player, final net.minecraft.world.phys.Vec3 input) {
		super.tickRidden(player, input);
		this.setRot(player.getYRot(), player.getXRot() * 0.5F);
		this.yRotO = this.yBodyRot = this.yHeadRot = this.getYRot();
		this.steering.tickBoost();
	}

	@Override
	protected net.minecraft.world.phys.Vec3 getRiddenInput(final Player player, final net.minecraft.world.phys.Vec3 input) {
		return new net.minecraft.world.phys.Vec3(0.0, 0.0, 1.0);
	}

	/** A little faster than a walk; a trot takes it half again past that, and more. */
	@Override
	protected float getRiddenSpeed(final Player player) {
		return (float) (this.getAttributeValue(Attributes.MOVEMENT_SPEED) * 0.6 * (1.0 + (this.steering.boostFactor() - 1.0) * 0.5));
	}

	@Override
	public boolean boost() {
		return this.steering.boost(this.getRandom());
	}

	/** Trotting (a Cube Bloom on a Stick's boost): Lurkers wake for that, not for a rider at a walk. */
	public boolean trotting() {
		return this.steering.boostFactor() > 1.01F;
	}

	/** Two can ride, one behind the other (as on a camel). */
	@Override
	protected boolean canAddPassenger(final net.minecraft.world.entity.Entity passenger) {
		return this.getPassengers().size() < 2;
	}

	@Override
	protected net.minecraft.world.phys.Vec3 getPassengerAttachmentPoint(final net.minecraft.world.entity.Entity passenger,
		final net.minecraft.world.entity.EntityDimensions dimensions, final float scale) {
		final int seat = Math.max(this.getPassengers().indexOf(passenger), 0);
		final double back = this.getPassengers().size() > 1 && seat > 0 ? -0.55 : 0.1;
		return new net.minecraft.world.phys.Vec3(0.0, dimensions.height() * 0.78, back * scale).yRot(-this.getYRot() * net.minecraft.util.Mth.DEG_TO_RAD);
	}

	/** Its light while someone rides it in the dark: a light block (12) on its back, moving with it, taken back behind it. */
	private void updateLight(final ServerLevel level) {
		if (this.staleLight != null) {
			takeLight(level, this.staleLight);
			this.staleLight = null;
		}
		final boolean dark = !level.isBrightOutside() || level.getBrightness(net.minecraft.world.level.LightLayer.SKY, this.blockPosition()) < 8;
		BlockPos at = null;
		if (this.isVehicle() && this.isAlive() && dark && !this.bare()) {
			for (BlockPos spot : new BlockPos[] {this.blockPosition().above(), this.blockPosition()}) {
				if (spot.equals(this.light) || level.getBlockState(spot).isAir()) {
					at = spot;
					break;
				}
			}
		}
		if (java.util.Objects.equals(at, this.light)) {
			return;
		}
		if (this.light != null) {
			takeLight(level, this.light);
		}
		this.light = at;
		if (at != null) {
			level.setBlock(at, net.minecraft.world.level.block.Blocks.LIGHT.defaultBlockState()
				.setValue(net.minecraft.world.level.block.LightBlock.LEVEL, LIGHT), net.minecraft.world.level.block.Block.UPDATE_ALL);
			for (net.minecraft.world.entity.Entity rider : this.getPassengers()) {
				if (rider instanceof net.minecraft.server.level.ServerPlayer sp && !level.isBrightOutside()) {
					nanotechbody.server.Advance.award(sp, "garden_path");
				}
			}
		}
	}

	/** Takes back a light it set down (only if it's still that light). */
	private static void takeLight(final ServerLevel level, final BlockPos at) {
		if (level.isLoaded(at)) {
			final BlockState state = level.getBlockState(at);
			if (state.is(net.minecraft.world.level.block.Blocks.LIGHT) && state.getValue(net.minecraft.world.level.block.LightBlock.LEVEL) == LIGHT) {
				level.setBlock(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_ALL);
			}
		}
	}

	@Override
	public void remove(final net.minecraft.world.entity.Entity.RemovalReason reason) {
		if (this.light != null && this.level() instanceof ServerLevel level) {
			takeLight(level, this.light);
			this.light = null;
		}
		super.remove(reason);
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
				// (1.27.0: three from a garden in storm bloom)
				this.spawnAtLocation(server, new ItemStack(nanotechbody.gadget.Gadgets.GLOW_NANITES, this.storm() ? STORM_NANITES : 1), 1.4F);
				// (1.32.1) something somebody lost in there: its own song (a garden in storm bloom shows it more often)
				if (this.random.nextInt(this.storm() ? DISC_IN_STORM : DISC_IN) == 0) {
					this.spawnAtLocation(server, new ItemStack(Bloom.MUSIC_DISC_BLOOMBACK), 1.4F);
				}
				this.setStorm(false);
				this.setBare(true);
				held.hurtAndBreak(16, player, hand);
				if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
					nanotechbody.server.Advance.award(sp, "garden_party");
				}
				this.level().playSound(null, this, nanotechbody.NanoSounds.BLOOMBACK_BRUSH, SoundSource.NEUTRAL, 1.0F, 1.0F);
			}
			return InteractionResult.SUCCESS;
		}
		if (this.isSaddled() && !this.isBaby() && this.getPassengers().size() < 2 && !player.isSecondaryUseActive() && !this.isFood(held)
			&& !held.is(Items.SADDLE) && !held.is(Items.SHEARS)) {
			// (1.26.0) up you get (a second rider sits behind the first)
			if (!this.level().isClientSide()) {
				player.startRiding(this);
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
			if (this.storm() && this.random.nextInt(4) == 0) {
				this.level().addParticle(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, this.getRandomX(0.5), this.getY() + this.getBbHeight() * 0.95,
					this.getRandomZ(0.5), 0.0, 0.04, 0.0);
			}
			if (this.grazing > 0) {
				this.grazing--;
			} else if (this.onGround() && this.random.nextInt(400) == 0) {
				this.grazing = 40;
			}
			return;
		}
		if (this.tickCount % 5 == 0 && this.level() instanceof ServerLevel level) {
			this.updateLight(level);
		}
		if (this.struck > 0) {
			this.struck--;
			this.clearFire();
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
		this.steering.save(output);
		output.putBoolean("StormBloom", this.storm());
		if (this.light != null) {
			output.store("LightAt", BlockPos.CODEC, this.light);
		}
	}

	@Override
	protected void readAdditionalSaveData(final ValueInput input) {
		super.readAdditionalSaveData(input);
		this.entityData.set(BARE, input.getBooleanOr("Bare", false));
		this.regrow = input.getIntOr("Regrow", 0);
		this.steering.load(input);
		this.entityData.set(STORM, input.getBooleanOr("StormBloom", false));
		// a light left from before: taken back on its first turn
		this.staleLight = input.read("LightAt", BlockPos.CODEC).orElse(null);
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
