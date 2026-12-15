package nanotechbody.server;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import nanotechbody.form.EnergyRules;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.form.NanoTools;
import nanotechbody.net.NanoPayloads;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundLevelEventPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Take a whole vein (1.12.0): crouch and dig an ore with the bare nanite hand, and the blocks of the same ore touching it
 * (side, edge or corner, the deepslate kind too) come out one after another, up to {@link #MOST_ORES}; dig a tree's log
 * and the rest of its logs come down, up to {@link #MOST_LOGS}. Only a real tree (logs with the tree's own leaves on
 * them, which a builder's leaves never are): never a log cabin's walls.
 *
 * Each block is dug as if you dug it yourself (the game's own digging: the same tool copied, the same drops, Fortune and
 * Silk Touch, the same wear, every land-claim and protection rule), and costs {@link EnergyRules#VEIN} energy. It stops
 * if the hand stops being the tool (something in it), if the tool that gets that ore's drops wears out, if energy runs
 * out, or if you walk away.
 */
public final class VeinServer {
	private VeinServer() {
	}

	public static final int MOST_ORES = 16;
	public static final int MOST_LOGS = 32;
	/** How many logs are looked through for the tree's own leaves (a tall tree's leaves can be far up). */
	private static final int LOOK_LOGS = 256;
	/** The first block comes out after the vein has lit up a moment, then one every {@link #GAP} ticks. */
	private static final int FIRST = 6;
	private static final int GAP = 2;
	/** Walk farther than this from where you dug (blocks) and the rest stays. */
	private static final double STAY = 6.0;

	/** The ore kinds (an ore and its deepslate kind are one kind; another mod's ore only matches itself). */
	private static final List<TagKey<Block>> KINDS = List.of(ConventionalBlockTags.COAL_ORES, ConventionalBlockTags.IRON_ORES,
		ConventionalBlockTags.COPPER_ORES, ConventionalBlockTags.GOLD_ORES, ConventionalBlockTags.REDSTONE_ORES, ConventionalBlockTags.LAPIS_ORES,
		ConventionalBlockTags.DIAMOND_ORES, ConventionalBlockTags.EMERALD_ORES, ConventionalBlockTags.QUARTZ_ORES,
		ConventionalBlockTags.NETHERITE_SCRAP_ORES);

	private static final class Vein {
		final ServerLevel level;
		final ArrayDeque<BlockPos> left;
		final BlockState first;
		final boolean ore;
		final Vec3 stand;
		long next;

		Vein(final ServerLevel level, final List<BlockPos> blocks, final BlockState first, final boolean ore, final Vec3 stand, final long next) {
			this.level = level;
			this.left = new ArrayDeque<>(blocks);
			this.first = first;
			this.ore = ore;
			this.stand = stand;
			this.next = next;
		}
	}

	private static final Map<UUID, Vein> VEINS = new HashMap<>();
	/** Players already told (this time the server's up) that crouching takes the whole vein. */
	private static final Set<UUID> HINTED = new HashSet<>();
	/** True while a vein's own block is being dug (that break doesn't start a vein of its own). */
	private static boolean digging;

	public static void init() {
		PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
			if (!digging && player instanceof ServerPlayer serverPlayer && level instanceof ServerLevel serverLevel) {
				start(serverLevel, serverPlayer, pos, state);
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(VeinServer::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> VEINS.remove(handler.player.getUUID()));
	}

	/** Is this block an ore (true), a log (false), or neither (null)? */
	private static Boolean kind(final BlockState state) {
		if (state.is(ConventionalBlockTags.ORES)) {
			return Boolean.TRUE;
		}
		return state.is(BlockTags.LOGS) ? Boolean.FALSE : null;
	}

	/** The same as the block dug: the same block, or the same ore in another stone (iron ore and deepslate iron ore). */
	private static boolean same(final BlockState first, final BlockState other, final boolean ore) {
		if (other.getBlock() == first.getBlock()) {
			return true;
		}
		if (!ore) {
			return false;
		}
		for (TagKey<Block> kind : KINDS) {
			if (first.is(kind)) {
				return other.is(kind);
			}
		}
		return false;
	}

	/** A player just dug a block: if it was crouching, with the bare nanite hand, at an ore or a tree, the rest comes too. */
	private static void start(final ServerLevel level, final ServerPlayer player, final BlockPos pos, final BlockState state) {
		if (VEINS.containsKey(player.getUUID()) || !NanoTools.active(player) || !NanoAttachments.get(player).feature(NanoFeatures.VEIN)) {
			return;
		}
		final Boolean ore = kind(state);
		if (ore == null || !NanoTools.getsDrops(player, state)) {
			return; // (not an ore or a log, or the hand couldn't get its drops: only the block you dug)
		}
		if (!player.isShiftKeyDown()) {
			// standing: only the one; the first time there was more to take, how to take it all (their game says it once ever)
			if (!HINTED.contains(player.getUUID()) && !find(level, pos, state, ore).isEmpty() && ServerPlayNetworking.canSend(player, NanoPayloads.Vein.TYPE)) {
				HINTED.add(player.getUUID());
				ServerPlayNetworking.send(player, new NanoPayloads.Vein(List.of()));
			}
			return;
		}
		final List<BlockPos> blocks = find(level, pos, state, ore);
		if (blocks.isEmpty()) {
			return;
		}
		VEINS.put(player.getUUID(), new Vein(level, blocks, state, ore, player.position(), level.getGameTime() + FIRST));
		if (ServerPlayNetworking.canSend(player, NanoPayloads.Vein.TYPE)) {
			ServerPlayNetworking.send(player, new NanoPayloads.Vein(List.copyOf(blocks)));
		}
	}

	/**
	 * The blocks that come out with it, nearest first (each touching one already found: side, edge or corner). A tree's
	 * logs only if some of its own leaves (or a huge fungus's wart blocks) are on them; empty otherwise.
	 */
	private static List<BlockPos> find(final ServerLevel level, final BlockPos start, final BlockState first, final boolean ore) {
		final int most = ore ? MOST_ORES : MOST_LOGS;
		final List<BlockPos> found = new ArrayList<>();
		final Set<BlockPos> seen = new HashSet<>();
		final ArrayDeque<BlockPos> next = new ArrayDeque<>();
		seen.add(start);
		next.add(start);
		boolean tree = ore;
		int looked = 0;
		while (!next.isEmpty() && (found.size() < most || !tree) && looked < LOOK_LOGS) {
			final BlockPos at = next.poll();
			looked++;
			for (int dx = -1; dx <= 1; dx++) {
				for (int dy = -1; dy <= 1; dy++) {
					for (int dz = -1; dz <= 1; dz++) {
						final BlockPos by = at.offset(dx, dy, dz);
						if (!seen.add(by) || !level.isLoaded(by)) {
							continue;
						}
						final BlockState there = level.getBlockState(by);
						if (!ore && !tree && (there.is(BlockTags.WART_BLOCKS)
							|| there.getBlock() instanceof LeavesBlock && there.hasProperty(LeavesBlock.PERSISTENT) && !there.getValue(LeavesBlock.PERSISTENT))) {
							tree = true;
						}
						if (same(first, there, ore)) {
							next.add(by);
							if (found.size() < most) {
								found.add(by);
							}
						}
					}
				}
			}
		}
		return tree ? found : List.of();
	}

	private static void tick(final MinecraftServer server) {
		if (!VEINS.isEmpty()) {
			VEINS.entrySet().removeIf(entry -> !step(server, entry.getKey(), entry.getValue()));
		}
	}

	/** The next block of a vein, when it's due: false once the vein is done (or has stopped). */
	private static boolean step(final MinecraftServer server, final UUID id, final Vein vein) {
		final ServerPlayer player = server.getPlayerList().getPlayer(id);
		if (player == null || player.level() != vein.level || !player.isAlive() || vein.left.isEmpty()) {
			return false;
		}
		if (vein.level.getGameTime() < vein.next) {
			return true;
		}
		if (!NanoTools.active(player) || !NanoAttachments.get(player).feature(NanoFeatures.VEIN)
			|| player.position().distanceToSqr(vein.stand) > STAY * STAY) {
			return false;
		}
		final BlockPos pos = vein.left.poll();
		final BlockState state = vein.level.getBlockState(pos);
		if (!same(vein.first, state, vein.ore)) {
			return !vein.left.isEmpty(); // (gone already: on to the next)
		}
		if (!NanoTools.getsDrops(player, state)) {
			return false; // the tool that got its drops wore out
		}
		if (!EnergyRules.affords(player, EnergyRules.VEIN)) {
			NanoServer.spend(player, EnergyRules.VEIN); // (says what it takes)
			return false;
		}
		final boolean dug;
		digging = true;
		try {
			dug = player.gameMode.destroyBlock(pos);
		} finally {
			digging = false;
		}
		if (dug) {
			NanoServer.drain(player, EnergyRules.VEIN);
			// (the game shows a block you dig to everyone else; your own game guessed its own digging, but not these)
			player.connection.send(new ClientboundLevelEventPacket(LevelEvent.PARTICLES_AND_SOUND_DESTROY_BLOCK, pos, Block.getId(state), false));
		}
		vein.next = vein.level.getGameTime() + GAP;
		return !vein.left.isEmpty();
	}

	/** Is a vein coming out for this player right now (for tests)? */
	public static boolean busy(final ServerPlayer player) {
		return VEINS.containsKey(player.getUUID());
	}
}
