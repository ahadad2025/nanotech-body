package nanotechbody.hive;

import java.util.Optional;
import nanotechbody.bloom.Bloom;
import nanotechbody.bloom.GlimmerJarBlock;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The Hive's rules (1.29.0). Walk into a Hive's arena while a Glimmer Jar stands on each of the four pedestals by its
 * pools, and the jars' glimmers pour into the pools and the Hive's swarm rises out of them (the jars are there when you
 * find it; set four more on the pedestals to call it again, like the dragon's crystals). Beaten, it leaves the Hive Vault
 * open for everyone there.
 */
public final class HiveRules {
	private HiveRules() {
	}

	/** (Tests: rises, swarms thrown out of a freezing pool, times beaten, vaults opened.) */
	public static int rises;
	public static int thrownOut;
	public static int beaten;
	public static int vaultsOpened;

	/** Everyone near enough when it's beaten earns the vault (blocks from the arena's middle). */
	static final double EARN_NEAR = 40.0;

	static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 20 != 0) {
				return;
			}
			for (ServerLevel level : server.getAllLevels()) {
				for (ServerPlayer player : level.players()) {
					check(level, player);
				}
			}
		});
	}

	/** The Hive this spot is in (its piece's box), if it's in one. */
	public static Optional<BoundingBox> hiveAt(final ServerLevel level, final BlockPos pos) {
		final StructureStart start = level.structureManager().getStructureWithPieceAt(pos, holder -> holder.is(Hive.KEY));
		if (start == null || start.getPieces().isEmpty()) {
			return Optional.empty();
		}
		for (StructurePiece piece : start.getPieces()) {
			if (piece instanceof HivePiece) {
				return Optional.of(piece.getBoundingBox());
			}
		}
		return Optional.empty();
	}

	/**
	 * (1.32.0) Is this spot on the floor of a Hive's halls or arena? (Asked for each spot a monster might come to, so the
	 * cheap look first: is it a floor a Hive has at all?)
	 */
	public static boolean inHive(final net.minecraft.world.level.ServerLevelAccessor accessor, final BlockPos pos) {
		if (!(accessor instanceof ServerLevel level)) {
			return false;
		}
		final BlockState floor = level.getBlockState(pos.below());
		return (floor.is(Blocks.DEEPSLATE_TILES) || floor.is(Blocks.CRACKED_DEEPSLATE_TILES) || floor.is(Blocks.POLISHED_DEEPSLATE)
			|| floor.is(Bloom.BLOOMSTONE)) && hiveAt(level, pos).isPresent();
	}

	private static void check(final ServerLevel level, final ServerPlayer player) {
		if (player.isSpectator() || !player.isAlive() || level.getDifficulty() == Difficulty.PEACEFUL) {
			return;
		}
		final Optional<BoundingBox> hive = hiveAt(level, player.blockPosition());
		if (hive.isEmpty()) {
			return;
		}
		nanotechbody.server.Advance.award(player, "into_the_hive");
		// (1.32.0) its guards keep coming while its jars stand
		if (level.getServer().getTickCount() / 20 % HiveHelp.GUARD_EVERY == 0 && jarsSet(level, hive.get())) {
			HiveHelp.guard(level, hive.get(), player);
		}
		if (HivePiece.inArena(hive.get(), player.position())) {
			rise(level, hive.get());
		}
	}

	/** Are all four jars on their pedestals? */
	public static boolean jarsSet(final ServerLevel level, final BoundingBox box) {
		for (int k = 0; k < 4; k++) {
			if (!(level.getBlockState(HivePiece.jar(box, k)).getBlock() instanceof GlimmerJarBlock)) {
				return false;
			}
		}
		return true;
	}

	/** With the four jars set and no swarm of its own about, the Hive's swarm rises (it's what's returned; or none). */
	public static @Nullable HiveSwarm rise(final ServerLevel level, final BoundingBox box) {
		final BlockPos middle = HivePiece.middle(box);
		if (!jarsSet(level, box) || !level.getEntitiesOfClass(HiveSwarm.class, new AABB(middle).inflate(48.0),
			swarm -> swarm.isAlive() && middle.equals(swarm.home())).isEmpty()) {
			return null;
		}
		for (int k = 0; k < 4; k++) {
			final BlockPos jar = HivePiece.jar(box, k);
			final BlockState state = level.getBlockState(jar);
			final int color = state.getBlock() instanceof GlimmerJarBlock ? state.getValue(GlimmerJarBlock.GLIMMER).rgb : Bloom.CYAN;
			level.setBlock(jar, Blocks.AIR.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_ALL);
			level.playSound(null, jar, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 1.0F, 0.8F);
			level.playSound(null, jar, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0F, 1.4F);
			// its glimmer streams down into the pool
			final BlockPos pool = HivePiece.pool(box, k);
			final Vec3 from = Vec3.atCenterOf(jar);
			final Vec3 to = Vec3.atCenterOf(pool).add(0.0, 0.4, 0.0);
			for (int i = 0; i <= 8; i++) {
				final Vec3 at = from.lerp(to, i / 8.0);
				level.sendParticles(new DustParticleOptions(color, 1.0F), at.x, at.y, at.z, 3, 0.05, 0.05, 0.05, 0.0);
			}
			level.sendParticles(ParticleTypes.GLOW, to.x, to.y, to.z, 20, 0.8, 0.2, 0.8, 0.05);
		}
		rises++;
		return HiveSwarm.rise(level, middle);
	}

	/** (Its freezing pool threw it out: a puff of frost.) */
	static void thrownOut(final HiveSwarm swarm) {
		thrownOut++;
		if (swarm.level() instanceof ServerLevel level) {
			level.sendParticles(ParticleTypes.SNOWFLAKE, swarm.getX(), swarm.getY() + swarm.getBbHeight() * 0.5, swarm.getZ(), 40, 1.0, 1.0, 1.0, 0.05);
		}
	}

	/** Blocks it won't pick apart: the Hive's own, and anything a wither couldn't break either. */
	private static boolean hives(final BlockState state) {
		return state.is(Bloom.BLOOMSTONE) || state.is(Bloom.LATTICE) || state.is(Bloom.NANITE_POOL) || state.is(Bloom.GLIMMER_JAR) || state.is(Bloom.GLIMROOT)
			|| state.is(HiveContent.HIVE_VAULT) || state.is(Blocks.DEEPSLATE_TILES) || state.is(Blocks.CRACKED_DEEPSLATE_TILES)
			|| state.is(Blocks.POLISHED_DEEPSLATE) || state.is(Blocks.CHISELED_DEEPSLATE)
			|| state.is(net.minecraft.tags.BlockTags.WITHER_IMMUNE);
	}

	/** Seeping through to someone hiding: it picks apart one block round them (the one nearest it), and it drops as if broken. */
	static void pickApart(final ServerLevel level, final HiveSwarm swarm, final BlockPos at) {
		final Vec3 from = swarm.getBoundingBox().getCenter();
		BlockPos best = null;
		double nearest = Double.MAX_VALUE;
		for (BlockPos pos : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 2, 1))) {
			final BlockState state = level.getBlockState(pos);
			if (state.isAir() || hives(state) || state.hasBlockEntity() || !state.getFluidState().isEmpty()) {
				continue;
			}
			final float hardness = state.getDestroySpeed(level, pos);
			if (hardness < 0.0F || hardness >= 50.0F) {
				continue;
			}
			final double far = Vec3.atCenterOf(pos).distanceToSqr(from);
			if (far < nearest) {
				nearest = far;
				best = pos.immutable();
			}
		}
		// (not inside a base's dome that's switched on: it shields what's in it, as from a wither)
		if (best != null && !nanotechbody.base.DomeGuard.shields(level, best)) {
			level.destroyBlock(best, true, swarm);
		}
	}

	/** The last of it beaten: everyone near earns the Hive Vault, and the advancement. */
	static void beaten(final ServerLevel level, final HiveSwarm swarm) {
		beaten++;
		final BlockPos home = swarm.home();
		if (home == null) {
			return;
		}
		HiveHelp.fallApart(level, home);
		final BlockPos vault = home.offset(0, 0, -HivePiece.VAULT_OUT);
		final HiveVaultBlockEntity entity = level.getBlockEntity(vault) instanceof HiveVaultBlockEntity found ? found : null;
		for (ServerPlayer player : level.players()) {
			if (!player.isSpectator() && player.distanceToSqr(Vec3.atCenterOf(home)) < EARN_NEAR * EARN_NEAR) {
				if (entity != null) {
					entity.earn(player.getUUID());
				}
				nanotechbody.server.Advance.award(player, "hive_beaten");
				// (1.33.1: their Swarm Compass looks for the next one)
				nanotechbody.gadget.SwarmSense.pass(player, level, home);
			}
		}
		level.playSound(null, home, SoundEvents.VAULT_ACTIVATE, SoundSource.BLOCKS, 2.0F, 0.9F);
	}

	/** (Tests.) */
	static void vaultOpened(final ServerPlayer player) {
		vaultsOpened++;
	}

	// ------------------------------------------------------------------ (1.31.0) The Unbound and nanite bodies

	/** How far from The Unbound (or one of its pieces) a nanite body heals slower, and how much slower (a quarter of the speed). */
	public static final double SLOW_MEND_REACH = 24.0;
	public static final float SLOW_MEND = 0.25F;
	/** For the tests: heals The Unbound has held back (none) or halved. */
	public static int healsStopped;
	public static int healsHalved;

	/**
	 * How much of a heal a player gets (1: all of it). With nanites in: none while shaken loose by The Unbound (its spear or
	 * its dive), a quarter near The Unbound while it's up. Without nanites, all of it.
	 */
	public static float healing(final net.minecraft.world.entity.player.Player player) {
		if (!nanotechbody.form.NanoAttachments.get(player).absorbed() || player.isCreative() || player.isSpectator()) {
			return 1.0F;
		}
		if (nanotechbody.form.NanoAttachments.loose(player)) {
			healsStopped++;
			return 0.0F;
		}
		if (!player.level().getEntitiesOfClass(HiveSwarm.class, player.getBoundingBox().inflate(SLOW_MEND_REACH), HiveSwarm::isAlive).isEmpty()) {
			healsHalved++;
			return SLOW_MEND;
		}
		return 1.0F;
	}
}
