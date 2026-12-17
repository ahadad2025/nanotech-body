package nanotechbody.server;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import nanotechbody.form.NanoAttachments;
import nanotechbody.net.NanoPayloads;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;

/**
 * The visor's threat arrows (1.22.0): twice a second, a suited player's game is told which creatures near them (24 blocks)
 * are after them right now, the nearest 8, so their visor can point to the ones out of view. Only creatures that really have
 * them as their target: not every hostile about, and nothing about what anything else is up to. Told only when it changes.
 */
public final class ThreatServer {
	private ThreatServer() {
	}

	public static final double RANGE = 24.0;
	public static final int MOST = 8;
	/** What each player was last told (to tell them only when it changes). */
	private static final Map<UUID, List<Integer>> TOLD = new HashMap<>();

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(ThreatServer::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> TOLD.remove(handler.player.getUUID()));
	}

	private static void tick(final MinecraftServer server) {
		if (server.getTickCount() % 10 != 5) {
			return;
		}
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			final List<Integer> after = after(player);
			final List<Integer> before = TOLD.getOrDefault(player.getUUID(), List.of());
			if (!after.equals(before) && ServerPlayNetworking.canSend(player, NanoPayloads.Threats.TYPE)) {
				TOLD.put(player.getUUID(), after);
				ServerPlayNetworking.send(player, new NanoPayloads.Threats(after));
			}
		}
	}

	/** The creatures near this player that are after them, nearest first (none unless suited, alive and playing). */
	public static List<Integer> after(final ServerPlayer player) {
		if (!player.isAlive() || player.isSpectator() || player.isCreative() || !NanoAttachments.get(player).suited()) {
			return List.of();
		}
		final List<Mob> mobs = new ArrayList<>(player.level().getEntitiesOfClass(Mob.class, new AABB(player.blockPosition()).inflate(RANGE),
			mob -> mob.isAlive() && mob.getTarget() == player && mob.distanceToSqr(player) <= RANGE * RANGE));
		if (mobs.isEmpty()) {
			return List.of();
		}
		mobs.sort(Comparator.comparingDouble(mob -> mob.distanceToSqr(player)));
		final List<Integer> ids = new ArrayList<>();
		for (int i = 0; i < mobs.size() && i < MOST; i++) {
			ids.add(mobs.get(i).getId());
		}
		return List.copyOf(ids);
	}
}
