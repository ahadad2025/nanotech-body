package nanotechbody.form;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.TreeSet;
import nanotechbody.NanoSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jspecify.annotations.Nullable;

public final class GapRules {
	private static final double FLAT = 0.46;
	private static final double UP = 2.1;
	private static final double RISE = 0.3;
	private static final double GO = 0.2;
	private static final int MOST = 30;
	public static final double STEP_BACK = 0.15;
	private static GapRules.@Nullable Gap into;
	private static int left;
	private static int stopped;

	private GapRules() {
	}

	private static double within(final double v, final double most) {
		return Math.max(-most, Math.min(most, v));
	}

	private static boolean clear(final Player player, final double x, final double y, final double z, final double half, final double high) {
		return player.level().noCollision(player, new AABB(x - half, y, z - half, x + half, y + high, z + half).deflate(0.005));
	}

	public static GapRules.@Nullable Gap inWall(final Player player) {
		Vec3 look = Vec3.directionFromRotation(0.0F, player.getYRot());
		Vec3 l = player.position();
		Level level = player.level();
		boolean alongX = Math.abs(look.x) > Math.abs(look.z);
		double tx = alongX ? Math.signum(look.x) : 0.0;
		double tz = alongX ? 0.0 : Math.signum(look.z);
		double half = 0.23;
		double from = alongX ? l.x : l.z;
		double sign = tx + tz;
		double face = sign > 0.0 ? Math.floor(from + 0.4) : Math.ceil(from - 0.4);
		double deep = face + sign * 0.26;
		TreeSet<Double> floors = new TreeSet<>();
		floors.add(l.y);
		List<Double> beside = new ArrayList<>();
		beside.add(0.0);
		double mine = alongX ? l.z : l.x;
		BlockPos low = BlockPos.containing(alongX ? deep : l.x - 0.5, l.y - 0.1, alongX ? l.z - 0.5 : deep);
		BlockPos high = BlockPos.containing(alongX ? deep : l.x + 0.5, l.y + 2.1 + 0.46, alongX ? l.z + 0.5 : deep);

		for (BlockPos pos : BlockPos.betweenClosed(low, high)) {
			for (AABB box : level.getBlockState(pos).getCollisionShape(level, pos, CollisionContext.of(player)).toAabbs()) {
				floors.add(pos.getY() + box.maxY);
				beside.add((alongX ? pos.getZ() + box.minZ : pos.getX() + box.minX) - 0.23 - 0.005 - mine);
				beside.add((alongX ? pos.getZ() + box.maxZ : pos.getX() + box.maxX) + 0.23 + 0.005 - mine);
			}
		}

		beside.removeIf(kx -> Math.abs(kx) > 0.45);
		beside.sort(Comparator.comparingDouble(Math::abs));

		for (double y : floors) {
			if (!(y <= l.y - 0.01) && !(y > l.y + 2.1)) {
				for (double k : beside) {
					double x = alongX ? deep : l.x + k;
					double z = alongX ? l.z + k : deep;
					if (clear(player, x, y, z, 0.23, 0.46)
						&& clear(player, x + tx * 0.5, y, z + tz * 0.5, 0.23, 0.46)
						&& !clear(player, alongX ? deep : l.x, y, alongX ? l.z : deep, 0.3, 1.5)
						&& clear(player, alongX ? l.x : l.x + k, y, alongX ? l.z + k : l.z, 0.21000000000000002, 0.46)
						&& clear(player, l.x, l.y, l.z, 0.21000000000000002, y - l.y + 0.46)) {
						return new GapRules.Gap(new Vec3(x, y, z), alongX);
					}
				}
			}
		}

		return null;
	}

	public static boolean offTheEdge(final Player player) {
		if (NanoAttachments.get(player).form() != NanoForm.SQUEEZE) {
			return false;
		}

		Vec3 way = Vec3.directionFromRotation(0.0F, player.getYRot()).scale(ClimbRules.input(player).backward() ? -0.7 : 0.7);
		Vec3 at = player.position().add(way);
		return !player.level().noCollision(player, new AABB(at.x - 0.22, at.y - 3.2, at.z - 0.22, at.x + 0.22, at.y - 0.05, at.z + 0.22));
	}

	public static void asked(final Player player) {
		into = inWall(player);
		if (into != null && into.at().y < player.getY() + 0.05) {
			into = null;
		}

		left = 30;
		stopped = 0;
	}

	public static @Nullable Vec3 clientTick(final Player player) {
		NanoState state = NanoAttachments.get(player);
		if (state.form() != NanoForm.SQUEEZE) {
			if (into != null && (state.form() != NanoForm.HUMAN || --left <= 0)) {
				into = null;
			}

			stopped = 0;
			return null;
		} else {
			Input input = ClimbRules.input(player);
			if (into == null) {
				stopped = input.shift() && input.forward() && player.onGround() && player.horizontalCollision ? stopped + 1 : 0;
				if (stopped >= 3 && stopped % 4 == 3) {
					asked(player);
				}

				if (into == null) {
					return null;
				}

				player.playSound(NanoSounds.SHIFT, 0.6F, 0.8F);
			}

			Vec3 to = into.at();
			double dx = to.x - player.getX();
			double dy = to.y + 0.02 - player.getY();
			double dz = to.z - player.getZ();
			if (Math.hypot(dx, dz) < 0.06 || --left <= 0 || input.backward()) {
				into = null;
				return null;
			}

			if (dy > 0.03) {
				return new Vec3(0.0, Math.min(0.3, dy), 0.0);
			}

			double side = into.alongX() ? dz : dx;
			double on = into.alongX() ? dx : dz;
			double goSide = Math.abs(side) > 0.02 ? within(side, 0.2) : 0.0;
			double goOn = Math.abs(side) > 0.02 ? 0.0 : within(on, 0.2);
			return new Vec3(into.alongX() ? goOn : goSide, within(dy, 0.05), into.alongX() ? goSide : goOn);
		}
	}

	public record Gap(Vec3 at, boolean alongX) {
	}
}
