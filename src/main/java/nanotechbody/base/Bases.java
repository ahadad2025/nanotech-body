package nanotechbody.base;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import nanotechbody.form.NanoAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import org.jspecify.annotations.Nullable;

/**
 * The rod sets, domes and Nanite Beacons of one dimension while the world runs (kept in the world's data as
 * BaseData.World), plus every owner's friends (kept with the overworld). Domes are worked out again whenever a rod,
 * a beacon or a switch changes.
 */
public final class Bases {
	private static final Map<ServerLevel, Bases> BY_LEVEL = new IdentityHashMap<>();
	/** owner -> who they've let in (uuid -> name), for the whole world. */
	private static final Map<UUID, LinkedHashMap<UUID, String>> FRIENDS = new HashMap<>();
	private static boolean friendsLoaded;

	final ServerLevel level;
	final LinkedHashMap<UUID, BaseData.RodSet> sets = new LinkedHashMap<>();
	final Map<BlockPos, UUID> rodAt = new HashMap<>();
	final LinkedHashMap<BlockPos, BaseData.Beacon> beacons = new LinkedHashMap<>();
	/** Every dome standing (on or off), and the ones switched on (protecting). */
	private List<Dome> domes = List.of();
	private List<Dome> guarding = List.of();
	/** Counts up with every change, so games can be sent the new shapes. */
	int version;

	private Bases(final ServerLevel level) {
		this.level = level;
		final BaseData.World saved = level.getAttached(NanoAttachments.BASES);
		if (saved != null) {
			for (BaseData.RodSet set : saved.sets()) {
				sets.put(set.id(), set);
				for (BlockPos rod : set.rods()) {
					rodAt.put(rod, set.id());
				}
			}
			for (BaseData.Beacon beacon : saved.beacons()) {
				beacons.put(beacon.pos(), beacon);
			}
		}
		rebuild();
	}

	public static Bases get(final ServerLevel level) {
		Bases bases = BY_LEVEL.get(level);
		if (bases == null) {
			bases = new Bases(level);
			BY_LEVEL.put(level, bases);
		}
		return bases;
	}

	/** Only if it's been looked at already (for checks that run very often: no domes loaded means none). */
	static @Nullable Bases loaded(final ServerLevel level) {
		return BY_LEVEL.get(level);
	}

	public static void forget() {
		BY_LEVEL.clear();
		FRIENDS.clear();
		friendsLoaded = false;
	}

	public List<Dome> domes() {
		return domes;
	}

	public List<Dome> guarding() {
		return guarding;
	}

	public BaseData.@Nullable RodSet set(final UUID id) {
		return sets.get(id);
	}

	public @Nullable UUID setAt(final BlockPos rod) {
		return rodAt.get(rod);
	}

	public java.util.Collection<BaseData.RodSet> sets() {
		return sets.values();
	}

	public java.util.Collection<BaseData.Beacon> beacons() {
		return beacons.values();
	}

	public @Nullable Dome dome(final UUID set) {
		for (Dome dome : domes) {
			if (dome.has(set)) {
				return dome;
			}
		}
		return null;
	}

	/** The dome switched on that holds this spot, if any. */
	public @Nullable Dome guardAt(final double x, final double y, final double z) {
		for (Dome dome : guarding) {
			if (dome.contains(x, y, z)) {
				return dome;
			}
		}
		return null;
	}

	/** Any dome (on or off) holding this spot. */
	public @Nullable Dome anyAt(final double x, final double y, final double z) {
		for (Dome dome : domes) {
			if (dome.contains(x, y, z)) {
				return dome;
			}
		}
		return null;
	}

	public void put(final BaseData.RodSet set) {
		final BaseData.RodSet old = sets.put(set.id(), set);
		if (old != null) {
			for (BlockPos rod : old.rods()) {
				rodAt.remove(rod);
			}
		}
		for (BlockPos rod : set.rods()) {
			rodAt.put(rod, set.id());
		}
		changed();
	}

	void putBeacon(final BaseData.Beacon beacon) {
		beacons.put(beacon.pos(), beacon);
		changed();
	}

	void removeBeacon(final BlockPos pos) {
		if (beacons.remove(pos) != null) {
			changed();
		}
	}

	/** Works the domes out again, saves, and counts a change (the games get the new shapes on the next tick). */
	void changed() {
		rebuild();
		level.setAttached(NanoAttachments.BASES, new BaseData.World(List.copyOf(sets.values()), List.copyOf(beacons.values())));
		version++;
	}

	private void rebuild() {
		final List<Dome> all = new ArrayList<>();
		for (BaseData.RodSet set : sets.values()) {
			if (!set.formed() || set.rods().size() < 3) {
				continue;
			}
			final Dome dome = Dome.of(set.id(), set.owner(), set.ownerName(), set.on() && BaseLimits.current.on(), set.sky(), set.bright(),
				set.rods(), beaconsNear(set.rods()));
			if (dome != null) {
				all.add(dome);
			}
		}
		// (1.16.1) one owner's touching domes are one dome
		domes = Dome.merged(all);
		final List<Dome> guards = new ArrayList<>();
		for (Dome dome : domes) {
			if (dome.on) {
				guards.add(dome);
			}
		}
		guarding = List.copyOf(guards);
	}

	/** How many Nanite Beacons stand within reach of any of these rods. */
	int beaconsNear(final List<BlockPos> rods) {
		int count = 0;
		for (BlockPos beacon : beacons.keySet()) {
			for (BlockPos rod : rods) {
				final double dx = beacon.getX() - rod.getX();
				final double dz = beacon.getZ() - rod.getZ();
				if (dx * dx + dz * dz <= Dome.BEACON_REACH * Dome.BEACON_REACH) {
					count++;
					break;
				}
			}
		}
		return count;
	}

	/** The domes joined with this one (one owner's domes that touch, and the ones touching those): one base. */
	public List<Dome> baseOf(final Dome dome) {
		final List<Dome> base = new ArrayList<>();
		base.add(dome);
		for (int i = 0; i < base.size(); i++) {
			for (Dome other : domes) {
				if (!base.contains(other) && other.owner.equals(dome.owner) && other.touches(base.get(i))) {
					base.add(other);
				}
			}
		}
		return base;
	}

	/** Each base in this dimension (one owner's touching domes), as lists of domes. */
	public List<List<Dome>> bases() {
		final List<List<Dome>> all = new ArrayList<>();
		final Set<Dome> seen = new HashSet<>();
		for (Dome dome : domes) {
			if (seen.add(dome)) {
				final List<Dome> base = baseOf(dome);
				seen.addAll(base);
				all.add(base);
			}
		}
		return all;
	}

	public static net.minecraft.world.phys.AABB box(final List<Dome> base) {
		net.minecraft.world.phys.AABB box = base.get(0).box;
		for (Dome dome : base) {
			box = box.minmax(dome.box);
		}
		return box;
	}

	// ---------------------------------------------------------------- friends

	private static void loadFriends(final MinecraftServer server) {
		if (friendsLoaded) {
			return;
		}
		friendsLoaded = true;
		final BaseData.Friends saved = server.overworld().getAttached(NanoAttachments.BASE_FRIENDS);
		if (saved != null) {
			saved.of().forEach((owner, list) -> {
				final LinkedHashMap<UUID, String> names = new LinkedHashMap<>();
				for (BaseData.Friend friend : list) {
					names.put(friend.id(), friend.name());
				}
				FRIENDS.put(owner, names);
			});
		}
	}

	private static void saveFriends(final MinecraftServer server) {
		final Map<UUID, List<BaseData.Friend>> out = new HashMap<>();
		FRIENDS.forEach((owner, names) -> {
			final List<BaseData.Friend> list = new ArrayList<>();
			names.forEach((id, name) -> list.add(new BaseData.Friend(id, name)));
			if (!list.isEmpty()) {
				out.put(owner, list);
			}
		});
		server.overworld().setAttached(NanoAttachments.BASE_FRIENDS, new BaseData.Friends(out));
	}

	public static boolean isFriend(final MinecraftServer server, final UUID owner, final UUID who) {
		loadFriends(server);
		final LinkedHashMap<UUID, String> names = FRIENDS.get(owner);
		return names != null && names.containsKey(who);
	}

	public static Map<UUID, String> friendsOf(final MinecraftServer server, final UUID owner) {
		loadFriends(server);
		final LinkedHashMap<UUID, String> names = FRIENDS.get(owner);
		return names == null ? Map.of() : java.util.Collections.unmodifiableMap(names);
	}

	public static void setFriend(final MinecraftServer server, final UUID owner, final UUID who, final String name, final boolean in) {
		loadFriends(server);
		final LinkedHashMap<UUID, String> names = FRIENDS.computeIfAbsent(owner, k -> new LinkedHashMap<>());
		if (in) {
			names.put(who, name);
		} else {
			names.remove(who);
		}
		saveFriends(server);
		// every dimension's games need to hear who may do what
		for (Bases bases : BY_LEVEL.values()) {
			bases.version++;
		}
	}
}
