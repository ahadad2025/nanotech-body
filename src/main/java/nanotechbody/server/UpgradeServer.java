package nanotechbody.server;

import java.util.HashSet;
import java.util.Set;
import nanotechbody.Txt;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.Upgrades;
import nanotechbody.net.NanoPayloads;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * Feeding your nanites upgrades (1.14.0, see Upgrades): hold the track's food and crouch + N (the take-in gesture), or
 * pick the track on the Inside you page (it's taken from anywhere in your inventory). Each level needs so many at once;
 * creative takes none. (1.29.0) From III, a Swarm Heart takes a track to IV.
 */
public final class UpgradeServer {
	private UpgradeServer() {
	}

	/** Crouch + N holding food for a track: feeds it from that stack. */
	public static void feedFromHand(final ServerPlayer player, final InteractionHand hand, final Upgrades.Track track) {
		final ItemStack held = player.getItemInHand(hand);
		final int level = Upgrades.level(Upgrades.of(player), track);
		if (level >= Upgrades.TOP) {
			player.sendOverlayMessage(Txt.t("upgrade.best", "Your nanites' %s is as good as it gets", name(track)));
			return;
		}
		if (level == Upgrades.MOST) {
			player.sendOverlayMessage(Txt.t("upgrade.needs_heart", "%s III is as far as food takes it: a Swarm Heart takes it to IV", name(track)));
			return;
		}
		final int cost = track.cost(level);
		if (!player.isCreative() && held.getCount() < cost) {
			player.sendOverlayMessage(Txt.t("upgrade.needs", "%s %s needs %s %s at once (you're holding %s)", name(track), roman(level + 1), cost + "\u00d7",
				held.getHoverName(), held.getCount()));
			return;
		}
		if (!player.isCreative()) {
			held.shrink(cost);
		}
		grow(player, track, level + 1);
	}

	/** Picked on the Inside you page: feeds the track from anywhere in the inventory. */
	public static void feedFromInventory(final ServerPlayer player, final Upgrades.Track track) {
		if (!NanoAttachments.get(player).absorbed()) {
			return;
		}
		final int level = Upgrades.level(Upgrades.of(player), track);
		if (level >= Upgrades.TOP) {
			player.sendOverlayMessage(Txt.t("upgrade.best", "Your nanites' %s is as good as it gets", name(track)));
			return;
		}
		final net.minecraft.world.item.Item food = track.nextFood(level);
		final int cost = track.nextCost(level);
		final Inventory inventory = player.getInventory();
		final int have = inventory.countItem(food);
		if (!player.isCreative() && have < cost) {
			player.sendOverlayMessage(Txt.t("upgrade.needs_inventory", "%s %s needs %s %s (you have %s)", name(track), roman(level + 1), cost + "\u00d7",
				new ItemStack(food).getHoverName(), have));
			return;
		}
		if (!player.isCreative()) {
			int left = cost;
			for (int slot = 0; slot < inventory.getContainerSize() && left > 0; slot++) {
				final ItemStack stack = inventory.getItem(slot);
				if (stack.is(food)) {
					final int take = Math.min(left, stack.getCount());
					stack.shrink(take);
					left -= take;
				}
			}
			inventory.setChanged();
		}
		grow(player, track, level + 1);
	}

	/**
	 * (1.29.0) Crouch + N holding a Swarm Heart: it takes the one track that's at III to IV. With more than one at III,
	 * the Upgrades page picks which; with none, nothing happens.
	 */
	public static void feedHeart(final ServerPlayer player, final InteractionHand hand) {
		final int packed = Upgrades.of(player);
		Upgrades.Track only = null;
		int atThree = 0;
		for (Upgrades.Track track : Upgrades.Track.values()) {
			if (Upgrades.level(packed, track) == Upgrades.MOST) {
				only = track;
				atThree++;
			}
		}
		if (atThree == 0) {
			player.sendOverlayMessage(Txt.t("upgrade.heart_none", "A Swarm Heart takes an upgrade from III to IV: none of yours is at III yet"));
			return;
		}
		if (atThree > 1) {
			player.sendOverlayMessage(Txt.t("upgrade.heart_pick", "Pick which upgrade it takes to IV on your Upgrades page"));
			return;
		}
		if (!player.isCreative()) {
			player.getItemInHand(hand).shrink(1);
		}
		grow(player, only, Upgrades.TOP);
	}

	/**
	 * A level more: kept, told, and seen, the way a thing growing an enchantment is (UpgradeLook): the food lifts out of
	 * you as a picture of pixels, a ring of light spreads round it, a chime, and the new level floats up over it.
	 */
	private static void grow(final ServerPlayer player, final Upgrades.Track track, final int level) {
		player.setAttached(NanoAttachments.UPGRADES, Upgrades.with(Upgrades.of(player), track, level));
		player.sendOverlayMessage(Txt.t("upgrade.grew", "Your nanites grew: %s %s (%s)", name(track), roman(level), effect(track, level)));
		final NanoPayloads.UpgradeFx fx = new NanoPayloads.UpgradeFx(player.getId(),
			new ItemStack(level >= Upgrades.TOP ? nanotechbody.bloom.Bloom.SWARM_HEART : track.food), level);
		final Set<ServerPlayer> watchers = new HashSet<>(PlayerLookup.tracking(player));
		watchers.add(player);
		for (ServerPlayer watcher : watchers) {
			if (ServerPlayNetworking.canSend(watcher, NanoPayloads.UpgradeFx.TYPE)) {
				ServerPlayNetworking.send(watcher, fx);
			}
		}
		Advance.award(player, "fed"); // (the first upgrade: an advancement on the way)
		if (level >= Upgrades.TOP) {
			Advance.award(player, "level_four"); // (1.29.0)
		}
		nanotechbody.NanotechBody.event("[nanotech] {} fed their nanites: {} {}", player.getName().getString(), track.id, level);
	}

	public static Component name(final Upgrades.Track track) {
		return switch (track) {
			case CAPACITY -> Txt.t("upgrade.capacity", "Capacity");
			case REFILL -> Txt.t("upgrade.refill", "Refill");
			case SCAN -> Txt.t("upgrade.scan", "Scan");
			case THRUST -> Txt.t("upgrade.thrust", "Thrust");
			case TOUGHNESS -> Txt.t("upgrade.toughness", "Toughness");
		};
	}

	/** What a track does at a level, in a few words ("150 energy", "28 a second standing"...). */
	public static Component effect(final Upgrades.Track track, final int level) {
		return switch (track) {
			case CAPACITY -> Txt.t("upgrade.capacity.effect", "%s energy", (int) Upgrades.ceiling(level));
			case REFILL -> Txt.t("upgrade.refill.effect", "refills %s a second, %s gliding", (int) Upgrades.refill(level), (int) Upgrades.glideRefill(level));
			case SCAN -> Txt.t("upgrade.scan.effect", "ores %s blocks, rare ores %s, creatures %s", (int) Upgrades.scanOres(level),
				(int) Upgrades.scanRareOres(level), (int) Upgrades.scanCreatures(level));
			case THRUST -> Txt.t("upgrade.thrust.effect", "the boost costs %s a second", decimal(Upgrades.boost(level)));
			case TOUGHNESS -> Txt.t("upgrade.toughness.effect", "landings and wall hits cost %s a point of damage", decimal(Upgrades.perDamage(level)));
		};
	}

	static String decimal(final float value) {
		final String text = String.format(java.util.Locale.ROOT, "%.2f", value);
		return text.replaceAll("0+$", "").replaceAll("\\.$", "");
	}

	public static String roman(final int level) {
		return switch (level) {
			case 1 -> "I";
			case 2 -> "II";
			case 3 -> "III";
			case 4 -> "IV";
			default -> "0";
		};
	}
}
