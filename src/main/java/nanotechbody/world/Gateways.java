package nanotechbody.world;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import nanotechbody.NanoSounds;
import nanotechbody.Versions;
import nanotechbody.bloom.LatticeBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Lattice with a signal on it stands in for obsidian that's missing in a Nether portal's frame (1.33.0): the portal opens
 * by itself when the line gets a signal (or a strike of lightning), and shuts when the signal goes. At least two pieces of
 * the frame have to be real obsidian, so a window of nothing but lattice stays a window. (The game asks each block of a
 * frame whether it holds: LatticeBlock.isPortalFrame, or PortalFrameMixin where the game itself decides.)
 */
public final class Gateways {
	private Gateways() {
	}

	private static final int SOME_OBSIDIAN = 2;
	/** (a portal's inside is at most 21 by 21) */
	private static final int MOST = 441;

	/** Does this piece hold a portal, right now? */
	public static boolean holds(final BlockState state) {
		return state.getBlock() instanceof LatticeBlock && (state.getValue(LatticeBlock.CHARGED) || state.getValue(LatticeBlock.POWER) > 0);
	}

	private static boolean portals(final Level level) {
		return level.dimension() == Level.OVERWORLD || level.dimension() == Level.NETHER;
	}

	/** A line has just been looked at (LatticeLines); was: each piece's signal before. */
	public static void line(final ServerLevel level, final BlockPos from, final List<BlockPos> line, final int[] was) {
		if (!portals(level)) {
			return;
		}
		boolean on = false;
		boolean change = false;
		for (int i = 0; i < was.length; i++) {
			final BlockState state = level.getBlockState(line.get(i));
			if (state.getBlock() instanceof LatticeBlock) {
				final boolean now = holds(state);
				on |= now;
				change |= now != was[i] > 0;
			}
		}
		if (change) {
			changed(level, line, on);
		} else if (on) {
			perhaps(level, from);
		}
	}

	/** This line's signal has just come or gone. */
	private static void changed(final ServerLevel level, final List<BlockPos> line, final boolean on) {
		for (BlockPos piece : line) {
			if (on ? byObsidian(level, piece) && open(level, piece) : shut(level, piece)) {
				return;
			}
		}
	}

	/** Something beside this piece, on a line with a signal, has changed: is there a portal now that wasn't there before? */
	private static void perhaps(final ServerLevel level, final BlockPos piece) {
		if (byObsidian(level, piece)) {
			open(level, piece);
		}
	}

	private static boolean byObsidian(final Level level, final BlockPos piece) {
		for (int x = -1; x <= 1; x++) {
			for (int y = -1; y <= 1; y++) {
				for (int z = -1; z <= 1; z++) {
					if (Math.abs(x) + Math.abs(y) + Math.abs(z) <= 2 && level.getBlockState(piece.offset(x, y, z)).is(Blocks.OBSIDIAN)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private static boolean open(final ServerLevel level, final BlockPos piece) {
		for (Direction side : Direction.values()) {
			final BlockPos in = piece.relative(side);
			if (!level.isEmptyBlock(in)) {
				continue;
			}
			for (Direction.Axis axis : side.getAxis() == Direction.Axis.Y ? new Direction.Axis[] {Direction.Axis.X, Direction.Axis.Z}
				: new Direction.Axis[] {side.getAxis()}) {
				if (!Versions.openGate(level, in, axis)) {
					continue;
				}
				if (obsidianRound(level, in, axis) < SOME_OBSIDIAN) {
					clear(level, in);
					continue;
				}
				level.playSound(null, in, NanoSounds.LATTICE_CHARGE, SoundSource.BLOCKS, 1.0F, 0.6F);
				for (ServerPlayer player : level.getPlayers(player -> player.distanceToSqr(in.getX(), in.getY(), in.getZ()) < 32 * 32)) {
					nanotechbody.server.Advance.award(player, "stand_in");
				}
				return true;
			}
		}
		return false;
	}

	/** The portal block at this place and all that hang together with it. */
	private static Set<BlockPos> inside(final Level level, final BlockPos from) {
		final Set<BlockPos> all = new HashSet<>();
		final ArrayDeque<BlockPos> next = new ArrayDeque<>();
		next.add(from.immutable());
		while (!next.isEmpty() && all.size() < MOST) {
			final BlockPos at = next.poll();
			if (level.getBlockState(at).is(Blocks.NETHER_PORTAL) && all.add(at)) {
				for (Direction side : Direction.values()) {
					next.add(at.relative(side));
				}
			}
		}
		return all;
	}

	private static int obsidianRound(final Level level, final BlockPos in, final Direction.Axis axis) {
		final Set<BlockPos> frame = new HashSet<>();
		for (BlockPos at : inside(level, in)) {
			for (Direction side : Direction.values()) {
				if ((side.getAxis() == axis || side.getAxis() == Direction.Axis.Y) && level.getBlockState(at.relative(side)).is(Blocks.OBSIDIAN)) {
					frame.add(at.relative(side));
				}
			}
		}
		return frame.size();
	}

	private static void clear(final ServerLevel level, final BlockPos in) {
		for (BlockPos at : inside(level, in)) {
			level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		}
	}

	/** The portals beside this piece look at their frames again. */
	private static boolean shut(final ServerLevel level, final BlockPos piece) {
		boolean any = false;
		for (Direction side : Direction.values()) {
			final BlockPos at = piece.relative(side);
			final BlockState state = level.getBlockState(at);
			if (state.is(Blocks.NETHER_PORTAL) && (side.getAxis() == Direction.Axis.Y || side.getAxis() == state.getValue(BlockStateProperties.HORIZONTAL_AXIS))
				&& !Block.updateFromNeighbourShapes(state, level, at).is(Blocks.NETHER_PORTAL)) {
				level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
				any = true;
			}
		}
		if (any) {
			level.playSound(null, piece, NanoSounds.LATTICE_FADE, SoundSource.BLOCKS, 1.0F, 0.6F);
		}
		return false;
	}
}
