package nanotechbody.base;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Asking about domes from anywhere (the game's own code, through the mixins, on the server and on each game): which
 * dome switched on holds a spot, and who may change things there. Each game keeps its own copy of the domes near it
 * (see client.base.ClientDomes), so moves it works out itself (pistons, say) match the server's.
 */
public final class Domes {
	private Domes() {
	}

	/** On a game: the domes in its world, and the ones its player is let into (set by client.base.ClientDomes). */
	public static volatile List<Dome> clientDomes = List.of();
	public static volatile List<Dome> clientGuarding = List.of();
	public static volatile Set<UUID> clientTrusted = Set.of();
	/** On a game: rods in its world that its player can't break (someone else's). */
	public static volatile Set<BlockPos> clientRodsNotMine = Set.of();
	/** On a game: the Nanite Beacons in its world (right-clicking one asks the server, not the beacon's own screen). */
	public static volatile Set<BlockPos> clientBeacons = Set.of();

	public static List<Dome> guarding(final Level level) {
		if (level instanceof ServerLevel server) {
			final Bases bases = Bases.loaded(server);
			return bases == null ? List.of() : bases.guarding();
		}
		return clientGuarding;
	}

	/** The dome switched on that holds this spot, if any. */
	public static @Nullable Dome guardAt(final Level level, final double x, final double y, final double z) {
		for (Dome dome : guarding(level)) {
			if (dome.contains(x, y, z)) {
				return dome;
			}
		}
		return null;
	}

	public static @Nullable Dome guardAt(final Level level, final BlockPos pos) {
		return guardAt(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
	}

	public static @Nullable Dome guardAt(final Level level, final Vec3 at) {
		return guardAt(level, at.x, at.y, at.z);
	}

	/** Is this player let into this dome: its owner, someone they've let in, or an op in creative? */
	public static boolean trusted(final Player player, final Dome dome) {
		if (player.getUUID().equals(dome.owner) || player.canUseGameMasterBlocks()) {
			return true;
		}
		if (player.level() instanceof ServerLevel server) {
			return Bases.isFriend(server.getServer(), dome.owner, player.getUUID());
		}
		// (any of a merged dome's sets: they're all the same owner's, who lets people in to all of them)
		for (java.util.UUID member : dome.members) {
			if (clientTrusted.contains(member)) {
				return true;
			}
		}
		return false;
	}

	/** May this player change things at this spot (break, place, use)? Anywhere outside a dome, yes. */
	public static boolean mayChange(final Player player, final Level level, final BlockPos pos) {
		final Dome dome = guardAt(level, pos);
		return dome == null || trusted(player, dome);
	}

	/** Is this projectile from someone the dome lets through (its owner's or a friend's, a player let in)? */
	public static boolean friendly(final Projectile projectile, final Dome dome) {
		return projectile.getOwner() instanceof Player player && trusted(player, dome);
	}

	/** Two spots on either side of a dome's wall (or one in a dome the other isn't in)? */
	public static boolean crosses(final Level level, final BlockPos from, final BlockPos to) {
		final Dome dome = guardAt(level, to);
		return dome != null && !dome.contains(from);
	}

	/** The dome that would stop this entity (a hostile mob, or something with no right to be there) at this spot. */
	public static @Nullable Dome keepsOut(final Entity entity, final Vec3 at) {
		final Dome dome = guardAt(entity.level(), at);
		return dome != null && DomeGuard.kept(entity, dome) ? dome : null;
	}
}
