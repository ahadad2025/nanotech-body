package nanotechbody.gadget;

import nanotechbody.Txt;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import nanotechbody.NanoSounds;
import nanotechbody.NanotechBody;
import nanotechbody.seed.SeedPayloads;
import nanotechbody.seed.SeedServer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The recall vials. A Recall Tonic is drunk once: stand still while the nanites take you apart, and they put you back
 * together at your bed (or wherever you'd wake up). A Recall Vial keeps working: its hub (some of your nanites, left in
 * a block you chose: your bed, a crafting table, a flower...) is where it takes you, at once, and for ten seconds after
 * you can use it again to go back where you were (then it needs a little while before it works again).
 */
public final class Recall {
	private Recall() {
	}

	/** How long you have to go back where you were (ticks): ten seconds. */
	public static final int UNDO = 200;
	/** The wait after going back, before the vial works again (ticks): thirty seconds. */
	public static final int AFTER_UNDO = 600;
	/** How long a Recall Tonic takes (ticks), standing still. */
	public static final int TONIC = 60;

	/** Where you were when a Recall Vial took you to its hub, and until when you can go back (game time). */
	public record Return(ResourceKey<Level> dimension, double x, double y, double z, float yaw, float pitch, long until) {
		public static final Codec<Return> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Level.RESOURCE_KEY_CODEC.fieldOf("dimension").forGetter(Return::dimension),
			Codec.DOUBLE.fieldOf("x").forGetter(Return::x),
			Codec.DOUBLE.fieldOf("y").forGetter(Return::y),
			Codec.DOUBLE.fieldOf("z").forGetter(Return::z),
			Codec.FLOAT.fieldOf("yaw").forGetter(Return::yaw),
			Codec.FLOAT.fieldOf("pitch").forGetter(Return::pitch),
			Codec.LONG.fieldOf("until").forGetter(Return::until)
		).apply(instance, Return::new));
		public static final StreamCodec<ByteBuf, Return> STREAM_CODEC = StreamCodec.of((buf, back) -> {
			ResourceKey.streamCodec(Registries.DIMENSION).encode(buf, back.dimension);
			buf.writeDouble(back.x);
			buf.writeDouble(back.y);
			buf.writeDouble(back.z);
			buf.writeFloat(back.yaw);
			buf.writeFloat(back.pitch);
			buf.writeLong(back.until);
		}, buf -> new Return(ResourceKey.streamCodec(Registries.DIMENSION).decode(buf), buf.readDouble(), buf.readDouble(), buf.readDouble(),
			buf.readFloat(), buf.readFloat(), buf.readLong()));
	}

	/** On a Recall Vial: the block its hub is in. */
	public static final DataComponentType<GlobalPos> HUB = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "recall_hub"),
		DataComponentType.<GlobalPos>builder().persistent(GlobalPos.CODEC).networkSynchronized(GlobalPos.STREAM_CODEC).build());
	/** On a Recall Vial that just took you to its hub: where you were. */
	public static final DataComponentType<Return> RETURN = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "recall_return"),
		DataComponentType.<Return>builder().persistent(Return.CODEC).networkSynchronized(Return.STREAM_CODEC).build());

	public static void init() {
		// the hub goes into a block before the block does its own thing (a bed, a crafting table): the Recall Vial and Hub
		// on any block, the Recall Vial crouching
		net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			final ItemStack held = player.getItemInHand(hand);
			if (player.isSpectator() || !held.is(Gadgets.RECALL_VIAL_AND_HUB) && !(held.is(Gadgets.RECALL_VIAL) && player.isShiftKeyDown())) {
				return net.minecraft.world.InteractionResult.PASS;
			}
			return RecallVialItem.placeHub(player, level, hand, hit.getBlockPos());
		});
		// while you can still go back: how long you have left, on your screen; once it's over, the vial forgets
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 10 != 0) {
				return;
			}
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				final long now = player.level().getGameTime();
				for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
					final ItemStack stack = player.getInventory().getItem(slot);
					final Return back = stack.get(RETURN);
					if (back == null) {
						continue;
					}
					if (back.until <= now) {
						stack.remove(RETURN);
					} else if (server.getTickCount() % 20 == 0) {
						player.sendOverlayMessage(Txt.t("recall.go_back_seconds", "Use the Recall Vial again to go back: %s s", (back.until - now + 19) / 20));
					}
				}
			}
		});
	}

	/** Can a player stand here (feet in this block): room for them, nothing hot, something under them (or water)? */
	private static boolean standable(final ServerLevel level, final ServerPlayer player, final BlockPos feet) {
		final AABB box = player.getDimensions(Pose.STANDING).makeBoundingBox(Vec3.atBottomCenterOf(feet));
		if (!level.noCollision(player, box)) {
			return false;
		}
		for (BlockPos at : new BlockPos[] {feet, feet.above()}) {
			if (level.getFluidState(at).is(net.minecraft.tags.FluidTags.LAVA) || level.getBlockState(at).is(net.minecraft.tags.BlockTags.FIRE)) {
				return false;
			}
		}
		final BlockPos below = feet.below();
		return !level.getBlockState(below).getCollisionShape(level, below).isEmpty() || level.getFluidState(feet).is(net.minecraft.tags.FluidTags.WATER);
	}

	/**
	 * Loads the ground around a spot (from another world, it may not be loaded: the game counts the blocks of ground that
	 * isn't loaded as empty when it looks for room, which would put you inside a wall).
	 */
	private static void load(final ServerLevel level, final BlockPos at, final int reach) {
		for (int cx = (at.getX() - reach) >> 4; cx <= (at.getX() + reach) >> 4; cx++) {
			for (int cz = (at.getZ() - reach) >> 4; cz <= (at.getZ() + reach) >> 4; cz++) {
				level.getChunk(cx, cz);
			}
		}
	}

	/** The nearest place to stand at a block: on it, beside it, or a little further off (null if it's boxed in). */
	static @Nullable Vec3 standNear(final ServerLevel level, final ServerPlayer player, final BlockPos block) {
		load(level, block, 2);
		BlockPos best = null;
		double bestDistance = Double.MAX_VALUE;
		for (BlockPos at : BlockPos.betweenClosed(block.offset(-2, -1, -2), block.offset(2, 2, 2))) {
			// beside it first, then on top of it, then further off (and below last)
			final double distance = at.distSqr(block) + (at.getY() > block.getY() ? 0.5 : 0.0) + (at.getY() < block.getY() ? 1.0 : 0.0);
			if (distance < bestDistance && standable(level, player, at)) {
				best = at.immutable();
				bestDistance = distance;
			}
		}
		return best == null ? null : Vec3.atBottomCenterOf(best);
	}

	// ---------------------------------------------------------------- no bed: your base (1.19.0)

	/** How far from a base's middle a Recall Tonic looks for room to stand (blocks), and how far up or down. */
	static final int BASE_REACH = 16;
	static final int BASE_RISE = 8;

	/** One of your bases: the dome, and the world it's in. */
	public record YourBase(ServerLevel level, nanotechbody.base.Dome dome) {
		/** Its middle, at the height its rods stand at (where the scan points). */
		public BlockPos middle() {
			return new BlockPos(net.minecraft.util.Mth.floor(dome.cx), ground(dome), net.minecraft.util.Mth.floor(dome.cz));
		}
	}

	/** The height a base's rods stand at, on average (the ground it's on). */
	static int ground(final nanotechbody.base.Dome dome) {
		if (dome.rods.isEmpty()) {
			return dome.minY + nanotechbody.base.Dome.BELOW;
		}
		long sum = 0;
		for (BlockPos rod : dome.rods) {
			sum += rod.getY();
		}
		return Math.round((float) sum / dome.rods.size());
	}

	/**
	 * Your bases (domes you own, on or off), in the order a Recall Tonic tries them when you have no bed: the world you're
	 * in first, then the Overworld, then any other; in each, the biggest first (more than one is most likely a home and
	 * an outpost or two, and home is the big one).
	 */
	public static java.util.List<YourBase> yourBases(final ServerPlayer player) {
		final java.util.List<YourBase> all = new java.util.ArrayList<>();
		for (ServerLevel level : player.level().getServer().getAllLevels()) {
			for (nanotechbody.base.Dome dome : nanotechbody.base.Bases.get(level).domes()) {
				if (dome.owner.equals(player.getUUID())) {
					all.add(new YourBase(level, dome));
				}
			}
		}
		final ServerLevel here = player.level();
		all.sort(java.util.Comparator.<YourBase>comparingInt(base -> base.level == here ? 0 : base.level.dimension() == Level.OVERWORLD ? 1 : 2)
			.thenComparing(java.util.Comparator.comparingDouble((YourBase base) -> base.dome.area()).reversed()));
		return all;
	}

	/** Where a Recall Tonic puts you at a base: the world, and the spot (null if you have no base with room to stand). */
	public record BaseSpot(ServerLevel level, Vec3 at) {
	}

	/** No bed: the first of your bases with room to stand (see yourBases). */
	public static @Nullable BaseSpot baseSpot(final ServerPlayer player) {
		for (YourBase base : yourBases(player)) {
			final Vec3 at = standAtBase(base.level, player, base.dome);
			if (at != null) {
				return new BaseSpot(base.level, at);
			}
		}
		return null;
	}

	/** How much a block up or down counts against a spot, as blocks across: so a roof 4 up loses to the ground 12 away. */
	static final double UP_COUNTS = 3.0;

	/**
	 * The spot to stand at a base: inside it, as near its middle as there's room, and at about the height its rods stand
	 * at (a block up or down counts as three across: so the floor of a house in the middle, or the ground beside it, rather
	 * than its roof), or on the ground's top where that's all there is; dry if anywhere's dry; else beside one of its rods.
	 */
	static @Nullable Vec3 standAtBase(final ServerLevel level, final ServerPlayer player, final nanotechbody.base.Dome dome) {
		final int ground = ground(dome);
		final int midX = net.minecraft.util.Mth.floor(dome.cx);
		final int midZ = net.minecraft.util.Mth.floor(dome.cz);
		load(level, new BlockPos(midX, ground, midZ), BASE_REACH);
		final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
		BlockPos best = null;
		double bestScore = Double.MAX_VALUE;
		BlockPos wet = null;
		double wetScore = Double.MAX_VALUE;
		// ring by ring outward (each ring's spots are at least r across), until no nearer spot could be left
		for (int r = 0; r <= BASE_REACH; r++) {
			if ((double) r * r >= bestScore) {
				break;
			}
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
						continue; // this ring only: the nearer ones were looked at already
					}
					// near the rods' height first (0, +1, -1, +2, -2...), then the ground's top there
					final int surface = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, midX + dx, midZ + dz);
					for (int i = 0; i <= 2 * BASE_RISE + 1; i++) {
						final int y = i > 2 * BASE_RISE ? surface : ground + (i + 1) / 2 * (i % 2 == 1 ? 1 : -1);
						final double up = (y - ground) * UP_COUNTS;
						final double score = dx * dx + dz * dz + up * up;
						if (score >= bestScore) {
							continue;
						}
						at.set(midX + dx, y, midZ + dz);
						if (!dome.contains(at) || !standable(level, player, at)) {
							continue;
						}
						if (level.getFluidState(at).is(net.minecraft.tags.FluidTags.WATER)) {
							if (score < wetScore) {
								wet = at.immutable();
								wetScore = score;
							}
							continue;
						}
						best = at.immutable();
						bestScore = score;
					}
				}
			}
		}
		if (best != null) {
			return Vec3.atBottomCenterOf(best);
		}
		if (wet != null) {
			return Vec3.atBottomCenterOf(wet);
		}
		for (BlockPos rod : dome.rods) {
			final Vec3 near = standNear(level, player, rod);
			if (near != null) {
				return near;
			}
		}
		return null;
	}

	/** Takes a player somewhere (another dimension too), nanites coming apart here and coming together there. */
	static void move(final ServerPlayer player, final ServerLevel to, final Vec3 where, final float yaw, final float pitch) {
		final ServerLevel from = player.level();
		final BlockPos fromPos = player.blockPosition();
		SeedServer.effect(from, fromPos, SeedPayloads.Effect.RECALL_OUT, Math.round(player.getBbHeight() * 100.0F));
		from.playSound(null, player.getX(), player.getY(), player.getZ(), NanoSounds.SCATTER, SoundSource.PLAYERS, 0.9F, 1.1F);
		from.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.CHORUS_FRUIT_TELEPORT, SoundSource.PLAYERS, 0.5F, 1.4F);
		player.teleport(new TeleportTransition(to, where, Vec3.ZERO, yaw, pitch, TeleportTransition.DO_NOTHING));
		player.resetFallDistance();
		SeedServer.effect(to, BlockPos.containing(where), SeedPayloads.Effect.RECALL_IN, Math.round(player.getBbHeight() * 100.0F));
		to.playSound(null, where.x, where.y, where.z, NanoSounds.GATHER, SoundSource.PLAYERS, 0.9F, 1.1F);
	}
}
