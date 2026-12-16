package nanotechbody.base;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import nanotechbody.NanotechBody;
import nanotechbody.Txt;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/**
 * The Base screen's server side: what it shows (a dome's switch, its look inside, who's let in, who's near to let in,
 * its size, and who its Nanite Beacons near it give their powers to) and what its buttons do. Its owner (or an op in
 * creative) changes things; friends can look.
 */
public final class BaseScreenServer {
	private BaseScreenServer() {
	}

	public static final int OPEN = 0;
	public static final int SWITCH = 1;
	public static final int SKY = 2;
	public static final int BRIGHT = 3;
	public static final int LET_IN = 4;
	public static final int TAKE_OUT = 5;
	public static final int AUDIENCE = 6;
	/** Beacons near a dome are the ones within this many blocks of its walls (their audience setting counts there). */
	public static final int BEACON_NEAR = 50;

	/** A player, by name. */
	public record Who(UUID id, String name) {
		public static final StreamCodec<RegistryFriendlyByteBuf, Who> CODEC = StreamCodec.composite(
			UUIDUtil.STREAM_CODEC, Who::id, ByteBufCodecs.STRING_UTF8, Who::name, Who::new);
	}

	/** The set's own facts. */
	public record Head(UUID set, String owner, boolean mine, boolean formed, boolean on, int sky, int bright, int rodsDown, int size,
		int height, int beacons, int audience) {
		public static final StreamCodec<RegistryFriendlyByteBuf, Head> CODEC = StreamCodec.composite(
			UUIDUtil.STREAM_CODEC, Head::set,
			ByteBufCodecs.STRING_UTF8, Head::owner,
			ByteBufCodecs.BOOL, Head::mine,
			ByteBufCodecs.BOOL, Head::formed,
			ByteBufCodecs.BOOL, Head::on,
			ByteBufCodecs.VAR_INT, Head::sky,
			ByteBufCodecs.VAR_INT, Head::bright,
			ByteBufCodecs.VAR_INT, Head::rodsDown,
			ByteBufCodecs.VAR_INT, Head::size,
			ByteBufCodecs.VAR_INT, Head::height,
			ByteBufCodecs.VAR_INT, Head::beacons,
			ByteBufCodecs.VAR_INT, Head::audience,
			Head::new);
	}

	/** Everything on the screen: the set, who's let in, and who's near (online, within 64 blocks) to let in. */
	public record View(Head head, List<Who> friends, List<Who> near) {
		public static final StreamCodec<RegistryFriendlyByteBuf, View> CODEC = StreamCodec.composite(
			Head.CODEC, View::head,
			Who.CODEC.apply(ByteBufCodecs.list()), View::friends,
			Who.CODEC.apply(ByteBufCodecs.list()), View::near,
			View::new);
	}

	public static void init() {
		ServerPlayNetworking.registerGlobalReceiver(BasePayloads.Act.TYPE, (payload, context) -> act(context.player(), payload));
	}

	/** Right-click on a rod: its owner and friends get the screen; anyone else is told whose it is. */
	static void openAtRod(final ServerPlayer player, final ServerLevel level, final BlockPos pos) {
		final UUID id = Bases.get(level).setAt(pos);
		final BaseData.RodSet set = id == null ? null : Bases.get(level).set(id);
		if (set == null) {
			return;
		}
		if (!mayLook(player, set)) {
			player.sendOverlayMessage(Txt.t("base.not_yours", "This is %s's base: they can let you in at one of its rods", set.ownerName())
				.withStyle(ChatFormatting.AQUA));
			return;
		}
		open(player, level, set);
	}

	private static boolean mayLook(final ServerPlayer player, final BaseData.RodSet set) {
		return mayChange(player, set) || Bases.isFriend(player.level().getServer(), set.owner(), player.getUUID());
	}

	private static boolean mayChange(final ServerPlayer player, final BaseData.RodSet set) {
		return set.owner().equals(player.getUUID()) || player.canUseGameMasterBlocks();
	}

	/** "Base" on the power wheel: the dome you're in, or else your nearest set in this dimension. */
	private static void openNearest(final ServerPlayer player) {
		final ServerLevel level = player.level();
		final Bases bases = Bases.get(level);
		final Dome in = bases.anyAt(player.getX(), player.getY() + 1.0, player.getZ());
		BaseData.RodSet best = in == null ? null : bases.set(in.set);
		if (best != null && !mayLook(player, best)) {
			best = null;
		}
		double bestDistance = Double.MAX_VALUE;
		if (best == null) {
			for (BaseData.RodSet set : bases.sets()) {
				if (!set.owner().equals(player.getUUID()) || set.rods().isEmpty()) {
					continue;
				}
				final double d = set.rods().get(0).distSqr(player.blockPosition());
				if (d < bestDistance) {
					bestDistance = d;
					best = set;
				}
			}
		}
		if (best == null) {
			player.sendOverlayMessage(Txt.t("base.none_here", "You have no Nanite Base Protection in this dimension").withStyle(ChatFormatting.AQUA));
			return;
		}
		open(player, level, best);
	}

	static void open(final ServerPlayer player, final ServerLevel level, final BaseData.RodSet set) {
		ServerPlayNetworking.send(player, new BasePayloads.Screen(view(player, level, set)));
	}

	static View view(final ServerPlayer player, final ServerLevel level, final BaseData.RodSet set) {
		final Bases bases = Bases.get(level);
		final Dome dome = bases.dome(set.id());
		final List<BaseData.Beacon> near = beaconsNear(bases, set, dome);
		final Head head = new Head(set.id(), set.ownerName(), mayChange(player, set), dome != null, set.on(), set.sky(), set.bright(),
			set.rods().size(), dome == null ? 0 : dome.size(), dome == null ? 0 : (int) (dome.top - dome.minY), dome == null ? 0 : dome.beacons,
			near.isEmpty() ? -1 : near.get(0).audience());
		final List<Who> friends = new ArrayList<>();
		final Map<UUID, String> let = Bases.friendsOf(level.getServer(), set.owner());
		let.forEach((id, name) -> friends.add(new Who(id, name)));
		final List<Who> nearby = new ArrayList<>();
		for (ServerPlayer other : level.players()) {
			if (!other.getUUID().equals(set.owner()) && !let.containsKey(other.getUUID()) && other.distanceTo(player) < 64.0F) {
				nearby.add(new Who(other.getUUID(), other.getName().getString()));
			}
		}
		return new View(head, friends, nearby);
	}

	/** The owner's Nanite Beacons within BEACON_NEAR blocks of this set's dome (or rods). */
	static List<BaseData.Beacon> beaconsNear(final Bases bases, final BaseData.RodSet set, final @Nullable Dome dome) {
		final List<BaseData.Beacon> found = new ArrayList<>();
		for (BaseData.Beacon beacon : bases.beacons()) {
			if (!beacon.owner().equals(set.owner())) {
				continue;
			}
			final boolean close = dome != null
				? dome.edge(beacon.pos().getX() + 0.5, beacon.pos().getZ() + 0.5) <= BEACON_NEAR
				: set.rods().stream().anyMatch(rod -> rod.closerThan(beacon.pos(), BEACON_NEAR));
			if (close) {
				found.add(beacon);
			}
		}
		return found;
	}

	private static void act(final ServerPlayer player, final BasePayloads.Act act) {
		if (act.action() == OPEN) {
			openNearest(player);
			return;
		}
		final ServerLevel level = player.level();
		final Bases bases = Bases.get(level);
		BaseData.RodSet set = bases.set(act.set());
		if (set == null || !mayChange(player, set)) {
			return;
		}
		// (1.16.1) a dome merged from several sets: switching it and its looks go for all of them, so it stays one dome
		final Dome before = bases.dome(set.id());
		final List<UUID> together = before != null ? before.members : List.of(set.id());
		switch (act.action()) {
			case SWITCH -> {
				for (UUID id : together) {
					final BaseData.RodSet one = bases.set(id);
					if (one != null && mayChange(player, one)) {
						bases.put(one.switched(act.value() != 0));
					}
				}
				set = bases.set(set.id());
				final Dome dome = bases.dome(set.id());
				if (set.on() && dome != null) {
					DomeGuard.clearOut(level, dome);
				}
				NanotechBody.LOG.info("[nanotech] {} switched their dome {}", player.getName().getString(), set.on() ? "on" : "off");
			}
			case SKY -> {
				for (UUID id : together) {
					final BaseData.RodSet one = bases.set(id);
					if (one != null && mayChange(player, one)) {
						bases.put(one.look(Math.floorMod(act.value(), 3), one.bright()));
					}
				}
			}
			case BRIGHT -> {
				for (UUID id : together) {
					final BaseData.RodSet one = bases.set(id);
					if (one != null && mayChange(player, one)) {
						bases.put(one.look(one.sky(), Math.max(0, Math.min(4, act.value()))));
					}
				}
			}
			case LET_IN -> Bases.setFriend(level.getServer(), set.owner(), act.who(), act.name(), true);
			case TAKE_OUT -> Bases.setFriend(level.getServer(), set.owner(), act.who(), act.name(), false);
			case AUDIENCE -> {
				for (BaseData.Beacon beacon : beaconsNear(bases, set, bases.dome(set.id()))) {
					bases.putBeacon(beacon.withAudience(Math.floorMod(act.value(), 3)));
				}
			}
			default -> {
				return;
			}
		}
		open(player, level, bases.set(act.set()));
	}
}
