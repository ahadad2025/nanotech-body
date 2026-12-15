package nanotechbody.base;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import nanotechbody.NanotechBody;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** What the server tells each game about domes (their shapes, ripples, rising and falling), and what the Base screen sends back. */
public final class BasePayloads {
	private BasePayloads() {
	}

	private static Identifier id(final String path) {
		return Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, path);
	}

	/** One rod set as a game needs it (it works the dome's shape out itself, with Dome.of). */
	public record SetView(UUID id, UUID owner, String ownerName, List<BlockPos> rods, boolean formed, boolean on, int sky, int bright,
		int beacons) {
		public static final StreamCodec<RegistryFriendlyByteBuf, SetView> CODEC = StreamCodec.composite(
			UUIDUtil.STREAM_CODEC, SetView::id,
			UUIDUtil.STREAM_CODEC, SetView::owner,
			ByteBufCodecs.STRING_UTF8, SetView::ownerName,
			BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(8)), SetView::rods,
			ByteBufCodecs.BOOL, SetView::formed,
			ByteBufCodecs.BOOL, SetView::on,
			ByteBufCodecs.VAR_INT, SetView::sky,
			ByteBufCodecs.VAR_INT, SetView::bright,
			ByteBufCodecs.VAR_INT, SetView::beacons,
			SetView::new);

		public Dome dome() {
			return formed ? Dome.of(id, owner, ownerName, on, sky, bright, rods, beacons) : null;
		}
	}

	/** Every rod set in the player's dimension, the ones they're let into, and the rods they can't break. */
	public record Sync(List<SetView> sets, List<UUID> trusted, List<BlockPos> notMine, List<BlockPos> beacons) implements CustomPacketPayload {
		public static final Type<Sync> TYPE = new Type<>(id("domes"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Sync> CODEC = StreamCodec.composite(
			SetView.CODEC.apply(ByteBufCodecs.list()), Sync::sets,
			UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs.list()), Sync::trusted,
			BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list()), Sync::notMine,
			BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list()), Sync::beacons,
			Sync::new);

		@Override
		public Type<Sync> type() {
			return TYPE;
		}
	}

	/** Something met a dome here: a ripple runs out over it (kind 0 a mob at the wall, 1 a mob put out, 2 a shot). */
	public record Ripple(Vec3 at, int kind) implements CustomPacketPayload {
		public static final Type<Ripple> TYPE = new Type<>(id("dome_ripple"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Ripple> CODEC = StreamCodec.composite(
			Vec3.STREAM_CODEC, Ripple::at,
			ByteBufCodecs.VAR_INT, Ripple::kind,
			Ripple::new);

		@Override
		public Type<Ripple> type() {
			return TYPE;
		}
	}

	/** A dome just went up (light runs between its rods and sweeps up over it) or came down. */
	public record Formed(UUID set, boolean up) implements CustomPacketPayload {
		public static final Type<Formed> TYPE = new Type<>(id("dome_formed"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Formed> CODEC = StreamCodec.composite(
			UUIDUtil.STREAM_CODEC, Formed::set,
			ByteBufCodecs.BOOL, Formed::up,
			Formed::new);

		@Override
		public Type<Formed> type() {
			return TYPE;
		}
	}

	/** Open the Base screen (see BaseScreenServer.View). */
	public record Screen(BaseScreenServer.View view) implements CustomPacketPayload {
		public static final Type<Screen> TYPE = new Type<>(id("base_screen"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Screen> CODEC = StreamCodec.composite(
			BaseScreenServer.View.CODEC, Screen::view,
			Screen::new);

		@Override
		public Type<Screen> type() {
			return TYPE;
		}
	}

	/** A choice on the Base screen (see BaseScreenServer for the actions). */
	public record Act(UUID set, int action, int value, UUID who, String name) implements CustomPacketPayload {
		public static final Type<Act> TYPE = new Type<>(id("base_act"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Act> CODEC = StreamCodec.composite(
			UUIDUtil.STREAM_CODEC, Act::set,
			ByteBufCodecs.VAR_INT, Act::action,
			ByteBufCodecs.VAR_INT, Act::value,
			UUIDUtil.STREAM_CODEC, Act::who,
			ByteBufCodecs.STRING_UTF8, Act::name,
			Act::new);

		@Override
		public Type<Act> type() {
			return TYPE;
		}
	}

	public static void register() {
		PayloadTypeRegistry.clientboundPlay().register(Sync.TYPE, Sync.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Ripple.TYPE, Ripple.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Formed.TYPE, Formed.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Screen.TYPE, Screen.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Act.TYPE, Act.CODEC);
	}

	// ---------------------------------------------------------------- sending

	/** What each player was last sent: their dimension and that dimension's change count. */
	private static final Map<UUID, String> SENT = new HashMap<>();

	public static void forget(final UUID player) {
		SENT.remove(player);
	}

	public static void forgetAll() {
		SENT.clear();
	}

	/** Each tick: players whose dimension changed, or whose dimension's domes did, get the new list. */
	static void tick(final ServerLevel level, final Bases bases) {
		final String now = level.dimension().identifier() + "#" + bases.version;
		for (ServerPlayer player : level.players()) {
			if (!now.equals(SENT.get(player.getUUID()))) {
				SENT.put(player.getUUID(), now);
				send(player, bases);
			}
		}
	}

	static void send(final ServerPlayer player, final Bases bases) {
		final List<SetView> sets = new ArrayList<>();
		final List<UUID> trusted = new ArrayList<>();
		final List<BlockPos> notMine = new ArrayList<>();
		for (BaseData.RodSet set : bases.sets()) {
			if (set.rods().isEmpty()) {
				continue;
			}
			sets.add(new SetView(set.id(), set.owner(), set.ownerName(), set.rods(), set.formed(), set.on() && BaseLimits.current.on(), set.sky(), set.bright(),
				bases.beaconsNear(set.rods())));
			final Dome dome = bases.dome(set.id());
			if (dome != null ? Domes.trusted(player, dome) : set.owner().equals(player.getUUID())) {
				trusted.add(set.id());
			}
			if (!set.owner().equals(player.getUUID()) && !player.canUseGameMasterBlocks()) {
				notMine.addAll(set.rods());
			}
		}
		ServerPlayNetworking.send(player, new Sync(sets, trusted, notMine, List.copyOf(bases.beacons.keySet())));
	}

	static void ripple(final ServerLevel level, final Vec3 at, final int kind) {
		final Ripple ripple = new Ripple(at, kind);
		for (ServerPlayer player : level.players()) {
			if (player.position().distanceToSqr(at) < 96.0 * 96.0) {
				ServerPlayNetworking.send(player, ripple);
			}
		}
	}

	static void formed(final ServerLevel level, final Dome dome, final boolean up) {
		final Formed formed = new Formed(dome.set, up);
		for (ServerPlayer player : level.players()) {
			ServerPlayNetworking.send(player, formed);
		}
	}
}
