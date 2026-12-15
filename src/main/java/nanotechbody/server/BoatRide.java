package nanotechbody.server;

import nanotechbody.NanotechBody;
import nanotechbody.Txt;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * A friend in your boat (1.15.0, design 41): while you're the boat, another player can right-click you to sit in the
 * back, like a boat's second seat. You steer; they look around and use what they hold (a bow, say). Dive under (crouch)
 * and they pop up at the surface; change into anything else or run aground and they're set down on the nearest ground.
 * Only players ride: the boat never scoops up mobs. (Where they sit: see BoatSeatMixin.)
 */
public final class BoatRide {
	private BoatRide() {
	}

	/** How far back from the middle of the boat the seat is (blocks), and how high above where the boat's body is. */
	public static final double SEAT_BACK = 0.35;
	public static final double SEAT_UP = 0.3;

	/** Who each boat's own game was last told is sitting in it (entity ids). */
	private static final Map<UUID, List<Integer>> SHOWN = new HashMap<>();

	public static void init() {
		UseEntityCallback.EVENT.register(BoatRide::board);
		ServerTickEvents.END_SERVER_TICK.register(BoatRide::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> SHOWN.clear());
	}

	/** Is this player a boat someone can climb into right now? */
	public static boolean boat(final @Nullable Entity entity) {
		return entity instanceof Player player && NanoAttachments.get(player).absorbed() && NanoAttachments.get(player).form() == NanoForm.BOAT;
	}

	/** Can this player climb into this boat right now (it's a boat, with room, and they're not crouching or riding something)? */
	public static boolean canBoard(final Player player, final Entity target) {
		return target != player && boat(target) && !player.isShiftKeyDown() && !player.isPassenger() && !player.isSpectator()
			&& target.getPassengers().isEmpty() && !target.isPassenger();
	}

	/** Right-clicking a player: climbing into their boat, if they're one. */
	private static InteractionResult board(final Player player, final Level level, final InteractionHand hand, final Entity target,
		final @Nullable EntityHitResult hit) {
		if (hand != InteractionHand.MAIN_HAND || !canBoard(player, target)) {
			return InteractionResult.PASS;
		}
		if (player instanceof ServerPlayer rider && target instanceof ServerPlayer boat) {
			if (!rider.startRiding(boat, true, true)) {
				return InteractionResult.PASS;
			}
			level.playSound(null, boat.getX(), boat.getY(), boat.getZ(), SoundEvents.BOAT_PADDLE_WATER, SoundSource.PLAYERS, 0.6F, 1.1F);
			boat.sendOverlayMessage(Txt.t("boat_ride.aboard", "%s climbed into your boat: you steer", rider.getDisplayName()));
			NanotechBody.event("[nanotech] {} climbed into {}'s boat", rider.getName().getString(), boat.getName().getString());
		}
		return InteractionResult.SUCCESS;
	}

	/** The boat's gone (dived, changed, ran aground): its rider gets out. */
	private static void tick(final MinecraftServer server) {
		for (ServerPlayer boat : server.getPlayerList().getPlayers()) {
			if (!boat.isVehicle() || boat(boat) && boat.isAlive()) {
				continue;
			}
			final boolean dived = boat.isInWater() && boat.isAlive();
			for (Entity rider : List.copyOf(boat.getPassengers())) {
				rider.stopRiding();
				if (!dived) {
					final Vec3 ground = ground(boat.level(), boat.blockPosition(), rider.position());
					if (ground != null) {
						rider.teleportTo(ground.x, ground.y, ground.z);
					}
					rider.resetFallDistance();
				}
			}
		}
		// The game tells everyone who can see a boat who's in it, and tells the rider, but never the boat itself
		// (players aren't normally ridden), so without this the boat would see its friend left floating where they climbed in.
		for (ServerPlayer boat : server.getPlayerList().getPlayers()) {
			final List<Integer> shown = SHOWN.get(boat.getUUID());
			if (shown == null && !boat.isVehicle()) {
				continue;
			}
			final List<Integer> riders = boat.getPassengers().stream().map(Entity::getId).toList();
			if (!riders.equals(shown)) {
				boat.connection.send(new ClientboundSetPassengersPacket(boat));
				if (riders.isEmpty()) {
					SHOWN.remove(boat.getUUID());
				} else {
					SHOWN.put(boat.getUUID(), riders);
				}
			}
		}
		if (!SHOWN.isEmpty()) {
			SHOWN.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
		}
	}

	/** The place to stand nearest the rider, out of the water, within a few blocks of where the boat ran aground (null if none). */
	private static @Nullable Vec3 ground(final ServerLevel level, final BlockPos from, final Vec3 rider) {
		Vec3 best = null;
		double bestDistance = Double.MAX_VALUE;
		for (BlockPos pos : BlockPos.betweenClosed(from.offset(-4, -3, -4), from.offset(4, 2, 4))) {
			if (!level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), net.minecraft.core.Direction.UP)
				|| !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() || !level.getFluidState(pos).isEmpty()
				|| !level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty() || level.getFluidState(pos.above()).is(FluidTags.WATER)) {
				continue;
			}
			final Vec3 spot = Vec3.atBottomCenterOf(pos);
			final double distance = spot.distanceToSqr(rider);
			if (distance < bestDistance) {
				bestDistance = distance;
				best = spot;
			}
		}
		return best;
	}

	/** Where a rider sits in this boat: in the back, facing the way the boat does. */
	public static Vec3 seat(final Player boat) {
		final double yaw = Math.toRadians(boat.yBodyRot);
		return boat.position().add(Math.sin(yaw) * SEAT_BACK, SEAT_UP, -Math.cos(yaw) * SEAT_BACK);
	}
}
