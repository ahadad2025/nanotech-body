package nanotechbody.water;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import nanotechbody.NanotechBody;
import nanotechbody.Txt;
import nanotechbody.form.ClimbRules;
import nanotechbody.form.RiptideRules;
import nanotechbody.server.MaceSmash;
import nanotechbody.server.NanoServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityType.Builder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Water gathered with Riptide (from the rain, or the sea), held together by your nanites: it floats where you look, in
 * the shape you pick (see WaterShape), and goes where you send it.
 * - Set: it becomes solid water where it floats (see SolidWaterBlock), only where there's room; out of the rain, it has
 *   to rest on something (in the rain it can hang in the air).
 * - Thrown: it flies, and where it hits it bursts: it knocks back what's near, puts out fire (on creatures, fire and
 *   campfires), and hurts what water hurts (blazes, endermen, striders), sparing what the mace smash spares.
 * - Let go (or its holder gone, chilled, or the rain over for rain water): it splashes down and is gone.
 * It's never real water, and it's never kept with the world (it's only ever in someone's hands for a moment).
 */
public final class HeldWater extends Entity {
	public static final byte HELD = 0;
	public static final byte THROWN = 1;

	private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(HeldWater.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Byte> MODE = SynchedEntityData.defineId(HeldWater.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Float> AMOUNT = SynchedEntityData.defineId(HeldWater.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> ACROSS = SynchedEntityData.defineId(HeldWater.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> UP = SynchedEntityData.defineId(HeldWater.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> ALONG = SynchedEntityData.defineId(HeldWater.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> LOOSE = SynchedEntityData.defineId(HeldWater.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Boolean> GATHERING = SynchedEntityData.defineId(HeldWater.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<BlockPos> FROM = SynchedEntityData.defineId(HeldWater.class, EntityDataSerializers.BLOCK_POS);
	private static final EntityDataAccessor<Byte> FACING = SynchedEntityData.defineId(HeldWater.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Boolean> RAIN = SynchedEntityData.defineId(HeldWater.class, EntityDataSerializers.BOOLEAN);

	public static final ResourceKey<EntityType<?>> KEY = ResourceKey.create(Registries.ENTITY_TYPE,
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "held_water"));
	public static final EntityType<HeldWater> TYPE = net.minecraft.core.Registry.register(BuiltInRegistries.ENTITY_TYPE, KEY,
		EntityType.Builder.<HeldWater>of(HeldWater::new, MobCategory.MISC).sized(0.9F, 0.9F).clientTrackingRange(10).updateInterval(1)
			.noSummon().build(KEY));

	public static void init() {
		// (loading the class registers it)
	}

	private @Nullable UUID owner;
	private float distance = WaterRules.HELD;
	private int age;
	private int moreTill = -1;
	private int pulls;
	private final Set<Integer> struck = new HashSet<>();
	public static final Map<Integer, HeldWater> SEEN = new ConcurrentHashMap<>();
	public static Consumer<HeldWater> letGo = water -> {};
	private final float[] shown = new float[4];
	private final float[] shownWas = new float[4];
	private final float[] speed = new float[3];
	private int gathered;

	public HeldWater(final EntityType<? extends HeldWater> type, final Level level) {
		super(type, level);
		this.noPhysics = true;
		this.setNoGravity(true);
	}

	@Override
	protected void defineSynchedData(final SynchedEntityData.Builder entityData) {
		entityData.define(OWNER, -1);
		entityData.define(MODE, HELD);
		entityData.define(AMOUNT, 0.0F);
		entityData.define(ACROSS, 0.0F);
		entityData.define(UP, 0.0F);
		entityData.define(ALONG, 0.0F);
		entityData.define(LOOSE, 0.0F);
		entityData.define(GATHERING, true);
		entityData.define(FROM, BlockPos.ZERO);
		entityData.define(FACING, (byte) 0);
		entityData.define(RAIN, true);
	}

	static HeldWater gather(final ServerLevel level, final ServerPlayer player, final boolean rain, final BlockPos from) {
		HeldWater water = new HeldWater(TYPE, level);
		water.owner = player.getUUID();
		water.entityData.set(OWNER, player.getId());
		water.entityData.set(RAIN, rain);
		water.entityData.set(FROM, from);
		water.entityData.set(FACING, (byte)WaterShape.facing(player.getYRot()));
		Vec3 at = player.getEyePosition().add(player.getViewVector(1.0F).scale(water.distance));
		water.setPos(at);
		level.addFreshEntity(water);
		return water;
	}

	public boolean gathering() {
		return this.entityData.get(GATHERING);
	}

	public float amount() {
		return this.entityData.get(AMOUNT);
	}

	public BlockPos from() {
		return this.entityData.get(FROM);
	}

	public float[] pulled() {
		return new float[]{this.entityData.get(ACROSS), this.entityData.get(UP), this.entityData.get(ALONG)};
	}

	public float[] lengths() {
		return WaterBody.lengths(this.amount(), this.entityData.get(LOOSE), this.pulled());
	}

	private void pulled(final float[] to) {
		this.entityData.set(ACROSS, to[0]);
		this.entityData.set(UP, to[1]);
		this.entityData.set(ALONG, to[2]);
	}

	void more() {
		this.moreTill = this.age + 8;
	}

	public int ownerId() {
		return this.entityData.get(OWNER);
	}

	public byte mode() {
		return this.entityData.get(MODE);
	}

	public WaterShape shape() {
		return WaterShape.of(this.pulled());
	}

	public int stretch() {
		return Math.round(this.entityData.get(LOOSE) / 0.1F);
	}

	public int facing() {
		return this.entityData.get(FACING);
	}

	public boolean rain() {
		return this.entityData.get(RAIN);
	}

	public boolean isOwnedBy(final @Nullable UUID player) {
		return player != null && player.equals(this.owner);
	}

	/** The blocks it fills now (from the block it's in), shaped, stretched and turned as it is. */
	public List<BlockPos> blocks() {
		return WaterBody.blocks(this.lengths(), this.facing());
	}

	/** The block its middle is in (what its shape is laid out from). */
	public BlockPos middle() {
		return BlockPos.containing(this.position());
	}

	void shape(final WaterShape shape) {
		this.pulled(shape.pulled());
	}

	void stretchBy(final int by) {
		this.entityData.set(LOOSE, Math.max(-0.3F, Math.min(0.3F, (this.stretch() + by) * 0.1F)));
	}

	void nearer(final boolean nearer) {
		this.distance = Math.max(WaterRules.NEAREST, Math.min(WaterRules.FARTHEST, this.distance + (nearer ? -1.0F : 1.0F)));
	}

	@Override
	public void tick() {
		super.tick();
		if (!(this.level() instanceof ServerLevel level)) {
			this.flow();
			if (this.level().getRandom().nextInt(3) == 0) {
				// drips
				this.level().addParticle(ParticleTypes.DRIPPING_WATER, this.getX() + (this.random.nextDouble() - 0.5) * 2.0, this.getY() - 0.6,
					this.getZ() + (this.random.nextDouble() - 0.5) * 2.0, 0.0, 0.0, 0.0);
			}
			return;
		}
		this.age++;
		final ServerPlayer player = this.owner != null && level.getPlayerByUUID(this.owner) instanceof ServerPlayer p ? p : null;
		if (this.rain() && !level.isRaining() || WaterRules.boilsAway(level, this.middle())) {
			this.splash(level); // rain water lasts while it rains; and none where water boils away
			return;
		}
		if (this.mode() == THROWN) {
			this.fly(level, player);
			return;
		}
		if (player == null || !player.isAlive() || player.level() != level || player.distanceTo(this) > 24.0F
			|| !nanotechbody.form.RiptideRules.on(player)) {
			this.splash(level); // nobody holding it together any more
			return;
		}
		final Vec3 eye = player.getEyePosition();
		final Vec3 look = player.getViewVector(1.0F);
		double far = Math.max(this.distance, this.lengths()[2] * 0.5 * Math.abs(Math.cos(Math.toRadians(player.getXRot()))) + 1.0);
					double reach = far;
					BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(look.scale(far + 1.0)), Block.COLLIDER, Fluid.NONE, player));
		if (hit.getType() != HitResult.Type.MISS) {
			reach = Math.max(1.5, hit.getLocation().distanceTo(eye) - 1.0);
		}
		final Vec3 target = eye.add(look.scale(reach));
		final Vec3 step = target.subtract(this.position()).scale(0.5);
		this.setDeltaMovement(step);
		this.setPos(this.position().add(step));
					if (this.gathering()) {
						this.grow(level, player);
					}

					Input keys = ClimbRules.input(player);
					if (keys.shift()) {
						int across = (keys.right() ? 1 : 0) - (keys.left() ? 1 : 0);
						int along = (keys.forward() ? 1 : 0) - (keys.backward() ? 1 : 0);
						if (across != 0 || along != 0 || keys.jump()) {
							this.pulled(WaterBody.pull(this.amount(), this.entityData.get(LOOSE), this.pulled(), across, keys.jump() ? 1 : 0, along));
							if (++this.pulls % 9 == 1) {
								level.playSound(
									null,
									this.getX(),
									this.getY(),
									this.getZ(),
									SoundEvents.PLAYER_SWIM,
									SoundSource.PLAYERS,
									0.25F,
									1.3F + this.random.nextFloat() * 0.3F
								);
							}
						}
					} else {
						this.pulls = 0;
		this.entityData.set(FACING, (byte) WaterShape.facing(player.getYRot()));
					}
	}

	private void grow(final ServerLevel level, final ServerPlayer player) {
		float was = this.amount();
		if (this.age <= 50) {
			float t = Math.max(0.0F, (this.age - 14) / 36.0F);
			this.entityData.set(AMOUNT, 27.0F * t);
		} else {
			if (this.age > this.moreTill || !(was < 64.0F) || !NanoServer.spend(player, 0.04F)) {
				this.entityData.set(GATHERING, false);
				level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.BUCKET_FILL, SoundSource.PLAYERS, 0.8F, 1.2F);
				return;
			}

			this.entityData.set(AMOUNT, Math.min(64.0F, was + 0.55F));
		}

		if (this.age > 14 && this.age % 4 == 0) {
			level.playSound(
				null,
				this.getX(),
				this.getY(),
				this.getZ(),
				SoundEvents.PLAYER_SPLASH_HIGH_SPEED,
				SoundSource.PLAYERS,
				0.12F,
				1.6F + this.random.nextFloat() * 0.4F
			);
		}
	}

	private void flow() {
		float[] to = this.lengths();
		if (this.tickCount <= 1) {
			System.arraycopy(to, 0, this.shown, 0, 3);
			this.shown[3] = this.facing() * 90.0F;
		}

		System.arraycopy(this.shown, 0, this.shownWas, 0, 4);

		for (int i = 0; i < 3; i++) {
			this.speed[i] = (this.speed[i] + (to[i] - this.shown[i]) * 0.16F) * 0.7F;
			this.shown[i] = Math.max(0.05F, this.shown[i] + this.speed[i]);
		}

		this.shown[3] = this.shown[3] + Mth.wrapDegrees(this.facing() * 90.0F - this.shown[3]) * 0.3F;
		this.gathered = this.gathering() ? this.tickCount : this.gathered;
		if (this.mode() == 0) {
			SEEN.put(this.ownerId(), this);
		} else if (SEEN.remove(this.ownerId(), this)) {
			letGo.accept(this);
		}
	}

	@Override
	public void onClientRemoval() {
		super.onClientRemoval();
		if (SEEN.remove(this.ownerId(), this)) {
			letGo.accept(this);
		}
	}

	public float shown(final int i, final float partial) {
		return Mth.lerp(partial, this.shownWas[i], this.shown[i]);
	}

	public int gathered() {
		return this.gathered;
	}

	// ---------------------------------------------------------------- set, thrown, let go

	/**
	 * Set where it floats: solid water in every spot of its shape that's empty. False (and the holder told why) if it
	 * can't be: no room, or (out of the rain) nothing to rest on.
	 */
	boolean set(final ServerLevel level, final ServerPlayer player) {
		final BlockPos middle = this.middle();
		final List<BlockPos> spots = new java.util.ArrayList<>();
		for (BlockPos offset : this.blocks()) {
			final BlockPos at = middle.offset(offset);
			if (level.getBlockState(at).isAir() && level.isInWorldBounds(at) && level.mayInteract(player, at) && player.mayBuild()) { // (1.33.8) (not where you may not build)
				spots.add(at);
			}
		}
		if (spots.isEmpty()) {
			player.sendOverlayMessage(Txt.t("water.no_room", "No room for the water there"));
			return false;
		}
		final boolean inRain = level.isRainingAt(middle) || level.isRainingAt(middle.above());
		if (!inRain && !this.rests(level, spots)) {
			player.sendOverlayMessage(Txt.t("water.no_rest", "It needs something to rest on (out in the rain it can hang in the air)"));
			return false;
		}
		// (paid for only now, and only for the blocks it sets; without enough energy, the player is told)
		if (!nanotechbody.server.NanoServer.spend(player, WaterRules.SET_COST_EACH * spots.size())) {
			return false;
		}
		final BlockState solid = WaterBlocks.SOLID_WATER.defaultBlockState().setValue(SolidWaterBlock.RAIN, this.rain());
		for (BlockPos at : spots) {
			level.setBlock(at, solid, net.minecraft.world.level.block.Block.UPDATE_ALL);
		}
		level.playSound(null, middle, SoundEvents.BUCKET_EMPTY, SoundSource.PLAYERS, 1.0F, 1.1F);
		level.sendParticles(ParticleTypes.SPLASH, middle.getX() + 0.5, middle.getY() + 0.5, middle.getZ() + 0.5, 30, 1.2, 1.2, 1.2, 0.1);
		this.discard();
		return true;
	}

	/** Out of the rain: does it touch something solid (other than itself)? */
	private boolean rests(final ServerLevel level, final List<BlockPos> spots) {
		final Set<BlockPos> mine = new HashSet<>(spots);
		for (BlockPos at : spots) {
			for (net.minecraft.core.Direction side : net.minecraft.core.Direction.values()) {
				final BlockPos next = at.relative(side);
				if (!mine.contains(next) && !level.getBlockState(next).getCollisionShape(level, next).isEmpty()) {
					return true;
				}
			}
		}
		return false;
	}

	/** Thrown the way its holder looks. */
	void throwIt(final ServerPlayer player) {
		this.entityData.set(MODE, THROWN);
		this.setDeltaMovement(player.getViewVector(1.0F).scale(1.2).add(player.getDeltaMovement().scale(0.5)));
		this.age = 0;
		this.level().playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.TRIDENT_THROW, SoundSource.PLAYERS, 0.8F, 0.7F);
	}

	/** Flying: it falls a little, and bursts on the first thing it meets (a creature, or a block). */
	private void fly(final ServerLevel level, final @Nullable ServerPlayer player) {
		final Vec3 motion = this.getDeltaMovement().add(0.0, -0.04, 0.0).scale(0.99);
		this.setDeltaMovement(motion);
		final AABB box = new AABB(this.position(), this.position()).inflate(0.8);
		final List<LivingEntity> hits = level.getEntitiesOfClass(LivingEntity.class, box.expandTowards(motion).inflate(0.2),
			e -> e.isAlive() && e != player && !e.isSpectator());
		if (!hits.isEmpty()) {
			this.burst(level, player, this.position(), motion);
			return;
		}
		final Vec3 to = this.position().add(motion);
		final BlockHitResult hit = level.clip(new ClipContext(this.position(), to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		if (hit.getType() != HitResult.Type.MISS) {
			this.setPos(hit.getLocation());
			this.burst(level, player, hit.getLocation(), motion);
			return;
		}
		this.setPos(to);
		if (this.age > 100 || this.getY() < level.getMinY()) {
			this.splash(level);
		}
	}

	/**
	 * It bursts here: what's near is put out, knocked back (away from the burst) and, if water hurts it, hurt (sparing
	 * what the mace smash spares), fire and campfires nearby go out; then the water splashes down and is gone.
	 */
	private void burst(final ServerLevel level, final @Nullable ServerPlayer player, final Vec3 at, final Vec3 motion) {
		final int size = this.blocks().size();
		final double reach = 1.8 + size / 12.0;
		for (LivingEntity hit : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(reach),
			e -> e.isAlive() && e != player && !e.isSpectator() && e.position().distanceTo(at) <= reach + e.getBbWidth())) {
			hit.clearFire();
			// (the rest spares what the mace smash spares: pets, villagers, golems people made, allays, happy ghasts, and
			// players where players can't hurt each other)
			if (player != null ? !nanotechbody.server.MaceSmash.hits(player, hit) : hit instanceof net.minecraft.world.entity.player.Player) {
				continue;
			}
			if (hit.isSensitiveToWater()) {
				hit.hurtServer(level, level.damageSources().drown(), 3.0F + size / 8.0F);
			}
			Vec3 away = hit.position().subtract(at);
			away = away.lengthSqr() < 1.0E-4 ? motion : away;
			final DamageSource source = level.damageSources().drown();
			hit.knockback(0.6 + size / 30.0, -away.x, -away.z, source, 0.0F);
		}
		final BlockPos center = BlockPos.containing(at);
		final int r = (int) Math.ceil(reach);
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-r, -r, -r), center.offset(r, r, r))) {
			final BlockState state = level.getBlockState(pos);
			if (state.getBlock() instanceof BaseFireBlock) {
				level.removeBlock(pos, false);
			} else if (CampfireBlock.isLitCampfire(state)) {
				CampfireBlock.douse(player, level, pos, state);
				level.setBlock(pos, state.setValue(CampfireBlock.LIT, false), net.minecraft.world.level.block.Block.UPDATE_ALL);
			}
		}
		level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 1.2F, 0.9F);
		level.sendParticles(ParticleTypes.SPLASH, at.x, at.y, at.z, 60, reach * 0.5, 0.6, reach * 0.5, 0.3);
		level.sendParticles(ParticleTypes.FALLING_WATER, at.x, at.y + 0.5, at.z, 30, reach * 0.4, 0.4, reach * 0.4, 0.0);
		this.discard();
	}

	/** Let go: it splashes down where it is, and is gone. */
	void splash(final ServerLevel level) {
		final Vec3 at = this.position();
		level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 0.8F, 1.1F);
		level.sendParticles(ParticleTypes.FALLING_WATER, at.x, at.y, at.z, 40, 1.0, 0.8, 1.0, 0.0);
		level.sendParticles(ParticleTypes.SPLASH, at.x, at.y - 0.5, at.z, 25, 1.0, 0.3, 1.0, 0.1);
		this.discard();
	}

	// ---------------------------------------------------------------- what it isn't: something to hit, push, pick or keep

	@Override
	public boolean hurtServer(final ServerLevel level, final DamageSource source, final float damage) {
		return false;
	}

	@Override
	public boolean isPickable() {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	protected void addAdditionalSaveData(final ValueOutput output) {
	}

	@Override
	protected void readAdditionalSaveData(final ValueInput input) {
	}
}
