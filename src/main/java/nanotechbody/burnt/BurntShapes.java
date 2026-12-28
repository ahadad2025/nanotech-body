package nanotechbody.burnt;

import nanotechbody.bloom.Bloom;
import nanotechbody.bloom.BurntSentryBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction.Plane;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

public final class BurntShapes {
	private BurntShapes() {
	}

	private static boolean over(final int x, final int y, final int z) {
		return noise(x * 0.087, y * 0.071, z * 0.087, 20261227) > 0.0;
	}

	public static boolean seam(final int x, final int y, final int z) {
		if (over(x, y, z) && !(noise(x * 0.03, y * 0.03, z * 0.03, 7122026) < -0.2)) {
			for (int k = 0; k < 9; k++) {
				if (k != 4 && !over(x + k % 3 - 1, y, z + k / 3 - 1)) {
					return true;
				}
			}

			return !over(x, y - 1, z) || !over(x, y + 1, z);
		} else {
			return false;
		}
	}

	private static double slope(final int x, final int y, final int z, final int seed, final double dx, final double dy, final double dz) {
		int h = x * 374761393 + y * 668265263 + z * 1274126177 + seed * 69069;
		h = (h ^ h >>> 13) * 1103515245;
		h ^= h >>> 16;
		double a = (h & 1023) * Math.PI / 512.0;
		double up = (h >>> 10 & 1023) / 511.5 - 1.0;
		double flat = Math.sqrt(Math.max(0.0, 1.0 - up * up));
		return Math.cos(a) * flat * dx + up * dy + Math.sin(a) * flat * dz;
	}

	private static double ease(final double t) {
		return t * t * t * (t * (t * 6.0 - 15.0) + 10.0);
	}

	static double noise(final double x, final double y, final double z, final int seed) {
		int i = (int)Math.floor(x);
		int j = (int)Math.floor(y);
		int k = (int)Math.floor(z);
		double u = x - i;
		double v = y - j;
		double w = z - k;
		double[] at = new double[2];

		for (int c = 0; c < 2; c++) {
			double low = slope(i, j, k + c, seed, u, v, w - c) * (1.0 - ease(u)) + slope(i + 1, j, k + c, seed, u - 1.0, v, w - c) * ease(u);
			double high = slope(i, j + 1, k + c, seed, u, v - 1.0, w - c) * (1.0 - ease(u)) + slope(i + 1, j + 1, k + c, seed, u - 1.0, v - 1.0, w - c) * ease(u);
			at[c] = low * (1.0 - ease(v)) + high * ease(v);
		}

		return at[0] * (1.0 - ease(w)) + at[1] * ease(w);
	}

	private static boolean rock(final BlockState state) {
		return state.is(Blocks.NETHERRACK)
			|| state.is(Blocks.BASALT)
			|| state.is(Blocks.BLACKSTONE)
			|| state.is(Blocks.SOUL_SAND)
			|| state.is(Blocks.SOUL_SOIL)
			|| state.is(Blocks.GRAVEL)
			|| state.is(Blocks.CRIMSON_NYLIUM)
			|| state.is(Blocks.WARPED_NYLIUM);
	}

	public static boolean surface(final WorldGenLevel level, final BlockPos origin) {
		int x0 = origin.getX() & -16;
		int z0 = origin.getZ() & -16;
		MutableBlockPos at = new MutableBlockPos();
		BlockState crust = Burnt.SLAGCRUST.defaultBlockState();
		BlockState glowing = Burnt.GLOWING_SLAGCRUST.defaultBlockState();
		BlockState[] column = new BlockState[128];
		boolean any = false;

		for (int x = x0; x < x0 + 16; x++) {
			for (int z = z0; z < z0 + 16; z++) {
				for (int y = 0; y < 128; y++) {
					column[y] = level.getBlockState(at.set(x, y, z));
				}

				int under = 0;

				for (int y = 122; y > 4; y--) {
					BlockState here = column[y];
					if (!rock(here)) {
						under = here.isAir() ? 4 : 0;
					} else {
						boolean floor = under > 0;
						boolean top = under == 4;
						under = Math.max(0, under - 1);
						boolean out = floor || column[y - 1].isAir() || rock(column[y - 1]) && column[y - 2].isAir();
						boolean bare = top || column[y - 1].isAir();
						if (!out) {
							for (Direction side : Plane.HORIZONTAL) {
								if (level.getBlockState(at.set(x + side.getStepX(), y, z + side.getStepZ())).isAir()) {
									out = true;
									bare = true;
									break;
								}
							}
						}

						at.set(x, y, z);
						if (out && level.getBiome(at).is(BurntKeys.BIOME)) {
							level.setBlock(at, bare && seam(x, y, z) ? glowing : crust, 2);
							any = true;
						}
					}
				}
			}
		}

		return any;
	}

	private static boolean ours(final BlockState state) {
		return state.is(Burnt.SLAGCRUST) || state.is(Burnt.GLOWING_SLAGCRUST);
	}

	public static boolean lumps(final WorldGenLevel level, final RandomSource random, final BlockPos origin) {
		int set = 0;
		int many = 1 + random.nextInt(3);

		for (int k = 0; k < many * 3 && set < many; k++) {
			BlockPos at = floor(level, origin.offset(random.nextInt(9) - 4, 2, random.nextInt(9) - 4), 5);
			if (at != null && level.getBlockState(at.below()).is(Burnt.SLAGCRUST)) {
				level.setBlock(at, Burnt.SLAG_LUMP.defaultBlockState(), 2);
				set++;
			}
		}

		return set > 0;
	}

	private static @Nullable BlockPos floor(final WorldGenLevel level, final BlockPos from, final int down) {
		BlockPos at = from;

		for (int k = 0; k <= down; k++) {
			if (level.isEmptyBlock(at) && ours(level.getBlockState(at.below()))) {
				return at;
			}

			at = at.below();
		}

		return null;
	}

	public static boolean spire(final WorldGenLevel level, final RandomSource random, final BlockPos origin) {
		BlockPos foot = floor(level, origin.above(), 4);
		if (foot == null) {
			return false;
		}

		int height = 4 + random.nextInt(9);
		grow(level, random, foot.below(), height, 1);
		if (random.nextInt(3) == 0) {
			MutableBlockPos up = foot.mutable();

			for (int k = 0; k < 40 && level.isEmptyBlock(up); k++) {
				up.move(Direction.UP);
			}

			if (up.getY() - foot.getY() > height + 6 && ours(level.getBlockState(up))) {
				grow(level, random, up.immutable(), Math.max(3, height / 2), -1);
			}
		}

		return true;
	}

	private static void grow(final WorldGenLevel level, final RandomSource random, final BlockPos root, final int height, final int way) {
		double wide = 1.2 + height * 0.11;
		int reach = (int)Math.ceil(wide);

		for (int k = -2; k <= height; k++) {
			double r = wide * (1.0 - Math.max(0, k) / (height + 1.0));

			for (int dx = -reach; dx <= reach; dx++) {
				for (int dz = -reach; dz <= reach; dz++) {
					double far = Math.sqrt(dx * dx + dz * dz);
					if (!(far > r + 0.35) && (!(far > 0.5) || !(far > r - 0.4) || random.nextInt(3) != 0)) {
						BlockPos at = root.offset(dx, k * way, dz);
						if (level.isEmptyBlock(at) || rock(level.getBlockState(at)) || ours(level.getBlockState(at))) {
							level.setBlock(
								at,
								(far < 0.5 ? k % 3 == 0 : random.nextInt(9) != 0) ? Burnt.SLAGCRUST.defaultBlockState() : Burnt.GLOWING_SLAGCRUST.defaultBlockState(),
								2
							);
						}
					}
				}
			}
		}
	}

	public static boolean floating(final WorldGenLevel level, final RandomSource random, final BlockPos origin) {
		BlockPos middle = origin.above(6 + random.nextInt(9));

		for (BlockPos at : BlockPos.betweenClosed(middle.offset(-2, -3, -2), middle.offset(2, 3, 2))) {
			if (!level.isEmptyBlock(at)) {
				return false;
			}
		}

		int many = 3 + random.nextInt(6);

		for (int k = 0; k < many; k++) {
			BlockPos at = k == 0 ? middle : middle.offset(random.nextInt(5) - 2, random.nextInt(5) - 2, random.nextInt(5) - 2);
			level.setBlock(at, random.nextInt(4) == 0 ? Burnt.GLOWING_SLAGCRUST.defaultBlockState() : Burnt.SLAGCRUST.defaultBlockState(), 2);
			if (k % 3 == 0 && level.isEmptyBlock(at.below())) {
				level.setBlock(at.below(), Burnt.SLAGCRUST.defaultBlockState(), 2);
			}
		}

		return true;
	}

	public static boolean sentry(final WorldGenLevel level, final RandomSource random, final BlockPos origin) {
		BlockPos at = floor(level, origin.above(2), 6);
		if (at == null) {
			return false;
		}

		level.setBlock(at, Bloom.BURNT_SENTRY.defaultBlockState().setValue(BurntSentryBlock.FACING, Plane.HORIZONTAL.getRandomDirection(random)), 2);
		return true;
	}
}
