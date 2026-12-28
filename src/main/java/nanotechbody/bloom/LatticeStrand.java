package nanotechbody.bloom;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import nanotechbody.NanoSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.entity.EntityType.Builder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public final class LatticeStrand extends Entity {
	public static final int FAR = 24;
	private static final int EVERY = 2;
	private static final EntityDataAccessor<Byte> WAY = SynchedEntityData.defineId(LatticeStrand.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Byte> LONG = SynchedEntityData.defineId(LatticeStrand.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Byte> POWER = SynchedEntityData.defineId(LatticeStrand.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Integer> CUT = SynchedEntityData.defineId(LatticeStrand.class, EntityDataSerializers.INT);
	public static final ResourceKey<EntityType<?>> KEY = ResourceKey.create(
		Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath("nanotechbody", "lattice_strand")
	);
	public static final EntityType<LatticeStrand> TYPE = Registry.register(
		BuiltInRegistries.ENTITY_TYPE,
		KEY,
		Builder.of(LatticeStrand::new, MobCategory.MISC).sized(0.25F, 0.25F).clientTrackingRange(8).updateInterval(20).noSave().noSummon().build(KEY)
	);
	private static final Map<Level, Long2ObjectOpenHashMap<LatticeStrand>> ALL = new WeakHashMap<>();
	private BlockPos rod = BlockPos.ZERO;
	private int age;

	public static void init() {
	}

	public LatticeStrand(final EntityType<? extends LatticeStrand> type, final Level level) {
		super(type, level);
		this.noPhysics = true;
		this.setNoGravity(true);
	}

	@Override
	protected void defineSynchedData(final net.minecraft.network.syncher.SynchedEntityData.Builder entityData) {
		entityData.define(WAY, (byte)0);
		entityData.define(LONG, (byte)0);
		entityData.define(POWER, (byte)0);
		entityData.define(CUT, -1);
	}

	public Direction way() {
		return Direction.values()[this.entityData.get(WAY)];
	}

	public int far() {
		return this.entityData.get(LONG);
	}

	public int power() {
		return this.entityData.get(POWER);
	}

	public float cut() {
		return this.entityData.get(CUT).intValue() / 10.0F;
	}

	private static @Nullable Direction rod(final BlockState state) {
		return state.getBlock() instanceof LightningRodBlock ? state.getValue(BlockStateProperties.FACING) : null;
	}

	private static boolean open(final Level level, final BlockPos pos, final BlockState state) {
		return state.getCollisionShape(level, pos).isEmpty();
	}

	static @Nullable BlockPos over(final ServerLevel level, final BlockPos rod, final Direction side) {
		Long2ObjectOpenHashMap<LatticeStrand> all = ALL.get(level);
		LatticeStrand strand = all == null ? null : all.get(rod.asLong());
		if (strand != null && !strand.isRemoved() && strand.entityData.get(CUT) < 0 && rod(level.getBlockState(rod)) == side) {
			return strand.rod.equals(rod) ? rod.relative(side, strand.far() + 1) : strand.rod.relative(side);
		} else {
			return null;
		}
	}

	static void look(final ServerLevel level, final List<BlockPos> line) {
		for (BlockPos p : line) {
			for (Direction side : Direction.values()) {
				BlockPos at = p.relative(side);
				if (level.isLoaded(at) && rod(level.getBlockState(at)) == side) {
					find(level, at, side);
				}
			}
		}
	}

	private static void find(final ServerLevel level, final BlockPos rod, final Direction side) {
		Long2ObjectOpenHashMap<LatticeStrand> all = ALL.computeIfAbsent(level, l -> new Long2ObjectOpenHashMap<>());
		LatticeStrand here = all.get(rod.asLong());
		if (here != null && !here.isRemoved()) {
			here.entityData.set(POWER, (byte)strength(level, rod.relative(side.getOpposite())));
		} else {
			for (int k = 1; k <= 24; k++) {
				BlockPos at = rod.relative(side, k);
				if (!level.isLoaded(at)) {
					return;
				}

				BlockState state = level.getBlockState(at);
				if (rod(state) == side.getOpposite()) {
					if (k >= 2 && level.getBlockState(at.relative(side)).getBlock() instanceof LatticeBlock) {
						LatticeStrand strand = new LatticeStrand(TYPE, level);
						strand.rod = rod.immutable();
						strand.entityData.set(WAY, (byte)side.ordinal());
						strand.entityData.set(LONG, (byte)k);
						strand.entityData.set(CUT, 0);
						strand.setPos(Vec3.atCenterOf(rod));
						all.put(rod.asLong(), strand);
						all.put(at.asLong(), strand);
						level.addFreshEntity(strand);
						return;
					}

					return;
				}

				if (!open(level, at, state)) {
					return;
				}
			}
		}
	}

	private static int strength(final Level level, final BlockPos piece) {
		BlockState state = level.getBlockState(piece);
		return state.getBlock() instanceof LatticeBlock ? (state.getValue(LatticeBlock.CHARGED) ? 15 : state.getValue(LatticeBlock.POWER)) : 0;
	}

	@Override
	public void tick() {
		super.tick();
		if (this.level() instanceof ServerLevel level && ++this.age % 2 == 0) {
			Direction way = this.way();
			int far = this.far();
			BlockPos end = this.rod.relative(way, far);
			if (!level.isLoaded(this.rod) || !level.isLoaded(end)) {
				this.discard();
			} else if (rod(level.getBlockState(this.rod)) == way
				&& rod(level.getBlockState(end)) == way.getOpposite()
				&& level.getBlockState(this.rod.relative(way.getOpposite())).getBlock() instanceof LatticeBlock
				&& level.getBlockState(end.relative(way)).getBlock() instanceof LatticeBlock) {
				int was = this.entityData.get(CUT);
				int cut = this.inTheWay(level, way, far);
				if (cut != was) {
					this.entityData.set(CUT, cut);
				}

				if (cut < 0 != was < 0) {
					Vec3 at = this.position()
						.add(way.getStepX() * Math.max(cut, 0) / 10.0, way.getStepY() * Math.max(cut, 0) / 10.0, way.getStepZ() * Math.max(cut, 0) / 10.0);
					level.playSound(
						null, at.x, at.y, at.z, cut >= 0 ? NanoSounds.SCATTER : NanoSounds.LATTICE_FADE, SoundSource.BLOCKS, cut >= 0 ? 0.35F : 0.25F, 1.6F
					);
					this.stirBoth(level);
				}
			} else {
				this.discard();
				this.stirBoth(level);
			}
		}
	}

	private void stirBoth(final ServerLevel level) {
		LatticeLines.stir(level, this.rod.relative(this.way().getOpposite()));
		LatticeLines.stir(level, this.rod.relative(this.way(), this.far() + 1));
	}

	private int inTheWay(final ServerLevel level, final Direction way, final int far) {
		int nearest = Integer.MAX_VALUE;

		for (int k = 1; k < far; k++) {
			BlockPos at = this.rod.relative(way, k);
			if (!open(level, at, level.getBlockState(at))) {
				nearest = k * 10;
				break;
			}
		}

		Vec3 from = this.position().add(way.getStepX() * 0.5, way.getStepY() * 0.5, way.getStepZ() * 0.5);
		Vec3 to = from.add(way.getStepX() * (far - 1.0), way.getStepY() * (far - 1.0), way.getStepZ() * (far - 1.0));

		for (Entity e : level.getEntities(
			this,
			new AABB(from, to).inflate(0.06),
			ex -> ex.isAlive() && !ex.isSpectator() && !(ex instanceof LatticeStrand) && !(ex instanceof Display) && !(ex instanceof Marker)
		)) {
			Vec3 middle = e.getBoundingBox().getCenter().subtract(this.position());
			nearest = Math.min(
				nearest,
				(int)Math.round(Math.max(0.5, Math.min(far - 0.5, middle.x * way.getStepX() + middle.y * way.getStepY() + middle.z * way.getStepZ())) * 10.0)
			);
		}

		return nearest == Integer.MAX_VALUE ? -1 : nearest;
	}

	@Override
	public void remove(final RemovalReason reason) {
		Long2ObjectOpenHashMap<LatticeStrand> all = ALL.get(this.level());
		if (all != null) {
			all.values().removeIf(s -> s == this);
		}

		super.remove(reason);
	}

	@Override
	public boolean hurtServer(final ServerLevel level, final DamageSource source, final float damage) {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(final ValueInput input) {
	}

	@Override
	protected void addAdditionalSaveData(final ValueOutput output) {
	}
}
