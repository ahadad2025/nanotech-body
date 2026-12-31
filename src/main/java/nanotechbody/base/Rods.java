package nanotechbody.base;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import nanotechbody.NanotechBody;
import nanotechbody.Txt;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * Putting rods down and taking them up: the rules (one dome is at most 256 across, a base at most 512 by 512, your
 * bases 1,000 blocks apart, and no dome near someone else's base unless they've let you in), forming the dome when the
 * 4th rod goes down, and bringing it down when too few rods are left (2, or 3 in a line).
 */
public final class Rods {
	private Rods() {
	}

	/** Where a set is (in which dimension), if it exists at all. */
	record Found(ServerLevel level, BaseData.RodSet set) {
	}

	static @Nullable Found find(final MinecraftServer server, final UUID id) {
		for (ServerLevel level : server.getAllLevels()) {
			final BaseData.RodSet set = Bases.get(level).set(id);
			if (set != null) {
				return new Found(level, set);
			}
		}
		return null;
	}

	/** Why this rod can't go down here (null: it can). */
	public static @Nullable Component whyNot(final ServerLevel level, final Player player, final ItemStack stack, final BlockPos pos) {
		final BaseLimits limits = BaseLimits.of(level.getServer());
		if (!limits.on()) {
			return Txt.t("base.no.off", "Nanite bases are switched off in this world");
		}
		final UUID id = BaseItems.set(stack);
		final Found found = id == null ? null : find(level.getServer(), id);
		List<BlockPos> rods = List.of();
		UUID owner = player.getUUID();
		boolean formed = false;
		if (found != null) {
			owner = found.set().owner();
			if (!owner.equals(player.getUUID()) && !player.canUseGameMasterBlocks()) {
				return Txt.t("base.no.not_yours", "These rods are %s's: only they can put them down", found.set().ownerName());
			}
			if (found.level() != level && !found.set().rods().isEmpty()) {
				return Txt.t("base.no.other_world", "Its other rods are in another dimension: a set's rods all stand in one");
			}
			if (found.level() == level) {
				rods = found.set().rods();
				formed = found.set().formed();
			}
			if (rods.size() >= 4) {
				return Txt.t("base.no.all_down", "All 4 of this set's rods are down already");
			}
		}
		final List<BlockPos> after = new ArrayList<>(rods);
		after.add(pos.immutable());
		if (Dome.across(after) > limits.across()) {
			return Txt.t("base.no.across", "Too far from its other rods: a dome is %s blocks across at most", limits.across());
		}
		final Bases bases = Bases.get(level);
		// the ground it's to cover: the dome it would make, or (while it's still being set out) the rods' own area
		final Dome would = formed || after.size() == 4
			? Dome.of(id == null ? UUID.randomUUID() : id, owner, player.getName().getString(), true, 0, 2, after, bases.beaconsNear(after))
			: null;
		AABB area = would != null ? would.box : around(after);
		// someone else's base: keep clear unless they've let you in
		for (List<Dome> base : bases.bases()) {
			final Dome first = base.get(0);
			if (first.owner.equals(owner) || Bases.isFriend(level.getServer(), first.owner, owner) || player.canUseGameMasterBlocks()) {
				continue;
			}
			if (Dome.gap(area, Bases.box(base)) < limits.clearance()) {
				return Txt.t("base.no.near_other", "Too close to %s's base: domes stay %s blocks from other players' bases unless they let you in",
					first.ownerName, limits.clearance());
			}
		}
		if (would == null) {
			return null;
		}
		// your own: what it joins (touching domes), how big that base gets, and how far from your other bases
		final List<Dome> joined = new ArrayList<>();
		joined.add(would);
		for (int i = 0; i < joined.size(); i++) {
			for (Dome other : bases.domes()) {
				if (!joined.contains(other) && other.owner.equals(owner) && !other.has(would.set) && other.touches(joined.get(i))) {
					joined.add(other);
				}
			}
		}
		final AABB base = Bases.box(joined);
		// (1.16.1) touching domes merge into one dome, which can reach into the corners between them: that keeps clear of
		// other players' bases too
		if (joined.size() > 1) {
			for (List<Dome> others : bases.bases()) {
				final Dome first = others.get(0);
				if (first.owner.equals(owner) || Bases.isFriend(level.getServer(), first.owner, owner) || player.canUseGameMasterBlocks()) {
					continue;
				}
				if (Dome.gap(base, Bases.box(others)) < limits.clearance()) {
					return Txt.t("base.no.near_other", "Too close to %s's base: domes stay %s blocks from other players' bases unless they let you in",
						first.ownerName, limits.clearance());
				}
			}
		}
		if (Math.max(base.maxX - base.minX, base.maxZ - base.minZ) > limits.size() + 1.0) {
			return Txt.t("base.no.too_big", "That would make your base bigger than %s by %s blocks", limits.size(), limits.size());
		}
		for (List<Dome> other : bases.bases()) {
			if (!other.get(0).owner.equals(owner) || other.stream().anyMatch(joined::contains) || other.stream().anyMatch(d -> d.has(would.set))) {
				continue;
			}
			final double gap = Dome.gap(base, Bases.box(other));
			if (gap < limits.spacing()) {
				return Txt.t("base.no.spacing", "Your other base is only %s blocks away: your bases have to be %s blocks apart",
					(int) gap, limits.spacing());
			}
		}
		return null;
	}

	private static AABB around(final List<BlockPos> rods) {
		AABB box = new AABB(rods.get(0));
		for (BlockPos rod : rods) {
			box = box.minmax(new AABB(rod));
		}
		return box;
	}

	/** A rod went down (whyNot said it could): returns its set (a new one for a freshly crafted item). */
	public static UUID placed(final ServerLevel level, final Player player, final BlockPos pos, final ItemStack stack) {
		final UUID given = BaseItems.set(stack);
		final UUID id = given != null ? given : UUID.randomUUID();
		final Bases bases = Bases.get(level);
		BaseData.RodSet set = bases.set(id);
		if (set == null && given != null) {
			// a set moving here from another dimension (all its rods were taken up there)
			final Found found = find(level.getServer(), given);
			if (found != null) {
				final Bases from = Bases.get(found.level());
				from.sets.remove(given);
				from.changed();
				set = found.set().withRods(List.of());
			}
		}
		if (set == null) {
			set = new BaseData.RodSet(id, player.getUUID(), player.getName().getString(), List.of(), false, true, 0, 2);
		}
		final Dome before = bases.dome(id);
		final List<BlockPos> rods = new ArrayList<>(set.rods());
		rods.add(pos.immutable());
		set = set.withRods(rods);
		if (rods.size() == 4 && !set.formed()) {
			set = set.formedNow();
		}
		bases.put(set);
		final Dome after = bases.dome(id);
		light(level, set, after);
		if (before == null && after != null) {
			raised(level, after, player);
		} else if (after != null && !after.shapes(pos)) {
			player.sendSystemMessage(Txt.t("base.rod_inside", "This rod is inside the others, so it doesn't shape the dome. Put it out past them to make the dome bigger.")
				.withStyle(ChatFormatting.AQUA));
		} else if (after == null && rods.size() >= 4) {
			player.sendSystemMessage(Txt.t("base.in_a_row", "All 4 rods stand in a row. Take one up and put it off to the side, and your dome goes up").withStyle(ChatFormatting.AQUA));
		} else if (after == null && !set.formed()) {
			player.sendOverlayMessage(Txt.t("base.rod_down", "Rod %s of 4 down: put the others around what you want to keep safe", rods.size())
				.withStyle(ChatFormatting.AQUA));
		} else if (after == null) {
			player.sendOverlayMessage(Txt.t("base.rod_back", "Rod back: %s of its set down", rods.size()).withStyle(ChatFormatting.AQUA));
		} else {
			player.sendOverlayMessage(Txt.t("base.reshaped", "The dome reshapes to its rods").withStyle(ChatFormatting.AQUA));
		}
		NanotechBody.LOG.info("[nanotech] {} put a nanite rod down at {} ({} of its set down)", player.getName().getString(), pos.toShortString(), rods.size());
		return id;
	}

	/** May this player break the rod here: its owner, or an op in creative (on a game: what the server said)? */
	static boolean mayBreak(final Level level, final BlockPos pos, final Player player) {
		if (player.canUseGameMasterBlocks()) {
			return true;
		}
		if (level instanceof ServerLevel server) {
			final UUID id = Bases.get(server).setAt(pos);
			final BaseData.RodSet set = id == null ? null : Bases.get(server).set(id);
			return set == null || set.owner().equals(player.getUUID());
		}
		return !Domes.clientRodsNotMine.contains(pos);
	}

	/** Its owner broke a rod: it drops as a single rod of its set, and the dome reshapes (or comes down). */
	static void broken(final ServerLevel level, final BlockPos pos, final Player player) {
		final Bases bases = Bases.get(level);
		final UUID id = bases.setAt(pos);
		if (id == null) {
			return;
		}
		takeUp(level, pos, id);
		Block.popResource(level, pos, BaseItems.single(id));
	}

	/** A rod is gone from here (broken, or found missing): the set and its dome change to match. */
	static void takeUp(final ServerLevel level, final BlockPos pos, final UUID id) {
		final Bases bases = Bases.get(level);
		BaseData.RodSet set = bases.set(id);
		if (set == null) {
			return;
		}
		final Dome before = bases.dome(id);
		final List<BlockPos> rods = new ArrayList<>(set.rods());
		rods.remove(pos);
		set = set.withRods(rods);
		bases.put(set);
		final Dome after = bases.dome(id);
		light(level, set, after);
		final ServerPlayer owner = level.getServer().getPlayerList().getPlayer(set.owner());
		if (before != null && after == null) {
			BasePayloads.formed(level, before, false);
			if (owner != null) {
				owner.sendSystemMessage(Txt.t("base.down", "Your dome came down: put a rod back to raise it again").withStyle(ChatFormatting.AQUA));
			}
			level.playSound(null, pos, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.0F, 1.3F);
		} else if (after != null && owner != null && before != null && after.xs.length < before.xs.length) {
			owner.sendOverlayMessage(Txt.t("base.fewer", "The dome stands on %s rods now", after.xs.length).withStyle(ChatFormatting.AQUA));
		}
	}

	/** Its rods glow brighter while its dome stands. */
	static void light(final ServerLevel level, final BaseData.RodSet set, final @Nullable Dome dome) {
		for (BlockPos rod : set.rods()) {
			if (level.isLoaded(rod)) {
				final BlockState state = level.getBlockState(rod);
				final boolean lit = dome != null;
				if (state.is(BaseItems.ROD) && state.getValue(NaniteRodBlock.LIT) != lit) {
					level.setBlock(rod, state.setValue(NaniteRodBlock.LIT, lit), Block.UPDATE_ALL);
				}
			}
		}
	}

	/** A dome went up: clear out the hostile mobs inside, show it rising, and tell its owner. */
	static void raised(final ServerLevel level, final Dome dome, final @Nullable Player by) {
		DomeGuard.clearOut(level, dome);
		BasePayloads.formed(level, dome, true);
		level.playSound(null, BlockPos.containing(dome.cx, dome.rods.get(0).getY() + 1, dome.cz), SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 2.0F, 1.2F);
		if (by != null) {
			by.sendSystemMessage(Txt.t("base.up", "Your dome is up: %s blocks across and %s high. Right-click a rod for its settings and who you let in.",
				dome.size(), (int) (dome.top - dome.minY)).withStyle(ChatFormatting.AQUA));
		}
	}

	/** Every few seconds: rods that aren't there any more (taken by a command, say) count as taken up (no drop). */
	static void check(final ServerLevel level) {
		final Bases bases = Bases.loaded(level);
		if (bases == null || bases.rodAt.isEmpty()) {
			return;
		}
		for (java.util.Map.Entry<BlockPos, UUID> rod : List.copyOf(bases.rodAt.entrySet())) {
			if (level.isLoaded(rod.getKey()) && !level.getBlockState(rod.getKey()).is(BaseItems.ROD)) {
				takeUp(level, rod.getKey(), rod.getValue());
			}
		}
	}
}
