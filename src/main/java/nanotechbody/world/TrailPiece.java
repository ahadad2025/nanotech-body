package nanotechbody.world;

import nanotechbody.NanotechBody;
import nanotechbody.bloom.Bloom;
import nanotechbody.bloom.BurntSentryBlock;
import nanotechbody.burnt.Burnt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.ScatteredFeaturePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * One of the trail's places, built block by block (1.33.0; see Trail): eleven by nine, turned any way, y 0 the first air
 * over its floor. The same on Bedrock Edition (there out of structure files).
 */
public class TrailPiece extends ScatteredFeaturePiece {
	public static final ResourceKey<LootTable> PORTAL_CHEST = chest("mended_portal");
	public static final ResourceKey<LootTable> BURNT_CHEST = chest("burnt_camp");
	public static final ResourceKey<LootTable> END_CHEST = chest("end_camp");

	private final Trail.Kind kind;

	public TrailPiece(final RandomSource random, final int x, final int y, final int z, final Trail.Kind kind) {
		super(Trail.PIECE, x, y, z, 11, 9, 9, getRandomHorizontalDirection(random));
		this.kind = kind;
	}

	public TrailPiece(final CompoundTag tag) {
		super(Trail.PIECE, tag);
		this.kind = Trail.Kind.values()[Math.floorMod(tag.getIntOr("Kind", 0), Trail.Kind.values().length)];
	}

	private static ResourceKey<LootTable> chest(final String name) {
		return ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "chests/" + name));
	}

	@Override
	protected void addAdditionalSaveData(final StructurePieceSerializationContext context, final CompoundTag tag) {
		super.addAdditionalSaveData(context, tag);
		tag.putInt("Kind", this.kind.ordinal());
	}

	public Trail.Kind kind() {
		return this.kind;
	}

	@Override
	public void postProcess(final WorldGenLevel level, final StructureManager structures, final ChunkGenerator generator, final RandomSource random,
		final BoundingBox box, final ChunkPos chunk, final BlockPos pivot) {
		switch (this.kind) {
			case PORTAL -> {
				if (this.updateAverageGroundHeight(level, box, 0)) {
					this.portal(level, random, box, false);
				}
			}
			case NETHER_PORTAL -> this.portal(level, random, box, true);
			case BURNT_CAMP -> this.burntCamp(level, random, box);
			case END_CAMP -> this.endCamp(level, random, box);
		}
	}

	private void put(final WorldGenLevel level, final BoundingBox box, final Block block, final int x, final int y, final int z) {
		this.placeBlock(level, block.defaultBlockState(), x, y, z, box);
	}

	private static Block copper(final net.minecraft.world.level.block.WeatheringCopperCollection<Block> blocks, final WeatheringCopper.WeatherState age) {
		return blocks.waxed().pick(age);
	}

	/** The ground there, filled in underneath where it dips, and air over it. */
	private void ground(final WorldGenLevel level, final BoundingBox box, final Block block, final Block under, final int x, final int z, final int high) {
		for (int y = 0; y < high; y++) {
			this.placeBlock(level, Blocks.AIR.defaultBlockState(), x, y, z, box);
		}
		this.put(level, box, block, x, -1, z);
		for (int y = -2; y >= -8; y--) {
			final BlockState there = this.getBlock(level, x, y, z, box);
			if (!there.isAir() && there.getFluidState().isEmpty()) {
				break;
			}
			this.put(level, box, under, x, y, z);
		}
	}

	private void lectern(final WorldGenLevel level, final BoundingBox box, final int page, final int x, final int y, final int z, final Direction facing) {
		this.placeBlock(level, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, facing).setValue(LecternBlock.HAS_BOOK, true), x, y, z, box);
		final BlockPos pos = this.getWorldPos(x, y, z);
		if (box.isInside(pos) && level.getBlockEntity(pos) instanceof LecternBlockEntity lectern) {
			lectern.setBook(TornPage.book(page));
		}
	}

	// ------------------------------------------------------------------ the mended portal

	/** A ruined portal: the lattice stands in for the obsidian that's missing, and a line of it runs to a rod on a mast. */
	private void portal(final WorldGenLevel level, final RandomSource random, final BoundingBox box, final boolean nether) {
		final Block rock = nether ? Blocks.BLACKSTONE : Blocks.NETHERRACK;
		for (int x = 0; x <= 10; x++) {
			for (int z = 0; z <= 8; z++) {
				final double far = Math.sqrt((x - 4.8) * (x - 4.8) * 0.75 + (z - 4) * (z - 4));
				if (far > 4.9 || far > 3.6 && random.nextInt(3) == 0) {
					continue;
				}
				final int k = random.nextInt(20);
				this.ground(level, box, x >= 6 && far < 4 && k < 9 ? Bloom.BLOOM_MOSS : k < 2 ? Blocks.MAGMA_BLOCK
					: k < 6 ? nether ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS : Blocks.CRACKED_STONE_BRICKS
					: k < 9 ? nether ? Blocks.POLISHED_BLACKSTONE_BRICKS : Blocks.MOSSY_STONE_BRICKS : rock, rock, x, z, 8);
			}
		}
		for (int[] spot : new int[][] {{6, 7}, {3, 7}, {9, 7}, {2, 2}, {1, 5}, {2, 4}, {7, 3}}) {
			this.ground(level, box, spot[0] == 7 ? Bloom.BLOOM_MOSS : rock, rock, spot[0], spot[1], 8);
		}
		// the frame: what's left of it, and what the nanites made of the rest
		for (int y = -1; y <= 3; y++) {
			this.put(level, box, Blocks.OBSIDIAN, 3, y, 4);
			this.put(level, box, Bloom.LATTICE, 6, y, 4);
		}
		this.put(level, box, Blocks.OBSIDIAN, 4, -1, 4);
		this.put(level, box, Blocks.OBSIDIAN, 5, -1, 4);
		this.put(level, box, Blocks.OBSIDIAN, 4, 3, 4);
		this.put(level, box, Bloom.LATTICE, 5, 3, 4);
		this.put(level, box, Blocks.CRYING_OBSIDIAN, 2, 0, 2);
		this.put(level, box, Blocks.CRYING_OBSIDIAN, 1, 0, 5);
		this.put(level, box, nether ? Blocks.CHISELED_POLISHED_BLACKSTONE : Blocks.CHISELED_STONE_BRICKS, 2, 0, 4);
		this.put(level, box, Blocks.GOLD_BLOCK, 2, 1, 4);
		this.put(level, box, Blocks.IRON_CHAIN, 4, 4, 4);
		// the line to the mast, and the rod on it
		for (int[] spot : new int[][] {{7, 4}, {8, 4}, {9, 4}, {9, 5}, {9, 6}}) {
			this.put(level, box, Bloom.LATTICE, spot[0], -1, spot[1]);
		}
		for (int y = 0; y <= 4; y++) {
			this.put(level, box, Bloom.LATTICE, 9, y, 6);
		}
		this.placeBlock(level, copper(Blocks.LIGHTNING_ROD, WeatheringCopper.WeatherState.WEATHERED).defaultBlockState()
			.setValue(BlockStateProperties.FACING, Direction.UP), 9, 5, 6, box);
		this.put(level, box, copper(Blocks.CUT_COPPER, WeatheringCopper.WeatherState.OXIDIZED), 9, 0, 7);
		this.put(level, box, copper(Blocks.COPPER_GRATE, WeatheringCopper.WeatherState.OXIDIZED), 9, 1, 7);
		this.put(level, box, Bloom.CUBE_BLOOM, 7, 0, 3);
		this.lectern(level, box, 1, 6, 0, 7, Direction.SOUTH);
		this.createChest(level, box, random, 3, 0, 7, PORTAL_CHEST);
	}

	// ------------------------------------------------------------------ the burnt camp

	private void burntCamp(final WorldGenLevel level, final RandomSource random, final BoundingBox box) {
		for (int x = 0; x <= 10; x++) {
			for (int z = 0; z <= 8; z++) {
				final double far = Math.sqrt((x - 5) * (x - 5) * 0.8 + (z - 4) * (z - 4));
				if (far > 5.2 || far > 4.2 && random.nextInt(3) == 0) {
					continue;
				}
				final int k = random.nextInt(12);
				this.ground(level, box, k == 0 ? Burnt.GLOWING_SLAGCRUST : k < 4 ? Blocks.BLACKSTONE : Burnt.SLAGCRUST, Burnt.SLAGCRUST, x, z, 6);
			}
		}
		for (int[] spot : new int[][] {{6, 8}, {0, 4}, {9, 7}, {1, 6}, {1, 3}, {8, 3}}) {
			this.ground(level, box, Burnt.SLAGCRUST, Burnt.SLAGCRUST, spot[0], spot[1], 6);
		}
		// what the heat left of the tent
		for (int x = 2; x <= 7; x++) {
			if (random.nextInt(3) != 0) {
				this.placeBlock(level, Blocks.WOOL_STAIRS.gray().defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH), x, 0, 1, box);
			}
			if (random.nextInt(3) != 0) {
				this.placeBlock(level, Blocks.WOOL_STAIRS.black().defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH), x, 1, 2, box);
			}
			if (random.nextInt(5) < 2) {
				this.put(level, box, random.nextBoolean() ? Blocks.WOOL.black() : Blocks.WOOL.gray(), x, 2, 3);
			}
			for (int z = 4; z <= 6; z++) {
				if (random.nextInt(5) < 2) {
					this.put(level, box, random.nextBoolean() ? Blocks.CARPET.black() : Blocks.CARPET.gray(), x, 0, z);
				}
			}
		}
		for (int y = 0; y <= 2; y++) {
			this.put(level, box, Blocks.POLISHED_BLACKSTONE_WALL, 1, y, 3);
		}
		this.put(level, box, Blocks.POLISHED_BLACKSTONE_WALL, 8, 0, 3);
		this.put(level, box, Blocks.SMITHING_TABLE, 3, 0, 3);
		this.createChest(level, box, random, 5, 0, 3, BURNT_CHEST);
		this.lectern(level, box, 2, 4, 0, 7, Direction.NORTH);
		this.put(level, box, Blocks.SOUL_LANTERN, 5, 0, 7);
		// the tank, burst: its nanites have gone hard
		for (int x = 7; x <= 9; x++) {
			for (int z = 5; z <= 7; z++) {
				this.put(level, box, x == 8 && z == 6 ? Blocks.MAGMA_BLOCK : copper(Blocks.CUT_COPPER, WeatheringCopper.WeatherState.OXIDIZED), x, -1, z);
			}
		}
		this.put(level, box, copper(Blocks.COPPER_GRATE, WeatheringCopper.WeatherState.OXIDIZED), 9, 0, 7);
		this.put(level, box, copper(Blocks.COPPER_GRATE, WeatheringCopper.WeatherState.OXIDIZED), 9, 1, 7);
		this.put(level, box, Blocks.TINTED_GLASS, 9, 0, 6);
		this.put(level, box, Blocks.TINTED_GLASS, 8, 0, 7);
		this.put(level, box, Burnt.GLOWING_SLAGCRUST, 8, 0, 6);
		this.placeBlock(level, Bloom.BURNT_SENTRY.defaultBlockState().setValue(BurntSentryBlock.FACING, Direction.NORTH), 1, 0, 6, box);
		this.put(level, box, Burnt.SLAG_LUMP, 6, 0, 8);
		this.put(level, box, Burnt.SLAG_LUMP, 0, 0, 4);
	}

	// ------------------------------------------------------------------ the last camp

	private void endCamp(final WorldGenLevel level, final RandomSource random, final BoundingBox box) {
		for (int x = 0; x <= 10; x++) {
			for (int z = 0; z <= 8; z++) {
				if (Math.sqrt((x - 5) * (x - 5) * 0.8 + (z - 4) * (z - 4)) <= 5.0) {
					this.ground(level, box, random.nextInt(5) == 0 ? Blocks.END_STONE_BRICKS : Blocks.END_STONE, Blocks.END_STONE, x, z, 5);
				}
			}
		}
		for (int x = 2; x <= 5; x++) {
			for (int z = 1; z <= 5; z += 4) {
				this.ground(level, box, Blocks.END_STONE, Blocks.END_STONE, x, z, 5);
			}
		}
		// the tent, still as it was
		final BlockState near = Blocks.WOOL_STAIRS.white().defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH);
		final BlockState far = Blocks.WOOL_STAIRS.white().defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH);
		for (int x = 2; x <= 5; x++) {
			this.placeBlock(level, near, x, 0, 1, box);
			this.placeBlock(level, near, x, 1, 2, box);
			this.put(level, box, Blocks.WOOL.white(), x, 2, 3);
			this.placeBlock(level, far, x, 1, 4, box);
			this.placeBlock(level, far, x, 0, 5, box);
			this.put(level, box, Blocks.CARPET.lightGray(), x, 0, 3);
		}
		this.createChest(level, box, random, 2, 0, 3, END_CHEST);
		this.placeBlock(level, Blocks.END_ROD.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP), 6, 0, 1, box);
		this.lectern(level, box, 4, 7, 0, 3, Direction.WEST);
		// two rods on lattice, that point at each other and listen
		final BlockState rod = copper(Blocks.LIGHTNING_ROD, WeatheringCopper.WeatherState.WEATHERED).defaultBlockState();
		for (int side = -1; side <= 1; side += 2) {
			final int x = side < 0 ? 3 : 8;
			this.put(level, box, Blocks.PURPUR_PILLAR, x, 0, 6);
			this.put(level, box, Bloom.LATTICE, x, 1, 6);
			this.put(level, box, Bloom.LATTICE, x, 2, 6);
			this.placeBlock(level, rod.setValue(BlockStateProperties.FACING, side < 0 ? Direction.EAST : Direction.WEST), x - side, 2, 6, box);
			this.placeBlock(level, rod.setValue(BlockStateProperties.FACING, Direction.UP), x, 3, 6, box);
		}
		// a spot to stand on, lit from below
		this.put(level, box, Blocks.PEARLESCENT_FROGLIGHT, 8, -1, 2);
		for (Direction side : Direction.Plane.HORIZONTAL) {
			this.put(level, box, Blocks.PURPUR_BLOCK, 8 + side.getStepX(), -1, 2 + side.getStepZ());
		}
	}
}
