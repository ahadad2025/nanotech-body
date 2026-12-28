package nanotechbody.lost;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;

public final class PaleHouse {
	public static final int KINDS = 3;
	private static final List<List<BlockPos>> PLANS = List.of(inOrder(house()), inOrder(tower()), inOrder(dome()));

	private PaleHouse() {
	}

	public static List<BlockPos> plan(final int kind) {
		return PLANS.get(Math.floorMod(kind, 3));
	}

	private static List<BlockPos> inOrder(final List<BlockPos> places) {
		places.sort(
			Comparator.comparingInt(Vec3i::getY)
				.thenComparingDouble(p -> Math.atan2(p.getZ(), p.getX()))
				.thenComparingInt(p -> p.getX() * p.getX() + p.getZ() * p.getZ())
		);
		return List.copyOf(places);
	}

	private static List<BlockPos> house() {
		List<BlockPos> all = new ArrayList<>();

		for (int x = -5; x <= 5; x++) {
			for (int z = -4; z <= 4; z++) {
				boolean wall = Math.abs(x) == 5 || Math.abs(z) == 4;

				for (int y = 0; y < 4 && wall; y++) {
					boolean door = z == 4 && x == 0 && y < 2;
					boolean window = (y == 1 || y == 2) && (Math.abs(z) == 4 && (Math.abs(x) == 3 || z == -4 && x == 0) || Math.abs(x) == 5 && Math.abs(z) == 2);
					if (!door && !window) {
						all.add(new BlockPos(x, y, z));
					}
				}
			}
		}

		for (int x = -6; x <= 6; x++) {
			for (int k = 0; k <= 5; k++) {
				all.add(new BlockPos(x, 3 + k, 5 - k));
				if (k < 5) {
					all.add(new BlockPos(x, 3 + k, k - 5));
				}
			}
		}

		for (int x = -5; x <= 5; x += 10) {
			for (int y = 4; y < 8; y++) {
				for (int z = y - 7; z <= 7 - y; z++) {
					if (y != 5 || z != 0) {
						all.add(new BlockPos(x, y, z));
					}
				}
			}
		}

		return all;
	}

	private static List<BlockPos> tower() {
		List<BlockPos> all = new ArrayList<>();

		for (int x = -5; x <= 5; x++) {
			for (int z = -5; z <= 5; z++) {
				double far = Math.sqrt(x * x + z * z);
				if (!(far > 4.6)) {
					boolean wall = far > 3.6;

					for (int y = 0; y < 11 && wall; y++) {
						boolean door = z == 4 && x == 0 && y < 3;
						boolean slit = (x == 0 || z == 0) && (y == 3 || y == 4 || y == 7 || y == 8);
						boolean gap = y == 10 && Math.floorMod(x + z, 2) == 0;
						if (!door && !slit && !gap) {
							all.add(new BlockPos(x, y, z));
						}
					}

					if (!wall && (Math.abs(x) > 1 || Math.abs(z) > 1)) {
						all.add(new BlockPos(x, 5, z));
					}
				}
			}
		}

		return all;
	}

	private static List<BlockPos> dome() {
		List<BlockPos> all = new ArrayList<>();

		for (int k = 0; k < 8; k++) {
			int x = (int)Math.round(Math.cos(k * Math.PI / 4.0 + (Math.PI / 8)) * 5.4);
			int z = (int)Math.round(Math.sin(k * Math.PI / 4.0 + (Math.PI / 8)) * 5.4);

			for (int y = 0; y < 5; y++) {
				all.add(new BlockPos(x, y, z));
			}
		}

		for (int x = -6; x <= 6; x++) {
			for (int z = -6; z <= 6; z++) {
				for (int y = 5; y <= 11; y++) {
					double far = Math.sqrt(x * x + (y - 5) * (y - 5) + z * z);
					if (far <= 6.3 && far > 5.3) {
						all.add(new BlockPos(x, y, z));
					}
				}
			}
		}

		return all;
	}
}
