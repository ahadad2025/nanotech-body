package nanotechbody.base;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;

/** What a world keeps about Nanite Base Protection: the rod sets in each dimension, Nanite Beacons, and who's let in. */
public final class BaseData {
	private BaseData() {
	}

	/**
	 * One crafted set of 4 rods: whose it is, where its rods stand in this dimension (down to none), whether its dome has
	 * formed (all 4 down once), whether it's switched on, how it looks inside (sky 0 real, 1 always day, 2 sunset;
	 * bright 0 to 4).
	 */
	public record RodSet(UUID id, UUID owner, String ownerName, List<BlockPos> rods, boolean formed, boolean on, int sky, int bright) {
		public static final Codec<RodSet> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			UUIDUtil.CODEC.fieldOf("id").forGetter(RodSet::id),
			UUIDUtil.CODEC.fieldOf("owner").forGetter(RodSet::owner),
			Codec.STRING.optionalFieldOf("owner_name", "").forGetter(RodSet::ownerName),
			BlockPos.CODEC.listOf().optionalFieldOf("rods", List.of()).forGetter(RodSet::rods),
			Codec.BOOL.optionalFieldOf("formed", false).forGetter(RodSet::formed),
			Codec.BOOL.optionalFieldOf("on", true).forGetter(RodSet::on),
			Codec.INT.optionalFieldOf("sky", 0).forGetter(RodSet::sky),
			Codec.INT.optionalFieldOf("bright", 2).forGetter(RodSet::bright)
		).apply(instance, RodSet::new));

		public RodSet withRods(final List<BlockPos> now) {
			return new RodSet(id, owner, ownerName, List.copyOf(now), formed, on, sky, bright);
		}

		public RodSet formedNow() {
			return new RodSet(id, owner, ownerName, rods, true, on, sky, bright);
		}

		public RodSet switched(final boolean now) {
			return new RodSet(id, owner, ownerName, rods, formed, now, sky, bright);
		}

		public RodSet look(final int newSky, final int newBright) {
			return new RodSet(id, owner, ownerName, rods, formed, on, newSky, newBright);
		}
	}

	/**
	 * A Nanite Beacon: who made it, the powers paid for (bits: 0 speed, 1 haste, 2 resistance, 3 jump boost, 4 strength,
	 * 5 regeneration), who gets them (0 its maker, 1 its maker and friends, 2 everyone), (1.19.5) how big its pyramid was
	 * when last seen (its signal goes out even while it's far off and not loaded) and its custom effect, from a potion.
	 */
	public record Beacon(BlockPos pos, UUID owner, String ownerName, int powers, int audience, int levels,
		List<nanotechbody.beacon.BeaconPowers.Custom> custom) {
		public static final Codec<Beacon> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			BlockPos.CODEC.fieldOf("pos").forGetter(Beacon::pos),
			UUIDUtil.CODEC.fieldOf("owner").forGetter(Beacon::owner),
			Codec.STRING.optionalFieldOf("owner_name", "").forGetter(Beacon::ownerName),
			Codec.INT.optionalFieldOf("powers", 0).forGetter(Beacon::powers),
			Codec.INT.optionalFieldOf("audience", 2).forGetter(Beacon::audience),
			Codec.INT.optionalFieldOf("levels", -1).forGetter(Beacon::levels),
			nanotechbody.beacon.BeaconPowers.Custom.CODEC.listOf().optionalFieldOf("custom", List.of()).forGetter(Beacon::custom)
		).apply(instance, Beacon::new));

		public Beacon withPowers(final int now) {
			return new Beacon(pos, owner, ownerName, now, audience, levels, custom);
		}

		public Beacon withAudience(final int now) {
			return new Beacon(pos, owner, ownerName, powers, now, levels, custom);
		}

		public Beacon withLevels(final int now) {
			return new Beacon(pos, owner, ownerName, powers, audience, now, custom);
		}

		public Beacon withCustom(final List<nanotechbody.beacon.BeaconPowers.Custom> now) {
			return new Beacon(pos, owner, ownerName, powers, audience, levels, List.copyOf(now));
		}

		/** What it gives (for the item, when it's broken). */
		public nanotechbody.beacon.BeaconPowers given() {
			return new nanotechbody.beacon.BeaconPowers(powers, custom);
		}
	}

	/** Everything for one dimension. */
	public record World(List<RodSet> sets, List<Beacon> beacons) {
		public static final World EMPTY = new World(List.of(), List.of());
		public static final Codec<World> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			RodSet.CODEC.listOf().optionalFieldOf("sets", List.of()).forGetter(World::sets),
			Beacon.CODEC.listOf().optionalFieldOf("beacons", List.of()).forGetter(World::beacons)
		).apply(instance, World::new));
	}

	/** Someone let into a base (kept with their name, to list them while they're away). */
	public record Friend(UUID id, String name) {
		public static final Codec<Friend> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			UUIDUtil.CODEC.fieldOf("id").forGetter(Friend::id),
			Codec.STRING.optionalFieldOf("name", "").forGetter(Friend::name)
		).apply(instance, Friend::new));
	}

	/** Each owner's friends, for all of their domes (kept with the overworld). */
	public record Friends(Map<UUID, List<Friend>> of) {
		public static final Friends EMPTY = new Friends(Map.of());
		public static final Codec<Friends> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Friend.CODEC.listOf())
			.xmap(Friends::new, Friends::of);
	}
}
