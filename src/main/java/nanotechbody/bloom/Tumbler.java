package nanotechbody.bloom;

import java.util.EnumSet;
import java.util.List;
import nanotechbody.NanoSounds;
import nanotechbody.pickup.PickupFilter;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.InventoryCarrier;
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
 * A Tumbler (1.19.5): the Bloom's gentle one: a frame of nanite cubes round a glowing core, that gets about by tumbling
 * over its own edges (its core stays level), and lies open flat in the noon sun. Iron nuggets tame it (one in three).
 * A tame one follows you, sits when you right-click it, and gathers what's lying about into its frame (where you can see
 * it turning), as your nanites would: never what you've told them to leave alone. Crouch and right-click it to take what
 * it's carrying. Two tame ones fed Seed Nanites build a little one.
 */
public class Tumbler extends TamableAnimal implements InventoryCarrier {
	private static final EntityDataAccessor<ItemStack> SHOWN = SynchedEntityData.defineId(Tumbler.class, EntityDataSerializers.ITEM_STACK);
	/** How far it looks for things to gather, and how far from you it goes for them (blocks). */
	public static final double GATHER_RANGE = 10.0;
	private static final double LEASH = 16.0;

	private final SimpleContainer inventory = new SimpleContainer(9);
	/** (Drawing: how far it's rolled, now and a tick ago.) */
	public float rolled;
	public float rolledBefore;

	public Tumbler(final EntityType<? extends Tumbler> type, final Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Animal.createAnimalAttributes().add(Attributes.MAX_HEALTH, 14.0).add(Attributes.MOVEMENT_SPEED, 0.24).add(Attributes.ARMOR, 4.0)
			.add(Attributes.TEMPT_RANGE, 10.0);
	}

	/** Where one may come on its own: on the Bloom's moss (or grass), in the light. */
	public static boolean canSpawn(final EntityType<Tumbler> type, final LevelAccessor level, final EntitySpawnReason reason, final BlockPos pos,
		final RandomSource random) {
		final BlockState below = level.getBlockState(pos.below());
		return (below.is(Bloom.BLOOM_MOSS) || below.is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK)) && level.getRawBrightness(pos, 0) > 8;
	}

	@Override
	protected void defineSynchedData(final SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(SHOWN, ItemStack.EMPTY);
	}

	/** What it shows turning inside its frame (the first thing it carries). */
	public ItemStack shown() {
		return this.entityData.get(SHOWN);
	}

	private void updateShown() {
		ItemStack first = ItemStack.EMPTY;
		for (int i = 0; i < this.inventory.getContainerSize(); i++) {
			if (!this.inventory.getItem(i).isEmpty()) {
				first = this.inventory.getItem(i).copyWithCount(1);
				break;
			}
		}
		this.entityData.set(SHOWN, first);
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(1, new FloatGoal(this));
		this.goalSelector.addGoal(2, new SitWhenOrderedToGoal(this));
		this.goalSelector.addGoal(3, new BreedGoal(this, 1.0));
		this.goalSelector.addGoal(4, new GatherGoal(this));
		this.goalSelector.addGoal(5, new TemptGoal(this, 1.1, stack -> stack.is(Items.IRON_NUGGET) || this.isFood(stack), false));
		this.goalSelector.addGoal(6, new FollowOwnerGoal(this, 1.1, 8.0F, 3.0F));
		this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.8));
		this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 6.0F));
		this.goalSelector.addGoal(9, new RandomLookAroundGoal(this));
	}

	@Override
	public boolean isFood(final ItemStack stack) {
		return stack.is(nanotechbody.item.NanoItems.SEED_NANITES);
	}

	@Override
	public @Nullable AgeableMob getBreedOffspring(final ServerLevel level, final AgeableMob partner) {
		final Tumbler baby = BloomMobs.TUMBLER.create(level, EntitySpawnReason.BREEDING);
		if (baby != null && this.getOwnerReference() != null) {
			baby.setOwnerReference(this.getOwnerReference());
			baby.setTame(true, true);
		}
		return baby;
	}

	@Override
	public InteractionResult mobInteract(final Player player, final InteractionHand hand) {
		final ItemStack held = player.getItemInHand(hand);
		if (!this.isTame()) {
			if (held.is(Items.IRON_NUGGET)) {
				held.consume(1, player);
				if (this.level() instanceof ServerLevel) {
					if (this.random.nextInt(3) == 0) {
						this.tame(player);
						this.navigation.stop();
						this.level().broadcastEntityEvent(this, (byte) 7);
					} else {
						this.level().broadcastEntityEvent(this, (byte) 6);
					}
				}
				return InteractionResult.SUCCESS;
			}
			return super.mobInteract(player, hand);
		}
		if (!this.isOwnedBy(player)) {
			return super.mobInteract(player, hand);
		}
		if (this.isFood(held)) {
			return super.mobInteract(player, hand);
		}
		if (held.isEmpty() && player.isSecondaryUseActive()) {
			// what it's carrying, to you
			if (this.level() instanceof ServerLevel) {
				for (ItemStack stack : this.inventory.removeAllItems()) {
					if (!player.getInventory().add(stack)) {
						player.spawnAtLocation((ServerLevel) this.level(), stack);
					}
				}
				this.updateShown();
				this.playSound(NanoSounds.TUMBLER_CLACK, 0.8F, 1.4F);
			}
			return InteractionResult.SUCCESS;
		}
		if (held.isEmpty()) {
			this.setOrderedToSit(!this.isOrderedToSit());
			this.jumping = false;
			this.navigation.stop();
			this.setTarget(null);
			return InteractionResult.SUCCESS;
		}
		return super.mobInteract(player, hand);
	}

	// ---------------------------------------------------------------- gathering

	@Override
	public SimpleContainer getInventory() {
		return this.inventory;
	}

	@Override
	public boolean canPickUpLoot() {
		return this.isTame() && !this.isOrderedToSit();
	}

	@Override
	public boolean wantsToPickUp(final ServerLevel level, final ItemStack stack) {
		if (!this.canPickUpLoot() || !this.inventory.canAddItem(stack)) {
			return false;
		}
		final LivingEntity owner = this.getOwner();
		return !(owner instanceof ServerPlayer player) || !PickupFilter.of(player).leaves(stack.getItem());
	}

	@Override
	protected void pickUpItem(final ServerLevel level, final ItemEntity entity) {
		InventoryCarrier.pickUpItem(level, this, this, entity);
		this.updateShown();
	}

	@Override
	protected void dropEquipment(final ServerLevel level) {
		super.dropEquipment(level);
		for (ItemStack stack : this.inventory.removeAllItems()) {
			this.spawnAtLocation(level, stack);
		}
	}

	@Override
	protected void addAdditionalSaveData(final ValueOutput output) {
		super.addAdditionalSaveData(output);
		this.writeInventoryToTag(output);
	}

	@Override
	protected void readAdditionalSaveData(final ValueInput input) {
		super.readAdditionalSaveData(input);
		this.readInventoryFromTag(input);
		this.updateShown();
	}

	/** Goes to whatever's lying near that it would gather (not far from its owner), and takes it in. */
	private static final class GatherGoal extends Goal {
		private final Tumbler tumbler;
		private @Nullable ItemEntity target;
		/**
		 * Looks about every half second, and paths again as often (counted, not from its tick count: a mob checks its goals on
		 * every other tick only, which tick by its id, so a tick-count test could fall on ticks it never checks).
		 */
		private int wait;
		private int repath;

		GatherGoal(final Tumbler tumbler) {
			this.tumbler = tumbler;
			this.setFlags(EnumSet.of(Goal.Flag.MOVE));
		}

		private @Nullable ItemEntity find() {
			if (!(this.tumbler.level() instanceof ServerLevel level) || !this.tumbler.canPickUpLoot()) {
				return null;
			}
			final LivingEntity owner = this.tumbler.getOwner();
			if (owner == null || owner.distanceToSqr(this.tumbler) > LEASH * LEASH) {
				return null;
			}
			final List<ItemEntity> items = level.getEntitiesOfClass(ItemEntity.class, this.tumbler.getBoundingBox().inflate(GATHER_RANGE, 4.0, GATHER_RANGE),
				item -> item.isAlive() && !item.hasPickUpDelay() && this.tumbler.wantsToPickUp(level, item.getItem()));
			ItemEntity best = null;
			double nearest = Double.MAX_VALUE;
			for (ItemEntity item : items) {
				final double d = item.distanceToSqr(this.tumbler);
				if (d < nearest) {
					nearest = d;
					best = item;
				}
			}
			return best;
		}

		@Override
		public boolean canUse() {
			if (this.wait > 0) {
				this.wait--;
				return false;
			}
			this.wait = 4;
			this.target = this.find();
			return this.target != null;
		}

		@Override
		public boolean canContinueToUse() {
			return this.target != null && this.target.isAlive() && this.tumbler.canPickUpLoot() && this.target.distanceToSqr(this.tumbler) < 20.0 * 20.0;
		}

		@Override
		public void start() {
			this.repath = 0;
			if (this.target != null) {
				this.tumbler.getNavigation().moveTo(this.target, 1.15);
			}
		}

		@Override
		public void tick() {
			if (this.target == null) {
				return;
			}
			if (this.tumbler.distanceToSqr(this.target) < 2.0 && this.tumbler.level() instanceof ServerLevel level) {
				this.tumbler.pickUpItem(level, this.target);
				this.target = null;
				return;
			}
			if (++this.repath >= 5) {
				this.repath = 0;
				this.tumbler.getNavigation().moveTo(this.target, 1.15);
			}
		}

		@Override
		public void stop() {
			this.target = null;
			this.tumbler.getNavigation().stop();
		}
	}

	// ---------------------------------------------------------------- the rest

	@Override
	public void tick() {
		super.tick();
		this.rolledBefore = this.rolled;
		final double dx = this.getX() - this.xo;
		final double dz = this.getZ() - this.zo;
		this.rolled += (float) Math.sqrt(dx * dx + dz * dz);
	}

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return NanoSounds.TUMBLER_CLACK;
	}

	@Override
	protected SoundEvent getHurtSound(final DamageSource source) {
		return NanoSounds.TUMBLER_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return NanoSounds.TUMBLER_DEATH;
	}

	@Override
	protected void playStepSound(final BlockPos pos, final BlockState state) {
		this.playSound(NanoSounds.TUMBLER_CLACK, 0.25F, 1.0F + this.random.nextFloat() * 0.3F);
	}

	@Override
	protected float getSoundVolume() {
		return 0.5F;
	}
}
