package nanotechbody.form;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import nanotechbody.NanoSounds;
import nanotechbody.base.Dome;
import nanotechbody.base.DomeGuard;
import nanotechbody.base.Domes;
import nanotechbody.bloom.LatticeBlock;
import nanotechbody.bloom.LatticePart;
import nanotechbody.server.Advance;
import nanotechbody.server.NanoServer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Riding the Lattice (1.27.0): as a swarm, jump while you touch Lattice and you stream into it, and along it: 30 blocks a
 * second down any line of joined Lattice, up and down too, through the Bloom's trees or along roads of it you've built.
 * Where it forks you take the way nearest where you look; at the end of a line you pop out past it; crouch to drop out
 * anywhere. Getting on takes 1 energy (the swarm's own upkeep goes on as you ride). It won't carry you into someone
 * else's base, and it stops where the world isn't loaded.
 *
 * Your own game moves you (see the client's LatticeRide); the world says when you're riding, and while you are, both
 * let you through Lattice (see LatticeBlock's collision).
 */
public final class LatticeRideRules {
	private LatticeRideRules() {
	}

	/** Blocks a tick at full speed (30 a second). */
	public static final double SPEED = 1.5;
	/** Getting on. */
	public static final float BOARD = 1.0F;

	public static boolean lattice(final Level level, final BlockPos pos) {
		return level.isLoaded(pos) && (level.getBlockState(pos).getBlock() instanceof LatticeBlock || level.getBlockState(pos).getBlock() instanceof LatticePart);
	}

	/** The Lattice block you're in or touching (the nearest), within this much of your box; null if none. */
	public static @Nullable BlockPos touching(final Player player, final double slack) {
		final AABB box = player.getBoundingBox().inflate(slack);
		BlockPos best = null;
		double bestDistance = Double.MAX_VALUE;
		for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
			if (lattice(player.level(), p)) {
				final double d = net.minecraft.world.phys.Vec3.atCenterOf(p).distanceToSqr(box.getCenter());
				if (d < bestDistance) {
					bestDistance = d;
					best = p.immutable();
				}
			}
		}
		return best;
	}

	/** Could this player get on now (a swarm, flying, not chilled)? */
	public static boolean mayRide(final Player player) {
		final NanoState state = NanoAttachments.get(player);
		return SwarmRules.flying(player) && !state.chilled();
	}

	/** In a base this player isn't let into? */
	private static boolean shutOut(final ServerPlayer player) {
		final nanotechbody.base.Dome dome = nanotechbody.base.Domes.guardAt(player.level(), player.blockPosition());
		return dome != null && !nanotechbody.base.Domes.trusted(player, dome);
	}

	/** Asked to get on: the world checks (as a swarm, touching Lattice, not in someone else's base, the energy). */
	public static void board(final ServerPlayer player) {
		if (NanoAttachments.latticeRiding(player) || !mayRide(player) || touching(player, 1.0) == null || shutOut(player)) {
			return;
		}
		if (!nanotechbody.server.NanoServer.spend(player, BOARD)) {
			return;
		}
		player.setAttached(NanoAttachments.LATTICE_RIDE, true);
		AWAY.remove(player.getUUID());
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), nanotechbody.NanoSounds.LATTICE_CRACKLE, SoundSource.PLAYERS, 0.8F, 1.3F);
		nanotechbody.server.Advance.award(player, "lattice_road");
	}

	public static void off(final ServerPlayer player) {
		if (NanoAttachments.latticeRiding(player)) {
			player.setAttached(NanoAttachments.LATTICE_RIDE, false);
		}
		AWAY.remove(player.getUUID());
	}

	private static final java.util.Map<java.util.UUID, Integer> AWAY = new java.util.HashMap<>();

	/** Every tick, for a rider: still a swarm, still on Lattice, not in someone else's base (otherwise off). */
	public static void tick(final ServerPlayer player) {
		if (!NanoAttachments.latticeRiding(player)) {
			return;
		}
		if (!mayRide(player)) {
			off(player);
			return;
		}
		if (shutOut(player)) {
			off(player);
			nanotechbody.base.DomeGuard.mayChange(player, player.level(), player.blockPosition()); // ("this is so-and-so's base")
			return;
		}
		if (touching(player, 0.6) == null) {
			final int away = AWAY.merge(player.getUUID(), 1, Integer::sum);
			if (away > 10) {
				off(player);
			}
		} else {
			AWAY.remove(player.getUUID());
		}
	}
}
