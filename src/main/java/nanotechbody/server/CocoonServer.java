package nanotechbody.server;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import nanotechbody.NanotechBody;
import nanotechbody.Txt;
import nanotechbody.block.NaniteCocoonBlockEntity;
import nanotechbody.block.NanoBlocks;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.scores.PlayerTeam;

/**
 * Nanite Cocoons (1.13.0): die with nanites in you (in a world that doesn't keep inventories) and your nanites gather
 * everything you'd have dropped, and the shulker box inside you, into a cocoon where you died. In lava it forms on the
 * nearest solid ground beside it (within {@link #SEARCH} blocks); in the void or in mid-air, where you last stood.
 *
 * Only you (or a teammate) can open it: right-click it and everything jumps into your inventory. While it's out there,
 * part of you is in it: each cocoon holds {@link #HOLDS} of your energy (see EnergyRules.max). Up to {@link #MOST} at
 * once; a death past that drops things the usual way. Experience drops as usual.
 *
 * The world keeps every cocoon (by owner, see NanoAttachments.COCOONS_WORLD); each player online gets their own list
 * (NanoAttachments.COCOONS), for their energy bar, the scan, home and the beam over their cocoons.
 */
public final class CocoonServer {
	private CocoonServer() {
	}

	public static final int MOST = 2;
	public static final float HOLDS = nanotechbody.form.EnergyRules.COCOON;
	/** How far from a death in lava solid ground is looked for (blocks). */
	public static final int SEARCH = 16;
	private static final DustParticleOptions CUBES = new DustParticleOptions(0x9FF0FF, 0.7F);

	/** Where each player last stood on solid ground, out of lava (for a death in the void, in mid-air, or in lava). */
	private static final Map<UUID, GlobalPos> STOOD = new HashMap<>();
	/** What's being gathered into the cocoon of a player dying right now. */
	private static final Map<UUID, List<ItemStack>> GATHERING = new HashMap<>();
	/** Players to tell, once they're back, where their cocoon is. */
	private static final Map<UUID, GlobalPos> TELL = new HashMap<>();

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(CocoonServer::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> STOOD.remove(handler.player.getUUID()));
	}

	// ------------------------------------------------------------------ the world's list

	private static Map<String, List<GlobalPos>> world(final MinecraftServer server) {
		final Map<String, List<GlobalPos>> all = server.overworld().getAttached(NanoAttachments.COCOONS_WORLD);
		return all != null ? all : Map.of();
	}

	/** Where this player's cocoons are (the world's list). */
	public static List<GlobalPos> of(final MinecraftServer server, final UUID owner) {
		return world(server).getOrDefault(owner.toString(), List.of());
	}

	private static void put(final MinecraftServer server, final UUID owner, final List<GlobalPos> cocoons) {
		final Map<String, List<GlobalPos>> all = new HashMap<>(world(server));
		if (cocoons.isEmpty()) {
			all.remove(owner.toString());
		} else {
			all.put(owner.toString(), List.copyOf(cocoons));
		}
		server.overworld().setAttached(NanoAttachments.COCOONS_WORLD, Map.copyOf(all));
	}

	/** The player's own copy (for their game), when it's out of date. */
	private static void mirror(final ServerPlayer player) {
		final List<GlobalPos> cocoons = of(player.level().getServer(), player.getUUID());
		if (!Objects.equals(player.getAttached(NanoAttachments.COCOONS), cocoons)) {
			player.setAttached(NanoAttachments.COCOONS, List.copyOf(cocoons));
		}
	}

	// ------------------------------------------------------------------ dying

	/**
	 * A player is dying and their inventory is about to drop (Player.dropEquipment, after Curse of Vanishing has taken
	 * its things): with nanites in them and room for another cocoon, it's all taken for the cocoon instead. True when it
	 * was (then nothing drops).
	 */
	public static boolean gather(final ServerPlayer player) {
		if (!NanoAttachments.get(player).feature(NanoFeatures.COCOON) || player.isSpectator() || of(player.level().getServer(), player.getUUID()).size() >= MOST) {
			return false;
		}
		final List<ItemStack> things = new ArrayList<>();
		final Inventory inventory = player.getInventory();
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			final ItemStack stack = inventory.getItem(slot);
			if (!stack.isEmpty()) {
				things.add(stack.copy());
				inventory.setItem(slot, ItemStack.EMPTY);
			}
		}
		GATHERING.put(player.getUUID(), things);
		return true;
	}

	/** Something more for the cocoon being gathered (the shulker box inside): false when there's no cocoon this time. */
	public static boolean add(final ServerPlayer player, final ItemStack stack) {
		final List<ItemStack> things = GATHERING.get(player.getUUID());
		if (things == null) {
			return false;
		}
		things.add(stack);
		return true;
	}

	/** Everything's gathered: the cocoon forms (or, with nowhere for it, the things drop the usual way). */
	public static void place(final ServerPlayer player) {
		final List<ItemStack> things = GATHERING.remove(player.getUUID());
		if (things == null || things.isEmpty()) {
			return; // (nothing to keep: no cocoon, and nothing held)
		}
		final GlobalPos spot = spot(player);
		final ServerLevel level = spot == null ? null : player.level().getServer().getLevel(spot.dimension());
		if (level == null) {
			for (ItemStack stack : things) {
				dropNear(player, stack, true);
			}
			return;
		}
		level.setBlock(spot.pos(), NanoBlocks.NANITE_COCOON.defaultBlockState(), 3);
		if (level.getBlockEntity(spot.pos()) instanceof NaniteCocoonBlockEntity cocoon) {
			cocoon.fill(player.getUUID(), player.getName().getString(), things);
		}
		final List<GlobalPos> cocoons = new ArrayList<>(of(level.getServer(), player.getUUID()));
		cocoons.add(spot);
		put(level.getServer(), player.getUUID(), cocoons);
		mirror(player);
		level.sendParticles(CUBES, spot.pos().getX() + 0.5, spot.pos().getY() + 0.4, spot.pos().getZ() + 0.5, 30, 0.4, 0.3, 0.4, 0.05);
		TELL.put(player.getUUID(), spot);
		NanotechBody.event("[nanotech] {} died: a nanite cocoon with {} stacks at {} in {}", player.getName().getString(), things.size(),
			spot.pos().toShortString(), spot.dimension().identifier());
	}

	/** Where a dying player's cocoon goes (null: nowhere at all). */
	private static GlobalPos spot(final ServerPlayer player) {
		final ServerLevel level = player.level();
		final BlockPos death = player.blockPosition();
		final GlobalPos stood = STOOD.get(player.getUUID());
		// the void, or nothing under you (killed in mid-air): where you last stood
		if (death.getY() < level.getMinY() || !groundBelow(level, death)) {
			if (stood != null) {
				final ServerLevel there = level.getServer().getLevel(stood.dimension());
				final BlockPos free = there == null ? null : free(there, stood.pos(), 3);
				if (free != null) {
					return GlobalPos.of(stood.dimension(), free);
				}
			}
			if (death.getY() < level.getMinY()) {
				return null;
			}
		}
		// in lava (or fire): the nearest solid ground beside it
		if (hot(level, death) || hot(level, death.above())) {
			final BlockPos bank = bank(level, death);
			if (bank != null) {
				return GlobalPos.of(level.dimension(), bank);
			}
			if (stood != null && stood.dimension() == level.dimension()) {
				final BlockPos free = free(level, stood.pos(), 3);
				if (free != null) {
					return GlobalPos.of(level.dimension(), free);
				}
			}
		}
		final BlockPos free = free(level, death, 3);
		return free == null ? null : GlobalPos.of(level.dimension(), free);
	}

	private static boolean hot(final ServerLevel level, final BlockPos pos) {
		return level.getFluidState(pos).is(FluidTags.LAVA) || level.getBlockState(pos).is(net.minecraft.tags.BlockTags.FIRE);
	}

	/** Is there something solid within a few blocks under this spot? */
	private static boolean groundBelow(final ServerLevel level, final BlockPos pos) {
		for (int down = 0; down <= 4; down++) {
			final BlockPos below = pos.below(down + 1);
			if (below.getY() < level.getMinY()) {
				return false;
			}
			if (level.getBlockState(below).isFaceSturdy(level, below, Direction.UP) || !level.getFluidState(below).isEmpty()) {
				return true;
			}
		}
		return false;
	}

	/** A spot a cocoon could go: a block it can take the place of (air, grass, water), not lava, on something solid. */
	private static boolean fits(final ServerLevel level, final BlockPos pos, final boolean needsGround) {
		if (!level.isInWorldBounds(pos) || !level.isLoaded(pos)) {
			return false;
		}
		final BlockState state = level.getBlockState(pos);
		if (!state.canBeReplaced() || hot(level, pos) || state.is(NanoBlocks.NANITE_COCOON)) {
			return false;
		}
		return !needsGround || level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
	}

	/** The nearest spot on solid ground beside a lava pool, within SEARCH blocks (nearest first). */
	private static BlockPos bank(final ServerLevel level, final BlockPos from) {
		return bank(level, from, SEARCH);
	}

	/** The nearest spot on solid ground beside a lava pool, within this many blocks (also for the lava shell). */
	static BlockPos bank(final ServerLevel level, final BlockPos from, final int reach) {
		BlockPos best = null;
		double bestDistance = Double.MAX_VALUE;
		for (BlockPos pos : BlockPos.betweenClosed(from.offset(-reach, -4, -reach), from.offset(reach, 8, reach))) {
			final double distance = pos.distSqr(from);
			if (distance < bestDistance && fits(level, pos, true)) {
				best = pos.immutable();
				bestDistance = distance;
			}
		}
		return best;
	}

	/** The nearest free spot around this one (it if it's free), within this many blocks. */
	private static BlockPos free(final ServerLevel level, final BlockPos from, final int reach) {
		if (fits(level, from, false)) {
			return from;
		}
		BlockPos best = null;
		double bestDistance = Double.MAX_VALUE;
		for (BlockPos pos : BlockPos.betweenClosed(from.offset(-reach, -reach, -reach), from.offset(reach, reach, reach))) {
			final double distance = pos.distSqr(from);
			if (distance < bestDistance && fits(level, pos, false)) {
				best = pos.immutable();
				bestDistance = distance;
			}
		}
		return best;
	}

	// ------------------------------------------------------------------ opening

	/** Someone right-clicked a cocoon: its owner (or a teammate) gets everything in it, and it's gone. */
	public static void open(final ServerLevel level, final BlockPos pos, final ServerPlayer opener) {
		if (!(level.getBlockEntity(pos) instanceof NaniteCocoonBlockEntity cocoon)) {
			return;
		}
		final UUID owner = cocoon.owner();
		final boolean own = owner == null || owner.equals(opener.getUUID());
		final PlayerTeam team = opener.getTeam();
		final boolean mate = !own && team != null && team == level.getScoreboard().getPlayersTeam(cocoon.ownerName());
		if (!own && !mate) {
			opener.sendOverlayMessage(Txt.t("cocoon.not_yours", "This cocoon is %s's: only they (or their team) can open it", cocoon.ownerName()));
			return;
		}
		final List<ItemStack> things = cocoon.takeAll();
		for (ItemStack stack : things) {
			if (!opener.getInventory().add(stack)) {
				dropNear(opener, stack, false); // (the rest at your feet)
			}
		}
		level.removeBlock(pos, false);
		forget(level, pos, owner);
		level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 1.2F);
		level.sendParticles(CUBES, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 40, 0.4, 0.4, 0.4, 0.15);
		opener.sendOverlayMessage(own ? Txt.t("cocoon.opened", "Your things are back (%s stacks), and so is your energy", things.size())
			: Txt.t("cocoon.opened_for", "%s's things: %s stacks, yours to carry back", cocoon.ownerName(), things.size()));
	}

	/** Drops a stack by a player, thrown about (as a death's drops are) or just at their feet. */
	private static void dropNear(final ServerPlayer player, final ItemStack stack, final boolean around) {
		final net.minecraft.world.entity.item.ItemEntity item = player.createItemStackToDrop(stack, around, false);
		if (item != null) {
			player.level().addFreshEntity(item); // (with the inventory's drops)
		}
	}

	/** A cocoon's gone (opened, or removed some other way): off its owner's list. */
	public static void forget(final ServerLevel level, final BlockPos pos, final UUID owner) {
		if (owner == null) {
			return;
		}
		final GlobalPos gone = GlobalPos.of(level.dimension(), pos);
		final List<GlobalPos> cocoons = new ArrayList<>(of(level.getServer(), owner));
		if (cocoons.remove(gone)) {
			put(level.getServer(), owner, cocoons);
			final ServerPlayer player = level.getServer().getPlayerList().getPlayer(owner);
			if (player != null) {
				mirror(player);
			}
		}
	}

	// ------------------------------------------------------------------ every tick

	private static void tick(final MinecraftServer server) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (player.isAlive() && player.onGround() && !player.isInLava() && !player.isSpectator()) {
				STOOD.put(player.getUUID(), GlobalPos.of(player.level().dimension(), player.blockPosition()));
			}
			if ((server.getTickCount() + player.getId()) % 20 == 0) {
				mirror(player);
			}
			final GlobalPos told = TELL.get(player.getUUID());
			if (told != null && player.isAlive() && player.tickCount > 20) {
				TELL.remove(player.getUUID());
				player.sendSystemMessage(Txt.t("cocoon.where", "Your things are in a nanite cocoon where you died (%s, %s, %s): it holds %s of your energy"
						+ " until you open it. A scan shows where it is.", told.pos().getX(), told.pos().getY(), told.pos().getZ(), (int) HOLDS)
					.withStyle(net.minecraft.ChatFormatting.AQUA));
			}
		}
	}

}
