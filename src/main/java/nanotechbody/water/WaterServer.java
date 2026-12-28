package nanotechbody.water;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import nanotechbody.Txt;
import nanotechbody.form.RiptideRules;
import nanotechbody.server.NanoServer;
import net.minecraft.core.BlockPos;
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
		return action >= 37 && action <= 48 || action == 69;
	}

	/** What the player's game asked for. */
	public static void act(final ServerPlayer player, final int action) {
		if (player.level() instanceof ServerLevel level) {
			HeldWater var5 = held(player);
			if (action == 37) {
				if (var5 != null) {
					if (!var5.gathering()) {
						var5.shape(var5.shape().next());
					}
				} else {
					gather(level, player);
				}
			} else if (var5 != null) {
				switch (action) {
					case 38:
						if (var5.set(level, player)) {
							HELD.remove(player.getUUID());
						}
						break;
					case 39:
						if (NanoServer.spend(player, 2.0F)) {
							var5.throwIt(player);
							HELD.remove(player.getUUID());
						}
						break;
					case 40:
						var5.splash(level);
						HELD.remove(player.getUUID());
						break;
					case 41:
						var5.nearer(true);
						break;
					case 42:
						var5.nearer(false);
						break;
					case 43:
						var5.stretchBy(1);
						break;
					case 44:
						var5.stretchBy(-1);
						break;
					case 69:
						var5.more();
						break;
					default:
						int shape = action - 45;
						if (shape >= 0 && shape < WaterShape.values().length) {
							var5.shape(WaterShape.values()[shape]);
						}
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
		BlockPos sea = rain ? null : WaterRules.seaAt(player);
			if (!rain && sea == null) {
			player.sendOverlayMessage(Txt.t("water.none_here", "No rain or water here to gather (look at water close by, or go out in the rain)"));
			return;
		}
		if (!NanoServer.spend(player, WaterRules.GATHER_COST)) {
			return;
		}
		HELD.put(player.getUUID(), HeldWater.gather(level, player, rain, sea == null ? player.blockPosition() : sea));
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
