package nanotechbody.server;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import nanotechbody.form.NanoAttachments;
import nanotechbody.net.NanoPayloads;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelData;
import org.jspecify.annotations.Nullable;

/**
 * The scan points home (1.12.0): with every scan your game is told where home is from here, and shows it on your screen
 * for as long as the scan's lights last. Home is your Nanite Cocoon until you open it (1.13.0: the nearest in this world),
 * else the hub of a Recall Vial you carry when it's in this world, else your bed
 * (or respawn anchor) when it's in this world, else (1.19.0), with no bed at all, your base when there's one in this world
 * (the middle of the biggest: where a Recall Tonic would take you), else the world's spawn when that's in this world; in the Nether (or
 * another world you came into) it's where you came in, the portal back; in the End, the way out in the middle.
 */
public final class HomeServer {
	private HomeServer() {
	}

	public static final int BED = 0;
	public static final int SPAWN = 1;
	public static final int PORTAL = 2;
	public static final int WAY_OUT = 3;
	public static final int HUB = 4;
	/** Your Nanite Cocoon (1.13.0): until you open it, home is where your things are. */
	public static final int COCOON = 5;
	/** Your base (1.19.0), when you have no bed: where a Recall Tonic would take you. */
	public static final int BASE = 6;

	/** The world each player was in when last looked at (to notice them arriving somewhere new). */
	private static final Map<UUID, ResourceKey<Level>> LAST = new HashMap<>();

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(HomeServer::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> LAST.remove(handler.player.getUUID()));
	}

	/** Every second: anyone who's come into another world (through a portal, or however) has where they came in kept. */
	private static void tick(final MinecraftServer server) {
		if (server.getTickCount() % 10 != 0) {
			return;
		}
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			final ResourceKey<Level> here = player.level().dimension();
			final ResourceKey<Level> before = LAST.put(player.getUUID(), here);
			if (before != null && before != here) {
				final Map<String, BlockPos> ways = new HashMap<>(player.getAttachedOrElse(NanoAttachments.WAY_BACK, Map.of()));
				ways.put(here.identifier().toString(), player.blockPosition());
				player.setAttached(NanoAttachments.WAY_BACK, Map.copyOf(ways));
			}
		}
	}

	/** Where home is from where this player is now (null: nowhere known in this world). */
	public static NanoPayloads.@Nullable Home home(final ServerPlayer player) {
		final ResourceKey<Level> here = player.level().dimension();
		// your Nanite Cocoon in this world first (1.13.0): the nearest, until you open it
		net.minecraft.core.GlobalPos nearest = null;
		for (net.minecraft.core.GlobalPos cocoon : CocoonServer.of(player.level().getServer(), player.getUUID())) {
			if (cocoon.dimension() == here && (nearest == null || cocoon.pos().distSqr(player.blockPosition()) < nearest.pos().distSqr(player.blockPosition()))) {
				nearest = cocoon;
			}
		}
		if (nearest != null) {
			return new NanoPayloads.Home(COCOON, nearest.pos());
		}
		// a Recall Vial's hub, if you carry one with its hub in this world
		for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
			final net.minecraft.world.item.ItemStack stack = player.getInventory().getItem(slot);
			final net.minecraft.core.GlobalPos hub = stack.is(nanotechbody.gadget.Gadgets.RECALL_VIAL) ? stack.get(nanotechbody.gadget.Recall.HUB) : null;
			if (hub != null && hub.dimension() == here) {
				return new NanoPayloads.Home(HUB, hub.pos());
			}
		}
		final ServerPlayer.RespawnConfig respawn = player.getRespawnConfig();
		if (respawn != null && respawn.respawnData().dimension() == here) {
			return new NanoPayloads.Home(BED, respawn.respawnData().pos());
		}
		if (respawn == null) {
			final java.util.List<nanotechbody.gadget.Recall.YourBase> bases = nanotechbody.gadget.Recall.yourBases(player);
			if (!bases.isEmpty() && bases.getFirst().level() == player.level()) {
				return new NanoPayloads.Home(BASE, bases.getFirst().middle());
			}
		}
		final LevelData.RespawnData spawn = player.level().getServer().getRespawnData();
		if (spawn.dimension() == here) {
			return new NanoPayloads.Home(SPAWN, spawn.pos());
		}
		if (here == Level.END) {
			return new NanoPayloads.Home(WAY_OUT, new BlockPos(0, 64, 0));
		}
		final BlockPos portal = player.getAttachedOrElse(NanoAttachments.WAY_BACK, Map.of()).get(here.identifier().toString());
		return portal != null ? new NanoPayloads.Home(PORTAL, portal) : null;
	}

	/** A scan went out: tell their game where home is. */
	public static void scanned(final ServerPlayer player) {
		final NanoPayloads.Home home = home(player);
		if (home != null && ServerPlayNetworking.canSend(player, NanoPayloads.Home.TYPE)) {
			ServerPlayNetworking.send(player, home);
		}
	}
}
