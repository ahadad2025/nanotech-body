package nanotechbody.lost;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.ScatteredFeaturePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

public class LostSignalPiece extends ScatteredFeaturePiece {
	private static final int MIDDLE = 20;
	private static final int SIZE = 41;
	private static final int FLOOR = 12;
	private static final int CLEAR = 15;
	private static final double WIDE = 18.0;

	public LostSignalPiece(final int x, final int y, final int z) {
		super(LostSignal.PIECE, x - 20, y - 12, z - 20, 41, 28, 41, Direction.SOUTH);
	}

	public LostSignalPiece(final CompoundTag tag) {
		super(LostSignal.PIECE, tag);
	}

	@Override
	protected void addAdditionalSaveData(final StructurePieceSerializationContext context, final CompoundTag tag) {
		super.addAdditionalSaveData(context, tag);
	}

	private static int luck(final int x, final int y, final int z, final int of) {
		return Math.floorMod((x * 73856093 ^ y * 19349663 ^ z * 83492791) >>> 7, of);
	}

	private static double edge(final double way) {
		return 18.0 + 0.9 * Math.sin(way * 5.0 + 1.0) + 0.7 * Math.sin(way * 11.0);
	}

	static boolean lit(final int dx, final int dz) {
		int ax = Math.abs(dx);
		int az = Math.abs(dz);
		double r = Math.sqrt(dx * dx + dz * dz);
		if (r < 1.8 && r > 0.5) {
			return true;
		}

		boolean straight = (ax == 0 || az == 0) && r <= 8.0;
		int on = ax > az ? dz * Integer.signum(dx) : -dx * Integer.signum(dz);
		int out = Math.max(ax, az);
		boolean aside = out == 8 && on >= 0 && on <= 3;
		boolean further = on == 3 && out >= 8 && out <= 16;
		double way = Math.atan2(dz, dx);
		boolean inner = Math.abs(r - 12.0) < 0.5 && Math.floorMod((int)Math.floor((way + Math.PI) / (Math.PI / 8)), 4) != 1;
		return (straight || aside || further || inner) && luck(dx, 3, dz, 11) != 0;
	}

	@Override
	public void postProcess(final WorldGenLevel level, final StructureManager structures, final ChunkGenerator generator, final RandomSource random, final BoundingBox box, final ChunkPos chunk, final BlockPos pivot) {
		BlockState air = Blocks.AIR.defaultBlockState();
		BlockState plate = Lost.PALE_PLATING.defaultBlockState();
		BlockState lit = Lost.LIT_PALE_PLATING.defaultBlockState();

		for (int x = 0; x < 41; x++) {
			for (int z = 0; z < 41; z++) {
				int dx = x - 20;
				int dz = z - 20;
				double r = Math.sqrt(dx * dx + dz * dz);
				double edge = edge(Math.atan2(dz, dx));
				if (!(r > edge)) {
					if (r < edge - 3.0 || luck(x, 5, z, 6) != 0) {
						this.placeBlock(level, lit(dx, dz) ? lit : plate, x, 12, z, box);
					}

					int deep = 1 + (int)(4.0 * Math.sqrt(Math.max(0.0, 1.0 - r / edge))) + luck(x, 9, z, 2);

					for (int k = 1; k <= deep; k++) {
						this.placeBlock(level, plate, x, 12 - k, z, box);
					}

					for (int y = 13; y <= 27; y++) {
						this.placeBlock(level, air, x, y, z, box);
					}
				}
			}
		}

		for (int k = 0; k < 6; k++) {
			double way = k * Math.PI / 3.0 + 0.4;
			int x = 20 + (int)Math.round(Math.cos(way) * 14.5);
			int z = 20 + (int)Math.round(Math.sin(way) * 14.5);
			int high = 3 + luck(k, 2, 5, 4);

			for (int n = 0; n < high; n++) {
				for (int side = 0; side < 4; side++) {
					int sx = side % 2;
					int sz = side / 2;
					if (k == 4) {
						this.placeBlock(level, n % 3 == 1 && sz == 0 ? lit : plate, x - n + 1, 13 + sx, z + sz, box);
					} else if (n < high - 1 || luck(k, side, 1, 2) == 0) {
						this.placeBlock(level, n == 1 && side == k % 4 ? lit : plate, x + sx, 13 + n, z + sz, box);
					}
				}
			}
		}

		for (int k = 0; k < 14; k++) {
			double way = k * 2.4;
			double out = 13.0 + luck(k, 7, 1, 50) / 10.0;
			int x = 20 + (int)Math.round(Math.cos(way) * out);
			int z = 20 + (int)Math.round(Math.sin(way) * out);
			this.placeBlock(level, k % 5 == 0 ? lit : plate, x, 17 + luck(k, 3, 8, 8), z, box);
		}

		this.placeBlock(level, Lost.SIGNAL_CORE.defaultBlockState(), 20, 13, 20, box);
	}
}
