package nanotechbody.world;

import nanotechbody.bloom.Bloom;
import nanotechbody.bloom.BurntSentryBlock;
import nanotechbody.bloom.LatticeBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.EndPortalFrameBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.structures.StrongholdPieces;
import net.minecraft.world.level.levelgen.structure.structures.StrongholdStructure;

/**
 * Half of the strongholds have had nanites in them for a long time (1.33.0): wires of lattice through the walls, iron
 * doors that open when you step on the light before them, Bloom moss on the mossy stones, more eyes in the portal's frame
 * than there were, and in the portal room a torn page and a Burnt Sentry on lattice. Put in right after the game has built
 * its own part of each chunk (StructureStartMixin). What a spawner makes beside such a wall has nanites in it as often as
 * in the Bloom (NaniteMobs). The same walls on Bedrock Edition.
 */
public final class WiredStronghold {
	private WiredStronghold() {
	}

	/** Is this one of them? */
	public static boolean wired(final StructureStart start) {
		final int x = start.getChunkPos().x();
		final int z = start.getChunkPos().z();
		return ((x * 73856093 ^ z * 19349663) * 0x9E3779B1 >>> 13 & 1) == 0;
	}

	public static void place(final WorldGenLevel level, final StructureStart start, final BoundingBox box) {
		if (!(start.getStructure() instanceof StrongholdStructure) || !wired(start)) {
			return;
		}
		final BlockState wire = Bloom.LATTICE.defaultBlockState();
		final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
		for (StructurePiece piece : start.getPieces()) {
			final BoundingBox its = piece.getBoundingBox();
			if (!its.intersects(box)) {
				continue;
			}
			for (int x = Math.max(its.minX(), box.minX()); x <= Math.min(its.maxX(), box.maxX()); x++) {
				for (int z = Math.max(its.minZ(), box.minZ()); z <= Math.min(its.maxZ(), box.maxZ()); z++) {
					for (int y = Math.max(its.minY(), box.minY()); y <= Math.min(its.maxY(), box.maxY()); y++) {
						at.set(x, y, z);
						final BlockState state = level.getBlockState(at);
						if (brick(state)) {
							if (wire(x, y, z)) {
								if (shows(level, at)) {
									level.setBlock(at, wire, Block.UPDATE_CLIENTS);
								}
							} else if (luck(x, y, z, 2) == 0 && (state.is(Blocks.MOSSY_STONE_BRICKS) || state.is(Blocks.INFESTED_MOSSY_STONE_BRICKS))
								&& level.getBlockState(at.above()).isAir()) {
								level.setBlock(at, Bloom.BLOOM_MOSS.defaultBlockState(), Block.UPDATE_CLIENTS);
							}
						} else if (door(state) != null) {
							level.setBlock(at.below(), wire, Block.UPDATE_CLIENTS);
						} else if (state.isAir()) {
							lock(level, at, wire);
						}
					}
				}
			}
			if (piece instanceof StrongholdPieces.PortalRoom && piece.getOrientation() != null) {
				portalRoom(level, box, its, piece.getOrientation());
			}
		}
	}

	private static boolean brick(final BlockState state) {
		return state.is(Blocks.STONE_BRICKS) || state.is(Blocks.MOSSY_STONE_BRICKS) || state.is(Blocks.CRACKED_STONE_BRICKS) || state.is(Blocks.INFESTED_STONE_BRICKS)
			|| state.is(Blocks.INFESTED_MOSSY_STONE_BRICKS) || state.is(Blocks.INFESTED_CRACKED_STONE_BRICKS);
	}

	/** The lower half of an iron door: the way through it. */
	private static Direction.Axis door(final BlockState state) {
		return state.is(Blocks.IRON_DOOR) && state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER ? state.getValue(DoorBlock.FACING).getAxis() : null;
	}

	/** Before and behind an iron door: a plate, on lattice that goes on under the door. (The door may stand in the next chunk.) */
	private static void lock(final WorldGenLevel level, final BlockPos at, final BlockState wire) {
		for (Direction side : Direction.Plane.HORIZONTAL) {
			if (door(level.getBlockState(at.relative(side))) == side.getAxis()) {
				final BlockState floor = level.getBlockState(at.below());
				if (brick(floor) || floor.getBlock() instanceof LatticeBlock || floor.is(Bloom.BLOOM_MOSS)) {
					level.setBlock(at.below(), wire, Block.UPDATE_CLIENTS);
					level.setBlock(at, Blocks.STONE_PRESSURE_PLATE.defaultBlockState(), Block.UPDATE_CLIENTS);
				}
				return;
			}
		}
	}

	private static boolean shows(final WorldGenLevel level, final BlockPos at) {
		for (Direction side : Direction.values()) {
			if (!level.getBlockState(at.relative(side)).canOcclude()) {
				return true;
			}
		}
		return false;
	}

	/** Where the wires run: along the edges of the shapes this makes in space. */
	public static boolean wire(final int x, final int y, final int z) {
		if (Math.sin(0.061 * x + 1) + Math.sin(0.053 * z + 2) + Math.sin(0.09 * y) < -0.6 || field(x, y, z) <= 0) {
			return false;
		}
		for (int i = -1; i <= 1; i++) {
			for (int j = -1; j <= 1; j++) {
				for (int k = -1; k <= 1; k++) {
					final int far = Math.abs(i) + Math.abs(j) + Math.abs(k);
					if (far > 0 && far <= 2 && field(x + i, y + j, z + k) <= 0) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private static double field(final int x, final int y, final int z) {
		return Math.sin(0.26 * x + 1.9 * Math.sin(0.13 * z + 0.7)) + Math.sin(0.37 * y + 1.3 * Math.sin(0.11 * x + 2.1))
			+ Math.sin(0.24 * z + 1.6 * Math.sin(0.12 * y + 0.1 * x + 4));
	}

	private static int luck(final int x, final int y, final int z, final int of) {
		return ((x * 73856093 ^ y * 19349663 ^ z * 83492791) * 0x9E3779B1 >>> 9) % of;
	}

	/** The portal room, in its own coordinates (its door at z 0, the portal's middle at 5, 3, 10). */
	private static void portalRoom(final WorldGenLevel level, final BoundingBox box, final BoundingBox room, final Direction way) {
		for (int k = 0; k < 12; k++) {
			final BlockPos at = in(room, way, k < 3 ? 4 + k : k < 6 ? 1 + k : k < 9 ? 3 : 7, 3, k < 3 ? 8 : k < 6 ? 12 : k < 9 ? 3 + k : k);
			final BlockState frame = box.isInside(at) ? level.getBlockState(at) : null;
			if (k != 5 && frame != null && frame.is(Blocks.END_PORTAL_FRAME) && luck(at.getX(), at.getY(), at.getZ(), 6) == 0) {
				level.setBlock(at, frame.setValue(EndPortalFrameBlock.HAS_EYE, true), Block.UPDATE_CLIENTS);
			}
		}
		final BlockPos desk = in(room, way, 8, 1, 13);
		if (box.isInside(desk) && level.getBlockState(desk).isAir()) {
			level.setBlock(desk, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, way.getOpposite()).setValue(LecternBlock.HAS_BOOK, true), Block.UPDATE_CLIENTS);
			if (level.getBlockEntity(desk) instanceof LecternBlockEntity lectern) {
				lectern.setBook(TornPage.book(3));
			}
		}
		final BlockPos guard = in(room, way, 1, 1, 14);
		if (box.isInside(guard) && level.getBlockState(guard).isAir()) {
			level.setBlock(guard.below(), Bloom.LATTICE.defaultBlockState(), Block.UPDATE_CLIENTS);
			level.setBlock(guard, Bloom.BURNT_SENTRY.defaultBlockState().setValue(BurntSentryBlock.FACING, way.getOpposite()), Block.UPDATE_CLIENTS);
		}
	}

	private static BlockPos in(final BoundingBox room, final Direction way, final int x, final int y, final int z) {
		return switch (way) {
			case SOUTH -> new BlockPos(room.minX() + x, room.minY() + y, room.minZ() + z);
			case WEST -> new BlockPos(room.maxX() - z, room.minY() + y, room.minZ() + x);
			case EAST -> new BlockPos(room.minX() + z, room.minY() + y, room.minZ() + x);
			default -> new BlockPos(room.minX() + x, room.minY() + y, room.maxZ() - z);
		};
	}

	/** Is there a wall with nanites in it around here? (For what a spawner makes: see NaniteMobs.) */
	public static boolean near(final Level level, final BlockPos at) {
		if (level.dimension() != Level.OVERWORLD) {
			return false;
		}
		for (BlockPos spot : BlockPos.betweenClosed(at.offset(-6, -3, -6), at.offset(6, 4, 6))) {
			if (lattice(level, spot)) {
				return true;
			}
		}
		return false;
	}

	private static boolean lattice(final BlockGetter level, final BlockPos at) {
		return level.getBlockState(at).getBlock() instanceof LatticeBlock;
	}
}
