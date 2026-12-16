package nanotechbody.water;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import nanotechbody.Txt;
import nanotechbody.form.RiptideRules;
import nanotechbody.net.NanoPayloads;
import nanotechbody.server.NanoServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/** The world's side of gathered water (see HeldWater, WaterRules): what a player's game asks for, and the costs. */
public final class WaterServer {
	private WaterServer() {
	}

	/** The water each player holds now (one at a time). */
	private static final Map<UUID, HeldWater> HELD = new HashMap<>();

	public static void init() {
		// (nothing to set up: the actions come in with the others, see NanoServer)
	}

	/** The water this player holds now, if any. */
	public static @Nullable HeldWater held(final ServerPlayer player) {
		final HeldWater water = HELD.get(player.getUUID());
		if (water == null || water.isRemoved() || water.mode() != HeldWater.HELD) {
			HELD.remove(player.getUUID());
			return null;
		}
		return water;
	}

	/** Is this one of the actions for gathered water? */
	public static boolean handles(final int action) {
		return action >= NanoPayloads.Action.WATER_GATHER && action <= NanoPayloads.Action.WATER_SHAPE_LAST;
	}

	/** What the player's game asked for. */
	public static void act(final ServerPlayer player, final int action) {
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		final HeldWater water = held(player);
		if (action == NanoPayloads.Action.WATER_GATHER) {
			if (water != null) {
				water.shape(water.shape().next()); // (the key again, holding water: the next shape)
				return;
			}
			gather(level, player);
			return;
		}
		if (water == null) {
			return;
		}
		switch (action) {
			case NanoPayloads.Action.WATER_SET -> {
				if (water.set(level, player)) { // (it pays for the blocks it sets, once it's sure they can be)
					HELD.remove(player.getUUID());
				}
			}
			case NanoPayloads.Action.WATER_THROW -> {
				if (NanoServer.spend(player, WaterRules.THROW_COST)) {
					water.throwIt(player);
					HELD.remove(player.getUUID());
				}
			}
			case NanoPayloads.Action.WATER_LET_GO -> {
				water.splash(level);
				HELD.remove(player.getUUID());
			}
			case NanoPayloads.Action.WATER_NEARER -> water.nearer(true);
			case NanoPayloads.Action.WATER_FARTHER -> water.nearer(false);
			case NanoPayloads.Action.WATER_STRETCH -> water.stretchBy(1);
			case NanoPayloads.Action.WATER_SQUASH -> water.stretchBy(-1);
			default -> {
				final int shape = action - NanoPayloads.Action.WATER_SHAPE_FIRST;
				if (shape >= 0 && shape < WaterShape.values().length) {
					water.shape(WaterShape.values()[shape]);
				}
			}
		}
	}

	/** Gathers rain (falling on you) or the sea (you're in, or look at): water held in front of you. */
	private static void gather(final ServerLevel level, final ServerPlayer player) {
		if (!RiptideRules.on(player)) {
			player.sendOverlayMessage(Txt.t("water.no_riptide", "Gathering water takes Riptide in your nanites"));
			return;
		}
		final boolean rain = WaterRules.rainHere(player);
		if (!rain && !WaterRules.seaHere(player)) {
			player.sendOverlayMessage(Txt.t("water.none_here", "No rain or water here to gather (look at water close by, or go out in the rain)"));
			return;
		}
		if (!NanoServer.spend(player, WaterRules.GATHER_COST)) {
			return;
		}
		HELD.put(player.getUUID(), HeldWater.gather(level, player, rain));
	}

	/** Each tick, for each player: swimming through the rain costs a trickle. */
	public static void tick(final ServerPlayer player) {
		if (RiptideRules.airSwimming(player)) {
			NanoServer.drain(player, WaterRules.RAIN_SWIM_COST);
			player.resetFallDistance(); // (sinking slowly in the rain's hold isn't a fall)
		}
	}

	/** Gone (logged out): what they held splashes down. */
	public static void forget(final ServerPlayer player) {
		final HeldWater water = HELD.remove(player.getUUID());
		if (water != null && !water.isRemoved() && water.level() instanceof ServerLevel level) {
			water.splash(level);
		}
	}
}
