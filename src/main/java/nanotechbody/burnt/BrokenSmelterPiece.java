package nanotechbody.burnt;

import nanotechbody.bloom.Bloom;
import nanotechbody.bloom.BurntSentryBlock;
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
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.ScatteredFeaturePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.storage.loot.LootTable;

public class BrokenSmelterPiece extends ScatteredFeaturePiece {
	public static final ResourceKey<LootTable> CHEST = ResourceKey.create(
		Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath("nanotechbody", "chests/broken_smelter")
	);
	private static final int SIZE = 17;
	private static final int MIDDLE = 8;
	private static final int TALL = 13;
	private static final double FLOOR = 7.6;
	private static final double RIM = 3.4;
	private static final int[] CHIMNEYS = new int[]{10, 6, 8, 3};

	public BrokenSmelterPiece(final int x, final int y, final int z) {
		super(BrokenSmelter.PIECE, x - 8, y - 1, z - 8, 17, 13, 17, Direction.NORTH);
	}

	public BrokenSmelterPiece(final CompoundTag tag) {
		super(BrokenSmelter.PIECE, tag);
	}

	@Override
	protected void addAdditionalSaveData(final StructurePieceSerializationContext context, final CompoundTag tag) {
		super.addAdditionalSaveData(context, tag);
	}

	private static int luck(final int x, final int y, final int z, final int of) {
		return Math.floorMod((x * 73856093 ^ y * 19349663 ^ z * 83492791) >>> 7, of);
	}

	private static BlockState brick(final int x, final int y, final int z) {
		return switch (luck(x, y, z, 6)) {
			case 0 -> Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
			case 1 -> Burnt.SLAGCRUST.defaultBlockState();
			default -> Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
		};
	}

	@Override
	public void postProcess(final WorldGenLevel level, final StructureManager structures, final ChunkGenerator generator, final RandomSource random, final BoundingBox box, final ChunkPos chunk, final BlockPos pivot) {
		BlockState air = Blocks.AIR.defaultBlockState();
		BlockState crust = Burnt.SLAGCRUST.defaultBlockState();
		BlockState glowing = Burnt.GLOWING_SLAGCRUST.defaultBlockState();

		for (int x = 0; x < 17; x++) {
			for (int z = 0; z < 17; z++) {
				int dx = x - 8;
				int dz = z - 8;
				double r = Math.sqrt(dx * dx + dz * dz);
				if (!(r > 7.6)) {
					boolean line = Math.abs(dx) == Math.abs(dz) && r > 3.4;
					this.placeBlock(level, line && luck(x, 1, z, 4) != 0 ? glowing : (luck(x, 1, z, 3) == 0 ? crust : brick(x, 1, z)), x, 1, z, box);
					this.fillColumnDown(level, crust, x, 0, z, box);

					for (int y = 2; y < 13; y++) {
						this.placeBlock(level, air, x, y, z, box);
					}

					if (r <= 3.9) {
						if (!(r > 2.7)) {
							this.placeBlock(level, Blocks.LAVA.defaultBlockState(), x, 2, z, box);
							this.placeBlock(level, r < 0.5 ? glowing : Blocks.LAVA.defaultBlockState(), x, 3, z, box);
							if (r < 0.5) {
								this.placeBlock(level, glowing, x, 2, z, box);
							}
						} else {
							int high = luck(x, 7, z, 5) == 0 ? 2 : 3;

							for (int y = 2; y < 2 + high; y++) {
								this.placeBlock(level, y == 4 && luck(x, 8, z, 3) == 0 ? glowing : brick(x, y, z), x, y, z, box);
							}
						}
					}
				}
			}
		}

		for (int k = 0; k < 4; k++) {
			int cx = 8 + (k % 2 == 0 ? 5 : -5);
			int cz = 8 + (k < 2 ? 5 : -5);

			for (int dx = -1; dx <= 1; dx++) {
				for (int dz = -1; dz <= 1; dz++) {
					int high = CHIMNEYS[k] - luck(cx + dx, k, cz + dz, 3);

					for (int y = 2; y < 2 + high; y++) {
						if (dx == 0 && dz == 0) {
							this.placeBlock(level, y == 2 ? glowing : air, cx, y, cz, box);
						} else if (y > 3 || dx * (cx - 8) >= 0 || dz != 0) {
							this.placeBlock(level, brick(cx + dx, y, cz + dz), cx + dx, y, cz + dz, box);
						}
					}
				}
			}

			if (CHIMNEYS[k] > 7) {
				this.placeBlock(level, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.SIGNAL_FIRE, true), cx, 3, cz, box);
			} else {
				for (int n = 0; n < 5; n++) {
					int fx = cx + luck(n, k, 3, 7) - 3;
					int fz = cz + luck(n, k, 9, 7) - 3;
					if (Math.abs(fx - cx) > 1 || Math.abs(fz - cz) > 1) {
						double r = Math.sqrt((fx - 8) * (fx - 8) + (fz - 8) * (fz - 8));
						if (r > 4.4 && r <= 7.6 && fx >= 0 && fz >= 0 && fx < 17 && fz < 17) {
							this.placeBlock(level, brick(fx, 2, fz), fx, 2, fz, box);
						}
					}
				}
			}
		}

		this.createChest(level, box, random, 8, 4, 8, CHEST);
		this.placeBlock(level, Bloom.BURNT_SENTRY.defaultBlockState().setValue(BurntSentryBlock.FACING, Direction.WEST), 13, 2, 8, box);
		this.placeBlock(level, Bloom.BURNT_SENTRY.defaultBlockState().setValue(BurntSentryBlock.FACING, Direction.SOUTH), 7, 2, 2, box);
		this.placeBlock(level, Burnt.SLAG_LUMP.defaultBlockState(), 2, 2, 9, box);
		this.placeBlock(level, Burnt.SLAG_LUMP.defaultBlockState(), 10, 2, 14, box);
		this.mob(level, box, 13, 2, 6);
		this.mob(level, box, 3, 2, 7);
		this.mob(level, box, 8, 2, 13);
	}

	private void mob(final WorldGenLevel level, final BoundingBox box, final int x, final int y, final int z) {
		BlockPos pos = this.getWorldPos(x, y, z);
		if (box.isInside(pos)) {
			Mob mob = Burnt.CINDER.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
			if (mob != null) {
				mob.setPersistenceRequired();
				mob.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0.0F, 0.0F);
				mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);
				level.addFreshEntityWithPassengers(mob);
			}
		}
	}
}
