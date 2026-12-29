package nanotechbody.server;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import nanotechbody.form.EnergyRules;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.net.NanoPayloads;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureCheckResult;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.minecraft.world.phys.Vec3;

/**
 * Listen for villages (1.12.0): stand still a moment and your nanites listen to the ground; an echo comes back from the
 * nearest villages, up to {@link #MOST} of them within {@link #RANGE} blocks (twice as far where powers are free), and
 * your game shows where they are. Moving spoils it (nothing paid). It costs {@link EnergyRules#LISTEN}, and then there's a
 * wait of a minute before it can be done again.
 *
 * The world is asked the way the game's own /locate asks it: where its village layout could put one, and whether one is
 * really there (a couple of places a tick, while you stand still).
 */
public final class ListenServer {
	private ListenServer() {
	}

	public static final int RANGE = 256;
	public static final int MOST = 3;
	/** How long you stand still (ticks). */
	public static final int HOLD = 20;
	/** The wait before listening again (ticks). */
	public static final int COOLDOWN = 1200;
	/** How far you can drift while listening (blocks). */
	private static final double STILL = 0.4;
	/** Places checked each tick. */
	private static final int CHECKS_A_TICK = 2;

	/** What a listen came to (the first number of a Listened message). */
	public static final int HEARD = 0;
	public static final int MOVED = 1;
	public static final int WAIT = 2;
	public static final int NO_ENERGY = 3;

	private record Place(ChunkPos chunk, StructurePlacement placement, List<Holder<Structure>> structures, double distance) {
	}

	private static final class Job {
		final ServerLevel level;
		final Vec3 origin;
		final long started;
		final ArrayDeque<Place> left;
		final List<BlockPos> found = new ArrayList<>();

		Job(final ServerLevel level, final Vec3 origin, final long started, final List<Place> places) {
			this.level = level;
			this.origin = origin;
			this.started = started;
			this.left = new ArrayDeque<>(places);
		}
	}

	private static final Map<UUID, Job> JOBS = new HashMap<>();
	/** When each player last heard an echo (game time), for the wait. */
	private static final Map<UUID, Long> LAST = new HashMap<>();

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(ListenServer::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> JOBS.remove(handler.player.getUUID()));
	}

	/** The player asked to listen. */
	public static void start(final ServerPlayer player) {
		if (!NanoAttachments.get(player).feature(NanoFeatures.LISTEN) || player.isSpectator() || JOBS.containsKey(player.getUUID())) {
			return;
		}
		final ServerLevel level = player.level();
		final Long last = LAST.get(player.getUUID());
		if (last != null && level.getGameTime() - last < COOLDOWN) {
			tell(player, WAIT, (int) Math.ceil((COOLDOWN - (level.getGameTime() - last)) / 20.0), List.of());
			return;
		}
		if (!EnergyRules.affords(player, EnergyRules.LISTEN)) {
			NanoServer.spend(player, EnergyRules.LISTEN); // (says what it takes)
			tell(player, NO_ENERGY, 0, List.of());
			return;
		}
		JOBS.put(player.getUUID(), new Job(level, player.position(), level.getGameTime(), places(level, player)));
	}

	/** Where the world's village layout could have put one, near enough, nearest first. */
	private static List<Place> places(final ServerLevel level, final ServerPlayer player) {
		final int range = EnergyRules.fair(player) ? RANGE : RANGE * 2;
		final ChunkGeneratorStructureState state = level.getChunkSource().getGeneratorState();
		final var villages = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).get(StructureTags.VILLAGE);
		if (villages.isEmpty()) {
			return List.of();
		}
		final Map<ChunkPos, Place> places = new LinkedHashMap<>();
		final ChunkPos here = ChunkPos.containing(player.blockPosition());
		final int reach = range / 16 + 1;
		for (Holder<Structure> structure : villages.get()) {
			for (StructurePlacement placement : state.getPlacementsForStructure(structure)) {
				if (!(placement instanceof RandomSpreadStructurePlacement spread)) {
					continue;
				}
				final int spacing = spread.spacing();
				for (int rx = Math.floorDiv(here.x() - reach, spacing); rx <= Math.floorDiv(here.x() + reach, spacing); rx++) {
					for (int rz = Math.floorDiv(here.z() - reach, spacing); rz <= Math.floorDiv(here.z() + reach, spacing); rz++) {
						final ChunkPos chunk = spread.getPotentialStructureChunk(state.getLevelSeed(), rx * spacing, rz * spacing);
						final double dx = chunk.getMiddleBlockX() - player.getX();
						final double dz = chunk.getMiddleBlockZ() - player.getZ();
						final double distance = Math.sqrt(dx * dx + dz * dz);
						if (distance > range || !spread.isStructureChunk(state, chunk.x(), chunk.z())) {
							continue;
						}
						final Place known = places.get(chunk);
						final List<Holder<Structure>> structures = new ArrayList<>(known != null ? known.structures() : List.of());
						structures.add(structure);
						places.put(chunk, new Place(chunk, spread, structures, distance));
					}
				}
			}
		}
		final List<Place> sorted = new ArrayList<>(places.values());
		sorted.sort(Comparator.comparingDouble(Place::distance));
		return sorted;
	}

	private static void tick(final MinecraftServer server) {
		if (!JOBS.isEmpty()) {
			JOBS.entrySet().removeIf(entry -> !step(server, entry.getKey(), entry.getValue()));
		}
	}

	/** A tick of listening: false once it's done (heard, or spoiled). */
	private static boolean step(final MinecraftServer server, final UUID id, final Job job) {
		final ServerPlayer player = server.getPlayerList().getPlayer(id);
		if (player == null || player.level() != job.level || !player.isAlive()) {
			return false;
		}
		if (player.position().distanceToSqr(job.origin) > STILL * STILL) {
			tell(player, MOVED, 0, List.of());
			return false;
		}
		for (int i = 0; i < CHECKS_A_TICK && !job.left.isEmpty() && job.found.size() < MOST; i++) {
			final Place place = job.left.poll();
			final BlockPos village = there(job.level, place);
			if (village != null) {
				job.found.add(new BlockPos(village.getX(), (int) Math.floor(player.getY()), village.getZ()));
			}
		}
		if (job.level.getGameTime() - job.started < HOLD || !job.left.isEmpty() && job.found.size() < MOST) {
			return true;
		}
		NanoServer.drain(player, EnergyRules.LISTEN);
		LAST.put(id, job.level.getGameTime());
		tell(player, HEARD, 0, job.found);
		return false;
	}

	/** Is a village really there (as the game's /locate checks it)? Where, or null. */
	private static BlockPos there(final ServerLevel level, final Place place) {
		for (Holder<Structure> structure : place.structures()) {
			final StructureCheckResult result = level.structureManager().checkStructurePresence(place.chunk(), structure.value(), place.placement(), false);
			if (result == StructureCheckResult.START_NOT_PRESENT) {
				continue;
			}
			if (result == StructureCheckResult.START_PRESENT) {
				return place.placement().getLocatePos(place.chunk());
			}
			final ChunkAccess chunk = level.getChunk(place.chunk().x(), place.chunk().z(), ChunkStatus.STRUCTURE_STARTS);
			final StructureStart start = level.structureManager().getStartForStructure(structure.value(), chunk);
			if (start != null && !start.getPieces().isEmpty()) {
				return place.placement().getLocatePos(start.getChunkPos());
			}
		}
		return null;
	}

	private static void tell(final ServerPlayer player, final int how, final int value, final List<BlockPos> villages) {
		if (ServerPlayNetworking.canSend(player, NanoPayloads.Listened.TYPE)) {
			ServerPlayNetworking.send(player, new NanoPayloads.Listened(how, value, List.copyOf(villages)));
		}
	}

	/** Is this player listening right now (for tests)? */
	public static boolean listening(final ServerPlayer player) {
		return JOBS.containsKey(player.getUUID());
	}

	/** Forgets the wait (for tests). */
	public static void forgetWait(final ServerPlayer player) {
		LAST.remove(player.getUUID());
	}
}
