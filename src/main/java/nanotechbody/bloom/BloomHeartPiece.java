package nanotechbody.bloom;

import nanotechbody.NanotechBody;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.ScatteredFeaturePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.storage.loot.LootTable;

/** The Bloom Heart, built (see BloomHeart): 21 by 21 blocks round its middle (10, 10), its floor 2 below the ground. */
public class BloomHeartPiece extends ScatteredFeaturePiece {
	public static final ResourceKey<LootTable> CHEST = ResourceKey.create(Registries.LOOT_TABLE,
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "chests/bloom_heart"));
	private static final int SIZE = 21;
	private static final int MIDDLE = 10;
	/** The court's radius, the pylons' (blocks), and the floor's depth below the ground. */
	private static final double COURT = 9.3;
	private static final double PYLONS = 7.0;
	private static final int DEPTH = 2;

	public BloomHeartPiece(final RandomSource random, final int x, final int y, final int z) {
		super(BloomHeart.PIECE, x - MIDDLE, y - DEPTH - 1, z - MIDDLE, SIZE, 12, SIZE, Direction.NORTH);
	}

	public BloomHeartPiece(final CompoundTag tag) {
		super(BloomHeart.PIECE, tag);
	}

	@Override
	protected void addAdditionalSaveData(final StructurePieceSerializationContext context, final CompoundTag tag) {
		super.addAdditionalSaveData(context, tag);
	}

	private static double out(final int x, final int z) {
		return Math.sqrt((x - MIDDLE) * (x - MIDDLE) + (z - MIDDLE) * (z - MIDDLE));
	}

	@Override
	public void postProcess(final WorldGenLevel level, final StructureManager structures, final ChunkGenerator generator, final RandomSource random,
		final BoundingBox box, final ChunkPos chunk, final BlockPos pivot) {
		// (in the piece's own space: y 0 is a block below the floor, the floor is y 1, the ground was y 3)
		final BlockState tiles = Blocks.DEEPSLATE_TILES.defaultBlockState();
		final BlockState polished = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
		final BlockState lattice = Bloom.LATTICE.defaultBlockState();
		for (int x = 0; x < SIZE; x++) {
			for (int z = 0; z < SIZE; z++) {
				final double r = out(x, z);
				if (r > COURT + 1.0) {
					continue;
				}
				if (r <= COURT) {
					// the court: a floor, and clear air over it
					this.placeBlock(level, polished, x, 0, z, box);
					this.placeBlock(level, this.floor(x, z, r, random), x, 1, z, box);
					for (int y = 2; y < 12; y++) {
						this.placeBlock(level, Blocks.AIR.defaultBlockState(), x, y, z, box);
					}
				} else {
					// its rim: a low wall of polished deepslate, the moss coming up to it
					this.placeBlock(level, polished, x, 1, z, box);
					this.placeBlock(level, polished, x, 2, z, box);
					this.placeBlock(level, random.nextInt(5) == 0 ? lattice : Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState(), x, 3, z, box);
				}
			}
		}
		// the six pylons
		for (int k = 0; k < 6; k++) {
			final double angle = k * Math.PI / 3.0 + Math.PI / 6.0;
			final int px = MIDDLE + (int) Math.round(Math.cos(angle) * PYLONS);
			final int pz = MIDDLE + (int) Math.round(Math.sin(angle) * PYLONS);
			final int height = 4 + (k % 3);
			for (int y = 2; y < 2 + height; y++) {
				this.placeBlock(level, y % 3 == 1 ? lattice : tiles, px, y, pz, box);
			}
			this.placeBlock(level, lattice, px, 2 + height, pz, box);
			if (k % 2 == 0) {
				this.placeBlock(level, Bloom.GLIMMER_JAR.defaultBlockState().setValue(LanternBlock.HANGING, false), px, 3 + height, pz, box);
			}
		}
		// the pedestal, and the Bloom Core over it
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				this.placeBlock(level, dx == 0 && dz == 0 ? Blocks.CHISELED_DEEPSLATE.defaultBlockState() : Blocks.POLISHED_DEEPSLATE_SLAB.defaultBlockState(),
					MIDDLE + dx, 2, MIDDLE + dz, box);
			}
		}
		this.placeBlock(level, Bloom.BLOOM_CORE.defaultBlockState(), MIDDLE, 4, MIDDLE, box);
		// a chest, and the notes
		this.createChest(level, box, random, MIDDLE + 3, 2, MIDDLE - 1, CHEST);
		this.placeBlock(level, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, Direction.WEST).setValue(LecternBlock.HAS_BOOK, true),
			MIDDLE - 3, 2, MIDDLE + 1, box);
		final BlockPos lectern = this.getWorldPos(MIDDLE - 3, 2, MIDDLE + 1);
		if (box.isInside(lectern) && level.getBlockEntity(lectern) instanceof LecternBlockEntity entity) {
			entity.setBook(BloomNotes.book());
		}
		// its watchers
		this.mob(level, box, BloomMobs.SENTRY, MIDDLE + 4, 7, MIDDLE + 4);
		this.mob(level, box, BloomMobs.SENTRY, MIDDLE - 4, 7, MIDDLE - 4);
		this.mob(level, box, BloomMobs.SHARDLING, MIDDLE - 5, 5, MIDDLE + 3);
		this.mob(level, box, BloomMobs.SHARDLING, MIDDLE + 5, 5, MIDDLE - 3);
	}

	/** The court's floor: tiles, with spokes of Lattice from the middle to each pylon and a ring of it round the middle. */
	private BlockState floor(final int x, final int z, final double r, final RandomSource random) {
		final double angle = Math.atan2(z - MIDDLE, x - MIDDLE);
		for (int k = 0; k < 6; k++) {
			final double spoke = k * Math.PI / 3.0 + Math.PI / 6.0;
			final double across = Math.abs(Math.sin(angle - spoke)) * r;
			if (r > 1.5 && r < PYLONS && across < 0.5 && Math.cos(angle - spoke) > 0.0) {
				return Bloom.LATTICE.defaultBlockState();
			}
		}
		if (Math.abs(r - 3.5) < 0.5) {
			return Bloom.LATTICE.defaultBlockState();
		}
		return random.nextInt(7) == 0 ? Blocks.CRACKED_DEEPSLATE_TILES.defaultBlockState() : Blocks.DEEPSLATE_TILES.defaultBlockState();
	}

	private void mob(final WorldGenLevel level, final BoundingBox box, final net.minecraft.world.entity.EntityType<? extends Mob> type, final int x, final int y,
		final int z) {
		final BlockPos pos = this.getWorldPos(x, y, z);
		if (!box.isInside(pos)) {
			return;
		}
		final Mob mob = type.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
		if (mob == null) {
			return;
		}
		mob.setPersistenceRequired();
		mob.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0.0F, 0.0F);
		mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);
		level.addFreshEntityWithPassengers(mob);
	}
}
