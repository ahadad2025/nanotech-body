package nanotechbody.hive;

import nanotechbody.NanotechBody;
import nanotechbody.bloom.Bloom;
import nanotechbody.bloom.BloomMobs;
import nanotechbody.bloom.GlimmerJarBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.ScatteredFeaturePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.Vec3;

/**
 * The Hive, built (see Hive). Seen from above, rings round the arena's middle: the arena (a dome 11 blocks round, its
 * floor 1 block up in the piece), its wall, the honeycomb (cells 7 blocks apart, their seams lit by Lattice, a doorway in
 * every wall between two cells), and the outer wall; the vault room is the biggest cell, to the north; three tunnels run
 * out through the rock to the east, south and west. (In the piece's own space, which is the world's turned no way at all:
 * the box's corner is (0, 0, 0), the floor is y 1, the arena's middle (MID, MID).)
 */
public class HivePiece extends ScatteredFeaturePiece {
	public static final ResourceKey<LootTable> CHEST = ResourceKey.create(Registries.LOOT_TABLE,
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "chests/hive"));

	/** The box: as far out as the tunnels go, and its middle. */
	static final int REACH = 32;
	static final int SIZE = REACH * 2 + 1;
	static final int MID = REACH;
	static final int HEIGHT = 19;
	/** The floor's height in the piece (what you stand on). */
	static final int FLOOR = 1;
	/** Radii (blocks, from the middle): the arena, its wall, the honeycomb's outer edge, the outer wall's. */
	static final double ARENA = 11.5;
	static final double ARENA_WALL = 12.7;
	static final double OUTER = 22.8;
	static final double SHELL = 24.2;
	/** The halls' ceiling (air under it from the floor up); where the arena's wall starts to curve into the dome; its top. */
	static final int HALL_TOP = 7;
	static final int WALL_TOP = 9;
	static final int PEAK = 16;
	/** The honeycomb's cells: how far apart their middles are. */
	static final double CELL = 7.0;
	/** The pools (3 by 3) are this far out from the middle (their middles), east, south, west and north; each pedestal for a jar is this far. */
	public static final int POOL_OUT = 9;
	public static final int JAR_OUT = 7;
	/** The vault room's middle: this far north of the arena's middle; its inside (from its middle to a flat side) and its wall. */
	public static final int VAULT_OUT = 18;
	static final double ROOM = 4.2;
	static final double ROOM_WALL = 5.2;
	/** East, south, west, north (pools and pedestals go round in this order). */
	public static final int[] DX = {1, 0, -1, 0};
	public static final int[] DZ = {0, 1, 0, -1};

	/** Where the honeycomb's grid starts (blocks; it differs from Hive to Hive). */
	private final double gridX;
	private final double gridZ;

	public HivePiece(final RandomSource random, final int x, final int floor, final int z) {
		super(Hive.PIECE, x - MID, floor - FLOOR, z - MID, SIZE, HEIGHT, SIZE, Direction.SOUTH);
		this.gridX = random.nextDouble() * CELL;
		this.gridZ = random.nextDouble() * CELL;
	}

	public HivePiece(final CompoundTag tag) {
		super(Hive.PIECE, tag);
		this.gridX = tag.getIntOr("GridX", 0) / 1000.0;
		this.gridZ = tag.getIntOr("GridZ", 0) / 1000.0;
	}

	@Override
	protected void addAdditionalSaveData(final StructurePieceSerializationContext context, final CompoundTag tag) {
		super.addAdditionalSaveData(context, tag);
		tag.putInt("GridX", (int) Math.round(this.gridX * 1000.0));
		tag.putInt("GridZ", (int) Math.round(this.gridZ * 1000.0));
	}

	// ---------------------------------------------------------------- where things are, in the world

	/** The arena's middle, at the height you stand at on its floor. */
	public static BlockPos middle(final BoundingBox box) {
		return new BlockPos(box.minX() + MID, box.minY() + FLOOR + 1, box.minZ() + MID);
	}

	/** Pool k's middle (k: 0 east, 1 south, 2 west, 3 north), in the floor. */
	public static BlockPos pool(final BoundingBox box, final int k) {
		return new BlockPos(box.minX() + MID + DX[k] * POOL_OUT, box.minY() + FLOOR, box.minZ() + MID + DZ[k] * POOL_OUT);
	}

	/** Where pool k's Glimmer Jar stands (on its pedestal). */
	public static BlockPos jar(final BoundingBox box, final int k) {
		return new BlockPos(box.minX() + MID + DX[k] * JAR_OUT, box.minY() + FLOOR + 2, box.minZ() + MID + DZ[k] * JAR_OUT);
	}

	/** The Hive Vault. */
	public static BlockPos vault(final BoundingBox box) {
		return new BlockPos(box.minX() + MID, box.minY() + FLOOR + 1, box.minZ() + MID - VAULT_OUT);
	}

	/** Is this place in the arena (inside its wall, under its dome)? */
	public static boolean inArena(final BoundingBox box, final Vec3 at) {
		final double dx = at.x - (box.minX() + MID + 0.5);
		final double dz = at.z - (box.minZ() + MID + 0.5);
		final double y = at.y - box.minY();
		return dx * dx + dz * dz <= ARENA * ARENA && y >= FLOOR && y <= PEAK;
	}

	/** The inside of the dome's height at this far out (the air goes up to just under it). */
	static double dome(final double r) {
		final double k = Math.min(1.0, r / ARENA_WALL);
		return WALL_TOP + (PEAK - WALL_TOP) * Math.sqrt(1.0 - k * k);
	}

	// ---------------------------------------------------------------- what's in each column

	private enum Kind {
		OUTSIDE, ARENA, ARENA_WALL, ARENA_DOOR, HALL_CELL, HALL_WALL, HALL_SEAM, HALL_DOOR, ROOM, ROOM_WALL, ROOM_DOOR, OUTER_WALL, TUNNEL, TUNNEL_SIDE
	}

	/** One column: its kind, how far out (r), its cell (a, b) in the honeycomb, how far along a tunnel. */
	private record Column(Kind kind, double r, int a, int b, double along) {
	}

	/** A number from 0 to 1 that's always the same for these. */
	private static double hash(final long a, final long b, final long c) {
		long h = a * 0x9E3779B97F4A7C15L + b * 0xC2B2AE3D27D4EB4FL + c * 0x165667B19E3779F9L;
		h ^= h >>> 31;
		h *= 0xBF58476D1CE4E5B9L;
		h ^= h >>> 29;
		return (h >>> 11) / (double) (1L << 53);
	}

	private long seed() {
		return this.boundingBox.minX() * 341873128712L + this.boundingBox.minZ() * 132897987541L;
	}

	/** The honeycomb cell (a, b)'s middle, in the piece. */
	private double cellX(final int a, final int b) {
		return this.gridX + a * CELL + b * CELL * 0.5;
	}

	private double cellZ(final int b) {
		return this.gridZ + b * CELL * Math.sqrt(3.0) * 0.5;
	}

	/** The cell nearest this point: {a, b} of the nearest, the next nearest and the third (their middles are all next to each other). */
	private int[] nearest(final double x, final double z) {
		final double fb = (z - this.gridZ) / (CELL * Math.sqrt(3.0) * 0.5);
		final double fa = (x - this.gridX - fb * CELL * 0.5) / CELL;
		final int a0 = (int) Math.floor(fa);
		final int b0 = (int) Math.floor(fb);
		final int[] best = new int[6];
		final double[] d = {Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE};
		for (int a = a0 - 2; a <= a0 + 2; a++) {
			for (int b = b0 - 2; b <= b0 + 2; b++) {
				final double dx = x - this.cellX(a, b);
				final double dz = z - this.cellZ(b);
				final double dist = dx * dx + dz * dz;
				for (int i = 0; i < 3; i++) {
					if (dist < d[i]) {
						for (int j = 2; j > i; j--) {
							d[j] = d[j - 1];
							best[j * 2] = best[(j - 1) * 2];
							best[j * 2 + 1] = best[(j - 1) * 2 + 1];
						}
						d[i] = dist;
						best[i * 2] = a;
						best[i * 2 + 1] = b;
						break;
					}
				}
			}
		}
		return best;
	}

	/** How far from the vault room's middle, measured to its flat sides (the room is a hexagon, flat to the north and south). */
	private static double roomDistance(final double dx, final double dz) {
		final double ax = Math.abs(dx);
		final double az = Math.abs(dz);
		return Math.max(az, ax * Math.sqrt(3.0) * 0.5 + az * 0.5);
	}

	private Column column(final int x, final int z) {
		final double dx = x - MID;
		final double dz = z - MID;
		final double r = Math.sqrt(dx * dx + dz * dz);
		final double angle = Math.atan2(dz, dx);
		// a tunnel, east, south or west: three wide, out through the outer wall and the rock beyond
		for (int k = 0; k < 3; k++) {
			final double ux = DX[k];
			final double uz = DZ[k];
			final double along = dx * ux + dz * uz;
			final double across = Math.abs(-dx * uz + dz * ux);
			if (along >= OUTER - 1.5 && along <= REACH) {
				if (across <= 1.5) {
					return new Column(Kind.TUNNEL, r, 0, 0, along);
				}
				if (across <= 2.5 && r <= SHELL + 0.5) {
					return new Column(Kind.TUNNEL_SIDE, r, 0, 0, along);
				}
			}
		}
		if (r > SHELL) {
			return new Column(Kind.OUTSIDE, r, 0, 0, 0);
		}
		// the arena's four doorways, at the corners between the pools (north-east and so on)
		for (int k = 0; k < 4; k++) {
			final double door = Math.PI / 4.0 + k * Math.PI / 2.0;
			final double ux = Math.cos(door);
			final double uz = Math.sin(door);
			final double along = dx * ux + dz * uz;
			final double across = Math.abs(-dx * uz + dz * ux);
			if (across <= 1.5 && r > ARENA && along > 0.0 && along <= ARENA_WALL + 2.2) {
				return new Column(Kind.ARENA_DOOR, r, 0, 0, along);
			}
		}
		if (r <= ARENA) {
			return new Column(Kind.ARENA, r, 0, 0, 0);
		}
		if (r <= ARENA_WALL) {
			return new Column(Kind.ARENA_WALL, r, 0, 0, angle);
		}
		// the vault room: the Hive's biggest cell
		final double room = roomDistance(dx, dz + VAULT_OUT);
		if (room <= ROOM_WALL) {
			if (room <= ROOM) {
				return new Column(Kind.ROOM, r, 0, 0, 0);
			}
			return new Column(roomDoor(dx, dz + VAULT_OUT) ? Kind.ROOM_DOOR : Kind.ROOM_WALL, r, 0, 0, 0);
		}
		if (r > OUTER) {
			return new Column(Kind.OUTER_WALL, r, 0, 0, 0);
		}
		// the honeycomb
		final int[] near = this.nearest(x, z);
		final double c1x = this.cellX(near[0], near[1]);
		final double c1z = this.cellZ(near[1]);
		final double c2x = this.cellX(near[2], near[3]);
		final double c2z = this.cellZ(near[3]);
		final double c3x = this.cellX(near[4], near[5]);
		final double c3z = this.cellZ(near[5]);
		final double d1 = (x - c1x) * (x - c1x) + (z - c1z) * (z - c1z);
		final double d2 = (x - c2x) * (x - c2x) + (z - c2z) * (z - c2z);
		final double d3 = (x - c3x) * (x - c3x) + (z - c3z) * (z - c3z);
		// how far from the wall between the nearest two (and between the nearest and the third)
		final double wall12 = (d2 - d1) / (2.0 * CELL);
		final double wall13 = (d3 - d1) / (2.0 * CELL);
		if (wall12 < 0.6) {
			if (wall13 < 1.0) {
				return new Column(Kind.HALL_SEAM, r, near[0], near[1], 0);
			}
			final double mx = (c1x + c2x) * 0.5 - x;
			final double mz = (c1z + c2z) * 0.5 - z;
			return new Column(mx * mx + mz * mz <= 1.3 * 1.3 ? Kind.HALL_DOOR : Kind.HALL_WALL, r, near[0], near[1], 0);
		}
		return new Column(Kind.HALL_CELL, r, near[0], near[1], 0);
	}

	/** The vault room's doorways: its east and west sides. */
	private static boolean roomDoor(final double dx, final double dz) {
		return Math.abs(dz) <= 1.2 && Math.abs(dx) >= ROOM;
	}

	// ---------------------------------------------------------------- building

	private static final BlockState AIR = Blocks.AIR.defaultBlockState();
	private static final BlockState TILES = Blocks.DEEPSLATE_TILES.defaultBlockState();
	private static final BlockState CRACKED = Blocks.CRACKED_DEEPSLATE_TILES.defaultBlockState();
	private static final BlockState POLISHED = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
	private static final BlockState CHISELED = Blocks.CHISELED_DEEPSLATE.defaultBlockState();

	private static BlockState lattice() {
		return Bloom.LATTICE.defaultBlockState();
	}

	private static BlockState bloomstone() {
		return Bloom.BLOOMSTONE.defaultBlockState();
	}

	private BlockState tiles(final int x, final int y, final int z) {
		return hash(this.seed() + 7, x * 31L + y, z) < 0.12 ? CRACKED : TILES;
	}

	@Override
	public void postProcess(final WorldGenLevel level, final StructureManager structures, final ChunkGenerator generator, final RandomSource random,
		final BoundingBox box, final ChunkPos chunk, final BlockPos pivot) {
		final int fromX = Math.max(0, box.minX() - this.boundingBox.minX());
		final int toX = Math.min(SIZE - 1, box.maxX() - this.boundingBox.minX());
		final int fromZ = Math.max(0, box.minZ() - this.boundingBox.minZ());
		final int toZ = Math.min(SIZE - 1, box.maxZ() - this.boundingBox.minZ());
		for (int x = fromX; x <= toX; x++) {
			for (int z = fromZ; z <= toZ; z++) {
				final Column column = this.column(x, z);
				switch (column.kind()) {
					case OUTSIDE -> {
					}
					case ARENA -> this.arena(level, box, x, z, column.r());
					case ARENA_WALL -> this.arenaWall(level, box, x, z, column);
					case ARENA_DOOR -> this.arenaDoor(level, box, x, z, column);
					case HALL_CELL -> this.hall(level, box, x, z, column, false);
					case HALL_WALL -> this.hallWall(level, box, x, z, TILES, false);
					case HALL_SEAM -> this.hallWall(level, box, x, z, lattice(), false);
					case HALL_DOOR -> this.hallWall(level, box, x, z, TILES, true);
					case ROOM -> this.hall(level, box, x, z, column, true);
					case ROOM_WALL -> this.hallWall(level, box, x, z, lattice(), false);
					case ROOM_DOOR -> this.hallWall(level, box, x, z, lattice(), true);
					case OUTER_WALL -> this.outerWall(level, box, x, z);
					case TUNNEL, TUNNEL_SIDE -> this.tunnel(level, box, x, z, column);
				}
			}
		}
		this.arenaThings(level, box);
		this.roomThings(level, box);
		this.hallThings(level, box, random);
	}

	/** The arena's floor (tiles, a ring and four veins of Lattice running in from the pools, Bloomstone in the middle), and the dome over it. */
	private void arena(final WorldGenLevel level, final BoundingBox box, final int x, final int z, final double r) {
		final int dx = x - MID;
		final int dz = z - MID;
		this.placeBlock(level, POLISHED, x, 0, z, box);
		final BlockState floor;
		if (this.inPool(dx, dz)) {
			floor = Bloom.NANITE_POOL.defaultBlockState();
			this.placeBlock(level, bloomstone(), x, 0, z, box);
		} else if (r <= 1.5) {
			floor = bloomstone();
		} else if (Math.abs(r - 5.0) < 0.45 || (dx == 0 || dz == 0) && r <= JAR_OUT && r > 1.5) {
			floor = lattice();
		} else if (r > ARENA - 1.0 || this.besidePool(dx, dz)) {
			floor = POLISHED;
		} else {
			floor = this.tiles(x, 1, z);
		}
		this.placeBlock(level, floor, x, FLOOR, z, box);
		final double top = dome(r);
		for (int y = FLOOR + 1; y < HEIGHT; y++) {
			if (y < top) {
				this.placeBlock(level, AIR, x, y, z, box);
			} else if (y < top + 1.5) {
				// (the ribs' Lattice on the inside only: stone behind it, so nothing outside shows through)
				this.placeBlock(level, y == (int) Math.ceil(top) ? this.domeBlock(x, y, z, r) : POLISHED, x, y, z, box);
			}
		}
	}

	private boolean inPool(final int dx, final int dz) {
		for (int k = 0; k < 4; k++) {
			if (Math.abs(dx - DX[k] * POOL_OUT) <= 1 && Math.abs(dz - DZ[k] * POOL_OUT) <= 1) {
				return true;
			}
		}
		return false;
	}

	private boolean besidePool(final int dx, final int dz) {
		for (int k = 0; k < 4; k++) {
			if (Math.abs(dx - DX[k] * POOL_OUT) <= 2 && Math.abs(dz - DZ[k] * POOL_OUT) <= 2) {
				return true;
			}
		}
		return false;
	}

	/** The dome: polished deepslate, ribs of Lattice every eighth of the way round, a ring of it at the top. */
	private BlockState domeBlock(final int x, final int y, final int z, final double r) {
		if (r < 1.6) {
			return lattice();
		}
		final double angle = Math.atan2(z - MID, x - MID);
		final double eighth = Math.PI / 4.0;
		final double off = Math.abs(angle - Math.rint(angle / eighth) * eighth) * Math.max(1.0, r);
		return off < 0.55 ? lattice() : POLISHED;
	}

	/** The arena's wall: tiles, a stripe of Lattice every twelfth of the way round, up into the dome. */
	private void arenaWall(final WorldGenLevel level, final BoundingBox box, final int x, final int z, final Column column) {
		final double twelfth = Math.PI / 6.0;
		final double angle = column.along();
		final boolean stripe = Math.abs(angle - Math.rint(angle / twelfth) * twelfth) * column.r() < 0.5;
		final double top = dome(column.r() - 1.0) + 1.5;
		for (int y = 0; y < Math.min(HEIGHT, top); y++) {
			this.placeBlock(level, y == 0 ? POLISHED : stripe && y > FLOOR && y < WALL_TOP ? lattice() : this.tiles(x, y, z), x, y, z, box);
		}
	}

	/** A doorway through the arena's wall into the halls: four high, a Lattice lintel over it; the wall goes on up over it. */
	private void arenaDoor(final WorldGenLevel level, final BoundingBox box, final int x, final int z, final Column column) {
		this.placeBlock(level, POLISHED, x, 0, z, box);
		this.placeBlock(level, POLISHED, x, FLOOR, z, box);
		for (int y = FLOOR + 1; y <= FLOOR + 4; y++) {
			this.placeBlock(level, AIR, x, y, z, box);
		}
		this.placeBlock(level, lattice(), x, FLOOR + 5, z, box);
		if (column.r() <= ARENA_WALL) {
			final double top = dome(column.r() - 1.0) + 1.5;
			for (int y = FLOOR + 6; y < Math.min(HEIGHT, top); y++) {
				this.placeBlock(level, this.tiles(x, y, z), x, y, z, box);
			}
		} else {
			this.placeBlock(level, POLISHED, x, HALL_TOP, z, box);
			this.placeBlock(level, this.tiles(x, HALL_TOP + 1, z), x, HALL_TOP + 1, z, box);
		}
	}

	/** A cell of the honeycomb (or the vault room): a floor, air, a ceiling. */
	private void hall(final WorldGenLevel level, final BoundingBox box, final int x, final int z, final Column column, final boolean room) {
		this.placeBlock(level, POLISHED, x, 0, z, box);
		final BlockState floor;
		if (room) {
			floor = roomDistance(x - MID, z - MID + VAULT_OUT) <= 2.0 ? bloomstone() : POLISHED;
		} else {
			// the cells' floors: tiles, Bloomstone in the middle of some
			final double cx = this.cellX(column.a(), column.b());
			final double cz = this.cellZ(column.b());
			final boolean middle = (x - cx) * (x - cx) + (z - cz) * (z - cz) <= 2.3;
			floor = middle && hash(this.seed(), column.a(), column.b()) < 0.5 ? bloomstone() : this.tiles(x, FLOOR, z);
		}
		this.placeBlock(level, floor, x, FLOOR, z, box);
		for (int y = FLOOR + 1; y < HALL_TOP; y++) {
			this.placeBlock(level, AIR, x, y, z, box);
		}
		this.placeBlock(level, room ? bloomstone() : POLISHED, x, HALL_TOP, z, box);
		this.placeBlock(level, this.tiles(x, HALL_TOP + 1, z), x, HALL_TOP + 1, z, box);
	}

	/** A wall between cells (or a seam where three meet), with a doorway in it or not. */
	private void hallWall(final WorldGenLevel level, final BoundingBox box, final int x, final int z, final BlockState wall, final boolean door) {
		this.placeBlock(level, POLISHED, x, 0, z, box);
		this.placeBlock(level, door ? POLISHED : wall, x, FLOOR, z, box);
		for (int y = FLOOR + 1; y < HALL_TOP; y++) {
			final boolean open = door && y <= FLOOR + 3;
			this.placeBlock(level, open ? AIR : door && y == FLOOR + 4 ? lattice() : wall, x, y, z, box);
		}
		this.placeBlock(level, POLISHED, x, HALL_TOP, z, box);
		this.placeBlock(level, this.tiles(x, HALL_TOP + 1, z), x, HALL_TOP + 1, z, box);
	}

	private void outerWall(final WorldGenLevel level, final BoundingBox box, final int x, final int z) {
		for (int y = 0; y <= HALL_TOP + 1; y++) {
			this.placeBlock(level, y == 0 || y == HALL_TOP ? POLISHED : this.tiles(x, y, z), x, y, z, box);
		}
	}

	/** A tunnel out: three wide and three high, a frame of Lattice every five blocks; walled inside the Hive, through bare rock beyond it. */
	private void tunnel(final WorldGenLevel level, final BoundingBox box, final int x, final int z, final Column column) {
		final boolean frame = Math.floorMod((int) Math.round(column.along()), 5) == 0;
		final boolean inside = column.r() <= SHELL;
		if (column.kind() == Kind.TUNNEL_SIDE) {
			for (int y = 0; y <= HALL_TOP + 1; y++) {
				this.placeBlock(level, frame && y > FLOOR && y <= FLOOR + 3 ? lattice() : this.tiles(x, y, z), x, y, z, box);
			}
			return;
		}
		this.placeBlock(level, POLISHED, x, 0, z, box);
		this.placeBlock(level, POLISHED, x, FLOOR, z, box);
		for (int y = FLOOR + 1; y <= FLOOR + 3; y++) {
			this.placeBlock(level, AIR, x, y, z, box);
		}
		this.placeBlock(level, frame ? lattice() : inside ? POLISHED : this.tiles(x, FLOOR + 4, z), x, FLOOR + 4, z, box);
		if (inside) {
			for (int y = FLOOR + 5; y <= HALL_TOP + 1; y++) {
				this.placeBlock(level, this.tiles(x, y, z), x, y, z, box);
			}
		}
	}

	/** The pools' pedestals, each with its Glimmer Jar; jars hanging from the dome; a few Glimroots under it. */
	private void arenaThings(final WorldGenLevel level, final BoundingBox box) {
		final GlimmerJarBlock.Color[] colors = GlimmerJarBlock.Color.values();
		for (int k = 0; k < 4; k++) {
			final int x = MID + DX[k] * JAR_OUT;
			final int z = MID + DZ[k] * JAR_OUT;
			this.placeBlock(level, CHISELED, x, FLOOR + 1, z, box);
			this.placeBlock(level, Bloom.GLIMMER_JAR.defaultBlockState().setValue(LanternBlock.HANGING, false)
				.setValue(GlimmerJarBlock.GLIMMER, colors[k % colors.length]), x, FLOOR + 2, z, box);
		}
		for (int k = 0; k < 4; k++) {
			final double angle = Math.PI / 4.0 + k * Math.PI / 2.0;
			final int x = MID + (int) Math.round(Math.cos(angle) * 5.0);
			final int z = MID + (int) Math.round(Math.sin(angle) * 5.0);
			final int top = (int) Math.ceil(dome(Math.hypot(x - MID, z - MID)));
			this.placeBlock(level, Bloom.GLIMMER_JAR.defaultBlockState().setValue(LanternBlock.HANGING, true), x, top - 1, z, box);
		}
		for (int k = 0; k < 8; k++) {
			final double angle = k * Math.PI / 4.0 + Math.PI / 8.0;
			final double r = 8.0;
			final int x = MID + (int) Math.round(Math.cos(angle) * r);
			final int z = MID + (int) Math.round(Math.sin(angle) * r);
			final int top = (int) Math.ceil(dome(Math.hypot(x - MID, z - MID)));
			this.placeBlock(level, Bloom.GLIMROOT.defaultBlockState(), x, top - 1, z, box);
		}
	}

	/** The vault room: the Hive Vault in the middle, facing south, two Glimmer Jars behind it. */
	private void roomThings(final WorldGenLevel level, final BoundingBox box) {
		final int x = MID;
		final int z = MID - VAULT_OUT;
		this.placeBlock(level, HiveContent.HIVE_VAULT.defaultBlockState().setValue(HiveVaultBlock.FACING, Direction.SOUTH), x, FLOOR + 1, z, box);
		for (int side = -1; side <= 1; side += 2) {
			this.placeBlock(level, CHISELED, x + side * 2, FLOOR + 1, z - 2, box);
			this.placeBlock(level, Bloom.GLIMMER_JAR.defaultBlockState().setValue(LanternBlock.HANGING, false)
				.setValue(GlimmerJarBlock.GLIMMER, GlimmerJarBlock.Color.GOLD), x + side * 2, FLOOR + 2, z - 2, box);
		}
	}

	/** A spot in the honeycomb at this angle and distance from the middle: the middle of the cell there. */
	private int[] cellAt(final double angle, final double r) {
		final double x = MID + Math.cos(angle) * r;
		final double z = MID + Math.sin(angle) * r;
		final int[] near = this.nearest(x, z);
		return new int[] {(int) Math.round(this.cellX(near[0], near[1])), (int) Math.round(this.cellZ(near[1]))};
	}

	/** Its guards (Nanite Swarms and Sentries in the halls), two chests, Glimroots in some cells. */
	private void hallThings(final WorldGenLevel level, final BoundingBox box, final RandomSource random) {
		// (cells by angle round the middle, clear of the vault room's to the north)
		for (double degrees : new double[] {20.0, 200.0}) {
			final int[] at = this.cellAt(Math.toRadians(degrees), 17.5);
			if (this.column(at[0], at[1]).kind() == Kind.HALL_CELL) {
				this.createChest(level, box, random, at[0], FLOOR + 1, at[1], CHEST);
			}
		}
		for (double degrees : new double[] {0.0, 110.0, 160.0, 250.0}) {
			final int[] at = this.cellAt(Math.toRadians(degrees), 17.0);
			if (this.column(at[0], at[1]).kind() == Kind.HALL_CELL) {
				this.mob(level, box, nanotechbody.mob.Swarms.NANITE_SWARM, at[0], FLOOR + 2, at[1]);
			}
		}
		for (double degrees : new double[] {60.0, 300.0}) {
			final int[] at = this.cellAt(Math.toRadians(degrees), 16.5);
			if (this.column(at[0], at[1]).kind() == Kind.HALL_CELL) {
				this.mob(level, box, BloomMobs.SENTRY, at[0], FLOOR + 3, at[1]);
			}
		}
		// glimroots hanging in about a third of the cells
		for (int x = Math.max(0, box.minX() - this.boundingBox.minX()); x <= Math.min(SIZE - 1, box.maxX() - this.boundingBox.minX()); x++) {
			for (int z = Math.max(0, box.minZ() - this.boundingBox.minZ()); z <= Math.min(SIZE - 1, box.maxZ() - this.boundingBox.minZ()); z++) {
				final Column column = this.column(x, z);
				if (column.kind() != Kind.HALL_CELL) {
					continue;
				}
				final double cx = this.cellX(column.a(), column.b());
				final double cz = this.cellZ(column.b());
				if ((x - cx) * (x - cx) + (z - cz) * (z - cz) <= 1.6 && hash(this.seed() + 3, column.a(), column.b()) < 0.35
					&& hash(this.seed() + 5, x, z) < 0.6) {
					this.placeBlock(level, Bloom.GLIMROOT.defaultBlockState(), x, HALL_TOP - 1, z, box);
				}
			}
		}
	}

	private void mob(final WorldGenLevel level, final BoundingBox box, final EntityType<? extends Mob> type, final int x, final int y, final int z) {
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
