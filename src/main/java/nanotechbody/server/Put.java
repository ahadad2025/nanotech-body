package nanotechbody.server;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.phys.Vec3;

/**
 * (1.33.3) Moving a player for one of their powers (the shield wall, the building platform, a shape that needs a little
 * room). Only the spot comes from the world: where they look stays their own, so the view doesn't jump back to where it was
 * a moment ago while they turn.
 */
public final class Put {
	private Put() {
	}

	/** To this spot, standing still. */
	public static void at(final ServerPlayer player, final double x, final double y, final double z) {
		player.connection.teleport(new PositionMoveRotation(new Vec3(x, y, z), Vec3.ZERO, 0.0F, 0.0F), Relative.ROTATION);
	}

	/** This much on from wherever they are in their own game (they may be walking about, or their connection slow). */
	public static void by(final ServerPlayer player, final double x, final double y, final double z) {
		player.connection.teleport(new PositionMoveRotation(new Vec3(x, y, z), Vec3.ZERO, 0.0F, 0.0F), Relative.ALL);
	}
}
