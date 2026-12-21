package nanotechbody.bloom;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import nanotechbody.form.NanoAttachments;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Nanite storms (1.27.0). Lightning in the Bloom does more than burn: struck Lattice charges (see LatticeBlock), a
 * Sentry it strikes becomes a Storm Sentry (see Sentry), a Bloombacks's garden bursts into full storm bloom (see
 * Bloomback), and out in a Bloom while it thunders, nanites in you crackle with it and refill a third faster.
 */
public final class Storms {
	private Storms() {
	}

	/** Lattice this close to a strike charges (blocks, each way)... */
	public static final int STRUCK = 6;
	/** ...and the lattice joined to it, this far from the strike, up to this many blocks. */
	public static final int SPREAD = 24;
	public static final int MOST = 256;
	/** A bolt of our own (a Storm Sentry's small one) is marked with this, and charges nothing. */
	public static final String SMALL = "nanotechbody_small_bolt";
	/** Charged Lattice within this many blocks feeds you energy... */
	public static final double NEAR = 2.5;
	/** ...this much a tick (10 a second), even while a power runs. */
	public static final float FEED = 0.5F;
	/** Out in a Bloom while it thunders: refill this much faster. */
	public static final float STORM_REFILL = 4.0F / 3.0F;

	public static void init() {
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof LightningBolt bolt && !bolt.entityTags().contains(SMALL)) {
				struck(level, bolt.blockPosition());
			}
		});
	}

	private static boolean lattice(final BlockState state) {
		return state.getBlock() instanceof LatticeBlock;
	}

	/** Lightning came down here: the lattice near it charges, and the lattice joined to that. Returns how many blocks. */
	public static int struck(final ServerLevel level, final BlockPos at) {
		final ArrayDeque<BlockPos> open = new ArrayDeque<>();
		final Set<BlockPos> seen = new HashSet<>();
		for (BlockPos p : BlockPos.betweenClosed(at.offset(-STRUCK, -STRUCK, -STRUCK), at.offset(STRUCK, STRUCK, STRUCK))) {
			if (level.isLoaded(p) && lattice(level.getBlockState(p))) {
				final BlockPos q = p.immutable();
				seen.add(q);
				open.add(q);
			}
		}
		int charged = 0;
		while (!open.isEmpty() && charged < MOST) {
			final BlockPos p = open.poll();
			LatticeBlock.charge(level, p);
			charged++;
			for (Direction d : Direction.values()) {
				final BlockPos q = p.relative(d);
				if (!seen.contains(q) && q.closerThan(at, SPREAD) && level.isLoaded(q) && lattice(level.getBlockState(q))) {
					seen.add(q);
					open.add(q);
				}
			}
		}
		if (charged > 0) {
			level.playSound(null, at, nanotechbody.NanoSounds.LATTICE_CHARGE, SoundSource.BLOCKS, 2.0F, 1.0F);
			for (ServerPlayer player : level.players()) {
				if (player.blockPosition().closerThan(at, 48.0)) {
					nanotechbody.server.Advance.award(player, "caught_lightning");
				}
			}
		}
		return charged;
	}

	/** Is there Charged Lattice within reach of this player? */
	public static boolean chargedNear(final Player player) {
		final Level level = player.level();
		final BlockPos from = BlockPos.containing(player.getX() - NEAR, player.getY() - NEAR, player.getZ() - NEAR);
		final BlockPos to = BlockPos.containing(player.getX() + NEAR, player.getY() + player.getBbHeight() + NEAR, player.getZ() + NEAR);
		for (BlockPos p : BlockPos.betweenClosed(from, to)) {
			final BlockState state = level.getBlockState(p);
			if (lattice(state) && state.getValue(LatticeBlock.CHARGED)) {
				return true;
			}
		}
		return false;
	}

	/** Out in a Bloom while it thunders (open sky over your head)? */
	public static boolean stormy(final Player player) {
		final Level level = player.level();
		if (!level.isThundering()) {
			return false;
		}
		final BlockPos head = BlockPos.containing(player.getEyePosition());
		return level.canSeeSky(head) && level.getBiome(head).is(Bloom.BIOME);
	}

	/** A storm's nanites, for anyone with nanites in them (for the sparks round them). */
	public static boolean crackling(final Player player) {
		return NanoAttachments.get(player).absorbed() && stormy(player);
	}
}
